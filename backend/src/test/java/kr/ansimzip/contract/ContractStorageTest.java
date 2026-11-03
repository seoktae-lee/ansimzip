package kr.ansimzip.contract;

import static org.junit.jupiter.api.Assertions.*;

import java.time.*;
import java.util.*;
import kr.ansimzip.auth.domain.User;
import kr.ansimzip.auth.repository.UserRepository;
import kr.ansimzip.common.error.*;
import kr.ansimzip.common.error.FieldErrorDto.Reason;
import kr.ansimzip.contract.service.ContractService;
import kr.ansimzip.timeline.dto.ManualScheduleRequest;
import kr.ansimzip.timeline.service.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.*;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@Import(ContractStorageTest.TimeConfig.class)
class ContractStorageTest {
    @TestConfiguration
    static class TimeConfig {
        @Bean
        @Primary
        Clock contractClock() {
            return Clock.fixed(Instant.parse("2026-11-27T03:00:00Z"), ZoneOffset.UTC);
        }
    }

    @Autowired ContractService contracts;
    @Autowired ManualScheduleService schedules;
    @Autowired TimelineService timeline;
    @Autowired UserRepository users;
    @Autowired JdbcTemplate jdbc;
    @Autowired JsonMapper json;
    final List<Long> ids = new ArrayList<>();

    static final String ADDRESS =
            """
            {"roadAddress":"서울특별시 동대문구 이문로 107","jibunAddress":"서울특별시 동대문구 이문동 270",
             "zipCode":"02450","buildingName":"한국외국어대학교","admCd":"1123011000","sigunguCd":"11230",
             "bjdongCd":"11000","isMountain":false,"mainNo":"270","subNo":"0","pnu":"1123011000102700000",
             "lawdCd":"11230","isMultiUnitHousing":false,"dong":"101","ho":"1204"}""";

    long user() {
        long id =
                users.saveAndFlush(
                                User.dev(
                                        "contract-" + UUID.randomUUID().toString().substring(0, 8),
                                        OffsetDateTime.now()))
                        .getId();
        ids.add(id);
        return id;
    }

    @AfterEach
    void cleanup() {
        for (long id : ids) users.deleteById(id);
    }

    JsonNode body(String value) {
        return json.readTree(value);
    }

    long revision(long id) {
        return jdbc.queryForObject("select revision from contract where user_id=?", Long.class, id);
    }

    @Test
    void emptyReadDoesNotCreateRowAndPartialPatchKeepsOtherKeys() {
        long id = user();
        var empty = contracts.get(id);
        assertNull(empty.deposit());
        assertNull(empty.updatedAt());
        assertEquals("BEFORE", empty.currentPhase());
        // 계약 행이 없을 때 바뀌는 값이 없는 요청은 행을 만들지 않는다(V3 revision >= 1 제약).
        assertNull(contracts.patch(id, body("{}")).updatedAt());
        assertNull(contracts.patch(id, body("{\"deposit\":null}")).updatedAt());
        assertEquals(
                0,
                jdbc.queryForObject(
                        "select count(*) from contract where user_id=?", Integer.class, id));

        var saved =
                contracts.patch(
                        id,
                        body(
                                "{\"houseType\":\"VILLA\",\"leaseType\":\"MONTHLY\",\"deposit\":10000000,"
                                        + "\"monthlyRent\":550000,\"moveInDate\":\"2026-12-05\",\"address\":"
                                        + ADDRESS
                                        + "}"));
        assertEquals("VILLA", saved.houseType());
        assertEquals(550_000L, saved.monthlyRent());
        assertEquals("2026-12-05", saved.moveInDate());
        assertEquals("1204", saved.address().ho());
        assertEquals("1123011000102700000", saved.address().pnu());
        assertNotNull(saved.updatedAt());
        // 8-2의 부가 키는 저장하지 않는다.
        assertFalse(
                jdbc.queryForObject(
                                "select address::text from contract where user_id=?",
                                String.class,
                                id)
                        .contains("zipCode"));
        assertEquals(1, revision(id));

        var cleared = contracts.patch(id, body("{\"monthlyRent\":null,\"address\":null}"));
        assertNull(cleared.monthlyRent());
        assertNull(cleared.address());
        assertEquals(10_000_000L, cleared.deposit());
        assertEquals("2026-12-05", cleared.moveInDate());
        // 새 행만 1로 만들고, 그 뒤 PATCH는 revision을 올리지 않는다.
        assertEquals(1, revision(id));
    }

    @Test
    void patchNeverInvalidatesOpenManualScheduleAndRetryKeepsTimestamp() {
        long id = user();
        var opened = schedules.put(id, schedule(0L, "2026-11-03", "2026-11-28"));
        assertEquals(1, opened.revision());
        // 공시가 화면이 조회할 때마다 PATCH해도 열어 둔 일정 화면이 409가 되지 않는다.
        contracts.patch(
                id,
                body(
                        "{\"deposit\":150000000,\"moveInDate\":\"2026-12-05\",\"address\":"
                                + ADDRESS
                                + "}"));
        assertEquals(1, revision(id));
        var at =
                jdbc.queryForObject(
                        "select updated_at from contract where user_id=?",
                        OffsetDateTime.class,
                        id);
        contracts.patch(id, body("{\"deposit\":150000000}"));
        assertEquals(
                at,
                jdbc.queryForObject(
                        "select updated_at from contract where user_id=?",
                        OffsetDateTime.class,
                        id));
        assertEquals(2, schedules.put(id, schedule(1L, "2026-11-04", "2026-11-28")).revision());
        // 일정 PUT은 PATCH가 저장한 칸을 덮지 않는다.
        var after = contracts.get(id);
        assertEquals("2026-11-04", after.contractDate());
        assertEquals(150_000_000L, after.deposit());
        assertEquals("2026-12-05", after.moveInDate());
    }

    @Test
    void addressAcceptsMissingPnuOfficetelHoAndReplacesDongHoAsWhole() {
        long id = user();
        var officetel =
                contracts.patch(
                        id,
                        body(
                                "{\"houseType\":\"OFFICETEL\",\"address\":"
                                        + ADDRESS.replace("\"1123011000102700000\"", "null")
                                                .replace("\"1204\"", "\"A-101\"")
                                        + "}"));
        assertNull(officetel.address().pnu());
        assertEquals("A-101", officetel.address().ho());
        // 8-2 항목에는 동·호가 없다. 프론트가 합치지 않고 보내면 동·호는 지워진다.
        var searchItem = ADDRESS.replace(",\"dong\":\"101\",\"ho\":\"1204\"", "");
        var replaced = contracts.patch(id, body("{\"address\":" + searchItem + "}"));
        assertNull(replaced.address().dong());
        assertNull(replaced.address().ho());
        assertEquals("1123011000102700000", replaced.address().pnu());
    }

    @Test
    void jeonseClearsRentAndRejectsPositiveRent() {
        long id = user();
        contracts.patch(
                id,
                body("{\"leaseType\":\"MONTHLY\",\"deposit\":30000000,\"monthlyRent\":500000}"));
        var jeonse = contracts.patch(id, body("{\"leaseType\":\"JEONSE\"}"));
        assertNull(jeonse.monthlyRent());
        assertNull(
                jdbc.queryForObject(
                        "select monthly_rent from contract where user_id=?", Long.class, id));
        var error =
                assertThrows(
                        ApiException.class,
                        () -> contracts.patch(id, body("{\"monthlyRent\":300000}")));
        assertEquals(
                List.of(new FieldErrorDto("monthlyRent", Reason.OUT_OF_RANGE)), error.getErrors());
        assertNull(contracts.patch(id, body("{\"monthlyRent\":0}")).monthlyRent());
        // 월세로 바꾸면서 같이 보내면 받는다.
        assertEquals(
                400_000L,
                contracts
                        .patch(id, body("{\"leaseType\":\"MONTHLY\",\"monthlyRent\":400000}"))
                        .monthlyRent());
    }

    @Test
    void movedInDateAndAmountsDriveAfterTimeline() {
        long id = user();
        schedules.put(id, schedule(0L, "2026-11-03", "2026-11-28"));
        var before = timeline.read(id, "AFTER", null);
        assertEquals("2026-12-12", before.tasks().getFirst().deadline());
        contracts.patch(
                id, body("{\"moveInDate\":\"2026-12-05\",\"deposit\":50000000,\"monthlyRent\":0}"));
        var after = timeline.read(id, "AFTER", null);
        assertEquals("2026-12-19", after.tasks().getFirst().deadline());
        assertFalse(after.tasks().get(1).isApplicable());
        assertEquals(3, after.totalCount());
    }

    @Test
    void invalidInputCollectsErrorsAndNeverWrites() {
        long id = user();
        contracts.patch(id, body("{\"deposit\":1}"));
        for (var c :
                List.of(
                        new Case(
                                "{\"balanceDate\":\"2026-11-28\"}",
                                "balanceDate",
                                Reason.INVALID_FORMAT),
                        new Case("{\"contractDate\":null}", "contractDate", Reason.INVALID_FORMAT),
                        new Case(
                                "{\"moveInReportDate\":\"2026-11-28\"}",
                                "moveInReportDate",
                                Reason.INVALID_FORMAT),
                        new Case("{\"nickname\":\"x\"}", "nickname", Reason.INVALID_FORMAT),
                        new Case("{\"houseType\":\"villa\"}", "houseType", Reason.INVALID_FORMAT),
                        new Case("{\"leaseType\":1}", "leaseType", Reason.INVALID_FORMAT),
                        new Case("{\"deposit\":1.5}", "deposit", Reason.INVALID_FORMAT),
                        new Case("{\"deposit\":\"1000\"}", "deposit", Reason.INVALID_FORMAT),
                        new Case("{\"deposit\":true}", "deposit", Reason.INVALID_FORMAT),
                        new Case("{\"deposit\":-1}", "deposit", Reason.OUT_OF_RANGE),
                        new Case(
                                "{\"monthlyRent\":100000000001}",
                                "monthlyRent",
                                Reason.OUT_OF_RANGE),
                        new Case(
                                "{\"deposit\":99999999999999999999999}",
                                "deposit",
                                Reason.OUT_OF_RANGE),
                        new Case(
                                "{\"moveInDate\":\"2026-02-30\"}",
                                "moveInDate",
                                Reason.INVALID_FORMAT),
                        new Case(
                                "{\"moveInDate\":\"2026-2-3\"}",
                                "moveInDate",
                                Reason.INVALID_FORMAT),
                        new Case("{\"address\":\"이문로\"}", "address", Reason.INVALID_FORMAT),
                        new Case(
                                "{\"address\":{\"roadAddress\":\"a\"}}",
                                "address.jibunAddress",
                                Reason.REQUIRED),
                        new Case(
                                "{\"address\":" + ADDRESS.replace("\"1204\"", "\"12/4\"") + "}",
                                "address.ho",
                                Reason.INVALID_FORMAT),
                        new Case(
                                "{\"address\":"
                                        + ADDRESS.replace("\"dong\":\"101\"", "\"name\":\"x\"")
                                        + "}",
                                "address.name",
                                Reason.INVALID_FORMAT))) {
            var error =
                    assertThrows(
                            ApiException.class,
                            () -> contracts.patch(id, body(c.body())),
                            c.body());
            assertEquals(ErrorCode.VALIDATION_FAILED, error.getCode());
            assertTrue(
                    error.getErrors().contains(new FieldErrorDto(c.field(), c.reason())),
                    c.body() + error.getErrors());
        }
        var many =
                assertThrows(
                        ApiException.class,
                        () ->
                                contracts.patch(
                                        id,
                                        body(
                                                "{\"deposit\":-1,\"houseType\":\"X\",\"monthlyRent\":5}")));
        assertEquals(2, many.getErrors().size());
        assertEquals(1L, contracts.get(id).deposit());
        assertNull(contracts.get(id).monthlyRent());
        assertEquals(1, revision(id));
        assertThrows(ApiException.class, () -> contracts.patch(id, body("[]")));
    }

    @Test
    void leaseEndMustFollowContractDateEvenWithoutBalance() {
        long id = user();
        schedules.put(id, schedule(0L, "2026-11-03", null));
        var error =
                assertThrows(
                        ApiException.class,
                        () -> contracts.patch(id, body("{\"leaseEndDate\":\"2026-11-02\"}")));
        assertEquals(
                List.of(new FieldErrorDto("leaseEndDate", Reason.OUT_OF_RANGE)), error.getErrors());
        assertEquals(
                "2026-11-04",
                contracts.patch(id, body("{\"leaseEndDate\":\"2026-11-04\"}")).leaseEndDate());
        long none = user();
        assertEquals(
                "2026-01-01",
                contracts.patch(none, body("{\"leaseEndDate\":\"2026-01-01\"}")).leaseEndDate());
    }

    @Test
    void leaseEndMustFollowBalanceOnlyWhenSent() {
        long id = user();
        schedules.put(id, schedule(0L, "2026-11-03", "2026-11-28"));
        var error =
                assertThrows(
                        ApiException.class,
                        () -> contracts.patch(id, body("{\"leaseEndDate\":\"2026-11-28\"}")));
        assertEquals(
                List.of(new FieldErrorDto("leaseEndDate", Reason.OUT_OF_RANGE)), error.getErrors());
        assertEquals(
                "2028-11-27",
                contracts.patch(id, body("{\"leaseEndDate\":\"2028-11-27\"}")).leaseEndDate());
        // 이미 저장된 불일치는 다른 칸 저장을 막지 않는다.
        jdbc.update("update contract set lease_end_date='2026-11-01' where user_id=?", id);
        assertEquals(5L, contracts.patch(id, body("{\"deposit\":5}")).deposit());
        assertNull(contracts.patch(id, body("{\"leaseEndDate\":null}")).leaseEndDate());
    }

    @Test
    void deletedUserCannotPatch() {
        long id = user();
        users.deleteById(id);
        ids.remove(Long.valueOf(id));
        var error =
                assertThrows(
                        ApiException.class, () -> contracts.patch(id, body("{\"deposit\":1}")));
        assertEquals(ErrorCode.AUTH_REQUIRED, error.getCode());
    }

    record Case(String body, String field, Reason reason) {}

    static ManualScheduleRequest schedule(long revision, String down, String balance) {
        return new ManualScheduleRequest(revision, down, null, balance, null, null, List.of());
    }
}
