package kr.ansimzip.timeline.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import kr.ansimzip.timeline.domain.*;
import kr.ansimzip.timeline.dto.TaskStatusResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class TaskStatusRepository {
    private final JdbcTemplate jdbc;

    public TaskStatusRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<TaskStatusResponse> find(long userId, TaskCode code) {
        return jdbc
                .query(
                        "select task_code, status, updated_at from task_status where user_id=? and task_code=?",
                        TaskStatusRepository::row,
                        userId,
                        code.name())
                .stream()
                .findFirst();
    }

    public java.util.List<TaskStatusResponse> findAll(long userId) {
        return jdbc.query(
                "select task_code, status, updated_at from task_status where user_id=?",
                TaskStatusRepository::row,
                userId);
    }

    public void save(long userId, TaskStatusResponse value) {
        jdbc.update(
                """
            insert into task_status(user_id, task_code, status, updated_at) values(?,?,?,?)
            on conflict(user_id,task_code) do update set status=excluded.status, updated_at=excluded.updated_at
            """,
                userId,
                value.taskCode().name(),
                value.status().name(),
                value.updatedAt());
    }

    private static TaskStatusResponse row(ResultSet rs, int index) throws SQLException {
        return new TaskStatusResponse(
                TaskCode.valueOf(rs.getString("task_code")),
                TaskStatus.valueOf(rs.getString("status")),
                rs.getObject("updated_at", OffsetDateTime.class)
                        .withOffsetSameInstant(ZoneOffset.ofHours(9)));
    }
}
