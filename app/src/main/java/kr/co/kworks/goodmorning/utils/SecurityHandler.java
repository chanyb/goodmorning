package kr.co.kworks.goodmorning.utils;

import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.KeyStoreException;
import java.security.SecureRandom;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import kr.co.kworks.goodmorning.BuildConfig;

public class SecurityHandler {
    private static final String AES_TRANSFORMATION = "AES/CBC/PKCS5Padding";
    private static final String RANDOM_IV_PREFIX = "cbc:";
    private static final String AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding";
    private static final String AES_GCM_PREFIX = "gcm:";
    private static final String ANDROID_KEY_STORE = "AndroidKeyStore";
    private static final String AES_GCM_KEY_ALIAS = "vehicle_local_aes_gcm_v1";
    private static final int GCM_IV_LENGTH_BYTES = 12;
    private static final int GCM_TAG_LENGTH_BITS = 128;

    public SecurityHandler() {
    }

    // The WebView and server expect unprefixed Base64 of a 16-byte IV and AES-256-CBC ciphertext.
    public String encAES_legacy(String text) throws GeneralSecurityException {
        byte[] iv = new byte[16];
        new SecureRandom().nextBytes(iv);

        Cipher cipher = Cipher.getInstance(AES_TRANSFORMATION);
        cipher.init(Cipher.ENCRYPT_MODE, getLegacyKey(), new IvParameterSpec(iv));
        byte[] ciphertext = cipher.doFinal(text.getBytes(StandardCharsets.UTF_8));
        byte[] payload = Arrays.copyOf(iv, iv.length + ciphertext.length);
        System.arraycopy(ciphertext, 0, payload, iv.length, ciphertext.length);
        return java.util.Base64.getEncoder().encodeToString(payload);
    }

    public String decAES_legacy(String text) throws GeneralSecurityException {
        SecretKeySpec key = getLegacyKey();
        byte[] payload = java.util.Base64.getDecoder().decode(text);
        int ivLength = 16;
        if (payload.length <= ivLength) {
            throw new IllegalArgumentException("잘못된 암호문 형식입니다.");
        }

        Cipher cipher = Cipher.getInstance(AES_TRANSFORMATION);
        cipher.init(Cipher.DECRYPT_MODE, key, new IvParameterSpec(payload, 0, ivLength));
        byte[] plaintext = cipher.doFinal(payload, ivLength, payload.length - ivLength);
        return new String(plaintext, StandardCharsets.UTF_8);
    }

    private SecretKeySpec getLegacyKey() {
        byte[] keyBytes = BuildConfig.AES_KEY.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length != 32) {
            throw new IllegalArgumentException("AES-256 키는 32바이트여야 합니다.");
        }
        return new SecretKeySpec(keyBytes, KeyProperties.KEY_ALGORITHM_AES);
    }

    public String decryptAes128Cbc(String text, String key) throws Exception {
        Cipher cipher = Cipher.getInstance(AES_TRANSFORMATION);
        SecretKeySpec keySpec = createAes128Key(key);
        boolean hasRandomIv = text.startsWith(RANDOM_IV_PREFIX);
        byte[] payload = Base64.decode(
                hasRandomIv ? text.substring(RANDOM_IV_PREFIX.length()) : text,
                Base64.DEFAULT);
        int blockSize = cipher.getBlockSize();
        int ivLength = hasRandomIv ? blockSize : 0;
        int ciphertextLength = payload.length - ivLength;
        if (ciphertextLength < blockSize || ciphertextLength % blockSize != 0) {
            throw new IllegalArgumentException("Invalid AES ciphertext length");
        }

        // Older ciphertexts contain no IV and used the key bytes as the IV.
        IvParameterSpec ivSpec = hasRandomIv
                ? new IvParameterSpec(payload, 0, ivLength)
                : new IvParameterSpec(keySpec.getEncoded());
        cipher.init(Cipher.DECRYPT_MODE, keySpec, ivSpec);
        byte[] plaintext = cipher.doFinal(payload, ivLength, ciphertextLength);
        return new String(plaintext, StandardCharsets.UTF_8);
    }

    public String encryptAes128Cbc(String text, String key) throws Exception {
        Cipher cipher = Cipher.getInstance(AES_TRANSFORMATION);
        cipher.init(Cipher.ENCRYPT_MODE, createAes128Key(key));
        byte[] iv = cipher.getIV();
        byte[] ciphertext = cipher.doFinal(text.getBytes(StandardCharsets.UTF_8));

        byte[] payload = Arrays.copyOf(iv, iv.length + ciphertext.length);
        System.arraycopy(ciphertext, 0, payload, iv.length, ciphertext.length);
        return RANDOM_IV_PREFIX + Base64.encodeToString(payload, Base64.NO_WRAP);
    }

    public String encryptAes128Gcm(String text) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION);
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateGcmKey());
        byte[] iv = cipher.getIV();
        byte[] ciphertextAndTag = cipher.doFinal(text.getBytes(StandardCharsets.UTF_8));

        byte[] payload = Arrays.copyOf(iv, iv.length + ciphertextAndTag.length);
        System.arraycopy(ciphertextAndTag, 0, payload, iv.length, ciphertextAndTag.length);
        return AES_GCM_PREFIX + Base64.encodeToString(payload, Base64.NO_WRAP);
    }

    public String decryptAes128Gcm(String text) throws GeneralSecurityException {
        if (!text.startsWith(AES_GCM_PREFIX)) {
            throw new IllegalArgumentException("Invalid AES-GCM ciphertext prefix");
        }
        byte[] payload = Base64.decode(text.substring(AES_GCM_PREFIX.length()), Base64.NO_WRAP);
        if (payload.length < GCM_IV_LENGTH_BYTES + GCM_TAG_LENGTH_BITS / Byte.SIZE) {
            throw new IllegalArgumentException("Invalid AES-GCM ciphertext length");
        }

        GCMParameterSpec parameters = new GCMParameterSpec(
                GCM_TAG_LENGTH_BITS, payload, 0, GCM_IV_LENGTH_BYTES);
        Cipher cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION);
        SecretKey key = getGcmKey();
        if (key == null) {
            throw new KeyStoreException("AES-GCM key is missing from AndroidKeyStore");
        }
        cipher.init(Cipher.DECRYPT_MODE, key, parameters);
        byte[] plaintext = cipher.doFinal(
                payload, GCM_IV_LENGTH_BYTES, payload.length - GCM_IV_LENGTH_BYTES);
        return new String(plaintext, StandardCharsets.UTF_8);
    }

    private static synchronized SecretKey getOrCreateGcmKey() throws GeneralSecurityException {
        SecretKey existingKey = getGcmKey();
        if (existingKey != null) {
            return existingKey;
        }

        KeyGenerator generator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEY_STORE);
        generator.init(new KeyGenParameterSpec.Builder(
                AES_GCM_KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setKeySize(128)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build());
        return generator.generateKey();
    }

    private static SecretKey getGcmKey() throws GeneralSecurityException {
        KeyStore keyStore = KeyStore.getInstance(ANDROID_KEY_STORE);
        try {
            keyStore.load(null);
        } catch (IOException e) {
            throw new KeyStoreException("Failed to load AndroidKeyStore", e);
        }
        return (SecretKey) keyStore.getKey(AES_GCM_KEY_ALIAS, null);
    }

    private SecretKeySpec createAes128Key(String key) {
        byte[] keyBytes = Arrays.copyOf(key.getBytes(StandardCharsets.UTF_8), 16);
        return new SecretKeySpec(keyBytes, "AES");
    }
}
