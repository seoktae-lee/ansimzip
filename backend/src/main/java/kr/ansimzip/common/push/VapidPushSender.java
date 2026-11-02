package kr.ansimzip.common.push;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.GeneralSecurityException;
import java.security.interfaces.ECPrivateKey;
import java.time.Clock;
import java.time.Duration;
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
    public Result send(Target target, byte[] payload, int ttlSeconds) {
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
                            .header("Urgency", "normal")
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
            int status = http.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
            if (status >= 200 && status < 300) return Result.SENT;
            if (status == 404 || status == 410) return Result.GONE;
            // 구독 주소에 토큰이 들어 있으므로 호스트만 남긴다.
            log.warn("푸시 실패 host={} status={}", endpoint.getHost(), status);
            return Result.FAILED;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Result.FAILED;
        } catch (Exception e) {
            log.warn("푸시 오류 {}", e.getClass().getSimpleName());
            return Result.FAILED;
        }
    }

    @Override
    public String publicKey() {
        return publicKey;
    }
}
