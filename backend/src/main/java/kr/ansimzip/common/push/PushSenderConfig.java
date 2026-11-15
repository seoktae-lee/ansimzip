package kr.ansimzip.common.push;

import java.security.GeneralSecurityException;
import java.time.Clock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class PushSenderConfig {
    private static final Logger log = LoggerFactory.getLogger(PushSenderConfig.class);

    @Bean
    public PushSender pushSender(
            @Value("${ansimzip.webpush.public-key:}") String publicKey,
            @Value("${ansimzip.webpush.private-key:}") String privateKey,
            @Value("${ansimzip.webpush.subject:}") String subject)
            throws GeneralSecurityException {
        if (publicKey.isBlank() || privateKey.isBlank()) {
            log.info("WEBPUSH 키 없음 → 가짜 푸시(FakePushSender)를 쓴다");
            return new FakePushSender();
        }
        // Apple 푸시 서버는 sub가 mailto:·https: 가 아니면 거절한다.
        if (!subject.startsWith("mailto:") && !subject.startsWith("https://"))
            throw new IllegalStateException("WEBPUSH_SUBJECT는 mailto: 또는 https:// 로 시작해야 한다");
        // VAPID 만료 시각은 푸시 서버가 실제 시각으로 검사한다. 시연 시계(DemoClock)를 쓰면 403이 난다.
        return new VapidPushSender(publicKey, privateKey, subject, Clock.systemUTC());
    }
}
