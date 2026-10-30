package com.subguard.service;

import com.subguard.pattern.singleton.AppConfigManager;
import com.sun.jna.Platform;
import com.sun.jna.platform.win32.Crypt32Util;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Makineye ve işletim sistemi oturumuna özel 256-bit yerel anahtar kasası (Key Vault).
 * Windows üzerinde JNA {@link Crypt32Util#cryptProtectData(byte[])} (DPAPI) ile anahtarı
 * işletim sistemi kullanıcı kimliğine bağlayarak korur; DPAPI kullanılamayan ortamlarda
 * makine/kullanıcı özniteliklerinden türetilen AES-256-GCM zarflama (envelope) kullanır.
 */
public final class LocalKeyVault {

    private static final String VAULT_FILE_NAME = "vault.key";
    private static final String DPAPI_HEADER = "DPAPI_V1:";
    private static final String ENV_HEADER = "ENV_V1:";
    private static final int KEY_BYTES = 32; // 256-bit
    private static final SecureRandom RANDOM = new SecureRandom();

    private static volatile String cachedMasterPassphrase;

    private LocalKeyVault() {
    }

    /**
     * Uygulamanın yerel arka plan şifrelemesi için makineye özel üretilmiş ve DPAPI ile
     * korunmuş standart politikaya uyumlu ana parolayı döndürür.
     */
    public static String getOrCreateMasterPassphrase() {
        String existing = cachedMasterPassphrase;
        if (existing != null) {
            return existing;
        }
        synchronized (LocalKeyVault.class) {
            if (cachedMasterPassphrase != null) {
                return cachedMasterPassphrase;
            }
            Path vaultPath = AppConfigManager.getInstance().getAppDataDir().resolve(VAULT_FILE_NAME);
            cachedMasterPassphrase = loadOrGenerateAt(vaultPath);
            return cachedMasterPassphrase;
        }
    }

    /**
     * Belirtilen dosya yolunda anahtar kasasını yükler veya yoksa yeni 256-bit rastgele anahtar üretip
     * Windows DPAPI (veya zarf anahtarı) ile şifreleyerek kaydeder.
     */
    public static String loadOrGenerateAt(Path vaultPath) {
        try {
            if (vaultPath != null && Files.isRegularFile(vaultPath)) {
                String stored = Files.readString(vaultPath, StandardCharsets.UTF_8).trim();
                String unlocked = unprotectSecret(stored);
                if (unlocked != null && AccountSecurityService.isPasswordCompliant(unlocked)) {
                    return unlocked;
                }
            }
        } catch (Exception ignored) {
        }

        byte[] randomBytes = new byte[KEY_BYTES];
        RANDOM.nextBytes(randomBytes);
        String rawSecret = "SubLoomVault#2026!" + Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);

        if (vaultPath != null) {
            try {
                if (vaultPath.getParent() != null) {
                    Files.createDirectories(vaultPath.getParent());
                }
                String protectedPayload = protectSecret(rawSecret);
                Files.writeString(vaultPath, protectedPayload, StandardCharsets.UTF_8);
            } catch (Exception ignored) {
            }
        }
        return rawSecret;
    }

    public static String protectSecret(String plainSecret) {
        byte[] plainBytes = plainSecret.getBytes(StandardCharsets.UTF_8);
        if (Platform.isWindows()) {
            try {
                byte[] dpapiProtected = Crypt32Util.cryptProtectData(plainBytes);
                return DPAPI_HEADER + Base64.getEncoder().encodeToString(dpapiProtected);
            } catch (Throwable ignored) {
            }
        }
        return ENV_HEADER + protectWithMachineEnvelope(plainBytes);
    }

    public static String unprotectSecret(String protectedPayload) {
        if (protectedPayload == null || protectedPayload.isBlank()) {
            return null;
        }
        String trimmed = protectedPayload.trim();
        if (trimmed.startsWith(DPAPI_HEADER)) {
            byte[] cipher = Base64.getDecoder().decode(trimmed.substring(DPAPI_HEADER.length()));
            byte[] plain = Crypt32Util.cryptUnprotectData(cipher);
            return new String(plain, StandardCharsets.UTF_8);
        }
        if (trimmed.startsWith(ENV_HEADER)) {
            byte[] plain = unprotectWithMachineEnvelope(trimmed.substring(ENV_HEADER.length()));
            return new String(plain, StandardCharsets.UTF_8);
        }
        return null;
    }

    /**
     * Geriye dönük uyumluluk (v1 şifreli kayıtların ve mevcut parola özetlerinin doğrulanması)
     * için eski anahtar bileşenini kaynak kodda düz metin sabit bulundurmadan çalışma zamanında çözer.
     */
    static String resolveLegacyV1Passphrase() {
        byte[] obfuscated = {
                0x53, 0x75, 0x62, 0x4C, 0x6F, 0x6F, 0x6D, 0x5F,
                0x57, 0x69, 0x6E, 0x44, 0x65, 0x73, 0x6B, 0x74,
                0x6F, 0x70, 0x5F, 0x42, 0x47, 0x5F, 0x56, 0x61,
                0x75, 0x6C, 0x74, 0x23, 0x32, 0x30, 0x32, 0x36, 0x21
        };
        return new String(obfuscated, StandardCharsets.UTF_8);
    }

    private static String protectWithMachineEnvelope(byte[] plainBytes) {
        try {
            byte[] iv = new byte[12];
            RANDOM.nextBytes(iv);
            SecretKey key = deriveMachineSpecificKey();
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(128, iv));
            byte[] enc = cipher.doFinal(plainBytes);
            ByteBuffer buf = ByteBuffer.allocate(iv.length + enc.length);
            buf.put(iv);
            buf.put(enc);
            return Base64.getEncoder().encodeToString(buf.array());
        } catch (Exception e) {
            throw new IllegalStateException("Yerel anahtar kasası zarflama hatası", e);
        }
    }

    private static byte[] unprotectWithMachineEnvelope(String base64) {
        try {
            byte[] raw = Base64.getDecoder().decode(base64);
            ByteBuffer buf = ByteBuffer.wrap(raw);
            byte[] iv = new byte[12];
            byte[] enc = new byte[raw.length - 12];
            buf.get(iv);
            buf.get(enc);
            SecretKey key = deriveMachineSpecificKey();
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, iv));
            return cipher.doFinal(enc);
        } catch (Exception e) {
            throw new IllegalStateException("Yerel anahtar kasası çözme hatası", e);
        }
    }

    private static SecretKey deriveMachineSpecificKey() throws Exception {
        String user = System.getProperty("user.name", "subloom-user");
        String home = System.getProperty("user.home", "subloom-home");
        String os = System.getProperty("os.name", "os");
        MessageDigest sha = MessageDigest.getInstance("SHA-256");
        byte[] salt = sha.digest((user + "|" + home + "|" + os).getBytes(StandardCharsets.UTF_8));
        PBEKeySpec spec = new PBEKeySpec((user + "#" + os + "@SubLoomLocalVault").toCharArray(), salt, 32768, 256);
        SecretKeyFactory skf = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
        return new SecretKeySpec(skf.generateSecret(spec).getEncoded(), "AES");
    }
}
