package kr.ansimzip.auth.controller;

import jakarta.servlet.http.HttpServletRequest;
import kr.ansimzip.auth.SessionUser;
import kr.ansimzip.auth.kakao.*;
import kr.ansimzip.auth.service.AuthService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.util.UriComponentsBuilder;

@RestController
@RequestMapping("/api/v1/auth/kakao")
public class KakaoLoginController {
    public static final String FAILED = "/timeline?loginError=KAKAO_FAILED";
    private final KakaoSettings settings;
    private final KakaoLoginState states;
    private final KakaoClient kakao;
    private final AuthService auth;

    public KakaoLoginController(
            KakaoSettings settings, KakaoLoginState states, KakaoClient kakao, AuthService auth) {
        this.settings = settings;
        this.states = states;
        this.kakao = kakao;
        this.auth = auth;
    }

    @GetMapping("/login")
    public ResponseEntity<Void> login(
            @RequestParam(defaultValue = "/timeline") String redirect, HttpServletRequest request) {
        if (!settings.ready()) return redirect(FAILED);
        try {
            String state = states.begin(request, redirect);
            return redirect(
                    UriComponentsBuilder.fromUriString("https://kauth.kakao.com/oauth/authorize")
                            .queryParam("client_id", settings.clientId())
                            .queryParam("redirect_uri", settings.redirectUri())
                            .queryParam("response_type", "code")
                            .queryParam("state", state)
                            .build()
                            .encode()
                            .toUriString());
        } catch (RuntimeException e) {
            // 제공자 예외 본문·인가 코드·시크릿은 로그/응답으로 내보내지 않는다.
            return redirect(FAILED);
        }
    }

    @GetMapping("/callback")
    public ResponseEntity<Void> callback(
            @RequestParam(required = false) String code,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String error,
            HttpServletRequest request) {
        try {
            String target = states.consume(request, state);
            if (target == null
                    || error != null
                    || code == null
                    || code.isBlank()
                    || code.length() > 2048
                    || !settings.ready()) return redirect(FAILED);
            long id = kakao.identify(code);
            var user = auth.kakaoLogin(id);
            SessionUser.login(request, user.getId());
            return redirect(target);
        } catch (RuntimeException e) {
            return redirect(FAILED);
        }
    }

    private static ResponseEntity<Void> redirect(String location) {
        return ResponseEntity.status(302)
                .header(HttpHeaders.LOCATION, location)
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header("Referrer-Policy", "no-referrer")
                .build();
    }
}
