package com.sracompany.godda.service;

import android.content.Context;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * Supabase Auth + RLS-backed technician read API.
 *
 * All methods are blocking and MUST be called from a background executor,
 * never from the Android main/UI thread. No service-role key belongs in this app.
 */
public final class SupabaseTechnicianApi {
    private static final int CONNECT_TIMEOUT_MS = 12000;
    private static final int READ_TIMEOUT_MS = 18000;
    private final String baseUrl;
    private final String anonKey;
    private final SecureSessionStore sessionStore;

    public SupabaseTechnicianApi(Context context) {
        this.baseUrl = trimTrailingSlash(BuildConfig.SUPABASE_URL);
        this.anonKey = BuildConfig.SUPABASE_ANON_KEY;
        this.sessionStore = new SecureSessionStore(context.getApplicationContext());
        if (baseUrl.isEmpty() || anonKey.isEmpty()) {
            throw new IllegalStateException("Supabase Android configuration is missing. Set SRA_SUPABASE_URL and SRA_SUPABASE_ANON_KEY.");
        }
    }

    /** Email/password login for an invited technician Auth account. */
    public JSONObject signIn(String email, String password) throws Exception {
        requireBackgroundThread();
        JSONObject body = new JSONObject();
        body.put("email", email == null ? "" : email.trim().toLowerCase());
        body.put("password", password == null ? "" : password);
        JSONObject response = request("POST", "/auth/v1/token?grant_type=password", null, body);
        if (!response.has("access_token") || !response.has("refresh_token")) {
            throw new IllegalStateException("Authentication did not return a valid session.");
        }
        response.put("saved_at_ms", System.currentTimeMillis());
        sessionStore.save(response);
        return getAuthenticatedUser();
    }

    /** Returns the Auth user for the current encrypted session. */
    public JSONObject getAuthenticatedUser() throws Exception {
        requireBackgroundThread();
        JSONObject session = requireFreshSession();
        return request("GET", "/auth/v1/user", session.getString("access_token"), null);
    }

    /**
     * Returns only active technician profiles linked to the signed-in Auth user.
     * If a user has multiple tenant profiles, the caller must let them select one.
     */
    public JSONArray getMyTechnicianProfiles() throws Exception {
        requireBackgroundThread();
        JSONObject user = getAuthenticatedUser();
        String userId = user.getString("id");
        String path = "/rest/v1/technicians?select=id,business_id,user_id,name,phone,is_active"
                + "&user_id=eq." + encode(userId) + "&is_active=eq.true&order=created_at.asc";
        String accessToken = requireFreshSession().getString("access_token");
        JSONArray profiles = requestArray("GET", path, accessToken, null);
        JSONArray memberships = requestArray("GET",
                "/rest/v1/business_members?select=business_id,role&user_id=eq." + encode(userId)
                        + "&role=eq.technician",
                accessToken, null);
        JSONArray permittedProfiles = new JSONArray();
        for (int i = 0; i < profiles.length(); i++) {
            JSONObject profile = profiles.getJSONObject(i);
            boolean hasTechnicianMembership = false;
            for (int j = 0; j < memberships.length(); j++) {
                if (profile.optString("business_id").equals(
                        memberships.getJSONObject(j).optString("business_id"))) {
                    hasTechnicianMembership = true;
                    break;
                }
            }
            if (hasTechnicianMembership
                    && hasModulePermission(profile.getString("business_id"), "profile", "view", accessToken)) {
                permittedProfiles.put(profile);
            }
        }
        if (permittedProfiles.length() == 0) {
            throw new SecurityException("No active technician profile with an enabled App profile permission was found.");
        }
        return permittedProfiles;
    }

    /**
     * Lists calls assigned to the selected technician profile. Supabase RLS is
     * the security boundary; explicit tenant and technician filters are added
     * as defence-in-depth and to avoid cross-tenant query ambiguity.
     */
    public JSONArray getAssignedCalls(JSONObject technicianProfile) throws Exception {
        requireBackgroundThread();
        JSONObject user = getAuthenticatedUser();
        String userId = user.getString("id");
        if (technicianProfile == null
                || !userId.equals(technicianProfile.optString("user_id"))
                || technicianProfile.optString("id").isEmpty()
                || technicianProfile.optString("business_id").isEmpty()
                || !technicianProfile.optBoolean("is_active", false)) {
            throw new SecurityException("Selected technician profile does not belong to the active login.");
        }
        String accessToken = requireFreshSession().getString("access_token");
        if (!hasModulePermission(technicianProfile.getString("business_id"),
                "assigned_calls", "view", accessToken)) {
            throw new SecurityException("Assigned Calls access is disabled for this technician.");
        }
        String path = "/rest/v1/service_calls?select=*"
                + "&business_id=eq." + encode(technicianProfile.getString("business_id"))
                + "&technician_id=eq." + encode(technicianProfile.getString("id"))
                + "&order=created_at.desc";
        return requestArray("GET", path, accessToken, null);
    }

    /** Clears local credentials. Server-side access is additionally controlled by Auth and RLS. */
    public void signOut() throws Exception {
        requireBackgroundThread();
        try {
            JSONObject session = sessionStore.load();
            if (session != null && session.has("access_token")) {
                request("POST", "/auth/v1/logout", session.getString("access_token"), new JSONObject());
            }
        } finally {
            sessionStore.clear();
        }
    }

    public boolean hasStoredSession() {
        try {
            return sessionStore.load() != null;
        } catch (Exception invalidSession) {
            sessionStore.clear();
            return false;
        }
    }

    private JSONObject requireFreshSession() throws Exception {
        JSONObject session = sessionStore.load();
        if (session == null) throw new SecurityException("Technician is signed out.");
        long expiresAt = session.optLong("expires_at", 0L) * 1000L;
        if (expiresAt == 0L) {
            expiresAt = session.optLong("saved_at_ms", 0L)
                    + session.optLong("expires_in", 3600L) * 1000L;
        }
        if (expiresAt > System.currentTimeMillis() + 60000L) return session;

        String refreshToken = session.optString("refresh_token", "");
        if (refreshToken.isEmpty()) {
            sessionStore.clear();
            throw new SecurityException("Session expired. Please sign in again.");
        }
        JSONObject body = new JSONObject();
        body.put("refresh_token", refreshToken);
        try {
            JSONObject refreshed = request("POST", "/auth/v1/token?grant_type=refresh_token", null, body);
            refreshed.put("saved_at_ms", System.currentTimeMillis());
            sessionStore.save(refreshed);
            return refreshed;
        } catch (Exception refreshFailure) {
            sessionStore.clear();
            throw new SecurityException("Session could not be refreshed. Please sign in again.");
        }
    }

    /**
     * Fail-closed server permission check. This RPC is part of the tenant
     * permission registry candidate; until that schema is installed and tested,
     * the Android app intentionally refuses to expose protected modules.
     */
    private boolean hasModulePermission(String businessId, String moduleKey,
                                        String action, String accessToken) throws Exception {
        JSONObject body = new JSONObject();
        body.put("p_business_id", businessId);
        body.put("p_module_key", moduleKey);
        body.put("p_action", action);
        String response = requestText("POST", "/rest/v1/rpc/has_business_module_permission",
                accessToken, body);
        if ("true".equalsIgnoreCase(response.trim())) return true;
        if ("false".equalsIgnoreCase(response.trim())) return false;
        throw new SecurityException("Technician permission service returned an invalid response.");
    }

    private String requestText(String method, String path, String accessToken, JSONObject body) throws Exception {
        HttpURLConnection connection = open(method, path, accessToken, body != null);
        try {
            if (body != null) {
                byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
                connection.setDoOutput(true);
                connection.setFixedLengthStreamingMode(bytes.length);
                try (OutputStream output = connection.getOutputStream()) {
                    output.write(bytes);
                }
            }
            int status = connection.getResponseCode();
            String responseText = readResponse(status >= 200 && status < 400
                    ? connection.getInputStream() : connection.getErrorStream());
            if (status < 200 || status >= 300) {
                throw new IllegalStateException("Supabase request failed (" + status + "): " + safeError(responseText));
            }
            return responseText;
        } finally {
            connection.disconnect();
        }
    }

    private JSONObject request(String method, String path, String accessToken, JSONObject body) throws Exception {
        HttpURLConnection connection = open(method, path, accessToken, body != null);
        try {
            if (body != null) {
                byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
                connection.setDoOutput(true);
                connection.setFixedLengthStreamingMode(bytes.length);
                try (OutputStream output = connection.getOutputStream()) {
                    output.write(bytes);
                }
            }
            int status = connection.getResponseCode();
            String responseText = readResponse(status >= 200 && status < 400
                    ? connection.getInputStream() : connection.getErrorStream());
            if (status < 200 || status >= 300) {
                throw new IllegalStateException("Supabase request failed (" + status + "): " + safeError(responseText));
            }
            return responseText.isEmpty() ? new JSONObject() : new JSONObject(responseText);
        } finally {
            connection.disconnect();
        }
    }

    private JSONArray requestArray(String method, String path, String accessToken, JSONObject body) throws Exception {
        HttpURLConnection connection = open(method, path, accessToken, body != null);
        try {
            if (body != null) {
                byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
                connection.setDoOutput(true);
                connection.setFixedLengthStreamingMode(bytes.length);
                try (OutputStream output = connection.getOutputStream()) {
                    output.write(bytes);
                }
            }
            int status = connection.getResponseCode();
            String responseText = readResponse(status >= 200 && status < 400
                    ? connection.getInputStream() : connection.getErrorStream());
            if (status < 200 || status >= 300) {
                throw new IllegalStateException("Supabase request failed (" + status + "): " + safeError(responseText));
            }
            return new JSONArray(responseText);
        } finally {
            connection.disconnect();
        }
    }

    private HttpURLConnection open(String method, String path, String accessToken, boolean hasBody) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(baseUrl + path).openConnection();
        connection.setRequestMethod(method);
        connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
        connection.setReadTimeout(READ_TIMEOUT_MS);
        connection.setRequestProperty("apikey", anonKey);
        connection.setRequestProperty("Accept", "application/json");
        connection.setRequestProperty("Content-Type", "application/json");
        connection.setRequestProperty("X-Client-Info", "sra-nexus-technician-android/0.1.0");
        connection.setRequestProperty("Authorization", "Bearer " + (accessToken == null ? anonKey : accessToken));
        connection.setDoInput(true);
        return connection;
    }

    private static String readResponse(InputStream input) throws Exception {
        if (input == null) return "";
        StringBuilder result = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) result.append(line);
        }
        return result.toString();
    }

    private static String safeError(String response) {
        try {
            JSONObject error = new JSONObject(response);
            String message = error.optString("message", error.optString("msg", "Request rejected"));
            return message.length() > 180 ? message.substring(0, 180) : message;
        } catch (Exception ignored) {
            return "Request rejected";
        }
    }

    private static String encode(String value) throws Exception {
        return URLEncoder.encode(value, "UTF-8");
    }

    private static String trimTrailingSlash(String value) {
        if (value == null) return "";
        return value.trim().replaceAll("/+$", "");
    }

    private static void requireBackgroundThread() {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            throw new IllegalStateException("Supabase calls must run on a background executor.");
        }
    }
}
