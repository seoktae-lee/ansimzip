package kr.ansimzip.common.push;

import java.time.Duration;

/** 구독 하나로 푸시 한 건을 보낸다. 키가 없으면 {@link FakePushSender}. */
public interface PushSender {

    /** 브라우저가 만든 구독 값. 키는 base64url. */
    record Target(String endpoint, String p256dh, String auth) {}

    enum Result {
        SENT,
        /** 404·410: 브라우저가 구독을 버렸다 → 지운다 */
        GONE,
        /** 429·5xx·타임아웃·연결 실패: 창 안에서 다시 시도한다 */
        RETRY,
        /** 400·403·413·3xx·그 밖의 4xx: 같은 요청은 다시 보내도 같다 → 그만둔다 */
        FAILED
    }

    /**
     * @param status 푸시 서비스 응답 코드. 응답을 못 받았으면 0
     * @param retryAfter Retry-After 헤더 값. 없으면 null
     */
    record Outcome(Result result, int status, Duration retryAfter) {
        public static Outcome sent() {
            return new Outcome(Result.SENT, 201, null);
        }
    }

    Outcome send(Target target, byte[] payload, int ttlSeconds);

    /** 프론트가 구독할 때 쓰는 VAPID 공개키. 키가 없으면 null. */
    String publicKey();
}
