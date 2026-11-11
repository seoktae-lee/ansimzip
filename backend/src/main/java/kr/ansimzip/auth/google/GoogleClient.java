package kr.ansimzip.auth.google;

import java.net.http.HttpClient;
import java.time.Clock;
import java.time.Duration;
import java.util.Base64;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** 서버에서 구글 TLS token endpoint에 직접 요청하고 sub 외에는 보관하지 않는다. */
@Component
public class GoogleClient {
    private final GoogleSettings settings;
    private final Clock clock;
    private final RestClient client;
    private final String tokenUri;
    private final JsonMapper json = JsonMapper.builder().build();

    @Autowired
    public GoogleClient(GoogleSettings settings, Clock clock) {
        this(settings, clock, "https://oauth2.googleapis.com/token");
    }

    GoogleClient(GoogleSettings settings, Clock clock, String tokenUri) {
        this.settings = settings;
        this.clock = clock;
        this.tokenUri = tokenUri;
        var factory =
                new JdkClientHttpRequestFactory(
                        HttpClient.newBuilder()
                                .connectTimeout(Duration.ofSeconds(5))
                                .followRedirects(HttpClient.Redirect.NEVER)
                                .build());
        factory.setReadTimeout(Duration.ofSeconds(5));
        client = RestClient.builder().requestFactory(factory).build();
    }

    public String identify(String code, String expectedNonce) {
        try {
            var form = new LinkedMultiValueMap<String, String>();
            form.add("grant_type", "authorization_code");
            form.add("client_id", settings.clientId);
            form.add("client_secret", settings.clientSecret);
            form.add("redirect_uri", settings.redirectUri);
            form.add("code", code);
            String response =
                    client.post()
                            .uri(tokenUri)
                            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                            .body(form)
                            .retrieve()
                            .body(String.class);
            if (response == null || response.length() > 65536) throw failed();
            JsonNode token = json.readTree(response).path("id_token");
            if (!token.isString()) throw failed();
            return validate(token.asString(), expectedNonce);
        } catch (RuntimeException e) {
            // HTTP 예외에는 코드·토큰·구글 응답이 있을 수 있으므로 cause도 외부로 전달하지 않는다.
            throw failed();
        }
    }

    String validate(String token, String expectedNonce) {
        try {
            if (token == null
                    || token.length() > 32768
                    || expectedNonce == null
                    || expectedNonce.isBlank()) throw failed();
            String[] parts = token.split("\\.", -1);
            if (parts.length != 3 || parts[0].isEmpty() || parts[1].isEmpty() || parts[2].isEmpty())
                throw failed();
            JsonNode header = json.readTree(Base64.getUrlDecoder().decode(parts[0]));
            JsonNode claims = json.readTree(Base64.getUrlDecoder().decode(parts[1]));
            // TLS로 직접 받은 토큰에만 사용한다. 브라우저가 준 ID 토큰을 받는 API가 아니다(OIDC 3.1.3.7).
            if (!"RS256".equals(header.path("alg").asString()) || !claims.isObject())
                throw failed();
            String issuer = text(claims, "iss");
            if (!issuer.equals("https://accounts.google.com")
                    && !issuer.equals("accounts.google.com")) throw failed();
            JsonNode audience = claims.path("aud");
            if (audience.isString()) {
                if (!settings.clientId.equals(audience.asString())) throw failed();
            } else if (audience.isArray()) {
                boolean matches = false;
                for (JsonNode entry : audience) {
                    if (!entry.isString()) throw failed();
                    matches |= settings.clientId.equals(entry.asString());
                }
                if (!matches
                        || audience.size() > 1 && !settings.clientId.equals(text(claims, "azp")))
                    throw failed();
            } else throw failed();
            if (claims.has("azp") && !settings.clientId.equals(text(claims, "azp"))) throw failed();
            JsonNode exp = claims.path("exp");
            if (!exp.isIntegralNumber() || exp.asLong() <= clock.instant().getEpochSecond())
                throw failed();
            if (!GoogleLoginState.equal(text(claims, "nonce"), expectedNonce)) throw failed();
            String sub = text(claims, "sub");
            if (sub.isBlank()
                    || sub.length() > 255
                    || sub.chars()
                            .anyMatch(c -> Character.isWhitespace(c) || Character.isISOControl(c)))
                throw failed();
            return sub;
        } catch (RuntimeException e) {
            throw failed();
        }
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.path(field);
        if (!value.isString()) throw failed();
        return value.asString();
    }

    private static IllegalStateException failed() {
        return new IllegalStateException("Google login failed");
    }
}
