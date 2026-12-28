package com.sracompany.godda.service;

import android.content.Context;
import android.net.Uri;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.UUID;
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
    private final Context appContext;
    private final String baseUrl;
    private final String anonKey;
    private final SecureSessionStore sessionStore;

    public SupabaseTechnicianApi(Context context) {
        this.appContext = context.getApplicationContext();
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

    /** Sends a Supabase Auth recovery email; the technician completes reset in the configured recovery web flow. */
    public void sendPasswordRecovery(String email) throws Exception {
        requireBackgroundThread();
        String normalized = email == null ? "" : email.trim().toLowerCase();
        if (normalized.isEmpty() || !normalized.contains("@")) {
            throw new IllegalArgumentException("Enter the email address used for your technician account.");
        }
        JSONObject body = new JSONObject();
        body.put("email", normalized);
        requestText("POST", "/auth/v1/recover", null, body);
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
        String path = "/rest/v1/service_calls?select=id,business_id,technician_id,call_number,status,problem,created_at,customer_name,customer_phone,customer_address,appliance_name,brand,model,serial_number,warranty_type,remarks"
                + "&business_id=eq." + encode(technicianProfile.getString("business_id"))
                + "&technician_id=eq." + encode(technicianProfile.getString("id"))
                + "&order=created_at.desc";
        return requestArray("GET", path, accessToken, null);
    }

    /** Returns the effective module action grant; errors intentionally propagate (fail closed). */
    public boolean isModuleActionAllowed(JSONObject technicianProfile, String moduleKey, String action) throws Exception {
        requireBackgroundThread();
        JSONObject user = getAuthenticatedUser();
        if (technicianProfile == null || !user.getString("id").equals(technicianProfile.optString("user_id"))) {
            throw new SecurityException("Technician profile does not belong to the signed-in user.");
        }
        return hasModulePermission(technicianProfile.getString("business_id"), moduleKey, action,
                requireFreshSession().getString("access_token"));
    }

    /** Creates a technician self-entered call through the permission-gated, idempotent database RPC. */
    public JSONObject createSelfEnteredCall(JSONObject technicianProfile, JSONObject details, String requestKey) throws Exception {
        requireBackgroundThread();
        if (technicianProfile == null || details == null) {
            throw new IllegalArgumentException("Technician profile and call details are required.");
        }
        JSONObject user = getAuthenticatedUser();
        String userId = user.getString("id");
        String businessId = technicianProfile.getString("business_id");
        if (!userId.equals(technicianProfile.optString("user_id"))
                || !technicianProfile.optBoolean("is_active", false)) {
            throw new SecurityException("Selected technician profile does not belong to the active login.");
        }
        String token = requireFreshSession().getString("access_token");
        if (!hasModulePermission(businessId, "add_call", "create", token)) {
            throw new SecurityException("Self-entered calls are disabled for this technician.");
        }
        JSONObject payload = new JSONObject(details.toString());
        payload.put("p_business_id", businessId);
        if (requestKey == null || requestKey.trim().isEmpty()) throw new IllegalArgumentException("Call request key is required.");
        payload.put("p_request_key", requestKey.trim());
        String response = requestText("POST",
                "/rest/v1/rpc/technician_create_self_entered_service_call", token, payload);
        if (response == null || response.trim().isEmpty()) {
            throw new IllegalStateException("The server did not confirm the service call.");
        }
        return new JSONObject(response);
    }

    /** Starts only a call assigned to the selected technician/tenant profile. */
    public boolean startAssignedCall(JSONObject technicianProfile, JSONObject call) throws Exception {
        requireBackgroundThread();
        if (technicianProfile == null || call == null
                || !technicianProfile.optString("business_id").equals(call.optString("business_id"))
                || !technicianProfile.optString("id").equals(call.optString("technician_id"))) {
            throw new SecurityException("This service call is not assigned to the selected technician profile.");
        }
        JSONObject user = getAuthenticatedUser();
        if (!user.getString("id").equals(technicianProfile.optString("user_id"))) {
            throw new SecurityException("Technician profile does not belong to the signed-in user.");
        }
        String token = requireFreshSession().getString("access_token");
        if (!hasModulePermission(technicianProfile.getString("business_id"), "assigned_calls", "edit", token)) {
            throw new SecurityException("Starting assigned calls is disabled for this technician.");
        }
        JSONObject body = new JSONObject();
        body.put("p_business_id", technicianProfile.getString("business_id"));
        body.put("p_service_call_id", call.getString("id"));
        String result = requestText("POST", "/rest/v1/rpc/technician_start_assigned_call_for_business", token, body);
        return "true".equalsIgnoreCase(result.replace("\"", "").trim());
    }

    /** Loads only the selected technician's own job reports, newest first. */
    public JSONArray getOwnJobReports(JSONObject technicianProfile) throws Exception {
        requireBackgroundThread();
        JSONObject user = getAuthenticatedUser();
        if (technicianProfile == null || !user.getString("id").equals(technicianProfile.optString("user_id"))) {
            throw new SecurityException("Technician profile does not belong to the signed-in user.");
        }
        String token = requireFreshSession().getString("access_token");
        if (!hasModulePermission(technicianProfile.getString("business_id"), "job_reports", "view", token)) {
            throw new SecurityException("Job report history is disabled for this technician.");
        }
        String path = "/rest/v1/technician_job_reports?select=id,service_call_id,review_status,admin_review_notes,completion_requested,technician_submitted_at"
                + "&business_id=eq." + encode(technicianProfile.getString("business_id"))
                + "&technician_id=eq." + encode(technicianProfile.getString("id"))
                + "&order=technician_submitted_at.desc&limit=200";
        return requestArray("GET", path, token, null);
    }

    /** Submits a technician job report for mandatory Admin review; completion is never technician-triggered. */
    public JSONObject submitJobReport(JSONObject technicianProfile, JSONObject call, JSONObject details, String requestKey) throws Exception {
        requireBackgroundThread();
        if (technicianProfile == null || call == null || details == null
                || !technicianProfile.optString("business_id").equals(call.optString("business_id"))
                || !technicianProfile.optString("id").equals(call.optString("technician_id"))) {
            throw new SecurityException("Job report must belong to a call assigned to this technician.");
        }
        JSONObject user = getAuthenticatedUser();
        if (!user.getString("id").equals(technicianProfile.optString("user_id"))) {
            throw new SecurityException("Technician profile does not belong to the signed-in user.");
        }
        String token = requireFreshSession().getString("access_token");
        if (!hasModulePermission(technicianProfile.getString("business_id"), "job_reports", "create", token)) {
            throw new SecurityException("Job report submission is disabled for this technician.");
        }
        JSONObject payload = new JSONObject(details.toString());
        payload.put("p_business_id", technicianProfile.getString("business_id"));
        payload.put("p_service_call_id", call.getString("id"));
        if (requestKey == null || requestKey.trim().isEmpty()) throw new IllegalArgumentException("Job report request key is required.");
        payload.put("p_request_key", requestKey.trim());
        String response = requestText("POST", "/rest/v1/rpc/technician_submit_job_report", token, payload);
        if (response == null || response.trim().isEmpty()) {
            throw new IllegalStateException("The server did not confirm the job report.");
        }
        return new JSONObject(response);
    }

    /** Lists the signed-in technician's own issued parts and remaining custody quantities. */
    public JSONArray getOwnPartCustody(JSONObject technicianProfile) throws Exception {
        requireBackgroundThread();
        JSONObject user = getAuthenticatedUser();
        if (technicianProfile == null || !user.getString("id").equals(technicianProfile.optString("user_id"))) {
            throw new SecurityException("Technician profile does not belong to the signed-in user.");
        }
        String token = requireFreshSession().getString("access_token");
        if (!hasModulePermission(technicianProfile.getString("business_id"), "parts_rental_return", "view", token)) {
            throw new SecurityException("Parts custody view is disabled for this technician.");
        }
        JSONObject body = new JSONObject();
        body.put("p_business_id", technicianProfile.getString("business_id"));
        return requestArray("POST", "/rest/v1/rpc/technician_list_own_part_custody", token, body);
    }

    /** Returns unused issued parts through the server-owned inventory ledger RPC. */
    public String returnIssuedPart(JSONObject technicianProfile, String issueId, double quantity, String notes) throws Exception {
        requireBackgroundThread();
        if (technicianProfile == null || issueId == null || issueId.trim().isEmpty() || quantity <= 0) {
            throw new IllegalArgumentException("A valid part issue and return quantity are required.");
        }
        JSONObject user = getAuthenticatedUser();
        if (!user.getString("id").equals(technicianProfile.optString("user_id"))) {
            throw new SecurityException("Technician profile does not belong to the signed-in user.");
        }
        String token = requireFreshSession().getString("access_token");
        if (!hasModulePermission(technicianProfile.getString("business_id"), "parts_rental_return", "create", token)) {
            throw new SecurityException("Parts return is disabled for this technician.");
        }
        JSONObject body = new JSONObject();
        body.put("p_issue_id", issueId);
        body.put("p_quantity", quantity);
        body.put("p_notes", notes == null ? "" : notes);
        String result = requestText("POST", "/rest/v1/rpc/technician_return_issued_part_with_permission", token, body);
        return result == null ? "" : result.replace("\"", "").trim();
    }

    /** Reports consumed quantity from the technician's own issued parts; Admin posts the finance ledger. */
    public String reportConsumedPart(JSONObject technicianProfile, String issueId, double quantity,
                                     String serviceCallId, String notes) throws Exception {
        requireBackgroundThread();
        if (technicianProfile == null || issueId == null || issueId.trim().isEmpty() || quantity <= 0) {
            throw new IllegalArgumentException("A valid part issue and consumed quantity are required.");
        }
        JSONObject user = getAuthenticatedUser();
        if (!user.getString("id").equals(technicianProfile.optString("user_id"))) {
            throw new SecurityException("Technician profile does not belong to the signed-in user.");
        }
        String token = requireFreshSession().getString("access_token");
        if (!hasModulePermission(technicianProfile.getString("business_id"), "parts_rental_return", "create", token)) {
            throw new SecurityException("Parts usage reporting is disabled for this technician.");
        }
        JSONObject body = new JSONObject();
        body.put("p_issue_id", issueId);
        body.put("p_quantity", quantity);
        body.put("p_service_call_id", serviceCallId == null || serviceCallId.isEmpty()
                ? JSONObject.NULL : serviceCallId);
        body.put("p_notes", notes == null ? "" : notes);
        String result = requestText("POST", "/rest/v1/rpc/technician_report_consumed_part", token, body);
        return result == null ? "" : result.replace("\"", "").trim();
    }

    /** Records a customer payment actually received by this technician for their own completed call. */
    public String recordCustomerCollection(JSONObject technicianProfile, JSONObject call, double amount,
                                           String paymentMethod, String reference, String requestKey, String notes) throws Exception {
        requireBackgroundThread();
        if (technicianProfile == null || call == null || amount <= 0
                || !technicianProfile.optString("business_id").equals(call.optString("business_id"))
                || !technicianProfile.optString("id").equals(call.optString("technician_id"))
                || !"completed".equals(call.optString("status"))) {
            throw new SecurityException("Collection can only be reported for your own completed service call.");
        }
        JSONObject user = getAuthenticatedUser();
        if (!user.getString("id").equals(technicianProfile.optString("user_id"))) {
            throw new SecurityException("Technician profile does not belong to the signed-in user.");
        }
        String token = requireFreshSession().getString("access_token");
        if (!hasModulePermission(technicianProfile.getString("business_id"), "payment_collection", "create", token)) {
            throw new SecurityException("Customer payment collection is disabled for this technician.");
        }
        if (!("cash".equals(paymentMethod) || "upi".equals(paymentMethod)
                || "bank_transfer".equals(paymentMethod) || "cheque".equals(paymentMethod)
                || "other".equals(paymentMethod))) {
            throw new IllegalArgumentException("Select a valid payment method.");
        }
        JSONObject body = new JSONObject();
        body.put("p_service_call_id", call.getString("id"));
        body.put("p_gross_amount", amount);
        body.put("p_payment_method", paymentMethod);
        body.put("p_payment_reference", reference == null ? "" : reference.trim());
        if (requestKey == null || requestKey.trim().isEmpty()) {
            throw new IllegalArgumentException("A stable collection request key is required.");
        }
        body.put("p_request_key", requestKey.trim());
        body.put("p_notes", notes == null ? "" : notes.trim());
        String result = requestText("POST",
                "/rest/v1/rpc/technician_record_service_call_collection", token, body);
        if (result == null || result.trim().isEmpty()) {
            throw new IllegalStateException("The server did not confirm the customer collection.");
        }
        return result.replace("\"", "").trim();
    }

    /** Returns the signed-in technician's own append-only earnings and settlement ledger. */
    public JSONArray getOwnFinancialEntries(JSONObject technicianProfile) throws Exception {
        requireBackgroundThread();
        JSONObject user = getAuthenticatedUser();
        if (technicianProfile == null || !user.getString("id").equals(technicianProfile.optString("user_id"))) {
            throw new SecurityException("Technician profile does not belong to the signed-in user.");
        }
        String token = requireFreshSession().getString("access_token");
        if (!hasModulePermission(technicianProfile.getString("business_id"), "earnings_ledger", "view", token)) {
            throw new SecurityException("Your earnings and settlement view is disabled.");
        }
        String path = "/rest/v1/technician_financial_entries?select=id,entry_type,balance_side,amount,payment_method,payment_reference,notes,created_at,service_call_id"
                + "&business_id=eq." + encode(technicianProfile.getString("business_id"))
                + "&technician_id=eq." + encode(technicianProfile.getString("id"))
                + "&order=created_at.desc&limit=250";
        return requestArray("GET", path, token, null);
    }

    /** Lists the signed-in technician's own helpdesk tickets. */
    public JSONArray getOwnHelpdeskTickets(JSONObject technicianProfile) throws Exception {
        requireBackgroundThread();
        JSONObject user = getAuthenticatedUser();
        if (technicianProfile == null || !user.getString("id").equals(technicianProfile.optString("user_id"))) {
            throw new SecurityException("Technician profile does not belong to the signed-in user.");
        }
        String token = requireFreshSession().getString("access_token");
        if (!hasModulePermission(technicianProfile.getString("business_id"), "helpdesk", "view", token)) {
            throw new SecurityException("Helpdesk view is disabled for this technician.");
        }
        JSONObject body = new JSONObject();
        body.put("p_business_id", technicianProfile.getString("business_id"));
        return requestArray("POST", "/rest/v1/rpc/technician_list_own_helpdesk_tickets", token, body);
    }

    /** Creates a technician-owned helpdesk ticket with server-side tenant and identity checks. */
    public JSONObject createHelpdeskTicket(JSONObject technicianProfile, String subject, String description,
                                           String category, String priority, String serviceCallId) throws Exception {
        requireBackgroundThread();
        JSONObject user = getAuthenticatedUser();
        if (technicianProfile == null || !user.getString("id").equals(technicianProfile.optString("user_id"))) {
            throw new SecurityException("Technician profile does not belong to the signed-in user.");
        }
        String token = requireFreshSession().getString("access_token");
        if (!hasModulePermission(technicianProfile.getString("business_id"), "helpdesk", "create", token)) {
            throw new SecurityException("Helpdesk ticket creation is disabled for this technician.");
        }
        JSONObject body = new JSONObject();
        body.put("p_business_id", technicianProfile.getString("business_id"));
        body.put("p_subject", subject == null ? "" : subject.trim());
        body.put("p_description", description == null ? "" : description.trim());
        body.put("p_category", category == null ? "general" : category);
        body.put("p_priority", priority == null ? "normal" : priority);
        body.put("p_service_call_id", serviceCallId == null || serviceCallId.isEmpty() ? JSONObject.NULL : serviceCallId);
        body.put("p_request_key", UUID.randomUUID().toString());
        String response = requestText("POST", "/rest/v1/rpc/technician_create_helpdesk_ticket", token, body);
        if (response == null || response.trim().isEmpty()) throw new IllegalStateException("Server did not confirm the helpdesk ticket.");
        return new JSONObject(response);
    }

    /** Adds a reply to an open ticket owned by the signed-in technician. */
    public String addHelpdeskReply(JSONObject technicianProfile, String ticketId, String message, String requestKey) throws Exception {
        requireBackgroundThread();
        JSONObject user = getAuthenticatedUser();
        if (technicianProfile == null || !user.getString("id").equals(technicianProfile.optString("user_id"))) {
            throw new SecurityException("Technician profile does not belong to the signed-in user.");
        }
        String token = requireFreshSession().getString("access_token");
        if (!hasModulePermission(technicianProfile.getString("business_id"), "helpdesk", "create", token)) {
            throw new SecurityException("Helpdesk replies are disabled for this technician.");
        }
        JSONObject body = new JSONObject();
        body.put("p_ticket_id", ticketId);
        body.put("p_message", message == null ? "" : message.trim());
        if (requestKey == null || requestKey.trim().isEmpty()) throw new IllegalArgumentException("Reply request key is required.");
        body.put("p_request_key", requestKey.trim());
        String result = requestText("POST", "/rest/v1/rpc/technician_add_helpdesk_reply", token, body);
        return result == null ? "" : result.replace("\\\"", "").trim();
    }

    /** Requests a scheduled customer revisit for a call assigned to this technician. */
    public JSONObject requestCallFollowup(JSONObject technicianProfile, String serviceCallId,
                                          String requestedFor, String reason, boolean customerConfirmed,
                                          String requestKey) throws Exception {
        requireBackgroundThread();
        JSONObject user = getAuthenticatedUser();
        if (technicianProfile == null || !user.getString("id").equals(technicianProfile.optString("user_id"))) {
            throw new SecurityException("Technician profile does not belong to the signed-in user.");
        }
        String token = requireFreshSession().getString("access_token");
        if (!hasModulePermission(technicianProfile.getString("business_id"), "call_followup", "create", token)) {
            throw new SecurityException("Call follow-up requests are disabled for this technician.");
        }
        JSONObject body = new JSONObject();
        body.put("p_service_call_id", serviceCallId);
        body.put("p_requested_for", requestedFor);
        body.put("p_reason", reason == null ? "" : reason.trim());
        body.put("p_customer_confirmed", customerConfirmed);
        body.put("p_request_key", requestKey);
        String response = requestText("POST", "/rest/v1/rpc/technician_request_call_followup", token, body);
        if (response == null || response.trim().isEmpty()) throw new IllegalStateException("Server did not confirm the follow-up request.");
        return new JSONObject(response);
    }

    /** Lists the selected technician's own follow-up requests and Admin decisions. */
    public JSONArray getOwnCallFollowups(JSONObject technicianProfile) throws Exception {
        requireBackgroundThread();
        JSONObject user = getAuthenticatedUser();
        if (technicianProfile == null || !user.getString("id").equals(technicianProfile.optString("user_id"))) {
            throw new SecurityException("Technician profile does not belong to the signed-in user.");
        }
        String token = requireFreshSession().getString("access_token");
        if (!hasModulePermission(technicianProfile.getString("business_id"), "call_followup", "view", token)) {
            throw new SecurityException("Call follow-up history is disabled for this technician.");
        }
        JSONObject body = new JSONObject();
        body.put("p_business_id", technicianProfile.getString("business_id"));
        return requestArray("POST", "/rest/v1/rpc/technician_list_own_call_followups", token, body);
    }

    /** Lists notifications addressed only to the signed-in technician. */
    public JSONArray getOwnNotifications(JSONObject technicianProfile) throws Exception {
        requireBackgroundThread();
        JSONObject user = getAuthenticatedUser();
        if (technicianProfile == null || !user.getString("id").equals(technicianProfile.optString("user_id"))) {
            throw new SecurityException("Technician profile does not belong to the signed-in user.");
        }
        String token = requireFreshSession().getString("access_token");
        if (!hasModulePermission(technicianProfile.getString("business_id"), "notifications", "view", token)) {
            throw new SecurityException("Notifications are disabled for this technician.");
        }
        JSONObject body = new JSONObject();
        body.put("p_business_id", technicianProfile.getString("business_id"));
        return requestArray("POST", "/rest/v1/rpc/technician_list_own_notifications", token, body);
    }

    /** Marks only the technician's own notification as read. */
    public boolean markNotificationRead(JSONObject technicianProfile, String notificationId) throws Exception {
        requireBackgroundThread();
        JSONObject user = getAuthenticatedUser();
        if (technicianProfile == null || !user.getString("id").equals(technicianProfile.optString("user_id"))) {
            throw new SecurityException("Technician profile does not belong to the signed-in user.");
        }
        String token = requireFreshSession().getString("access_token");
        if (!hasModulePermission(technicianProfile.getString("business_id"), "notifications", "edit", token)) {
            throw new SecurityException("Notification updates are disabled for this technician.");
        }
        JSONObject body = new JSONObject();
        body.put("p_notification_id", notificationId);
        String result = requestText("POST", "/rest/v1/rpc/technician_mark_notification_read", token, body);
        return "true".equalsIgnoreCase(result.replace("\\\"", "").trim());
    }

    /** Uploads one customer-consented photo or short video to a private tenant/call path. */
    public JSONObject uploadWorkMedia(JSONObject technicianProfile, JSONObject call, Uri fileUri,
                                      String caption, boolean customerConsent) throws Exception {
        requireBackgroundThread();
        if (technicianProfile == null || call == null || fileUri == null || !customerConsent) {
            throw new SecurityException("A valid call and explicit customer media consent are required.");
        }
        JSONObject user = getAuthenticatedUser();
        String userId = user.getString("id");
        String businessId = technicianProfile.getString("business_id");
        String technicianId = technicianProfile.getString("id");
        String callId = call.getString("id");
        if (!userId.equals(technicianProfile.optString("user_id"))
                || !businessId.equals(call.optString("business_id"))
                || !technicianId.equals(call.optString("technician_id"))) {
            throw new SecurityException("Media can only be attached to a call assigned to this technician.");
        }
        String token = requireFreshSession().getString("access_token");
        if (!hasModulePermission(businessId, "work_media", "create", token)) {
            throw new SecurityException("Work media upload is disabled for this technician.");
        }
        String mime = appContext.getContentResolver().getType(fileUri);
        if (mime == null || !(mime.startsWith("image/") || mime.startsWith("video/"))) {
            throw new IllegalArgumentException("Choose a supported photo or video file.");
        }
        if (!(mime.equals("image/jpeg") || mime.equals("image/png") || mime.equals("image/webp")
                || mime.equals("video/mp4") || mime.equals("video/quicktime"))) {
            throw new IllegalArgumentException("Supported formats: JPG, PNG, WEBP, MP4 and MOV.");
        }
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (InputStream input = appContext.getContentResolver().openInputStream(fileUri)) {
            if (input == null) throw new IllegalStateException("Selected media could not be opened.");
            byte[] chunk = new byte[8192];
            int read;
            while ((read = input.read(chunk)) != -1) {
                if (buffer.size() + read > 20 * 1024 * 1024) {
                    throw new IllegalArgumentException("Media must be 20 MB or smaller.");
                }
                buffer.write(chunk, 0, read);
            }
        }
        byte[] bytes = buffer.toByteArray();
        if (bytes.length == 0) throw new IllegalArgumentException("Selected media file is empty.");
        String extension = mime.equals("image/jpeg") ? ".jpg"
                : mime.equals("image/png") ? ".png"
                : mime.equals("image/webp") ? ".webp"
                : mime.equals("video/quicktime") ? ".mov" : ".mp4";
        String storagePath = businessId + "/" + callId + "/" + technicianId + "/" + UUID.randomUUID() + extension;
        HttpURLConnection upload = (HttpURLConnection) new URL(baseUrl
                + "/storage/v1/object/technician-work-media/" + storagePath).openConnection();
        try {
            upload.setRequestMethod("POST");
            upload.setConnectTimeout(CONNECT_TIMEOUT_MS);
            upload.setReadTimeout(READ_TIMEOUT_MS);
            upload.setDoOutput(true);
            upload.setFixedLengthStreamingMode(bytes.length);
            upload.setRequestProperty("apikey", anonKey);
            upload.setRequestProperty("Authorization", "Bearer " + token);
            upload.setRequestProperty("Content-Type", mime);
            upload.setRequestProperty("x-upsert", "false");
            try (OutputStream output = upload.getOutputStream()) { output.write(bytes); }
            int status = upload.getResponseCode();
            String response = readResponse(status >= 200 && status < 300
                    ? upload.getInputStream() : upload.getErrorStream());
            if (status < 200 || status >= 300) {
                throw new IllegalStateException("Media upload failed (" + status + "): " + safeError(response));
            }
        } finally {
            upload.disconnect();
        }
        JSONObject metadata = new JSONObject();
        metadata.put("p_business_id", businessId);
        metadata.put("p_service_call_id", callId);
        metadata.put("p_storage_path", storagePath);
        metadata.put("p_media_type", mime.startsWith("image/") ? "photo" : "video");
        metadata.put("p_caption", caption == null ? "" : caption);
        metadata.put("p_customer_consent", true);
        final String registered;
        try {
            registered = requestText("POST", "/rest/v1/rpc/technician_register_service_call_media",
                    token, metadata);
        } catch (Exception registrationFailure) {
            // Remove only the just-uploaded object if metadata registration failed.
            // Storage RLS permits this only while no service_call_media row exists.
            try {
                HttpURLConnection cleanup = (HttpURLConnection) new URL(baseUrl
                        + "/storage/v1/object/technician-work-media/" + storagePath).openConnection();
                try {
                    cleanup.setRequestMethod("DELETE");
                    cleanup.setConnectTimeout(CONNECT_TIMEOUT_MS);
                    cleanup.setReadTimeout(READ_TIMEOUT_MS);
                    cleanup.setRequestProperty("apikey", anonKey);
                    cleanup.setRequestProperty("Authorization", "Bearer " + token);
                    cleanup.getResponseCode();
                } finally {
                    cleanup.disconnect();
                }
            } catch (Exception ignored) {
                // Preserve the original registration error; an Admin can inspect orphaned uploads.
            }
            throw registrationFailure;
        }
        JSONObject result = new JSONObject();
        result.put("storage_path", storagePath);
        result.put("media_id", registered.replace("\"", "").trim());
        result.put("media_type", mime.startsWith("image/") ? "photo" : "video");
        return result;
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
