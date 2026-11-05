package kr.ansimzip.auth.kakao;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class LoginRedirectTest {
    @Test
    void 외부주소_제어문자_인코딩우회_API경로는_기본값으로() {
        for (String path :
                new String[] {
                    "https://evil.example",
                    "//evil.example",
                    "/\\evil.example",
                    "/%2fevil",
                    "/%252fevil",
                    "/a\r\nLocation:x",
                    "/%0aX",
                    "/api/v1/auth/kakao/login",
                    "/bad path"
                }) assertEquals("/timeline", LoginRedirect.safe(path));
        assertEquals("/timeline", LoginRedirect.safe(null));
    }

    @Test
    void 같은서비스의_일정경로와_쿼리는_보존() {
        assertEquals("/schedule?mode=manual", LoginRedirect.safe("/schedule?mode=manual"));
        assertEquals(
                "/dev/schedule-save?view=partial",
                LoginRedirect.safe("/dev/schedule-save?view=partial"));
        // 프론트의 URLSearchParams 가 쿼리 값의 "/" 를 %2F 로 만든다
        assertEquals("/tasks/X?from=%2Fschedule", LoginRedirect.safe("/tasks/X?from=%2Fschedule"));
        assertEquals("/timeline", LoginRedirect.safe("/%2fevil?from=%2Fschedule"));
        assertEquals("/timeline", LoginRedirect.safe("/a?x=\\y"));
    }

    @Test
    void 프로덕션설정은_HTTPS와_정확한콜백만_허용() {
        assertFalse(
                new KakaoSettings("id", "secret", "http://host/api/v1/auth/kakao/callback", false)
                        .ready());
        assertTrue(
                new KakaoSettings("id", "secret", "http://host/api/v1/auth/kakao/callback", true)
                        .ready());
        assertTrue(
                new KakaoSettings(
                                "id",
                                "secret",
                                "https://ansimzip.kr/api/v1/auth/kakao/callback",
                                false)
                        .ready());
        assertFalse(new KakaoSettings("id", "secret", "https://host/wrong", false).ready());
        assertFalse(
                new KakaoSettings("id", "", "https://host/api/v1/auth/kakao/callback", false)
                        .ready());
    }
}
