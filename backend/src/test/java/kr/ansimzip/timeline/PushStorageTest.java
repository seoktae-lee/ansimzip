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
import kr.ansimzip.common.push.PushSender.Outcome;
import kr.ansimzip.common.push.PushSender.Result;
import kr.ansimzip.common.time.DemoTokenFilter;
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
    /** 엔드포인트별로 결과를 정해 두고 보낸 내용·TTL을 기록한다. */
    static class ScriptedSender implements PushSender {
        final Map<String, Outcome> results = new HashMap<>();
        final List<String> sent = new CopyOnWriteArrayList<>();
        final List<Integer> ttls = new CopyOnWriteArrayList<>();

        @Override
        public Outcome send(Target target, byte[] payload, int ttlSeconds) {
            ttls.add(ttlSeconds);
            var result = results.getOrDefault(target.endpoint(), Outcome.sent());
            if (result.result() == Result.SENT)
                sent.add(target.endpoint() + " " + new String(payload));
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
    static final Instant DAY = Instant.parse("2026-11-27T23:00:00Z"); // 11-28 08:00 KST
    static final Outcome UNAVAILABLE = new Outcome(Result.RETRY, 503, null);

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
        sender.ttls.clear();
        // 다른 테스트가 남긴 구독이 이 테스트의 발송 수에 섞이지 않게 한다.
        jdbc.update("delete from push_subscription");
        jdbc.update("delete from notification_delivery");
    }

    @AfterEach
    void cleanup() {
        for (long id : ids) users.deleteById(id);
    }

    /** 시연 시계와 실제 시각이 같이 흐르는 보통 경우. */
    int tick(Instant at) {
        return notifications.tick(null, at, at);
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

    /** 계약일 11-03, 잔금일 11-28. 잔금 전 등기부는 완료해 두 신고 알림만 검증한다. */
    long userWithBalanceOn28() {
        long id = user();
        schedules.put(
                id,
                new ManualScheduleRequest(
                        0L, "2026-11-03", null, "2026-11-28", null, null, List.of()));
        status(id, TaskCode.REGISTRY_BEFORE_BALANCE, TaskStatus.DONE);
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

    void status(long id, TaskCode code, TaskStatus value) {
        statuses.put(id, code, new TaskStatusRequest(value, null));
    }

    static final String FCM = "https://fcm.googleapis.com/fcm/send/abc";
    static final String APPLE = "https://web.push.apple.com/QGuQyavXutnMH";

    @Test
    void registryBeforeBalanceLeadsThreeTaskNotification() {
        long id = user();
        schedules.put(
                id,
                new ManualScheduleRequest(
                        0L, "2026-11-03", null, "2026-11-28", null, null, List.of()));
        subscribe(id, FCM);
        assertEquals(1, tick(EVE));
        assertEquals(3, records());
        assertTrue(sender.sent.getFirst().contains("내일 할 일 3개"));
        assertTrue(sender.sent.getFirst().contains("잔금 전 등기부 확인 외 2개"));
    }

    @Test
    void sameSlotGoesOnceToEveryDeviceAndNeverAgain() {
        long id = userWithBalanceOn28();
        subscribe(id, FCM);
        subscribe(id, APPLE);
        assertEquals(0, tick(EVE.minusSeconds(1)));
        assertEquals(2, tick(EVE));
        assertEquals(2, sender.sent.size());
        assertTrue(sender.sent.getFirst().contains("내일 할 일 2개"));
        assertTrue(sender.sent.getFirst().contains("효력은 신고 다음 날 0시부터"));
        assertTrue(sender.sent.getFirst().contains("/timeline?phase=AFTER"));
        assertFalse(sender.sent.getFirst().contains("push-"), "닉네임 같은 개인정보 없음");
        // 창 끝까지 남은 시간이 TTL이다(꺼진 폰이 다음 날 받지 않게).
        assertEquals(List.of(7200, 7200), sender.ttls);
        // 재시작·두 번 실행·시연 시계를 되돌렸다 다시 지나가도 같은 슬롯은 한 번.
        assertEquals(0, tick(EVE));
        assertEquals(0, tick(EVE.plusSeconds(1800)));
        assertEquals(2, sender.sent.size());
        // 다음 날 08:00 슬롯은 따로 온다.
        assertEquals(2, tick(DAY));
    }

    @Test
    void disabledDoneAndUnsubscribedUsersGetNothing() {
        long off = userWithBalanceOn28();
        subscribe(off, FCM);
        jdbc.update("update users set notification_enabled=false where id=?", off);
        long done = userWithBalanceOn28();
        subscribe(done, APPLE);
        status(done, TaskCode.MOVE_IN_REPORT, TaskStatus.DONE);
        status(done, TaskCode.LEASE_REPORT, TaskStatus.SKIPPED);
        userWithBalanceOn28(); // 구독 없음
        assertEquals(0, tick(EVE));
        assertTrue(sender.sent.isEmpty());
    }

    @Test
    void oneDeviceFailingIsRetriedAloneWhileTheOtherIsNotResent() {
        long id = userWithBalanceOn28();
        subscribe(id, FCM);
        subscribe(id, APPLE);
        sender.results.put(APPLE, UNAVAILABLE);
        assertEquals(1, tick(EVE));
        sender.results.clear();
        // 첫 재시도는 1분 뒤. 그 전에는 다시 보내지 않는다.
        assertEquals(0, tick(EVE.plusSeconds(30)));
        assertEquals(1, tick(EVE.plusSeconds(60)));
        assertEquals(2, sender.sent.size());
        assertTrue(sender.sent.get(1).startsWith(APPLE));
    }

    @Test
    void newTaskInSameSlotIsSentAloneOnce() {
        long id = userWithBalanceOn28();
        subscribe(id, FCM);
        status(id, TaskCode.LEASE_REPORT, TaskStatus.SKIPPED);
        assertEquals(1, tick(EVE));
        assertTrue(sender.sent.getFirst().contains("내일 할 일 1개"));
        // 20:30에 같은 슬롯 할 일이 다시 생기면 그 할 일만 한 번 더.
        status(id, TaskCode.LEASE_REPORT, TaskStatus.TODO);
        assertEquals(1, tick(EVE.plusSeconds(1800)));
        assertTrue(sender.sent.get(1).contains("주택 임대차 신고"));
        assertFalse(sender.sent.get(1).contains("전입신고"));
        assertEquals(0, tick(EVE.plusSeconds(1860)));
    }

    @Test
    void taskDoneWhileWaitingForRetryIsNotSent() {
        long id = userWithBalanceOn28();
        subscribe(id, FCM);
        sender.results.put(FCM, UNAVAILABLE);
        assertEquals(0, tick(EVE));
        sender.results.clear();
        status(id, TaskCode.MOVE_IN_REPORT, TaskStatus.DONE);
        assertEquals(1, tick(EVE.plusSeconds(60)));
        assertTrue(sender.sent.getFirst().contains("내일 할 일 1개"));
        assertTrue(sender.sent.getFirst().contains("주택 임대차 신고"));
    }

    @Test
    void retryAfterIsHonoredAndPermanentFailuresStop() {
        long id = userWithBalanceOn28();
        subscribe(id, FCM);
        subscribe(id, APPLE);
        sender.results.put(FCM, new Outcome(Result.RETRY, 429, Duration.ofSeconds(300)));
        sender.results.put(APPLE, new Outcome(Result.FAILED, 403, null));
        assertEquals(0, tick(EVE));
        sender.results.clear();
        assertEquals(0, tick(EVE.plusSeconds(240)));
        assertEquals(1, tick(EVE.plusSeconds(300)));
        assertTrue(sender.sent.getFirst().startsWith(FCM));
        // 403은 같은 요청을 다시 보내도 같으므로 창 안에서도 다시 보내지 않는다.
        assertEquals(0, tick(EVE.plusSeconds(3600)));
        assertEquals(
                List.of("FAILED", "FAILED"),
                jdbc.queryForList(
                        "select d.status from notification_delivery d join push_subscription s"
                                + " on s.id=d.subscription_id where s.endpoint=? order by d.task_code",
                        String.class,
                        APPLE));
    }

    @Test
    void retryPastWindowEndGivesUpAndTtlNeverDropsBelowOneMinute() {
        long id = userWithBalanceOn28();
        subscribe(id, FCM);
        sender.results.put(FCM, UNAVAILABLE);
        // 창이 30초 남았을 때 실패하면 1분 뒤 재시도는 창을 넘으므로 그만둔다.
        assertEquals(0, tick(EVE.plusSeconds(7170)));
        assertEquals(List.of(60), sender.ttls);
        assertEquals(
                List.of("FAILED", "FAILED"),
                jdbc.queryForList(
                        "select status from notification_delivery order by task_code",
                        String.class));
    }

    @Test
    void goneSubscriptionIsRemovedWithItsRecords() {
        long id = userWithBalanceOn28();
        subscribe(id, FCM);
        subscribe(id, APPLE);
        sender.results.put(FCM, new Outcome(Result.GONE, 410, null));
        assertEquals(1, tick(EVE));
        assertEquals(
                List.of(APPLE),
                jdbc.queryForList(
                        "select endpoint from push_subscription where user_id=?",
                        String.class,
                        id));
    }

    @Test
    void deviceMovedToAnotherAccountDropsPreviousUsersPendingRecords() {
        long a = userWithBalanceOn28();
        subscribe(a, FCM);
        sender.results.put(FCM, UNAVAILABLE);
        tick(EVE);
        assertEquals(2, pending());
        sender.results.clear();
        long b = user();
        subscribe(b, FCM);
        assertEquals(0, pending());
        // b는 할 일이 없으니 a의 할 일 이름이 이 기기로 가지 않는다.
        assertEquals(0, tick(EVE.plusSeconds(60)));
        assertTrue(sender.sent.isEmpty());
    }

    @Test
    void cleanupUsesRealTimeSoMovingDemoClockKeepsRecords() {
        long id = userWithBalanceOn28();
        subscribe(id, FCM);
        assertEquals(1, tick(EVE));
        // 시연 시계만 40일 뒤로 옮겨도 기록은 남는다.
        notifications.tick(null, EVE.plus(Duration.ofDays(40)), EVE);
        assertEquals(2, records());
        // 실제 시각이 30일 넘게 지나야 지운다(업무 시각은 슬롯 창 밖이라 다시 보내지 않음).
        notifications.tick(null, EVE.plus(Duration.ofDays(40)), EVE.plus(Duration.ofDays(31)));
        assertEquals(0, records());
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
                                "{\"endpoint\":\"https://fcm.googleapis.com@attacker.example/x\"}",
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
                                "{\"endpoint\":\"https://fcm.googleapis.com/x#frag\"}",
                                "endpoint",
                                Reason.INVALID_FORMAT),
                        new Case(
                                "{\"endpoint\":\"https://142.250.0.1/x\"}",
                                "endpoint",
                                Reason.INVALID_FORMAT),
                        new Case(
                                "{\"endpoint\":\"https://.notify.windows.com/x\"}",
                                "endpoint",
                                Reason.INVALID_FORMAT),
                        new Case(
                                "{\"endpoint\":\"https://evilnotify.windows.com/x\"}",
                                "endpoint",
                                Reason.INVALID_FORMAT),
                        new Case(
                                "{\"endpoint\":\"https://notify.windows.com.attacker.example/x\"}",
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
    void demoPathsAreAbsentOutsideDemoProfile() {
        assertTrue(context.getBeansOfType(DemoNotifyController.class).isEmpty());
        assertTrue(context.getBeansOfType(DemoTokenFilter.class).isEmpty());
        assertTrue(context.getBeansOfType(NotificationScheduler.class).isEmpty());
    }

    int count(long id) {
        return jdbc.queryForObject(
                "select count(*) from push_subscription where user_id=?", Integer.class, id);
    }

    int pending() {
        return jdbc.queryForObject(
                "select count(*) from notification_delivery where status='PENDING'", Integer.class);
    }

    int records() {
        return jdbc.queryForObject("select count(*) from notification_delivery", Integer.class);
    }

    record Case(String body, String field, Reason reason) {}
}
