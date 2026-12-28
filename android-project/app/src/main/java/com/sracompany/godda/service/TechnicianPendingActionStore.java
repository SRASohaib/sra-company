package com.sracompany.godda.service;

import android.content.Context;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Encrypted, device-local queue for technician actions whose network outcome
 * may be unknown. The same request key is reused on retry so server RPC
 * idempotency prevents duplicate calls/reports. Passwords and access tokens
 * are never stored in this queue.
 */
final class TechnicianPendingActionStore {
    private static final String PREFS = "sra_technician_pending_actions";
    private static final String KEY_ALIAS = "sra_technician_pending_actions_key_v1";
    private static final String VALUE_KEY = "encrypted_actions";
    private final android.content.SharedPreferences preferences;

    TechnicianPendingActionStore(Context context) {
        preferences = context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    synchronized JSONArray list() throws Exception {
        String encoded = preferences.getString(VALUE_KEY, null);
        if (encoded == null) return new JSONArray();
        byte[] packed = Base64.decode(encoded, Base64.NO_WRAP);
        if (packed.length <= 12) throw new IllegalStateException("Pending action store is invalid.");
        byte[] iv = new byte[12];
        byte[] encrypted = new byte[packed.length - iv.length];
        System.arraycopy(packed, 0, iv, 0, iv.length);
        System.arraycopy(packed, iv.length, encrypted, 0, encrypted.length);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), new GCMParameterSpec(128, iv));
        return new JSONArray(new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8));
    }

    synchronized void save(JSONObject action) throws Exception {
        if (action == null || action.optString("id").isEmpty()
                || action.optString("type").isEmpty() || action.optString("request_key").isEmpty()) {
            throw new IllegalArgumentException("Pending action identity is incomplete.");
        }
        JSONArray current = list();
        JSONArray next = new JSONArray();
        boolean replaced = false;
        for (int i = 0; i < current.length(); i++) {
            JSONObject existing = current.optJSONObject(i);
            if (existing == null) continue;
            if (action.optString("id").equals(existing.optString("id"))) {
                if (!replaced) next.put(action);
                replaced = true;
            } else next.put(existing);
        }
        if (!replaced) next.put(action);
        if (next.length() > 50) {
            throw new IllegalStateException("Offline queue is full. Connect to the internet and sync saved actions first.");
        }
        if (next.toString().getBytes(StandardCharsets.UTF_8).length > 512 * 1024) {
            throw new IllegalStateException("Offline queue storage limit reached. Sync saved actions before adding more.");
        }
        persist(next);
    }

    synchronized void remove(String id) throws Exception {
        JSONArray current = list();
        JSONArray next = new JSONArray();
        for (int i = 0; i < current.length(); i++) {
            JSONObject existing = current.optJSONObject(i);
            if (existing != null && !id.equals(existing.optString("id"))) next.put(existing);
        }
        persist(next);
    }

    private void persist(JSONArray actions) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey());
        byte[] encrypted = cipher.doFinal(actions.toString().getBytes(StandardCharsets.UTF_8));
        byte[] iv = cipher.getIV();
        byte[] packed = new byte[iv.length + encrypted.length];
        System.arraycopy(iv, 0, packed, 0, iv.length);
        System.arraycopy(encrypted, 0, packed, iv.length, encrypted.length);
        if (!preferences.edit().putString(VALUE_KEY, Base64.encodeToString(packed, Base64.NO_WRAP)).commit()) {
            throw new IllegalStateException("Could not save encrypted pending action.");
        }
    }

    private SecretKey getOrCreateKey() throws Exception {
        KeyStore keyStore = KeyStore.getInstance("AndroidKeyStore");
        keyStore.load(null);
        if (keyStore.containsAlias(KEY_ALIAS)) return (SecretKey) keyStore.getKey(KEY_ALIAS, null);
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build());
        return generator.generateKey();
    }
}
