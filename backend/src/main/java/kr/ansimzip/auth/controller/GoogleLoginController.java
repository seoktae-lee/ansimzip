package kr.ansimzip.auth.controller;

import jakarta.servlet.http.HttpServletRequest;
import kr.ansimzip.auth.SessionUser;
import kr.ansimzip.auth.google.GoogleClient;
import kr.ansimzip.auth.google.GoogleLoginState;
import kr.ansimzip.auth.google.GoogleSettings;
import kr.ansimzip.auth.service.AuthService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.util.UriComponentsBuilder;

@RestController
@RequestMapping("/api/v1/auth/google")
public class GoogleLoginController {
    public static final String FAILED = "/timeline?loginError=GOOGLE_FAILED";
    private final GoogleSettings settings;
    private final GoogleLoginState states;
    private final GoogleClient google;
    private final AuthService auth;

    public GoogleLoginController(
            GoogleSettings settings,
            GoogleLoginState states,
            GoogleClient google,
            AuthService auth) {
        this.settings = settings;
        this.states = states;
        this.google = google;
        this.auth = auth;
    }

    @GetMapping("/login")
    public ResponseEntity<Void> login(
            @RequestParam(defaultValue = "/timeline") String redirect, HttpServletRequest request) {
        if (!settings.ready()) return redirect(FAILED);
        try {
            var state = states.begin(request, redirect);
            return redirect(
                    UriComponentsBuilder.fromUriString(
                                    "https://accounts.google.com/o/oauth2/v2/auth")
                            .queryParam("client_id", settings.clientId())
                            .queryParam("redirect_uri", settings.redirectUri())
                            .queryParam("response_type", "code")
                            .queryParam("scope", "openid")
                            .queryParam("state", state.state())
                            .queryParam("nonce", state.nonce())
                            .queryParam("prompt", "select_account")
                            .build()
                            .encode()
                            .toUriString());
        } catch (RuntimeException e) {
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
            var authorization = states.consume(request, state);
            if (authorization == null
                    || error != null
                    || code == null
                    || code.isBlank()
                    || code.length() > 2048
                    || !settings.ready()) return redirect(FAILED);
            String sub = google.identify(code, authorization.nonce());
            var user = auth.googleLogin(sub);
            SessionUser.login(request, user.getId());
            return redirect(authorization.redirect());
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
