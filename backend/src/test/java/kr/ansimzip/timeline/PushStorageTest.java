package kr.ansimzip.timeline;

import static org.junit.jupiter.api.Assertions.*;

import java.time.*;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import kr.ansimzip.auth.domain.User;
import kr.ansimzip.auth.repository.UserRepository;
import kr.ansimzip.common.error.*;
import kr.ansimzip.common.error.FieldErrorDto.Reason;
import kr.ansimzip.common.push.PushSender;
import kr.ansimzip.timeline.controller.DemoNotifyController;
import kr.ansimzip.timeline.domain.*;
import kr.ansimzip.timeline.dto.*;
import kr.ansimzip.timeline.service.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.*;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(properties = "ansimzip.notification.scheduler=false")
@Import(PushStorageTest.Config.class)
class PushStorageTest {
    /** 엔드포인트별로 결과를 정해 두고 보낸 내용을 기록한다. */
    static class ScriptedSender implements PushSender {
        final Map<String, Result> results = new HashMap<>();
        final List<String> sent = new CopyOnWriteArrayList<>();

        @Override
        public Result send(Target target, byte[] payload, int ttlSeconds) {
            var result = results.getOrDefault(target.endpoint(), Result.SENT);
            if (result == Result.SENT) sent.add(target.endpoint() + " " + new String(payload));
            return result;
        }

        @Override
        public String publicKey() {
            return "test-key";
        }
    }

    @TestConfiguration
    static class Config {
        @Bean
        @Primary
        ScriptedSender scriptedSender() {
            return new ScriptedSender();
        }
    }

    static final String UA_PUBLIC =
            "BCVxsr7N_eNgVRqvHtD0zTZsEc6-VV-JvLexhqUzORcxaOzi6-AYWXvTBHm4bjyPjs7Vd8pZGH6SRpkNtoIAiw4";
    static final String AUTH = "BTBZMqHH6r4Tts7J_aSIgg";
    static final Instant EVE = Instant.parse("2026-11-27T11:00:00Z"); // 11-27 20:00 KST

    @Autowired PushSubscriptionService subscriptions;
    @Autowired NotificationService notifications;
    @Autowired ManualScheduleService schedules;
    @Autowired TaskStatusService statuses;
    @Autowired UserRepository users;
    @Autowired JdbcTemplate jdbc;
    @Autowired JsonMapper json;
    @Autowired ScriptedSender sender;
    @Autowired ApplicationContext context;
    final List<Long> ids = new ArrayList<>();

    @BeforeEach
    void reset() {
        sender.results.clear();
        sender.sent.clear();
        // 다른 테스트가 남긴 구독이 이 테스트의 발송 수에 섞이지 않게 한다.
        jdbc.update("delete from push_subscription");
        jdbc.update("delete from notification_delivery");
    }

    @AfterEach
    void cleanup() {
        for (long id : ids) users.deleteById(id);
    }

    long user() {
        long id =
                users.saveAndFlush(
                                User.dev(
                                        "push-" + UUID.randomUUID().toString().substring(0, 8),
                                        OffsetDateTime.now()))
                        .getId();
        ids.add(id);
        return id;
    }

    /** 계약일 11-03, 잔금일 11-28 → 계약 후 전입신고·임대차 신고가 11-28. */
    long userWithBalanceOn28() {
        long id = user();
        schedules.put(
                id,
                new ManualScheduleRequest(
                        0L, "2026-11-03", null, "2026-11-28", null, null, List.of()));
        return id;
    }

    void subscribe(long id, String endpoint) {
        subscriptions.subscribe(
                id,
                json.readTree(
                        "{\"endpoint\":\""
                                + endpoint
                                + "\",\"expirationTime\":null,\"keys\":{\"p256dh\":\""
                                + UA_PUBLIC
                                + "\",\"auth\":\""
                                + AUTH
                                + "\"}}"));
    }

    static final String FCM = "https://fcm.googleapis.com/fcm/send/abc";
    static final String APPLE = "https://web.push.apple.com/QGuQyavXutnMH";

    @Test
    void sameSlotGoesOnceToEveryDeviceAndNeverAgain() {
        long id = userWithBalanceOn28();
        subscribe(id, FCM);
        subscribe(id, APPLE);
        assertEquals(0, notifications.tick(EVE.minusSeconds(1)));
        assertEquals(1, notifications.tick(EVE));
        assertEquals(2, sender.sent.size());
        assertTrue(sender.sent.getFirst().contains("내일 할 일 2개"));
        assertTrue(sender.sent.getFirst().contains("효력은 신고 다음 날 0시부터"));
        assertTrue(sender.sent.getFirst().contains("/timeline?phase=AFTER"));
        assertFalse(sender.sent.getFirst().contains("push-"), "닉네임 같은 개인정보 없음");
        // 재시작·두 번 실행·시연 시계를 되돌렸다 다시 지나가도 같은 슬롯은 한 번.
        assertEquals(0, notifications.tick(EVE));
        assertEquals(0, notifications.tick(EVE.plusSeconds(1800)));
        assertEquals(2, sender.sent.size());
        // 다음 날 08:00 슬롯은 따로 온다.
        assertEquals(1, notifications.tick(Instant.parse("2026-11-27T23:00:00Z")));
    }

    @Test
    void disabledDoneAndUnsubscribedUsersGetNothing() {
        long off = userWithBalanceOn28();
        subscribe(off, FCM);
        jdbc.update("update users set notification_enabled=false where id=?", off);
        long done = userWithBalanceOn28();
        subscribe(done, APPLE);
        statuses.put(done, TaskCode.MOVE_IN_REPORT, new TaskStatusRequest(TaskStatus.DONE, null));
        statuses.put(done, TaskCode.LEASE_REPORT, new TaskStatusRequest(TaskStatus.SKIPPED, null));
        userWithBalanceOn28(); // 구독 없음
        assertEquals(0, notifications.tick(EVE));
        assertTrue(sender.sent.isEmpty());
    }

    @Test
    void temporaryFailureRetriesAndGoneSubscriptionIsRemoved() {
        long id = userWithBalanceOn28();
        subscribe(id, FCM);
        sender.results.put(FCM, PushSender.Result.FAILED);
        assertEquals(0, notifications.tick(EVE));
        sender.results.clear();
        assertEquals(1, notifications.tick(EVE.plusSeconds(60)));
        // 한 기기는 구독이 버려졌고 다른 기기는 받으면 성공으로 보고 버려진 구독만 지운다.
        subscribe(id, APPLE);
        sender.results.put(FCM, PushSender.Result.GONE);
        assertEquals(1, notifications.tick(Instant.parse("2026-11-27T23:00:00Z")));
        assertEquals(
                List.of(APPLE),
                jdbc.queryForList(
                        "select endpoint from push_subscription where user_id=?",
                        String.class,
                        id));
    }

    @Test
    void subscriptionRulesAndOwnership() {
        long a = user(), b = user();
        for (var c :
                List.of(
                        new Case("{\"keys\":{}}", "endpoint", Reason.REQUIRED),
                        new Case(
                                "{\"endpoint\":\"http://fcm.googleapis.com/x\"}",
                                "endpoint",
                                Reason.INVALID_FORMAT),
                        new Case(
                                "{\"endpoint\":\"https://evil.example/x\"}",
                                "endpoint",
                                Reason.INVALID_FORMAT),
                        new Case(
                                "{\"endpoint\":\"https://fcm.googleapis.com.evil.example/x\"}",
                                "endpoint",
                                Reason.INVALID_FORMAT),
                        new Case(
                                "{\"endpoint\":\"https://u@fcm.googleapis.com/x\"}",
                                "endpoint",
                                Reason.INVALID_FORMAT),
                        new Case(
                                "{\"endpoint\":\"https://fcm.googleapis.com:8443/x\"}",
                                "endpoint",
                                Reason.INVALID_FORMAT),
                        new Case(
                                "{\"endpoint\":\"https://.notify.windows.com/x\"}",
                                "endpoint",
                                Reason.INVALID_FORMAT),
                        new Case(
                                "{\"endpoint\":\"https://fcm.googleapis.com/"
                                        + "a".repeat(2048)
                                        + "\"}",
                                "endpoint",
                                Reason.TOO_LONG),
                        new Case(
                                "{\"endpoint\":\""
                                        + FCM
                                        + "\",\"keys\":{\"p256dh\":\""
                                        + AUTH
                                        + "\",\"auth\":\""
                                        + AUTH
                                        + "\"}}",
                                "keys.p256dh",
                                Reason.INVALID_FORMAT),
                        new Case(
                                "{\"endpoint\":\""
                                        + FCM
                                        + "\",\"keys\":{\"p256dh\":\""
                                        + UA_PUBLIC
                                        + "\",\"auth\":\""
                                        + UA_PUBLIC
                                        + "\"}}",
                                "keys.auth",
                                Reason.INVALID_FORMAT),
                        new Case(
                                "{\"endpoint\":\"" + FCM + "\"}",
                                "keys.p256dh",
                                Reason.REQUIRED))) {
            var error =
                    assertThrows(
                            ApiException.class,
                            () -> subscriptions.subscribe(a, json.readTree(c.body())));
            assertTrue(
                    error.getErrors().contains(new FieldErrorDto(c.field(), c.reason())),
                    c.body() + error.getErrors());
        }
        assertEquals(0, count(a));
        subscribe(a, "https://wns2-par02p.notify.windows.com/w/?token=x");
        subscribe(a, FCM);
        // 같은 기기에서 다른 계정으로 로그인하면 구독이 옮겨 간다.
        subscribe(b, FCM);
        assertEquals(1, count(a));
        assertEquals(1, count(b));
        for (int i = 0; i < 6; i++) subscribe(b, "https://web.push.apple.com/device-" + i);
        assertEquals(5, count(b));
        assertEquals(
                0,
                jdbc.queryForObject(
                        "select count(*) from push_subscription where endpoint=?",
                        Integer.class,
                        FCM));
        // 남의 구독은 지우지 못하고, 없는 구독 해제는 조용히 성공한다.
        subscriptions.unsubscribe(
                a, json.readTree("{\"endpoint\":\"https://web.push.apple.com/device-5\"}"));
        assertEquals(5, count(b));
        subscriptions.unsubscribe(
                b, json.readTree("{\"endpoint\":\"https://web.push.apple.com/device-5\"}"));
        subscriptions.unsubscribe(
                b, json.readTree("{\"endpoint\":\"https://web.push.apple.com/device-5\"}"));
        assertEquals(4, count(b));
        users.deleteById(b);
        ids.remove(Long.valueOf(b));
        assertEquals(
                0,
                jdbc.queryForObject(
                        "select count(*) from push_subscription where user_id=?",
                        Integer.class,
                        b));
    }

    @Test
    void demoNotifyIsAbsentOutsideDemoProfile() {
        assertTrue(context.getBeansOfType(DemoNotifyController.class).isEmpty());
        assertTrue(context.getBeansOfType(NotificationScheduler.class).isEmpty());
    }

    int count(long id) {
        return jdbc.queryForObject(
                "select count(*) from push_subscription where user_id=?", Integer.class, id);
    }

    record Case(String body, String field, Reason reason) {}
}
