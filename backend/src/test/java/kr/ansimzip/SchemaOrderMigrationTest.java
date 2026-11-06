package kr.ansimzip;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.UUID;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class SchemaOrderMigrationTest {
    @Autowired DataSource dataSource;

    @Test
    void 기존_V2_회원은_보존하고_V3_V4를_한번만_적용한다() throws SQLException {
        // 공용 스키마나 개발 회원을 건드리지 않고 기존 main의 V2 상태부터 재현한다.
        // 연결은 풀로 돌아가 다른 테스트가 다시 쓰므로 setSchema 대신 테이블에 스키마를 붙인다.
        String schema = "migration_" + UUID.randomUUID().toString().replace("-", "");
        try {
            migrations(schema).target("2").load().migrate();
            try (Connection connection = dataSource.getConnection()) {
                connection
                        .createStatement()
                        .executeUpdate(
                                "insert into "
                                        + schema
                                        + ".users (id, nickname, created_at, updated_at)"
                                        + " values (100, 'migration-test', now(), now())");
            }

            // V4까지만 올린다. 뒤에 번호가 늘어도 이 테스트는 V3·V4 순서만 본다.
            Flyway upgraded = migrations(schema).target("4").load();
            assertThat(upgraded.migrate().migrationsExecuted).isEqualTo(2);
            upgraded.validate();
            assertThat(upgraded.migrate().migrationsExecuted).isZero();

            try (Connection connection = dataSource.getConnection()) {
                assertThat(count(connection, schema + ".users")).isEqualTo(1);
                connection
                        .createStatement()
                        .executeUpdate(
                                "insert into "
                                        + schema
                                        + ".contract (user_id, revision, updated_at)"
                                        + " values (100, 1, now())");
                connection
                        .createStatement()
                        .executeUpdate(
                                "insert into "
                                        + schema
                                        + ".timeline_event (user_id, event_type, source, title, date)"
                                        + " values (100, 'OTHER', 'USER', 'migration-test', current_date)");
                assertThat(count(connection, schema + ".contract")).isEqualTo(1);
                assertThat(count(connection, schema + ".timeline_event")).isEqualTo(1);
                connection
                        .createStatement()
                        .executeUpdate("delete from " + schema + ".users where id = 100");
                assertThat(count(connection, schema + ".contract")).isZero();
                assertThat(count(connection, schema + ".timeline_event")).isZero();
            }
        } finally {
            try (Connection connection = dataSource.getConnection()) {
                connection
                        .createStatement()
                        .execute("drop schema if exists " + schema + " cascade");
            }
        }
    }

    private org.flywaydb.core.api.configuration.FluentConfiguration migrations(String schema) {
        return Flyway.configure()
                .dataSource(dataSource)
                .schemas(schema)
                .defaultSchema(schema)
                .locations("classpath:db/migration");
    }

    private long count(Connection connection, String table) throws SQLException {
        try (var statement = connection.createStatement();
                var result = statement.executeQuery("select count(*) from " + table)) {
            result.next();
            return result.getLong(1);
        }
    }
}
