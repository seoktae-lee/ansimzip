package kr.ansimzip.timeline.service;

import java.net.URI;
import java.security.GeneralSecurityException;
import java.time.*;
import java.util.*;
import kr.ansimzip.common.error.*;
import kr.ansimzip.common.error.FieldErrorDto.Reason;
import kr.ansimzip.common.push.PushSender.Target;
import kr.ansimzip.common.push.WebPushCrypto;
import kr.ansimzip.common.time.ClockConfig;
import kr.ansimzip.timeline.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

@Service
public class PushSubscriptionService {
    // 서버가 이 주소로 요청을 보내므로 푸시 서비스만 허용한다(SSRF 차단).
    static final Set<String> HOSTS =
            Set.of("fcm.googleapis.com", "updates.push.services.mozilla.com", "web.push.apple.com");
    static final String WINDOWS_SUFFIX = ".notify.windows.com";
    static final int MAX_ENDPOINT = 2048;
    private final PushSubscriptionRepository subscriptions;
    private final NotificationDeliveryRepository deliveries;
    private final Clock clock;

    public PushSubscriptionService(
            PushSubscriptionRepository subscriptions,
            NotificationDeliveryRepository deliveries,
            Clock clock) {
        this.subscriptions = subscriptions;
        this.deliveries = deliveries;
        this.clock = clock;
    }

    @Transactional
    public void subscribe(long userId, JsonNode body) {
        var errors = new ArrayList<FieldErrorDto>();
        String endpoint = endpoint(body == null ? null : body.get("endpoint"), errors);
        JsonNode keys = body == null ? null : body.get("keys");
        String p256dh = key(keys, "p256dh", 65, errors);
        String auth = key(keys, "auth", 16, errors);
        if (!errors.isEmpty())
            throw new ApiException(ErrorCode.VALIDATION_FAILED, "입력값을 확인해 주세요", errors);
        Long moved =
                subscriptions.upsert(
                        userId,
                        new Target(endpoint, p256dh, auth),
                        OffsetDateTime.now(clock.withZone(ClockConfig.SEOUL)));
        // 공용 기기에서 이전 사용자의 할 일 이름이 새 사용자에게 뜨지 않게 한다.
        if (moved != null) deliveries.dropPendingOf(moved);
    }

    public void unsubscribe(long userId, JsonNode body) {
        var errors = new ArrayList<FieldErrorDto>();
        String endpoint = endpoint(body == null ? null : body.get("endpoint"), errors);
        if (!errors.isEmpty())
            throw new ApiException(ErrorCode.VALIDATION_FAILED, "입력값을 확인해 주세요", errors);
        subscriptions.delete(userId, endpoint);
    }

    /** 정확히 같거나, Windows는 점 경계로 끝나야 한다(evilnotify.windows.com 거절). IP 리터럴은 어느 쪽에도 맞지 않는다. */
    static boolean allowedHost(String host) {
        if (host == null) return false;
        String lower = host.toLowerCase(Locale.ROOT);
        return HOSTS.contains(lower)
                || (lower.endsWith(WINDOWS_SUFFIX) && lower.length() > WINDOWS_SUFFIX.length());
    }

    private static String endpoint(JsonNode node, List<FieldErrorDto> errors) {
        if (node == null || node.isNull()) {
            errors.add(new FieldErrorDto("endpoint", Reason.REQUIRED));
            return null;
        }
        if (!node.isString()) {
            errors.add(new FieldErrorDto("endpoint", Reason.INVALID_FORMAT));
            return null;
        }
        String value = node.asString();
        if (value.length() > MAX_ENDPOINT) {
            errors.add(new FieldErrorDto("endpoint", Reason.TOO_LONG));
            return null;
        }
        try {
            // 문자열 비교가 아니라 파싱한 값으로 본다(fcm.googleapis.com@attacker.example 같은 값 차단).
            var uri = new URI(value);
            if ("https".equals(uri.getScheme())
                    && uri.getRawUserInfo() == null
                    && uri.getRawFragment() == null
                    && (uri.getPort() == -1 || uri.getPort() == 443)
                    && allowedHost(uri.getHost())) return value;
        } catch (Exception ignored) {
            // 아래에서 형식 오류로 돌려준다.
        }
        errors.add(new FieldErrorDto("endpoint", Reason.INVALID_FORMAT));
        return null;
    }

    /** 브라우저가 준 키가 실제로 쓸 수 있는 값인지(길이·곡선 위 점) 저장 전에 확인한다. */
    private static String key(JsonNode keys, String name, int bytes, List<FieldErrorDto> errors) {
        String field = "keys." + name;
        var node = keys == null || !keys.isObject() ? null : keys.get(name);
        if (node == null || node.isNull()) {
            errors.add(new FieldErrorDto(field, Reason.REQUIRED));
            return null;
        }
        try {
            if (node.isString() && node.asString().length() <= 200) {
                byte[] raw = WebPushCrypto.decode(node.asString());
                if (raw.length == bytes) {
                    if (bytes == 65) WebPushCrypto.publicKey(raw);
                    return node.asString().strip();
                }
            }
        } catch (IllegalArgumentException | GeneralSecurityException ignored) {
            // 아래에서 형식 오류로 돌려준다.
        }
        errors.add(new FieldErrorDto(field, Reason.INVALID_FORMAT));
        return null;
    }
}
