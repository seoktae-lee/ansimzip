package kr.ansimzip.auth.controller;

import jakarta.servlet.http.HttpServletRequest;
import kr.ansimzip.auth.CurrentUser;
import kr.ansimzip.auth.SessionUser;
import kr.ansimzip.auth.dto.MeResponse;
import kr.ansimzip.auth.service.AuthService;
import kr.ansimzip.common.error.ApiException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    /** 비로그인이면 401 AUTH_REQUIRED. 프론트는 이걸로 로그인 여부를 판단하고 화면에 에러를 띄우지 않는다. */
    @GetMapping("/me")
    public MeResponse me(@CurrentUser Long userId, HttpServletRequest request) {
        try {
            return MeResponse.from(authService.me(userId));
        } catch (ApiException e) {
            SessionUser.logout(request);
            throw e;
        }
    }

    @PostMapping("/auth/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request) {
        SessionUser.logout(request);
        return ResponseEntity.noContent().build();
    }
}
