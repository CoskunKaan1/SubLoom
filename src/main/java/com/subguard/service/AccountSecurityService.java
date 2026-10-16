package com.subguard.service;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Kullanıcı hesapları için gerçek kriptografik parola özetleme (PBKDF2WithHmacSHA256)
 * ve sabit zamanlı (constant-time) parola doğrulama işlemlerini gerçekleştiren güvenlik servisi.
 */
public final class AccountSecurityService {

    private static final int ITERATIONS = 65536;
    private static final int KEY_LENGTH = 256;
    private static final SecureRandom RANDOM = new SecureRandom();

    private AccountSecurityService() {
    }

    public static String generateSalt() {
        byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        return Base64.getEncoder().encodeToString(salt);
    }

    public static String hashPassword(String rawPassword, String base64Salt) {
        if (rawPassword == null || rawPassword.length() < 4) {
            throw new IllegalArgumentException("Parola en az 4 karakter olmalıdır.");
        }
        try {
            byte[] salt = Base64.getDecoder().decode(base64Salt);
            PBEKeySpec spec = new PBEKeySpec(rawPassword.toCharArray(), salt, ITERATIONS, KEY_LENGTH);
            SecretKeyFactory skf = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            byte[] hash = skf.generateSecret(spec).getEncoded();
            return Base64.getEncoder().encodeToString(hash);
        } catch (Exception e) {
            // Fallback SHA-256 with salt if PBKDF2 is unavailable
            try {
                MessageDigest md = MessageDigest.getInstance("SHA-256");
                md.update(Base64.getDecoder().decode(base64Salt));
                byte[] digest = md.digest(rawPassword.getBytes(StandardCharsets.UTF_8));
                return Base64.getEncoder().encodeToString(digest);
            } catch (Exception ex) {
                throw new IllegalStateException("Kriptografik parola özetleme hatası", ex);
            }
        }
    }

    public static boolean verifyPassword(String rawPassword, String expectedHash, String base64Salt) {
        if (rawPassword == null || expectedHash == null || base64Salt == null) {
            return false;
        }
        try {
            String computedHash = hashPassword(rawPassword, base64Salt);
            return MessageDigest.isEqual(
                    computedHash.getBytes(StandardCharsets.UTF_8),
                    expectedHash.getBytes(StandardCharsets.UTF_8)
            );
        } catch (Exception e) {
            return false;
        }
    }
}
