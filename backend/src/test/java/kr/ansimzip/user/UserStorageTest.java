package kr.ansimzip.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import kr.ansimzip.auth.domain.Language;
import kr.ansimzip.auth.domain.User;
import kr.ansimzip.auth.repository.UserRepository;
import kr.ansimzip.common.error.ApiException;
import kr.ansimzip.common.error.ErrorCode;
import kr.ansimzip.common.error.FieldErrorDto;
import kr.ansimzip.common.error.FieldErrorDto.Reason;
import kr.ansimzip.user.service.UserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@Import(UserStorageTest.TimeConfig.class)
class UserStorageTest {

    static final Instant NOW = Instant.parse("2026-11-08T03:00:00Z");

    @TestConfiguration
    static class TimeConfig {
        @Bean
        @Primary
        Clock userClock() {
            return Clock.fixed(NOW, ZoneOffset.UTC);
        }
    }

    @Autowired UserService service;
    @Autowired UserRepository users;
    @Autowired JdbcTemplate jdbc;
    @Autowired JsonMapper json;
    final List<Long> ids = new ArrayList<>();

    long user() {
        long id =
                users.saveAndFlush(
                                User.dev(
                                        "me-" + UUID.randomUUID().toString().substring(0, 8),
                                        OffsetDateTime.now()))
                        .getId();
        ids.add(id);
        return id;
    }

    @AfterEach
    void cleanup() {
        ids.forEach(id -> users.findById(id).ifPresent(users::delete));
    }

    User patch(long id, String body) {
        return service.update(id, json.readTree(body));
    }

    List<FieldErrorDto> errorsOf(long id, String body) {
        try {
            patch(id, body);
        } catch (ApiException e) {
            assertThat(e.getCode()).isEqualTo(ErrorCode.VALIDATION_FAILED);
            return e.getErrors();
        }
        throw new AssertionError("400 이어야 한다: " + body);
    }

    @Test
    void 보낸_키만_바뀌고_나머지는_그대로() {
        long id = user();

        patch(id, "{\"nickname\":\"  새 이름  \"}");
        User saved = users.findById(id).orElseThrow();

        assertThat(saved.getNickname()).isEqualTo("새 이름");
        assertThat(saved.getLanguage()).isEqualTo(Language.KO);
        assertThat(saved.isNotificationEnabled()).isTrue();
        // 닉네임만 바꾼 건 온보딩이 아니다
        assertThat(saved.getOnboardedAt()).isNull();
    }

    @Test
    void 언어나_외국인_여부가_처음_들어오면_onboardedAt을_한_번만_기록한다() {
        long id = user();

        patch(id, "{\"isForeigner\":true,\"language\":\"en\"}");
        OffsetDateTime first = users.findById(id).orElseThrow().getOnboardedAt();
        assertThat(first.toInstant()).isEqualTo(NOW);

        jdbc.update(
                "update users set onboarded_at = onboarded_at - interval '1 day' where id=?", id);
        patch(id, "{\"language\":\"vi\"}");
        User saved = users.findById(id).orElseThrow();

        assertThat(saved.isForeigner()).isTrue();
        assertThat(saved.getLanguage()).isEqualTo(Language.VI);
        assertThat(saved.getOnboardedAt().toInstant()).isEqualTo(NOW.minusSeconds(86_400));
    }

    @Test
    void 잘못된_값은_칸마다_이유를_모아_400() {
        long id = user();

        assertThat(
                        errorsOf(
                                id,
                                "{\"nickname\":null,\"isForeigner\":\"yes\","
                                        + "\"language\":\"fr\",\"notificationEnabled\":null}"))
                .containsExactly(
                        new FieldErrorDto("nickname", Reason.REQUIRED),
                        new FieldErrorDto("isForeigner", Reason.INVALID_FORMAT),
                        new FieldErrorDto("language", Reason.INVALID_FORMAT),
                        new FieldErrorDto("notificationEnabled", Reason.REQUIRED));
        assertThat(errorsOf(id, "{\"nickname\":\"   \"}"))
                .containsExactly(new FieldErrorDto("nickname", Reason.REQUIRED));
        assertThat(errorsOf(id, "{\"nickname\":\"가나다라마바사아자차카타파하가나다라마바사\"}"))
                .containsExactly(new FieldErrorDto("nickname", Reason.TOO_LONG));
        assertThat(errorsOf(id, "{\"nickname\":\"줄\\n바꿈\"}"))
                .containsExactly(new FieldErrorDto("nickname", Reason.INVALID_FORMAT));
        assertThat(errorsOf(id, "[]"))
                .containsExactly(new FieldErrorDto("body", Reason.INVALID_FORMAT));

        // 하나라도 틀리면 아무것도 바꾸지 않는다
        assertThat(users.findById(id).orElseThrow().getNickname()).startsWith("me-");
    }

    @Test
    void 이모지가_섞여도_20글자까지는_저장된다() {
        long id = user();
        String twenty = "가".repeat(19) + "🏠"; // 글자 20개, Java length 21

        patch(id, "{\"nickname\":\"" + twenty + "\"}");

        assertThat(users.findById(id).orElseThrow().getNickname()).isEqualTo(twenty);
    }

    @Test
    void 탈퇴하면_회원과_내_데이터가_모두_지워지고_다른_회원은_남는다() {
        long me = user();
        long other = user();
        for (long id : List.of(me, other)) {
            jdbc.update(
                    "insert into task_status (user_id, task_code, status, updated_at)"
                            + " values (?, 'DEFAULTER_LIST', 'DONE', now())",
                    id);
        }

        service.delete(me);

        assertThat(users.findById(me)).isEmpty();
        assertThat(count("task_status", me)).isZero();
        assertThat(users.findById(other)).isPresent();
        assertThat(count("task_status", other)).isOne();
    }

    @Test
    void 이미_탈퇴한_회원이면_401_AUTH_REQUIRED() {
        long id = user();
        service.delete(id);

        assertThatThrownBy(() -> service.delete(id))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).getCode())
                .isEqualTo(ErrorCode.AUTH_REQUIRED);
        assertThatThrownBy(() -> patch(id, "{}"))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).getCode())
                .isEqualTo(ErrorCode.AUTH_REQUIRED);
    }

    int count(String table, long userId) {
        return jdbc.queryForObject(
                "select count(*) from " + table + " where user_id=?", Integer.class, userId);
    }
}
