package kr.ansimzip.timeline.repository;

import java.util.EnumMap;
import java.util.Map;
import kr.ansimzip.timeline.domain.TaskCode;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** 결과를 다시 여는 ID만 읽는다. 업로드 여부로 완료 상태를 바꾸지 않는다. */
@Repository
public class RegistryTaskRepository {
    private final JdbcTemplate jdbc;

    public RegistryTaskRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Map<TaskCode, Long> latestIds(long userId) {
        return jdbc.query(
                "select purpose, max(id) as id from registry_check where user_id=? group by purpose",
                rs -> {
                    Map<TaskCode, Long> ids = new EnumMap<>(TaskCode.class);
                    while (rs.next()) {
                        TaskCode code =
                                switch (rs.getString("purpose")) {
                                    case "BEFORE_CONTRACT" -> TaskCode.REGISTRY_BEFORE_CONTRACT;
                                    case "BEFORE_BALANCE" -> TaskCode.REGISTRY_BEFORE_BALANCE;
                                    case "AFTER_MOVE_IN" -> TaskCode.REGISTRY_AFTER_MOVE_IN;
                                    default ->
                                            throw new IllegalStateException(
                                                    "Unknown registry purpose");
                                };
                        ids.put(code, rs.getLong("id"));
                    }
                    return ids;
                },
                userId);
    }
}
