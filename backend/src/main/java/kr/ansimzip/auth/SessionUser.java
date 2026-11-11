package kr.ansimzip.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.session.FindByIndexNameSessionRepository;

/** 세션에는 사용자 id와 같은 값의 회원별 색인만 둔다. 변경 가능한 닉네임 등은 DB에서 읽는다. */
public final class SessionUser {

    static final String USER_ID = "ansimzip.userId";

    private SessionUser() {}

    public static Long get(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        return session == null ? null : (Long) session.getAttribute(USER_ID);
    }

    /** 로그인. 세션 고정 공격을 막으려고 로그인 순간 세션 id 를 새로 받는다. */
    public static void login(HttpServletRequest request, long userId) {
        HttpSession session = request.getSession(true);
        request.changeSessionId();
        session.setAttribute(USER_ID, userId);
        // Spring Security 없이도 탈퇴 시 이 회원의 모든 브라우저 세션을 찾을 수 있게 한다.
        session.setAttribute(
                FindByIndexNameSessionRepository.PRINCIPAL_NAME_INDEX_NAME, Long.toString(userId));
    }

    public static void logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
    }
}
