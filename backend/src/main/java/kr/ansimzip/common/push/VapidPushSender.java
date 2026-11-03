package kr.ansimzip.common.push;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.GeneralSecurityException;
import java.security.interfaces.ECPrivateKey;
import java.time.Clock;
import java.time.Duration;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** RFC 8030 전송 + RFC 8291 암호화 + RFC 8292 VAPID. */
public class VapidPushSender implements PushSender {
    private static final Logger log = LoggerFactory.getLogger(VapidPushSender.class);
    private static final Duration TIMEOUT = Duration.ofSeconds(5);
    private final String publicKey;
    private final ECPrivateKey privateKey;
    private final String subject;

    /** 실제 시각. 시연 시계를 넣지 않는다(PushSenderConfig). */
    private final Clock clock;

    private final HttpClient http =
            HttpClient.newBuilder()
                    .connectTimeout(TIMEOUT)
                    .followRedirects(HttpClient.Redirect.NEVER)
                    .build();

    public VapidPushSender(String publicKey, String privateKey, String subject, Clock clock)
            throws GeneralSecurityException {
        // 공개키·개인키가 한 쌍인지 시작할 때 확인한다(틀린 키로 조용히 실패하지 않게).
        var key = WebPushCrypto.privateKey(WebPushCrypto.decode(privateKey));
        WebPushCrypto.publicKey(WebPushCrypto.decode(publicKey));
        this.publicKey = publicKey;
        this.privateKey = key;
        this.subject = subject;
        this.clock = clock;
    }

    @Override
    public Outcome send(Target target, byte[] payload, int ttlSeconds) {
        try {
            URI endpoint = URI.create(target.endpoint());
            String audience = endpoint.getScheme() + "://" + endpoint.getHost();
            long exp = clock.instant().getEpochSecond() + 12 * 3600;
            byte[] body =
                    WebPushCrypto.encrypt(
                            payload,
                            WebPushCrypto.decode(target.p256dh()),
                            WebPushCrypto.decode(target.auth()));
            var request =
                    HttpRequest.newBuilder(endpoint)
                            .timeout(TIMEOUT)
                            .header("TTL", String.valueOf(ttlSeconds))
                            // 하루 두 번뿐인 날짜 안내라 절전 모드에서 늦게 오지 않게 한다.
                            .header("Urgency", "high")
                            .header("Content-Encoding", "aes128gcm")
                            .header("Content-Type", "application/octet-stream")
                            .header(
                                    "Authorization",
                                    "vapid t="
                                            + WebPushCrypto.vapidToken(
                                                    audience, subject, exp, privateKey)
                                            + ", k="
                                            + publicKey)
                            .POST(HttpRequest.BodyPublishers.ofByteArray(body))
                            .build();
            var response = http.send(request, HttpResponse.BodyHandlers.discarding());
            int status = response.statusCode();
            var result = classify(status);
            // 구독 주소에 토큰이 들어 있으므로 호스트만 남긴다.
            if (result != Result.SENT)
                log.warn("푸시 실패 host={} status={}", endpoint.getHost(), status);
            return new Outcome(
                    result,
                    status,
                    retryAfter(
                            response.headers().firstValue("Retry-After").orElse(null),
                            clock.instant()));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Outcome(Result.RETRY, 0, null);
        } catch (Exception e) {
            // 타임아웃·연결 실패는 일시 장애로 본다.
            log.warn("푸시 오류 {}", e.getClass().getSimpleName());
            return new Outcome(Result.RETRY, 0, null);
        }
    }

    static Result classify(int status) {
        if (status >= 200 && status < 300) return Result.SENT;
        if (status == 404 || status == 410) return Result.GONE;
        if (status == 429 || status >= 500) return Result.RETRY;
        return Result.FAILED;
    }

    /** 초 또는 HTTP 날짜. 못 읽으면 null(기본 백오프를 쓴다). */
    static Duration retryAfter(String value, java.time.Instant now) {
        if (value == null || value.isBlank()) return null;
        String text = value.strip();
        try {
            if (text.chars().allMatch(Character::isDigit))
                return Duration.ofSeconds(Long.parseLong(text));
            var at = ZonedDateTime.parse(text, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant();
            var wait = Duration.between(now, at);
            return wait.isNegative() ? Duration.ZERO : wait;
        } catch (NumberFormatException | DateTimeParseException e) {
            return null;
        }
    }

    @Override
    public String publicKey() {
        return publicKey;
    }
}
