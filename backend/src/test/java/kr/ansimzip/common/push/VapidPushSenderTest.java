package kr.ansimzip.common.push;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.time.Instant;
import kr.ansimzip.common.push.PushSender.Result;
import org.junit.jupiter.api.Test;

class VapidPushSenderTest {
    @Test
    void statusCodesMapToSentGoneRetryOrStop() {
        assertEquals(Result.SENT, VapidPushSender.classify(201));
        assertEquals(Result.SENT, VapidPushSender.classify(202));
        assertEquals(Result.GONE, VapidPushSender.classify(404));
        assertEquals(Result.GONE, VapidPushSender.classify(410));
        assertEquals(Result.RETRY, VapidPushSender.classify(429));
        assertEquals(Result.RETRY, VapidPushSender.classify(500));
        assertEquals(Result.RETRY, VapidPushSender.classify(503));
        // 같은 요청을 다시 보내도 같은 결과라 그만둔다. 리다이렉트도 따라가지 않는다.
        for (int status : new int[] {301, 302, 400, 401, 403, 413})
            assertEquals(Result.FAILED, VapidPushSender.classify(status), "status " + status);
    }

    @Test
    void retryAfterReadsSecondsOrHttpDate() {
        var now = Instant.parse("2026-11-27T11:00:00Z");
        assertEquals(Duration.ofSeconds(120), VapidPushSender.retryAfter("120", now));
        assertEquals(
                Duration.ofMinutes(5),
                VapidPushSender.retryAfter("Fri, 27 Nov 2026 11:05:00 GMT", now));
        assertEquals(
                Duration.ZERO, VapidPushSender.retryAfter("Fri, 27 Nov 2026 10:00:00 GMT", now));
        assertNull(VapidPushSender.retryAfter(null, now));
        assertNull(VapidPushSender.retryAfter("soon", now));
        assertNull(VapidPushSender.retryAfter("-5", now));
    }
}
