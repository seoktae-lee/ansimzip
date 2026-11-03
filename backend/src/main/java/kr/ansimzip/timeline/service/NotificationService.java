package kr.ansimzip.timeline.service;

import java.time.*;
import java.util.*;
import kr.ansimzip.common.push.PushSender;
import kr.ansimzip.common.push.PushSender.Outcome;
import kr.ansimzip.timeline.domain.TaskCode;
import kr.ansimzip.timeline.domain.TaskStatus;
import kr.ansimzip.timeline.repository.*;
import kr.ansimzip.timeline.repository.PushSubscriptionRepository.Subscription;
import kr.ansimzip.timeline.service.NotificationPlanner.Due;
import kr.ansimzip.timeline.service.NotificationPlanner.Slot;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

/**
 * 1분마다(또는 시연 notify-now) 지금 보낼 알림을 계산해 보낸다 (알림_API.md "발송"). 예약 행이 없으므로 날짜·완료 상태가 바뀌어도 다시 예약할 것이
 * 없다. 기록은 기기 × 슬롯 × 할 일이라 한 기기 실패가 다른 기기에 번지지 않는다. 외부 전송은 트랜잭션 밖에서 한다.
 *
 * <p>슬롯과 창은 업무 시계(demo에서는 시연 시계)로, lease·재시도·정리는 실제 시각으로 판단한다.
 */
@Service
public class NotificationService {
    static final Duration LEASE = Duration.ofSeconds(60);
    static final Duration KEEP = Duration.ofDays(30);
    private static final List<Duration> BACKOFF =
            List.of(1, 2, 4, 8, 16, 30).stream().map(Duration::ofMinutes).toList();

    private final TimelineService timeline;
    private final PushSubscriptionRepository subscriptions;
    private final NotificationDeliveryRepository deliveries;
    private final PushSender sender;
    private final JsonMapper json;
    private final Clock clock;
    // 시연 시계를 옮겨도 재시도 간격·기록 정리가 흔들리지 않게 실제 시각을 따로 쓴다.
    private final Clock real = Clock.systemUTC();

    public NotificationService(
            TimelineService timeline,
            PushSubscriptionRepository subscriptions,
            NotificationDeliveryRepository deliveries,
            PushSender sender,
            JsonMapper json,
            Clock clock) {
        this.timeline = timeline;
        this.subscriptions = subscriptions;
        this.deliveries = deliveries;
        this.sender = sender;
        this.json = json;
        this.clock = clock;
    }

    /** 알림을 켠 모든 사용자. 받은 기기 수를 돌려준다. */
    public int tick() {
        return tick(null, clock.instant(), real.instant());
    }

    /** 시연 notify-now: 호출한 사용자에게만. */
    public int tickFor(long userId) {
        return tick(userId, clock.instant(), real.instant());
    }

    /**
     * @param only null이면 알림을 켠 모든 사용자
     * @param now 업무 시각(슬롯·창)
     * @param realNow 실제 시각(lease·재시도·정리)
     */
    public int tick(Long only, Instant now, Instant realNow) {
        deliveries.deleteCreatedBefore(realNow.minus(KEEP));
        int sent = 0;
        for (long userId : subscriptions.usersToNotify()) {
            if (only != null && only != userId) continue;
            var slots = NotificationPlanner.plan(due(userId), now);
            if (slots.isEmpty()) continue;
            var devices = subscriptions.findByUser(userId);
            for (var slot : slots)
                for (var device : devices) if (deliver(userId, device, slot, now, realNow)) sent++;
        }
        return sent;
    }

    private boolean deliver(
            long userId, Subscription device, Slot slot, Instant now, Instant realNow) {
        deliveries.addPending(device.id(), userId, slot.slotAt(), slot.codes(), realNow);
        var claimed = deliveries.claim(device.id(), slot.slotAt(), realNow, realNow.plus(LEASE));
        if (claimed.isEmpty()) return false;
        // 가져간 사이에 완료했거나 날짜가 바뀐 할 일은 보내지 않는다.
        var current = new HashSet<>(slot.codes());
        var stale = claimed.stream().filter(code -> !current.contains(code)).toList();
        if (!stale.isEmpty()) deliveries.drop(device.id(), slot.slotAt(), stale);
        List<TaskCode> codes = claimed.stream().filter(current::contains).toList();
        if (codes.isEmpty()) return false;
        var tasks = slot.tasks().stream().filter(t -> codes.contains(t.code())).toList();
        var message = NotificationPlanner.message(slot.slotAt(), tasks);
        byte[] payload =
                json.writeValueAsBytes(
                        Map.of(
                                "title", message.title(),
                                "body", message.body(),
                                "url", message.url()));
        // 창이 끝난 뒤(예: 다음 날) 늦게 도착하지 않게 남은 시간만 보관을 맡긴다. RFC 8030 필수 헤더.
        Duration left = Duration.between(now, slot.windowEnd());
        int ttl = (int) Math.max(60, (left.toMillis() + 999) / 1000);
        Outcome outcome = sender.send(device.target(), payload, ttl);
        switch (outcome.result()) {
            case SENT -> {
                deliveries.markSent(device.id(), slot.slotAt(), codes, outcome.status(), realNow);
                return true;
            }
            case GONE -> subscriptions.deleteById(device.id());
            case RETRY -> {
                int attempt = deliveries.attempts(device.id(), slot.slotAt(), codes);
                Duration wait =
                        outcome.retryAfter() != null ? outcome.retryAfter() : backoff(attempt);
                // 다음 시도가 창을 넘으면 그만둔다(밤늦게·한참 지난 알림 방지).
                if (wait.compareTo(left) >= 0)
                    deliveries.markFailed(device.id(), slot.slotAt(), codes, outcome.status());
                else
                    deliveries.retryAt(
                            device.id(),
                            slot.slotAt(),
                            codes,
                            outcome.status(),
                            realNow.plus(wait));
            }
            case FAILED ->
                    deliveries.markFailed(device.id(), slot.slotAt(), codes, outcome.status());
        }
        return false;
    }

    /** 1·2·4·8·16·30분, 그 뒤로 30분. 장애가 2시간 이어져도 한 기기·슬롯에 8번 이하. */
    static Duration backoff(int attempt) {
        return BACKOFF.get(Math.min(Math.max(attempt, 1), BACKOFF.size()) - 1);
    }

    private List<Due> due(long userId) {
        var out = new ArrayList<Due>();
        for (String phase : List.of("BEFORE", "DURING", "AFTER"))
            for (var task : timeline.read(userId, phase, null).tasks())
                if (task.isApplicable()
                        && task.status() == TaskStatus.TODO
                        && task.dueDate() != null)
                    out.add(
                            new Due(
                                    task.taskCode(),
                                    phase,
                                    task.order(),
                                    LocalDate.parse(task.dueDate())));
        return out;
    }
}
