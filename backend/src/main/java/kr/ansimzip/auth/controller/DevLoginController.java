package kr.ansimzip.auth.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import kr.ansimzip.auth.SessionUser;
import kr.ansimzip.auth.domain.User;
import kr.ansimzip.auth.dto.DevLoginRequest;
import kr.ansimzip.auth.service.AuthService;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 카카오 앱 설정 전에도 로그인이 필요한 화면을 만들 수 있게 하는 개발용 로그인. <b>local 프로필에서만</b> 열린다 — 서버(prod)에서 열리면 아무나 아무
 * 계정으로 들어온다.
 */
@RestController
@RequestMapping("/api/v1/auth")
@Profile("local")
public class DevLoginController {

    private final AuthService authService;

    public DevLoginController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/dev-login")
    public ResponseEntity<Void> devLogin(
            @Valid @RequestBody DevLoginRequest body, HttpServletRequest request) {
        User user = authService.devLogin(body.nickname().strip());
        SessionUser.login(request, user.getId());
        return ResponseEntity.noContent().build();
    }
}
