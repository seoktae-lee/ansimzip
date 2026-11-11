package kr.ansimzip.auth.google;

import java.net.URI;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** 키는 환경변수로만 받으며 설정 객체를 로그로 출력하지 않는다. */
@Component
public class GoogleSettings {
    final String clientId;
    final String clientSecret;
    final String redirectUri;
    private final boolean allowHttp;

    public GoogleSettings(
            @Value("${ansimzip.google.client-id:}") String clientId,
            @Value("${ansimzip.google.client-secret:}") String clientSecret,
            @Value("${ansimzip.google.redirect-uri:}") String redirectUri,
            @Value("${ansimzip.google.allow-http:false}") boolean allowHttp) {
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
            boolean localHttp =
                    allowHttp
                            && "http".equals(uri.getScheme())
                            && ("localhost".equals(uri.getHost())
                                    || "127.0.0.1".equals(uri.getHost()));
            return ("https".equals(uri.getScheme()) || localHttp)
                    && uri.getHost() != null
                    && uri.getUserInfo() == null
                    && uri.getQuery() == null
                    && uri.getFragment() == null
                    && "/api/v1/auth/google/callback".equals(uri.getPath());
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
