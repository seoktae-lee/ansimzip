package kr.ansimzip.timeline.controller;

import java.util.Map;
import kr.ansimzip.auth.CurrentUser;
import kr.ansimzip.timeline.service.NotificationService;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;

/**
 * 시연 서버 전용. 1분을 기다리지 않고 지금 시각(DemoClock)으로 호출한 사람에게만 발송 확인을 한 번 돌린다. 다른 프로필·시연 토큰이 없거나 틀리면 404
 * (DemoTokenFilter).
 */
@RestController
@Profile("demo")
@RequestMapping("/api/v1/demo")
public class DemoNotifyController {
    private final NotificationService notifications;

    public DemoNotifyController(NotificationService notifications) {
        this.notifications = notifications;
    }

    @PostMapping("/notify-now")
    public Map<String, Integer> notifyNow(@CurrentUser Long userId) {
        return Map.of("sent", notifications.tickFor(userId));
    }
}
