package kr.ansimzip.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/** 세션에는 사용자 id 하나만 둔다. 닉네임 같은 값을 넣으면 바뀌었을 때 세션과 DB 가 어긋난다. */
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
    }

    public static void logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
    }
}
