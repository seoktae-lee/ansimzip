package kr.ansimzip.user.controller;

import jakarta.servlet.http.HttpServletRequest;
import kr.ansimzip.auth.CurrentUser;
import kr.ansimzip.auth.SessionUser;
import kr.ansimzip.auth.dto.MeResponse;
import kr.ansimzip.user.service.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.ResponseEntity;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

/** 내 정보 수정 · 탈퇴 (API.md 8-1). {@code GET /me}는 {@code auth/}(석태)에 있다. */
@RestController
@RequestMapping("/api/v1/me")
public class UserController {

    private static final Logger log = LoggerFactory.getLogger(UserController.class);

    private final UserService userService;

    /**
     * 회원별로 세션을 찾는 저장소. indexed Redis 전환(#158) 전에는 없어서 지금 브라우저 세션만 지운다. 남은 다른 기기 세션은 회원 행이 없어 {@code
     * GET /me}가 401 이므로 로그인 안 한 것과 같다.
     */
    private final ObjectProvider<FindByIndexNameSessionRepository<? extends Session>> sessions;

    public UserController(
            UserService userService,
            ObjectProvider<FindByIndexNameSessionRepository<? extends Session>> sessions) {
        this.userService = userService;
        this.sessions = sessions;
    }

    @PatchMapping
    public MeResponse update(@CurrentUser Long userId, @RequestBody JsonNode body) {
        return MeResponse.from(userService.update(userId, body));
    }

    /** 순서는 구글로그인_API.md 3장: DB 삭제(커밋) → 그 회원의 모든 세션 → 지금 세션과 쿠키 */
    @DeleteMapping
    public ResponseEntity<Void> delete(@CurrentUser Long userId, HttpServletRequest request) {
        userService.delete(userId);
        deleteAllSessions(userId);
        SessionUser.logout(request);
        return ResponseEntity.noContent().build();
    }

    /** 실패해도 탈퇴는 이미 끝났으니 성공으로 두고 로그만 남긴다 */
    private void deleteAllSessions(long userId) {
        FindByIndexNameSessionRepository<? extends Session> repository = sessions.getIfAvailable();
        if (repository == null) return;
        try {
            repository
                    .findByPrincipalName(Long.toString(userId))
                    .keySet()
                    .forEach(repository::deleteById);
        } catch (RuntimeException e) {
            log.warn("탈퇴한 회원 세션 정리 실패 userId={}", userId, e);
        }
    }
}
