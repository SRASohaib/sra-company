package com.sracompany.godda.service;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

/** Device-level regression tests for Android-Keystore encrypted Supabase sessions. */
@RunWith(AndroidJUnit4.class)
public final class SecureSessionStoreTest {
    private Context context;
    private SecureSessionStore store;
    private SharedPreferences preferences;

    @Before
    public void setUp() {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        store = new SecureSessionStore(context);
        preferences = context.getSharedPreferences("sra_technician_secure_session", Context.MODE_PRIVATE);
        store.clear();
    }

    @Test
    public void persistsSessionWithoutWritingBearerTokensAsPlaintext() throws Exception {
        String accessToken = "test-access-token-never-store-in-plaintext";
        String refreshToken = "test-refresh-token-never-store-in-plaintext";
        JSONObject session = new JSONObject();
        session.put("access_token", accessToken);
        session.put("refresh_token", refreshToken);
        session.put("expires_in", 3600);

        store.save(session);

        String stored = preferences.getString("encrypted_session", "");
        assertNotNull(stored);
        assertFalse(stored.contains(accessToken));
        assertFalse(stored.contains(refreshToken));
        JSONObject restored = store.load();
        assertNotNull(restored);
        assertEquals(accessToken, restored.getString("access_token"));
        assertEquals(refreshToken, restored.getString("refresh_token"));
    }

    @Test
    public void clearRemovesPersistedSession() throws Exception {
        JSONObject session = new JSONObject().put("access_token", "access").put("refresh_token", "refresh");
        store.save(session);
        assertNotNull(store.load());

        store.clear();

        assertNull(store.load());
        assertFalse(preferences.contains("encrypted_session"));
    }

    @Test
    public void rejectsTamperedCiphertext() throws Exception {
        JSONObject session = new JSONObject().put("access_token", "access").put("refresh_token", "refresh");
        store.save(session);
        String encoded = preferences.getString("encrypted_session", "");
        assertTrue(encoded.length() > 16);
        int tamperIndex = encoded.length() / 2;
        char replacement = encoded.charAt(tamperIndex) == 'A' ? 'B' : 'A';
        preferences.edit().putString("encrypted_session",
                encoded.substring(0, tamperIndex) + replacement + encoded.substring(tamperIndex + 1)).commit();

        assertThrows(Exception.class, () -> store.load());
    }
}
