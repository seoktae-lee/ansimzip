package kr.ansimzip.auth.kakao;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;

/** 카카오 토큰은 회원 확인에만 쓰며 DB·Redis·세션에 보관하지 않는다. */
@Component
public class KakaoClient {
    private final KakaoSettings settings;
    private final RestClient client;
    private final String tokenUri;
    private final String userUri;

    @Autowired
    public KakaoClient(KakaoSettings settings) {
        this(settings, "https://kauth.kakao.com/oauth/token", "https://kapi.kakao.com/v2/user/me");
    }

    KakaoClient(KakaoSettings settings, String tokenUri, String userUri) {
        this.settings = settings;
        this.tokenUri = tokenUri;
        this.userUri = userUri;
        var factory =
                new JdkClientHttpRequestFactory(
                        HttpClient.newBuilder()
                                .connectTimeout(Duration.ofSeconds(5))
                                .followRedirects(HttpClient.Redirect.NEVER)
                                .build());
        factory.setReadTimeout(Duration.ofSeconds(5));
        client = RestClient.builder().requestFactory(factory).build();
    }

    public long identify(String code) {
        var form = new LinkedMultiValueMap<String, String>();
        form.add("grant_type", "authorization_code");
        form.add("client_id", settings.clientId);
        form.add("client_secret", settings.clientSecret);
        form.add("redirect_uri", settings.redirectUri);
        form.add("code", code);
        Token token =
                client.post()
                        .uri(tokenUri)
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .body(form)
                        .retrieve()
                        .body(Token.class);
        if (token == null || token.accessToken() == null || token.accessToken().isBlank())
            throw new IllegalStateException("Kakao token missing");
        // 추가 프로필·이메일 동의를 요구하지 않는다. 회원번호만 식별에 사용한다.
        Identity identity =
                client.get()
                        .uri(userUri)
                        .headers(h -> h.setBearerAuth(token.accessToken()))
                        .retrieve()
                        .body(Identity.class);
        if (identity == null || identity.id() == null || identity.id() <= 0)
            throw new IllegalStateException("Kakao identity missing");
        return identity.id();
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Token(@JsonProperty("access_token") String accessToken) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Identity(Long id) {}
}
