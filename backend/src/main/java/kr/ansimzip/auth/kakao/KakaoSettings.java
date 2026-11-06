package kr.ansimzip.auth.kakao;

import java.net.URI;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** 환경변수로만 주입한다. 키·시크릿을 toString이나 로그로 노출하지 않는다. */
@Component
public class KakaoSettings {
    final String clientId;
    final String clientSecret;
    final String redirectUri;
    final boolean allowHttp;

    public KakaoSettings(
            @Value("${ansimzip.kakao.client-id:}") String clientId,
            @Value("${ansimzip.kakao.client-secret:}") String clientSecret,
            @Value("${ansimzip.kakao.redirect-uri:}") String redirectUri,
            @Value("${ansimzip.kakao.allow-http:false}") boolean allowHttp) {
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.redirectUri = redirectUri;
        this.allowHttp = allowHttp;
    }

    public String clientId() {
        return clientId;
    }

    public String redirectUri() {
        return redirectUri;
    }

    public boolean ready() {
        if (clientId.isBlank() || clientSecret.isBlank() || redirectUri.isBlank()) return false;
        try {
            URI uri = URI.create(redirectUri);
            return ("https".equals(uri.getScheme())
                            || (allowHttp && "http".equals(uri.getScheme())))
                    && uri.getHost() != null
                    && uri.getUserInfo() == null
                    && uri.getQuery() == null
                    && uri.getFragment() == null
                    && "/api/v1/auth/kakao/callback".equals(uri.getPath());
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
