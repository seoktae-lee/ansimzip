package kr.ansimzip.timeline.controller;

import java.util.HashMap;
import java.util.Map;
import kr.ansimzip.auth.CurrentUser;
import kr.ansimzip.common.push.PushSender;
import kr.ansimzip.timeline.service.PushSubscriptionService;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.JsonNode;

@RestController
@RequestMapping("/api/v1/push")
public class PushController {
    private final PushSubscriptionService service;
    private final PushSender sender;

    public PushController(PushSubscriptionService service, PushSender sender) {
        this.service = service;
        this.sender = sender;
    }

    /** 키를 프론트 빌드에 넣지 않고 서버에서 받는다. 키가 없는 환경이면 null. */
    @GetMapping("/public-key")
    public Map<String, String> publicKey() {
        var body = new HashMap<String, String>();
        body.put("publicKey", sender.publicKey());
        return body;
    }

    @PostMapping("/subscriptions")
    public ResponseEntity<Void> subscribe(@CurrentUser Long userId, @RequestBody JsonNode body) {
        service.subscribe(userId, body);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @DeleteMapping("/subscriptions")
    public ResponseEntity<Void> unsubscribe(@CurrentUser Long userId, @RequestBody JsonNode body) {
        service.unsubscribe(userId, body);
        return ResponseEntity.noContent().build();
    }
}
