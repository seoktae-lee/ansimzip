package kr.ansimzip.common;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 서버 · DB · 마이그레이션이 모두 살아있는지 한 번에 확인하는 엔드포인트. 배포 파이프라인이 제대로 돌았는지 여기로 확인한다. */
@RestController
@RequestMapping("/api/v1")
public class HealthController {

    private final JdbcTemplate jdbcTemplate;
    private final Clock clock;

    public HealthController(JdbcTemplate jdbcTemplate, Clock clock) {
        this.jdbcTemplate = jdbcTemplate;
        this.clock = clock;
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", "UP");
        body.put("time", OffsetDateTime.now(clock).toString());

        try {
            String initialized =
                    jdbcTemplate.queryForObject(
                            "select value from app_meta where key = 'schema_initialized'",
                            String.class);
            body.put("database", "connected");
            body.put("migration", "true".equals(initialized) ? "applied" : "unknown");
        } catch (Exception e) {
            body.put("database", "unreachable");
            body.put("migration", "unknown");
        }
        return body;
    }
}
