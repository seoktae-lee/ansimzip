package kr.ansimzip.timeline.service;

import java.time.*;
import java.util.*;
import kr.ansimzip.common.push.PushSender;
import kr.ansimzip.common.push.PushSender.Result;
import kr.ansimzip.common.time.ClockConfig;
import kr.ansimzip.timeline.domain.TaskStatus;
import kr.ansimzip.timeline.repository.*;
import kr.ansimzip.timeline.service.NotificationPlanner.Due;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

/**
 * 1분마다(또는 시연 notify-now) 지금 보낼 알림을 계산해 보낸다. 예약 행이 없으므로 날짜·완료 상태가 바뀌어도 다시 예약할 것이 없다. 외부 전송은 트랜잭션 밖에서
 * 하고, 중복은 notification_delivery 유니크로만 막는다.
 */
@Service
public class NotificationService {
    private final TimelineService timeline;
    private final PushSubscriptionRepository subscriptions;
    private final NotificationDeliveryRepository deliveries;
    private final PushSender sender;
    private final JsonMapper json;
    private final Clock clock;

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

    public int tick() {
        return tick(clock.instant());
    }

    /** 보낸(한 기기라도 받은) 알림 수. */
    public int tick(Instant now) {
        var at = now.atZone(ClockConfig.SEOUL).toOffsetDateTime();
        deliveries.deleteBefore(at.minusDays(30));
        int sent = 0;
        for (long userId : subscriptions.usersToNotify()) {
            for (var plan : NotificationPlanner.plan(due(userId), now)) {
                if (!deliveries.claim(userId, plan.slotAt(), plan.codes())) continue;
                byte[] payload =
                        json.writeValueAsBytes(
                                Map.of(
                                        "title",
                                        plan.title(),
                                        "body",
                                        plan.body(),
                                        "url",
                                        plan.url()));
                // 창이 끝난 뒤에 늦게 도착하지 않게 남은 시간만 보관을 맡긴다.
                int ttl =
                        (int)
                                Math.max(
                                        60,
                                        Duration.between(
                                                        now,
                                                        plan.slotAt()
                                                                .toInstant()
                                                                .plus(NotificationPlanner.WINDOW))
                                                .toSeconds());
                boolean delivered = false, retry = false;
                for (var target : subscriptions.findByUser(userId)) {
                    var result = sender.send(target, payload, ttl);
                    if (result == Result.SENT) delivered = true;
                    else if (result == Result.GONE) subscriptions.deleteEndpoint(target.endpoint());
                    else retry = true;
                }
                if (delivered) {
                    deliveries.markSent(userId, plan.slotAt(), at);
                    sent++;
                } else if (retry) deliveries.release(userId, plan.slotAt());
            }
        }
        return sent;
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
