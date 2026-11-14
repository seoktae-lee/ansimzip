package kr.ansimzip.timeline;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import jakarta.servlet.http.Cookie;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import kr.ansimzip.common.ai.LlmClient;
import kr.ansimzip.common.job.*;
import kr.ansimzip.timeline.service.ScheduleExtractionService.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.session.Session;
import org.springframework.session.SessionRepository;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@AutoConfigureMockMvc
class ScheduleExtractionIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired JobService jobs;
    @Autowired StringRedisTemplate redis;
    @Autowired JdbcTemplate jdbc;
    @Autowired JsonMapper json;
    @Autowired SessionRepository<?> sessions;
    final List<String> sessionIds = new ArrayList<>();
    @MockitoBean LlmClient llm;

    <S extends Session> Cookie session(SessionRepository<S> repository, long id) {
        S s = repository.createSession();
        s.setAttribute("ansimzip.userId", id);
        repository.save(s);
        sessionIds.add(s.getId());
        return new Cookie(
                "SESSION",
                Base64.getEncoder()
                        .encodeToString(
                                s.getId().getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }

    @AfterEach
    void clearSessions() {
        sessionIds.forEach(sessions::deleteById);
    }

    @Test
    void acceptedJobIsPrivateAndNeverSavesConversationOrSchedule() throws Exception {
        when(llm.completeJson(any(), eq(RawResult.class)))
                .thenReturn(
                        new RawResult(List.of(new RawCandidate("BALANCE", "2026-11-28", null))));
        long contracts = jdbc.queryForObject("select count(*) from contract", Long.class);
        long events = jdbc.queryForObject("select count(*) from timeline_event", Long.class);
        String response =
                mvc.perform(
                                post("/api/v1/schedule-extractions")
                                        .cookie(session(sessions, 9137001))
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                "{\"text\":\"[김안심] +82 10-1234-5678 잔금은 11월28일\"}"))
                        .andExpect(status().isAccepted())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        String id = json.readTree(response).path("jobId").asString();
        try {
            Job job = null;
            for (int i = 0; i < 100; i++) {
                job = jobs.get(id, 9137001L);
                if (job.status() == JobStatus.DONE || job.status() == JobStatus.FAILED) break;
                Thread.sleep(20);
            }
            assertThat(job.status()).isEqualTo(JobStatus.DONE);
            mvc.perform(get("/api/v1/jobs/" + id).cookie(session(sessions, 9137001)))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Cache-Control", "no-store, private"))
                    .andExpect(jsonPath("$.result.candidates[0].date").value("2026-11-28"));
            mvc.perform(get("/api/v1/jobs/" + id).cookie(session(sessions, 9137002)))
                    .andExpect(status().isForbidden());
            mvc.perform(get("/api/v1/jobs/" + id)).andExpect(status().isUnauthorized());
            assertThat(redis.opsForValue().get("job:" + id))
                    .doesNotContain("김안심", "1234-5678", "잔금은", "[참여자]");
            assertThat(jdbc.queryForObject("select count(*) from contract", Long.class))
                    .isEqualTo(contracts);
            assertThat(jdbc.queryForObject("select count(*) from timeline_event", Long.class))
                    .isEqualTo(events);
        } finally {
            redis.delete("job:" + id);
        }
    }
}
