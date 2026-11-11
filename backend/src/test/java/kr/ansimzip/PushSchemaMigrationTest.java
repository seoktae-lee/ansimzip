package kr.ansimzip;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
class PushSchemaMigrationTest {
    @Autowired DataSource dataSource;

    @Test
    void V9_회원을_보존하고_V10을_한번만_적용하며_회원별_구독과_발송을_함께_삭제한다() {
        String schema = "push_migration_" + UUID.randomUUID().toString().replace("-", "");
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        try {
            migrations(schema).target("9").load().migrate();
            jdbc.update(
                    "insert into "
                            + schema
                            + ".users (id,nickname,created_at,updated_at) values (100,'first',now(),now()),(200,'other',now(),now())");
            jdbc.update(
                    "insert into "
                            + schema
                            + ".contract (user_id,revision,updated_at) values (100,7,now())");

            Flyway upgraded = migrations(schema).target("10").load();
            assertEquals(1, upgraded.migrate().migrationsExecuted);
            upgraded.validate();
            assertEquals(0, upgraded.migrate().migrationsExecuted);
            assertEquals(2, count(jdbc, schema + ".users"));
            assertEquals(
                    7,
                    jdbc.queryForObject(
                            "select revision from " + schema + ".contract where user_id=100",
                            Long.class));

            subscribe(jdbc, schema, 1, 100, "https://fcm.googleapis.com/schema-fixture/first");
            subscribe(jdbc, schema, 2, 100, "https://fcm.googleapis.com/schema-fixture/second");
            subscribe(jdbc, schema, 3, 200, "https://fcm.googleapis.com/schema-fixture/other");
            assertThrows(
                    DataIntegrityViolationException.class,
                    () ->
                            subscribe(
                                    jdbc,
                                    schema,
                                    4,
                                    200,
                                    "https://fcm.googleapis.com/schema-fixture/first"));

            delivery(jdbc, schema, 1, 100, "PENDING");
            delivery(jdbc, schema, 2, 100, "SENT");
            delivery(jdbc, schema, 3, 200, "FAILED");
            assertEquals(3, count(jdbc, schema + ".notification_delivery"));
            assertThrows(
                    DataIntegrityViolationException.class,
                    () -> delivery(jdbc, schema, 1, 100, "PENDING"));
            jdbc.update("delete from " + schema + ".notification_delivery where subscription_id=2");
            assertThrows(
                    DataIntegrityViolationException.class,
                    () -> delivery(jdbc, schema, 2, 100, "UNKNOWN"));

            jdbc.update("delete from " + schema + ".users where id=100");
            assertEquals(1, count(jdbc, schema + ".users"));
            assertEquals(1, count(jdbc, schema + ".push_subscription"));
            assertEquals(1, count(jdbc, schema + ".notification_delivery"));
            assertEquals(
                    200L,
                    jdbc.queryForObject(
                            "select user_id from " + schema + ".notification_delivery",
                            Long.class));

            jdbc.update("delete from " + schema + ".push_subscription where id=3");
            assertEquals(0, count(jdbc, schema + ".notification_delivery"));
            assertEquals(1, count(jdbc, schema + ".users"));
        } finally {
            jdbc.execute("drop schema if exists " + schema + " cascade");
        }
    }

    private org.flywaydb.core.api.configuration.FluentConfiguration migrations(String schema) {
        return Flyway.configure()
                .dataSource(dataSource)
                .schemas(schema)
                .defaultSchema(schema)
                .locations("classpath:db/migration");
    }

    private long count(JdbcTemplate jdbc, String table) {
        return jdbc.queryForObject("select count(*) from " + table, Long.class);
    }

    private void subscribe(JdbcTemplate jdbc, String schema, long id, long user, String endpoint) {
        jdbc.update(
                "insert into "
                        + schema
                        + ".push_subscription (id,user_id,endpoint,p256dh,auth,created_at,updated_at) values (?,?,?,'test-public-key','test-auth',now(),now())",
                id,
                user,
                endpoint);
    }

    private void delivery(
            JdbcTemplate jdbc, String schema, long subscription, long user, String status) {
        jdbc.update(
                "insert into "
                        + schema
                        + ".notification_delivery (subscription_id,user_id,slot_at,task_code,status,next_attempt_at,created_at) values (?,?,timestamptz '2026-11-07 08:00:00+09','MOVE_IN_REPORT',?,now(),now())",
                subscription,
                user,
                status);
    }
}
