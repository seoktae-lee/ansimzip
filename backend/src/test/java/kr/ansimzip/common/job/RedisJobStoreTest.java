package kr.ansimzip.common.job;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import tools.jackson.databind.json.JsonMapper;

/** 실제 Redis 에 넣고 다시 읽어서 결과 본문(JsonNode)·시각이 그대로 돌아오는지 본다. 로컬 Docker / CI Redis 필요. */
@SpringBootTest
class RedisJobStoreTest {

    @Autowired RedisJobStore store;
    @Autowired StringRedisTemplate redis;
    @Autowired JsonMapper jsonMapper;

    @Test
    void 저장하고_다시_읽으면_같고_30분_뒤_사라진다() {
        String jobId = UUID.randomUUID().toString();
        Job job =
                Job.pending(
                                jobId,
                                JobType.SCHEDULE_EXTRACTION,
                                List.of("A"),
                                7L,
                                OffsetDateTime.parse("2026-11-01T09:00:00+09:00"))
                        .done(null, jsonMapper.readTree("{\"isEmpty\":true,\"candidates\":[]}"));

        store.save(job);

        assertThat(store.find(jobId)).contains(job);
        Long ttl = redis.getExpire("job:" + jobId);
        assertThat(ttl).isBetween(RedisJobStore.TTL.toSeconds() - 5, RedisJobStore.TTL.toSeconds());
        redis.delete("job:" + jobId);
    }
}
