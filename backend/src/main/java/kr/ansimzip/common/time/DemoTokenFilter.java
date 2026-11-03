package kr.ansimzip.common.time;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import kr.ansimzip.common.error.ErrorCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * 시연 경로(/api/v1/demo/**)는 X-Demo-Token 이 DEMO_ADMIN_TOKEN 과 같을 때만 연다. 시계를 옮기면 서버 전체 날짜가 바뀌고 실제 푸시가
 * 나가므로 아무나 부르면 안 된다. 틀리면 경로가 있다는 것도 알리지 않게 404, 토큰이 비어 있으면 늘 404.
 */
@Component
@Profile("demo")
public class DemoTokenFilter extends OncePerRequestFilter {
    static final String HEADER = "X-Demo-Token";
    private final byte[] token;

    public DemoTokenFilter(@Value("${ansimzip.demo.admin-token:}") String token) {
        this.token = token.strip().getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/v1/demo/");
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String given = request.getHeader(HEADER);
        // 길이·내용을 시간 차로 알아내지 못하게 상수 시간으로 비교한다.
        if (token.length > 0
                && given != null
                && MessageDigest.isEqual(token, given.getBytes(StandardCharsets.UTF_8))) {
            chain.doFilter(request, response);
            return;
        }
        var code = ErrorCode.NOT_FOUND;
        response.setStatus(code.status().value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter()
                .write(
                        "{\"type\":\""
                                + code.type()
                                + "\",\"title\":\""
                                + code.title()
                                + "\",\"status\":404,\"code\":\"NOT_FOUND\"}");
    }
}
