package kr.ansimzip.timeline;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
class RegistryBalanceMigrationTest {
    @Autowired DataSource dataSource;

    @Test
    void upgradePreservesExistingStatusesAndAcceptsTheNewCode() {
        String schema = "balance_" + UUID.randomUUID().toString().replace("-", "");
        var jdbc = new JdbcTemplate(dataSource);
        var config =
                Flyway.configure()
                        .dataSource(dataSource)
                        .schemas(schema)
                        .defaultSchema(schema)
                        .locations("classpath:db/migration");
        try {
            config.target("9").load().migrate();
            jdbc.update(
                    "insert into "
                            + schema
                            + ".users (id, nickname, created_at, updated_at) values (1, 'migration', now(), now())");
            jdbc.update(
                    "insert into "
                            + schema
                            + ".task_status (user_id, task_code, status, updated_at) values (1, 'REGISTRY_AFTER_MOVE_IN', 'DONE', now())");
            var upgraded = config.target("12").load();
            upgraded.migrate();
            upgraded.validate();
            assertEquals(0, upgraded.migrate().migrationsExecuted);
            assertEquals(
                    "DONE",
                    jdbc.queryForObject(
                            "select status from "
                                    + schema
                                    + ".task_status where task_code='REGISTRY_AFTER_MOVE_IN'",
                            String.class));
            jdbc.update(
                    "insert into "
                            + schema
                            + ".task_status (user_id, task_code, status, updated_at) values (1, 'REGISTRY_BEFORE_BALANCE', 'TODO', now())");
            assertThrows(
                    org.springframework.dao.DataIntegrityViolationException.class,
                    () ->
                            jdbc.update(
                                    "insert into "
                                            + schema
                                            + ".task_status (user_id, task_code, status, updated_at) values (1, 'INVALID', 'TODO', now())"));
        } finally {
            jdbc.execute("drop schema if exists " + schema + " cascade");
        }
    }
}
