package kr.ansimzip.registry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import kr.ansimzip.auth.domain.User;
import kr.ansimzip.auth.repository.UserRepository;
import kr.ansimzip.common.error.ApiException;
import kr.ansimzip.registry.domain.CheckResult;
import kr.ansimzip.registry.domain.OwnerNameMatch;
import kr.ansimzip.registry.domain.RegistryCheckPurpose;
import kr.ansimzip.registry.domain.RegistrySnapshot;
import kr.ansimzip.registry.parser.MortgageItem;
import kr.ansimzip.registry.parser.RegistrySection;
import kr.ansimzip.registry.parser.RestrictionItem;
import kr.ansimzip.registry.parser.RestrictionType;
import kr.ansimzip.registry.service.OwnerNameHasher;
import kr.ansimzip.registry.service.RegistryCheckStore;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;

/** V5 저장 → 다시 읽기 → 계약 전 결과와 비교 (API.md 8-7). 값은 모두 가짜다. */
@SpringBootTest
@Import(RegistryCheckStorageTest.TimeConfig.class)
class RegistryCheckStorageTest {

    @TestConfiguration
    static class TimeConfig {
        @Bean
        @Primary
        Clock registryClock() {
            // 2026-11-29 08:13 (서울)
            return Clock.fixed(Instant.parse("2026-11-28T23:13:00Z"), ZoneOffset.UTC);
        }
    }

    @Autowired RegistryCheckStore store;
    @Autowired OwnerNameHasher hasher;
    @Autowired UserRepository users;
    @Autowired JdbcTemplate jdbc;
    final List<Long> ids = new ArrayList<>();

    long user() {
        long id =
                users.saveAndFlush(
                                User.dev(
                                        "registry-" + UUID.randomUUID().toString().substring(0, 8),
                                        OffsetDateTime.now()))
                        .getId();
        ids.add(id);
        return id;
    }

    @AfterEach
    void cleanup() {
        for (long id : ids) users.deleteById(id);
    }

    @Test
    void 저장한_값을_그대로_다시_읽고_계약_전_결과와_비교한다() {
        long userId = user();
        jdbc.update(
                "insert into contract (user_id, contract_date, revision, updated_at)"
                        + " values (?, ?, 1, now())",
                userId,
                LocalDate.of(2026, 10, 20));
        var old = new MortgageItem("1", LocalDate.of(2021, 10, 1), "161941", 36_000_000L);
        long baseId =
                store.save(
                        userId,
                        snapshot(
                                RegistryCheckPurpose.BEFORE_CONTRACT,
                                OffsetDateTime.parse("2026-10-18T14:00:00+09:00"),
                                OwnerNameMatch.MATCHED,
                                List.of(old),
                                List.of()));

        var fresh = new MortgageItem("2", LocalDate.of(2026, 11, 28), "200001", null);
        var seizure =
                new RestrictionItem(
                        RestrictionType.PROVISIONAL_SEIZURE,
                        RegistrySection.GAP,
                        "4",
                        LocalDate.of(2026, 10, 24),
                        "5636");
        long id =
                store.save(
                        userId,
                        snapshot(
                                RegistryCheckPurpose.AFTER_MOVE_IN,
                                OffsetDateTime.parse("2026-11-29T08:12:00+09:00"),
                                OwnerNameMatch.NOT_PROVIDED,
                                List.of(old, fresh),
                                List.of(seizure)));

        var result = store.get(userId, id);

        assertThat(result.id()).isEqualTo(id);
        assertThat(result.base().id()).isEqualTo(baseId);
        assertThat(result.isStale()).isFalse();
        assertThat(result.createdAt()).isNotNull();
        assertThat(result.mortgage().count()).isEqualTo(2);
        // 금액을 못 읽은 근저당은 합계에서 빠진다
        assertThat(result.mortgage().maxClaimTotal()).isEqualTo(36_000_000L);
        assertThat(result.mortgage().items().get(0).isNew()).isFalse();
        assertThat(result.mortgage().items().get(1).isNew()).isTrue();
        assertThat(result.mortgage().result()).isEqualTo(CheckResult.VIOLATION);
        assertThat(result.restriction().items().getFirst().type())
                .isEqualTo(RestrictionType.PROVISIONAL_SEIZURE);
        assertThat(result.restriction().newCount()).isEqualTo(1);
        assertThat(result.ownership().isOwnerChanged()).isFalse();

        // 이름은 해시만 남는다
        String saved =
                jdbc.queryForObject(
                        "select array_to_string(owner_name_hashes, ',') from registry_check"
                                + " where id = ?",
                        String.class,
                        id);
        assertThat(saved).isEqualTo(hasher.hash("가나다")).doesNotContain("가나다");

        assertThat(store.list(userId, RegistryCheckPurpose.BEFORE_CONTRACT))
                .extracting(r -> r.id())
                .containsExactly(baseId);
    }

    @Test
    void 남의_결과는_404() {
        long owner = user();
        long other = user();
        long id =
                store.save(
                        owner,
                        snapshot(
                                RegistryCheckPurpose.BEFORE_CONTRACT,
                                null,
                                OwnerNameMatch.MATCHED,
                                List.of(),
                                List.of()));

        assertThatThrownBy(() -> store.get(other, id)).isInstanceOf(ApiException.class);
    }

    @Test
    void 사용자를_지우면_결과도_지운다() {
        long userId = user();
        long id =
                store.save(
                        userId,
                        snapshot(
                                RegistryCheckPurpose.BEFORE_CONTRACT,
                                null,
                                OwnerNameMatch.MATCHED,
                                List.of(
                                        new MortgageItem(
                                                "1", LocalDate.of(2021, 1, 1), "1", 1_000L)),
                                List.of()));

        users.deleteById(userId);
        ids.remove(Long.valueOf(userId));

        assertThat(
                        jdbc.queryForObject(
                                "select count(*) from registry_entry where registry_check_id = ?",
                                Integer.class,
                                id))
                .isZero();
    }

    private RegistrySnapshot snapshot(
            RegistryCheckPurpose purpose,
            OffsetDateTime issuedAt,
            OwnerNameMatch nameMatch,
            List<MortgageItem> mortgages,
            List<RestrictionItem> restrictions) {
        return new RegistrySnapshot(
                purpose,
                issuedAt,
                false,
                false,
                List.of(hasher.hash("가나다")),
                nameMatch,
                List.of("1000"),
                true,
                false,
                false,
                mortgages,
                restrictions);
    }
}
