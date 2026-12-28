package com.sracompany.godda.service;

import android.content.Context;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/** Device-level tests for encrypted, durable technician offline actions. */
@RunWith(AndroidJUnit4.class)
public final class TechnicianPendingActionStoreTest {
    private TechnicianPendingActionStore store;

    @Before
    public void setUp() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        store = new TechnicianPendingActionStore(context);
    }

    @Test
    public void savesAndRestoresEncryptedPendingAction() throws Exception {
        String id = "instrumentation-self-call";
        JSONObject action = new JSONObject();
        action.put("id", id);
        action.put("type", "self_call");
        action.put("request_key", "stable-request-key-001");
        action.put("business_id", "tenant-test");
        action.put("details", new JSONObject().put("p_customer_name", "Test Customer"));

        store.save(action);

        JSONArray saved = store.list();
        JSONObject restored = find(saved, id);
        assertNotNull(restored);
        assertEquals("stable-request-key-001", restored.getString("request_key"));
        assertEquals("Test Customer", restored.getJSONObject("details").getString("p_customer_name"));

        store.remove(id);
        assertTrue(find(store.list(), id) == null);
    }

    @Test
    public void savingSameActionIdReplacesInsteadOfDuplicating() throws Exception {
        String id = "instrumentation-idempotency";
        JSONObject first = new JSONObject();
        first.put("id", id);
        first.put("type", "self_call");
        first.put("request_key", "stable-request-key-002");
        first.put("details", new JSONObject().put("p_customer_name", "First"));

        JSONObject updated = new JSONObject(first.toString());
        updated.getJSONObject("details").put("p_customer_name", "Updated");

        store.save(first);
        store.save(updated);

        JSONArray saved = store.list();
        int matches = 0;
        JSONObject found = null;
        for (int i = 0; i < saved.length(); i++) {
            JSONObject item = saved.optJSONObject(i);
            if (item != null && id.equals(item.optString("id"))) {
                matches++;
                found = item;
            }
        }
        assertEquals(1, matches);
        assertNotNull(found);
        assertEquals("Updated", found.getJSONObject("details").getString("p_customer_name"));
        store.remove(id);
    }

    private JSONObject find(JSONArray items, String id) {
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            if (item != null && id.equals(item.optString("id"))) return item;
        }
        return null;
    }
}
