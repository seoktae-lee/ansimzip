package kr.ansimzip.common.push;

import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.interfaces.*;
import java.security.spec.*;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * 웹 푸시 암호화(RFC 8291, aes128gcm)와 VAPID 서명(RFC 8292). 외부 라이브러리 없이 JDK 암호 기능만 쓴다. 정확성은 RFC 8291 5장 예시
 * 값과 같은 암호문이 나오는지로 검증한다(WebPushCryptoTest).
 */
public final class WebPushCrypto {
    static final int RECORD_SIZE = 4096;
    private static final ECParameterSpec P256 = p256();
    private static final SecureRandom RANDOM = new SecureRandom();

    private WebPushCrypto() {}

    /** 요청 본문 = 헤더(salt·레코드 크기·서버 공개키) + 암호문. 키와 salt는 매번 새로 만든다. */
    public static byte[] encrypt(byte[] plaintext, byte[] uaPublic, byte[] authSecret) {
        try {
            var generator = KeyPairGenerator.getInstance("EC");
            generator.initialize(new ECGenParameterSpec("secp256r1"));
            byte[] salt = new byte[16];
            RANDOM.nextBytes(salt);
            return encrypt(plaintext, uaPublic, authSecret, generator.generateKeyPair(), salt);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("웹 푸시 암호화 실패", e);
        }
    }

    static byte[] encrypt(
            byte[] plaintext, byte[] uaPublic, byte[] authSecret, KeyPair server, byte[] salt)
            throws GeneralSecurityException {
        byte[] asPublic = uncompressed((ECPublicKey) server.getPublic());
        var agreement = KeyAgreement.getInstance("ECDH");
        agreement.init(server.getPrivate());
        agreement.doPhase(publicKey(uaPublic), true);
        byte[] ecdhSecret = agreement.generateSecret();

        byte[] keyInfo =
                concat(
                        "WebPush: info".getBytes(StandardCharsets.US_ASCII),
                        new byte[] {0},
                        uaPublic,
                        asPublic);
        byte[] ikm = expand(hmac(authSecret, ecdhSecret), keyInfo, 32);
        byte[] prk = hmac(salt, ikm);
        byte[] cek =
                expand(
                        prk,
                        "Content-Encoding: aes128gcm\0".getBytes(StandardCharsets.US_ASCII),
                        16);
        byte[] nonce =
                expand(prk, "Content-Encoding: nonce\0".getBytes(StandardCharsets.US_ASCII), 12);

        var cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(
                Cipher.ENCRYPT_MODE,
                new SecretKeySpec(cek, "AES"),
                new GCMParameterSpec(128, nonce));
        // 레코드 하나뿐이므로 마지막 레코드 구분자 0x02만 붙인다.
        byte[] body = cipher.doFinal(concat(plaintext, new byte[] {2}));
        var header =
                ByteBuffer.allocate(16 + 4 + 1 + asPublic.length)
                        .put(salt)
                        .putInt(RECORD_SIZE)
                        .put((byte) asPublic.length)
                        .put(asPublic);
        return concat(header.array(), body);
    }

    /** VAPID JWT(ES256). aud는 푸시 서버 origin, exp는 24시간 이내여야 한다. */
    public static String vapidToken(
            String audience, String subject, long expiresAt, ECPrivateKey key) {
        try {
            var url = Base64.getUrlEncoder().withoutPadding();
            String header =
                    url.encodeToString(
                            "{\"typ\":\"JWT\",\"alg\":\"ES256\"}".getBytes(StandardCharsets.UTF_8));
            String claims =
                    url.encodeToString(
                            ("{\"aud\":\""
                                            + json(audience)
                                            + "\",\"exp\":"
                                            + expiresAt
                                            + ",\"sub\":\""
                                            + json(subject)
                                            + "\"}")
                                    .getBytes(StandardCharsets.UTF_8));
            // JWT의 ES256은 DER이 아니라 r||s 64바이트 형식이다.
            var signer = Signature.getInstance("SHA256withECDSAinP1363Format");
            signer.initSign(key);
            signer.update((header + "." + claims).getBytes(StandardCharsets.US_ASCII));
            return header + "." + claims + "." + url.encodeToString(signer.sign());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("VAPID 서명 실패", e);
        }
    }

    public static ECPublicKey publicKey(byte[] uncompressed) throws GeneralSecurityException {
        if (uncompressed.length != 65 || uncompressed[0] != 4)
            throw new InvalidKeySpecException("P-256 비압축 공개키가 아님");
        var point =
                new ECPoint(
                        new BigInteger(1, Arrays.copyOfRange(uncompressed, 1, 33)),
                        new BigInteger(1, Arrays.copyOfRange(uncompressed, 33, 65)));
        // 곡선 위 점인지는 KeyFactory·KeyAgreement가 검사한다.
        return (ECPublicKey)
                KeyFactory.getInstance("EC").generatePublic(new ECPublicKeySpec(point, P256));
    }

    public static ECPrivateKey privateKey(byte[] d) throws GeneralSecurityException {
        if (d.length != 32) throw new InvalidKeySpecException("P-256 개인키는 32바이트");
        return (ECPrivateKey)
                KeyFactory.getInstance("EC")
                        .generatePrivate(new ECPrivateKeySpec(new BigInteger(1, d), P256));
    }

    public static byte[] uncompressed(ECPublicKey key) {
        return concat(
                new byte[] {4}, fixed(key.getW().getAffineX()), fixed(key.getW().getAffineY()));
    }

    public static byte[] decode(String base64url) {
        return Base64.getUrlDecoder().decode(base64url.strip().replace("=", ""));
    }

    private static byte[] fixed(BigInteger value) {
        byte[] raw = value.toByteArray();
        byte[] out = new byte[32];
        int length = Math.min(raw.length, 32);
        System.arraycopy(raw, raw.length - length, out, 32 - length, length);
        return out;
    }

    private static byte[] hmac(byte[] key, byte[] data) throws GeneralSecurityException {
        var mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key, "HmacSHA256"));
        return mac.doFinal(data);
    }

    /** HKDF-Expand에서 32바이트 이하만 쓰므로 블록 하나(T(1))로 충분하다. */
    private static byte[] expand(byte[] prk, byte[] info, int length)
            throws GeneralSecurityException {
        return Arrays.copyOf(hmac(prk, concat(info, new byte[] {1})), length);
    }

    private static byte[] concat(byte[]... parts) {
        int size = 0;
        for (byte[] part : parts) size += part.length;
        var out = ByteBuffer.allocate(size);
        for (byte[] part : parts) out.put(part);
        return out.array();
    }

    private static String json(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private static ECParameterSpec p256() {
        try {
            var parameters = AlgorithmParameters.getInstance("EC");
            parameters.init(new ECGenParameterSpec("secp256r1"));
            return parameters.getParameterSpec(ECParameterSpec.class);
        } catch (GeneralSecurityException e) {
            throw new ExceptionInInitializerError(e);
        }
    }
}
