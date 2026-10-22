package com.subguard.service;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Kullanıcı hesapları için gerçek kriptografik parola özetleme (PBKDF2WithHmacSHA256),
 * sabit zamanlı (constant-time) parola doğrulama ve yedek/veri güvenliği için
 * kimlik doğrulamalı AES-256-GCM şifreleme işlemlerini gerçekleştiren güvenlik servisi.
 */
public final class AccountSecurityService {

    private static final int ITERATIONS = 65536;
    private static final int KEY_LENGTH = 256;
    private static final int SALT_BYTES = 16;
    private static final int GCM_IV_BYTES = 12;
    private static final int GCM_TAG_BITS = 128;
    private static final String ENCRYPTED_MAGIC_PREFIX = "SUBLOOM_ENC_V1:";
    private static final SecureRandom RANDOM = new SecureRandom();

    private AccountSecurityService() {
    }

    public static String generateSalt() {
        byte[] salt = new byte[SALT_BYTES];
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
            try {
                MessageDigest md = MessageDigest.getInstance("SHA-256");
                md.update(Base64.getDecoder().decode(base64Salt));
                byte[] digest = md.digest(rawPassword.getBytes(StandardCharsets.UTF_8));
                return Base64.getEncoder().encodeToString(digest);
            } catch (Exception ex) {
                throw new IllegalStateException("Parola özetleme hatası", ex);
            }
        }
    }

    public static boolean verifyPassword(String rawPassword, String expectedHash, String base64Salt) {
        if (rawPassword == null || rawPassword.length() < 4 || expectedHash == null || base64Salt == null) {
            return false;
        }
        try {
            String candidateHash = hashPassword(rawPassword, base64Salt);
            return MessageDigest.isEqual(
                    candidateHash.getBytes(StandardCharsets.UTF_8),
                    expectedHash.getBytes(StandardCharsets.UTF_8)
            );
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Verilen düz metni kullanıcının parolasından PBKDF2 ile türetilen 256-bit anahtar ve
     * rastgele 12-bayt IV kullanarak AES-256-GCM ile şifreler.
     */
    public static String encryptAesGcm(String plainText, String passphrase) {
        if (plainText == null) {
            throw new IllegalArgumentException("Şifrelenecek metin boş olamaz.");
        }
        if (passphrase == null || passphrase.length() < 4) {
            throw new IllegalArgumentException("Şifreleme parolası en az 4 karakter olmalıdır.");
        }
        try {
            byte[] salt = new byte[SALT_BYTES];
            byte[] iv = new byte[GCM_IV_BYTES];
            RANDOM.nextBytes(salt);
            RANDOM.nextBytes(iv);

            SecretKey key = deriveAesKey(passphrase, salt);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] cipherBytes = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));

            ByteBuffer buffer = ByteBuffer.allocate(SALT_BYTES + GCM_IV_BYTES + cipherBytes.length);
            buffer.put(salt);
            buffer.put(iv);
            buffer.put(cipherBytes);
            return ENCRYPTED_MAGIC_PREFIX + Base64.getEncoder().encodeToString(buffer.array());
        } catch (Exception e) {
            throw new IllegalStateException("AES-256-GCM şifreleme hatası: " + e.getMessage(), e);
        }
    }

    /**
     * {@link #encryptAesGcm(String, String)} ile üretilmiş şifreli veriyi doğrular ve çözer.
     */
    public static String decryptAesGcm(String encryptedPayload, String passphrase) {
        if (encryptedPayload == null || encryptedPayload.isBlank()) {
            throw new IllegalArgumentException("Şifreli veri boş olamaz.");
        }
        if (passphrase == null || passphrase.length() < 4) {
            throw new IllegalArgumentException("Şifre çözme parolası en az 4 karakter olmalıdır.");
        }
        try {
            String trimmed = encryptedPayload.trim();
            if (trimmed.startsWith(ENCRYPTED_MAGIC_PREFIX)) {
                trimmed = trimmed.substring(ENCRYPTED_MAGIC_PREFIX.length());
            }
            byte[] raw = Base64.getDecoder().decode(trimmed);
            if (raw.length <= SALT_BYTES + GCM_IV_BYTES) {
                throw new IllegalArgumentException("Geçersiz veya bozuk şifreli yedek verisi.");
            }
            ByteBuffer buffer = ByteBuffer.wrap(raw);
            byte[] salt = new byte[SALT_BYTES];
            byte[] iv = new byte[GCM_IV_BYTES];
            byte[] cipherBytes = new byte[raw.length - SALT_BYTES - GCM_IV_BYTES];
            buffer.get(salt);
            buffer.get(iv);
            buffer.get(cipherBytes);

            SecretKey key = deriveAesKey(passphrase, salt);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] plainBytes = cipher.doFinal(cipherBytes);
            return new String(plainBytes, StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IllegalArgumentException("Şifre çözülemedi (Parola hatalı veya dosya bozulmuş olabilir).", e);
        }
    }

    private static SecretKey deriveAesKey(String passphrase, byte[] salt) throws Exception {
        PBEKeySpec spec = new PBEKeySpec(passphrase.toCharArray(), salt, ITERATIONS, KEY_LENGTH);
        SecretKeyFactory skf = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
        byte[] keyBytes = skf.generateSecret(spec).getEncoded();
        return new SecretKeySpec(keyBytes, "AES");
    }
}
