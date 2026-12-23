package za.co.kasiconnect.common.security;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.HexFormat;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

import za.co.kasiconnect.common.config.AppProperties;

/** Keys derived from the single application secret, one per purpose. */
@Component
public final class Secrets {

    private static final Logger log = LoggerFactory.getLogger(Secrets.class);

    private final SecureRandom random = new SecureRandom();
    private final byte[] root;

    public Secrets(AppProperties properties, Environment environment) {
        String configured = properties.secret();
        if (configured != null && !configured.isBlank()) {
            if (configured.length() < 32) {
                throw new IllegalStateException("APP_SECRET must be at least 32 characters.");
            }
            root = configured.getBytes(StandardCharsets.UTF_8);
        } else if (environment.acceptsProfiles(Profiles.of("dev", "test"))) {
            log.warn("APP_SECRET is not set; using a temporary one. Access tokens end when the app restarts.");
            root = randomBytes(32);
        } else {
            throw new IllegalStateException("APP_SECRET is required.");
        }
    }

    public byte[] randomBytes(int length) {
        byte[] bytes = new byte[length];
        random.nextBytes(bytes);
        return bytes;
    }

    public int randomInt(int bound) {
        return random.nextInt(bound);
    }

    public SecretKey jwtKey() {
        return new SecretKeySpec(mac(root, "jwt"), "HmacSHA256");
    }

    /** Keyed hash, so low-entropy values such as OTPs and IP addresses cannot be brute-forced from the database. */
    public String keyedHash(String purpose, String value) {
        return HexFormat.of().formatHex(mac(mac(root, purpose), value));
    }

    public static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    public String encrypt(byte[] plain) {
        try {
            byte[] iv = randomBytes(12);
            byte[] sealed = cipher(Cipher.ENCRYPT_MODE, iv).doFinal(plain);
            byte[] out = Arrays.copyOf(iv, iv.length + sealed.length);
            System.arraycopy(sealed, 0, out, iv.length, sealed.length);
            return Base64.getEncoder().encodeToString(out);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    public byte[] decrypt(String encoded) {
        try {
            byte[] in = Base64.getDecoder().decode(encoded);
            return cipher(Cipher.DECRYPT_MODE, Arrays.copyOf(in, 12)).doFinal(in, 12, in.length - 12);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Could not decrypt; has APP_SECRET changed?", e);
        }
    }

    private Cipher cipher(int mode, byte[] iv) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(mode, new SecretKeySpec(mac(root, "encrypt"), "AES"), new GCMParameterSpec(128, iv));
        return cipher;
    }

    private static byte[] mac(byte[] key, String value) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            return mac.doFinal(value.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
