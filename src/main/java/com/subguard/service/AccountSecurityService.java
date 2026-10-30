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
 * Kullanıcı hesapları ve uygulama verileri için standart güçlü parola doğrulama
 * (en az 8 karakter; büyük harf, küçük harf, rakam ve özel karakter zorunluluğu),
 * PBKDF2WithHmacSHA256 + arka plan AES-256-GCM kriptografik parola şifreleme,
 * sabit zamanlı (constant-time) parola doğrulama ve kimlik doğrulamalı AES-256-GCM
 * veri/yedek şifreleme işlemlerini gerçekleştiren güvenlik servisi.
 */
public final class AccountSecurityService {

    public static final int MIN_PASSWORD_LENGTH = 8;
    private static final int ITERATIONS = 65536;
    private static final int KEY_LENGTH = 256;
    private static final int SALT_BYTES = 16;
    private static final int GCM_IV_BYTES = 12;
    private static final int GCM_TAG_BITS = 128;
    private static final String ENCRYPTED_MAGIC_PREFIX = "SUBLOOM_ENC_V1:";
    private static final String ENCRYPTED_V2_PREFIX = "SUBLOOM_ENC_V2:";
    private static final String HASH_V2_PREFIX = "v2:";

    private static final String UPPER_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final String LOWER_CHARS = "abcdefghijkmnopqrstuvwxyz";
    private static final String DIGIT_CHARS = "23456789";
    private static final String SPECIAL_CHARS = "!@#$%&*+-=?_";
    private static final String ALL_PASSWORD_CHARS = UPPER_CHARS + LOWER_CHARS + DIGIT_CHARS + SPECIAL_CHARS;

    private static final SecureRandom RANDOM = new SecureRandom();

    private AccountSecurityService() {
    }

    /**
     * Parolanın standart güvenlik politikasına (en az 8 karakter, en az 1 büyük harf,
     * 1 küçük harf, 1 rakam ve 1 özel karakter) uygun olup olmadığını kontrol eder.
     */
    public static boolean isPasswordCompliant(String rawPassword) {
        if (rawPassword == null || rawPassword.length() < MIN_PASSWORD_LENGTH) {
            return false;
        }
        boolean hasUpper = false;
        boolean hasLower = false;
        boolean hasDigit = false;
        boolean hasSpecial = false;

        for (int i = 0; i < rawPassword.length(); i++) {
            char ch = rawPassword.charAt(i);
            if (Character.isUpperCase(ch)) {
                hasUpper = true;
            } else if (Character.isLowerCase(ch)) {
                hasLower = true;
            } else if (Character.isDigit(ch)) {
                hasDigit = true;
            } else if (!Character.isWhitespace(ch)) {
                hasSpecial = true;
            }
        }
        return hasUpper && hasLower && hasDigit && hasSpecial;
    }

    /**
     * Parola standart güvenlik politikasını sağlamıyorsa açıklayıcı {@link IllegalArgumentException} fırlatır.
     */
    public static void validatePasswordStrength(String rawPassword) {
        if (!isPasswordCompliant(rawPassword)) {
            throw new IllegalArgumentException(
                    "Parola en az 8 karakter olmalı ve en az bir büyük harf, bir küçük harf, bir sayı ve bir özel karakter içermelidir."
            );
        }
    }

    /**
     * Arka plan işlemleri, otomatik çalışma alanı kurulumu ve migrasyonlar için
     * standart parola politikasına (%100 uyumlu: büyük/küçük harf, sayı, özel karakter, 16 karakter)
     * kriptografik rastgele parola üretir.
     */
    public static String generateCompliantPassword() {
        return generateCompliantPassword(16);
    }

    public static String generateCompliantPassword(int length) {
        int targetLen = Math.max(MIN_PASSWORD_LENGTH, length);
        char[] chars = new char[targetLen];
        chars[0] = UPPER_CHARS.charAt(RANDOM.nextInt(UPPER_CHARS.length()));
        chars[1] = LOWER_CHARS.charAt(RANDOM.nextInt(LOWER_CHARS.length()));
        chars[2] = DIGIT_CHARS.charAt(RANDOM.nextInt(DIGIT_CHARS.length()));
        chars[3] = SPECIAL_CHARS.charAt(RANDOM.nextInt(SPECIAL_CHARS.length()));
        for (int i = 4; i < targetLen; i++) {
            chars[i] = ALL_PASSWORD_CHARS.charAt(RANDOM.nextInt(ALL_PASSWORD_CHARS.length()));
        }
        for (int i = targetLen - 1; i > 0; i--) {
            int j = RANDOM.nextInt(i + 1);
            char tmp = chars[i];
            chars[i] = chars[j];
            chars[j] = tmp;
        }
        return new String(chars);
    }

    public static String generateSalt() {
        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);
        return Base64.getEncoder().encodeToString(salt);
    }

    /**
     * Parolayı önce standart güvenlik politikasına göre doğrular, ardından
     * PBKDF2WithHmacSHA256 ile türetilen özeti yerel anahtar kasası ({@link LocalKeyVault})
     * anahtarıyla AES-256-GCM katmanında şifreleyerek döndürür.
     */
    public static String hashPassword(String rawPassword, String base64Salt) {
        return HASH_V2_PREFIX + computeEncryptedHash(rawPassword, base64Salt, LocalKeyVault.getOrCreateMasterPassphrase());
    }

    private static String computeEncryptedHash(String rawPassword, String base64Salt, String vaultSecret) {
        validatePasswordStrength(rawPassword);
        if (base64Salt == null || base64Salt.isBlank()) {
            throw new IllegalArgumentException("Parola tuzu (salt) boş olamaz.");
        }
        try {
            byte[] salt = Base64.getDecoder().decode(base64Salt);
            PBEKeySpec spec = new PBEKeySpec(rawPassword.toCharArray(), salt, ITERATIONS, KEY_LENGTH);
            SecretKeyFactory skf = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            byte[] pbkdf2Bytes = skf.generateSecret(spec).getEncoded();

            SecretKey bgKey = deriveAesKey(vaultSecret, salt);
            byte[] deterministicIv = deriveDeterministicIv(salt);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, bgKey, new GCMParameterSpec(GCM_TAG_BITS, deterministicIv));
            byte[] encryptedHash = cipher.doFinal(pbkdf2Bytes);
            return Base64.getEncoder().encodeToString(encryptedHash);
        } catch (Exception e) {
            throw new IllegalStateException("Kriptografik parola şifreleme hatası (PBKDF2 + AES-256-GCM)", e);
        }
    }

    public static boolean verifyPassword(String rawPassword, String expectedHash, String base64Salt) {
        if (!isPasswordCompliant(rawPassword) || expectedHash == null || base64Salt == null) {
            return false;
        }
        try {
            if (expectedHash.startsWith(HASH_V2_PREFIX)) {
                String candidateV2 = hashPassword(rawPassword, base64Salt);
                return MessageDigest.isEqual(
                        candidateV2.getBytes(StandardCharsets.UTF_8),
                        expectedHash.getBytes(StandardCharsets.UTF_8)
                );
            }
            // Geriye dönük uyumluluk: v1 (önek içermeyen) mevcut hesap özetlerini doğrula
            String candidateV1 = computeEncryptedHash(rawPassword, base64Salt, LocalKeyVault.resolveLegacyV1Passphrase());
            return MessageDigest.isEqual(
                    candidateV1.getBytes(StandardCharsets.UTF_8),
                    expectedHash.getBytes(StandardCharsets.UTF_8)
            );
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Uygulama verilerini (ör. yerel fallback kayıtları veya OAuth kimlik bilgilerini)
     * kullanıcıdan ek parola istemeden {@link LocalKeyVault} makine anahtarıyla AES-256-GCM ile şifreler.
     */
    public static String encryptInBackground(String plainText) {
        return encryptAesGcm(plainText, LocalKeyVault.getOrCreateMasterPassphrase());
    }

    /**
     * {@link #encryptInBackground(String)} ile arka planda şifrelenmiş veriyi çözer.
     * Hem yeni DPAPI/Vault hem de eski formatları destekler.
     */
    public static String decryptInBackground(String encryptedPayload) {
        if (encryptedPayload == null || encryptedPayload.isBlank()) {
            throw new IllegalArgumentException("Şifreli veri boş olamaz.");
        }
        String trimmed = encryptedPayload.trim();
        if (trimmed.startsWith(ENCRYPTED_V2_PREFIX)) {
            String normalized = ENCRYPTED_MAGIC_PREFIX + trimmed.substring(ENCRYPTED_V2_PREFIX.length());
            return decryptAesGcm(normalized, LocalKeyVault.getOrCreateMasterPassphrase());
        }
        try {
            return decryptAesGcm(trimmed, LocalKeyVault.getOrCreateMasterPassphrase());
        } catch (Exception ignored) {
            return decryptAesGcm(trimmed, LocalKeyVault.resolveLegacyV1Passphrase());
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
        validatePasswordStrength(passphrase);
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
        validatePasswordStrength(passphrase);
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

    private static byte[] deriveDeterministicIv(byte[] salt) throws Exception {
        MessageDigest sha = MessageDigest.getInstance("SHA-256");
        sha.update("SUBLOOM_IV_DERIVE_V1:".getBytes(StandardCharsets.UTF_8));
        byte[] digest = sha.digest(salt);
        byte[] iv = new byte[GCM_IV_BYTES];
        System.arraycopy(digest, 0, iv, 0, GCM_IV_BYTES);
        return iv;
    }
}
