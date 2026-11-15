package kr.ansimzip.common.push;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** VAPID 키가 없을 때·테스트용. 실제로 보내지 않고 보낸 내용을 기억한다. 내용은 로그에 남기지 않는다. */
public class FakePushSender implements PushSender {
    private static final Logger log = LoggerFactory.getLogger(FakePushSender.class);
    private final List<String> sent = new CopyOnWriteArrayList<>();

    @Override
    public Outcome send(Target target, byte[] payload, int ttlSeconds) {
        sent.add(new String(payload, StandardCharsets.UTF_8));
        log.info("가짜 푸시 1건(실제 전송 없음)");
        return Outcome.sent();
    }

    @Override
    public String publicKey() {
        return null;
    }

    public List<String> sent() {
        return List.copyOf(sent);
    }

    public void clear() {
        sent.clear();
    }
}
