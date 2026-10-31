package kr.ansimzip.common.job;

import java.time.Duration;
import java.util.Optional;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** {@code job:{uuid}} 키에 JSON 으로 30분 보관 (API.md 2-4). 결과 본문도 여기 같이 들어가므로 DB 에 남지 않는다. */
@Component
public class RedisJobStore implements JobStore {

    static final Duration TTL = Duration.ofMinutes(30);
    private static final String PREFIX = "job:";

    private final StringRedisTemplate redis;
    private final JsonMapper jsonMapper;

    public RedisJobStore(StringRedisTemplate redis, JsonMapper jsonMapper) {
        this.redis = redis;
        this.jsonMapper = jsonMapper;
    }

    @Override
    public void save(Job job) {
        redis.opsForValue().set(PREFIX + job.jobId(), jsonMapper.writeValueAsString(job), TTL);
    }

    @Override
    public Optional<Job> find(String jobId) {
        String json = redis.opsForValue().get(PREFIX + jobId);
        return Optional.ofNullable(json).map(j -> jsonMapper.readValue(j, Job.class));
    }
}
