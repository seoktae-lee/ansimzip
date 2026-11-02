package kr.ansimzip.common.push;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.interfaces.*;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.*;
import org.junit.jupiter.api.Test;

class WebPushCryptoTest {
    // RFC 8291 5장 예시(브라우저·서버 키, salt, 인증 비밀값, 결과 본문)
    static final String UA_PUBLIC =
            "BCVxsr7N_eNgVRqvHtD0zTZsEc6-VV-JvLexhqUzORcxaOzi6-AYWXvTBHm4bjyPjs7Vd8pZGH6SRpkNtoIAiw4";
    static final String UA_PRIVATE = "q1dXpw3UpT5VOmu_cf_v6ih07Aems3njxI-JWgLcM94";
    static final String AS_PUBLIC =
            "BP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A8";
    static final String AS_PRIVATE = "yfWPiYE-n46HLnH0KqZOF1fJJU3MYrct3AELtAQ-oRw";
    static final String AUTH = "BTBZMqHH6r4Tts7J_aSIgg";
    static final String SALT = "DGv6ra1nlYgDCS1FRnbzlw";
    static final String BODY =
            "DGv6ra1nlYgDCS1FRnbzlwAAEABBBP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27ml"
                    + "mlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A_yl95bQpu6cVPT"
                    + "pK4Mqgkf1CXztLVBSt2Ks3oZwbuwXPXLWyouBWLVWGNWQexSgSxsj_Qulcy4a-fN";

    static byte[] b(String value) {
        return WebPushCrypto.decode(value);
    }

    @Test
    void matchesRfc8291Example() throws Exception {
        var server =
                new KeyPair(
                        WebPushCrypto.publicKey(b(AS_PUBLIC)),
                        WebPushCrypto.privateKey(b(AS_PRIVATE)));
        byte[] body =
                WebPushCrypto.encrypt(
                        "When I grow up, I want to be a watermelon"
                                .getBytes(StandardCharsets.US_ASCII),
                        b(UA_PUBLIC),
                        b(AUTH),
                        server,
                        b(SALT));
        assertEquals(BODY, Base64.getUrlEncoder().withoutPadding().encodeToString(body));
        assertArrayEquals(
                b(AS_PUBLIC), WebPushCrypto.uncompressed((ECPublicKey) server.getPublic()));
    }

    @Test
    void randomKeysProduceBodyTheBrowserCanDecrypt() throws Exception {
        byte[] message = "{\"title\":\"오늘 할 일 2개\"}".getBytes(StandardCharsets.UTF_8);
        byte[] first = WebPushCrypto.encrypt(message, b(UA_PUBLIC), b(AUTH));
        byte[] second = WebPushCrypto.encrypt(message, b(UA_PUBLIC), b(AUTH));
        assertFalse(java.util.Arrays.equals(first, second), "salt·서버 키는 매번 새로");
        assertArrayEquals(message, decryptAsBrowser(first));
    }

    @Test
    void vapidTokenIsVerifiableEs256Jwt() throws Exception {
        var generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new java.security.spec.ECGenParameterSpec("secp256r1"));
        var keys = generator.generateKeyPair();
        String token =
                WebPushCrypto.vapidToken(
                        "https://web.push.apple.com",
                        "mailto:team@ansimzip.kr",
                        1_800_000_000L,
                        (ECPrivateKey) keys.getPrivate());
        String[] parts = token.split("\\.");
        assertEquals(3, parts.length);
        String claims = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
        assertEquals(
                "{\"aud\":\"https://web.push.apple.com\",\"exp\":1800000000,\"sub\":\"mailto:team@ansimzip.kr\"}",
                claims);
        byte[] signature = Base64.getUrlDecoder().decode(parts[2]);
        assertEquals(64, signature.length);
        var verifier = Signature.getInstance("SHA256withECDSAinP1363Format");
        verifier.initVerify(keys.getPublic());
        verifier.update((parts[0] + "." + parts[1]).getBytes(StandardCharsets.US_ASCII));
        assertTrue(verifier.verify(signature));
    }

    @Test
    void rejectsKeysThatAreNotP256Points() {
        assertThrows(GeneralSecurityException.class, () -> WebPushCrypto.publicKey(new byte[65]));
        assertThrows(GeneralSecurityException.class, () -> WebPushCrypto.publicKey(b(AUTH)));
        assertThrows(GeneralSecurityException.class, () -> WebPushCrypto.privateKey(new byte[31]));
    }

    /** 브라우저 쪽 복호화(RFC 8291 3.4 user agent 절차)를 그대로 따라 한다. */
    static byte[] decryptAsBrowser(byte[] body) throws Exception {
        byte[] salt = java.util.Arrays.copyOfRange(body, 0, 16);
        int idLength = body[20];
        byte[] asPublic = java.util.Arrays.copyOfRange(body, 21, 21 + idLength);
        byte[] cipherText = java.util.Arrays.copyOfRange(body, 21 + idLength, body.length);
        var agreement = KeyAgreement.getInstance("ECDH");
        agreement.init(WebPushCrypto.privateKey(b(UA_PRIVATE)));
        agreement.doPhase(WebPushCrypto.publicKey(asPublic), true);
        byte[] secret = agreement.generateSecret();
        byte[] info =
                java.nio.ByteBuffer.allocate(14 + 65 + 65)
                        .put("WebPush: info\0".getBytes(StandardCharsets.US_ASCII))
                        .put(b(UA_PUBLIC))
                        .put(asPublic)
                        .array();
        byte[] ikm = hkdf(hmac(b(AUTH), secret), info, 32);
        byte[] prk = hmac(salt, ikm);
        byte[] cek =
                hkdf(prk, "Content-Encoding: aes128gcm\0".getBytes(StandardCharsets.US_ASCII), 16);
        byte[] nonce =
                hkdf(prk, "Content-Encoding: nonce\0".getBytes(StandardCharsets.US_ASCII), 12);
        var cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(
                Cipher.DECRYPT_MODE,
                new SecretKeySpec(cek, "AES"),
                new GCMParameterSpec(128, nonce));
        byte[] padded = cipher.doFinal(cipherText);
        assertEquals(2, padded[padded.length - 1]);
        return java.util.Arrays.copyOf(padded, padded.length - 1);
    }

    static byte[] hmac(byte[] key, byte[] data) throws Exception {
        var mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key, "HmacSHA256"));
        return mac.doFinal(data);
    }

    static byte[] hkdf(byte[] prk, byte[] info, int length) throws Exception {
        byte[] input = java.util.Arrays.copyOf(info, info.length + 1);
        input[info.length] = 1;
        return java.util.Arrays.copyOf(hmac(prk, input), length);
    }
}
