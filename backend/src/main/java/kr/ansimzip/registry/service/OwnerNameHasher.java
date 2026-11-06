package kr.ansimzip.registry.service;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.text.Normalizer;
import java.util.HexFormat;
import java.util.regex.Pattern;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

/**
 * 등기부 소유자 이름 → HMAC-SHA256 (API.md 6장 {@code owner_name_hashes}, 11장 {@code NAME_HASH_SECRET}).
 *
 * <p>이름은 종류가 적어서 그냥 해시하면 사전 대입으로 되돌릴 수 있다. 그래서 서버만 아는 키로 HMAC 한다. 공백 제거 · NFC 정규화 뒤에 해시해서 대조 규칙(8-7
 * owner-match)과 같게 한다.
 */
@Component
public class OwnerNameHasher {

    private static final Logger log = LoggerFactory.getLogger(OwnerNameHasher.class);
    private static final String ALGORITHM = "HmacSHA256";
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    /**
     * 로컬 · 테스트 전용. {@code local} 프로필(아무 프로필도 안 주면 기본값)에서만 쓴다. {@code demo} 만 켠 시연 서버처럼 그 밖의 프로필에서
     * 키가 없으면 켜지지 않는다.
     */
    private static final String LOCAL_KEY = "local-only-name-hash-key";

    /** 고유번호 해시가 이름 해시와 우연히라도 겹치지 않게 앞에 붙인다 */
    private static final String UNIQUE_NO_PREFIX = "registry-unique-no:";

    private final SecretKeySpec key;

    public OwnerNameHasher(
            @Value("${ansimzip.registry.name-hash-secret:}") String secret,
            Environment environment) {
        String value = secret;
        if (value == null || value.isBlank()) {
            if (!environment.acceptsProfiles(Profiles.of("local"))
                    || environment.acceptsProfiles(Profiles.of("prod"))) {
                throw new IllegalStateException("NAME_HASH_SECRET 이 없어요");
            }
            log.warn("NAME_HASH_SECRET 이 없어 로컬용 키로 이름을 해시해요");
            value = LOCAL_KEY;
        }
        this.key = new SecretKeySpec(value.getBytes(StandardCharsets.UTF_8), ALGORITHM);
    }

    public String hash(String name) {
        return hmac(
                WHITESPACE.matcher(Normalizer.normalize(name, Normalizer.Form.NFC)).replaceAll(""));
    }

    /** 부동산 고유번호(숫자 14자리) → HMAC. 같은 집인지만 보려고 남긴다 (API.md 6장 {@code property_key_hash}). */
    public String hashUniqueNo(String uniqueNo) {
        return hmac(UNIQUE_NO_PREFIX + uniqueNo);
    }

    private String hmac(String normalized) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(key);
            return HexFormat.of()
                    .formatHex(mac.doFinal(normalized.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
