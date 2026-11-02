package kr.ansimzip.common.push;

/** 구독 하나로 푸시 한 건을 보낸다. 키가 없으면 {@link FakePushSender}. */
public interface PushSender {

    /** 브라우저가 만든 구독 값. 키는 base64url. */
    record Target(String endpoint, String p256dh, String auth) {}

    enum Result {
        SENT,
        /** 404·410: 브라우저가 구독을 버렸다 → 지운다 */
        GONE,
        /** 5xx·타임아웃·그 밖: 다음에 다시 시도할 수 있다 */
        FAILED
    }

    Result send(Target target, byte[] payload, int ttlSeconds);

    /** 프론트가 구독할 때 쓰는 VAPID 공개키. 키가 없으면 null. */
    String publicKey();
}
