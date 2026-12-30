package com.sracompany.godda.service;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.net.Uri;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkRequest;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.view.WindowManager;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Native technician workflow screen. The legacy WebView remains available
 * during migration until full workflow parity and backend acceptance tests pass.
 */
public final class TechnicianSecureActivity extends Activity {
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private SupabaseTechnicianApi api;
    private TechnicianPendingActionStore pendingActionStore;
    private ConnectivityManager connectivityManager;
    private ConnectivityManager.NetworkCallback networkCallback;
    private boolean networkCallbackRegistered;
    private volatile boolean retryInProgress;
    private EditText emailInput;
    private EditText passwordInput;
    private Button signInButton;
    private Button recoveryButton;
    private Button loadCallsButton;
    private Button selfEnteredCallButton;
    private Button loadPartsButton;
    private Button myEarningsButton;
    private Button helpdeskButton;
    private Button notificationsButton;
    private Button followupsButton;
    private Button signOutButton;
    private Spinner profileSpinner;
    private TextView statusText;
    private LinearLayout content;
    private JSONArray profiles = new JSONArray();
    private JSONObject selectedProfile;
    private JSONObject pendingMediaCall;
    private JSONObject latestJobReportsByCall = new JSONObject();
    private boolean pendingCustomerConsent;
    private boolean canAttachWorkMedia;
    private boolean canReturnParts;
    private boolean canStartCalls;
    private boolean canSubmitJobReports;
    private boolean canCollectPayments;
    private boolean canViewEarnings;
    private boolean canViewHelpdesk;
    private boolean canCreateHelpdesk;
    private boolean canViewNotifications;
    private boolean canMarkNotificationsRead;
    private boolean canViewFollowups;
    private boolean canCreateFollowups;
    private String pendingCollectionCallId;
    private String pendingCollectionRequestKey;
    private String pendingHelpdeskReplyTicketId;
    private String pendingHelpdeskReplyRequestKey;
    private String pendingSelfCallRequestKey;
    private String pendingJobReportRequestKey;
    private static final int REQUEST_WORK_MEDIA = 4207;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Customer addresses, phone numbers, service details and session UI must
        // not be exposed through screenshots or the recent-apps preview.
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE);
        buildScreen();
        try {
            api = new SupabaseTechnicianApi(getApplicationContext());
            pendingActionStore = new TechnicianPendingActionStore(getApplicationContext());
        } catch (Exception configurationError) {
            statusText.setText(configurationError.getMessage());
            signInButton.setEnabled(false);
            return;
        }
        connectivityManager = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
        if (api.hasStoredSession()) restoreSession();
    }

    @Override
    protected void onStart() {
        super.onStart();
        registerNetworkCallback();
    }

    @Override
    protected void onStop() {
        unregisterNetworkCallback();
        super.onStop();
    }

    private void registerNetworkCallback() {
        if (connectivityManager == null || networkCallbackRegistered) return;
        try {
            networkCallback = new ConnectivityManager.NetworkCallback() {
                @Override public void onAvailable(Network network) {
                    runOnUiThread(() -> retryPendingActions());
                }
            };
            NetworkRequest request = new NetworkRequest.Builder()
                    .addCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .build();
            connectivityManager.registerNetworkCallback(request, networkCallback);
            networkCallbackRegistered = true;
        } catch (Exception ignored) {
            statusText.setText("Automatic sync monitoring is unavailable. Pending work will retry when you reopen the app or select your profile.");
        }
    }

    private void unregisterNetworkCallback() {
        if (connectivityManager == null || networkCallback == null || !networkCallbackRegistered) return;
        try { connectivityManager.unregisterNetworkCallback(networkCallback); } catch (Exception ignored) { }
        networkCallbackRegistered = false;
        networkCallback = null;
    }

    private void buildScreen() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(24, 28, 24, 20);

        TextView heading = new TextView(this);
        heading.setText("SRA NEXUS — Technician");
        heading.setTextSize(22);
        heading.setTextColor(0xff15304f);
        root.addView(heading);

        statusText = new TextView(this);
        statusText.setText("Sign in with the email and password from your technician invitation.");
        statusText.setTextSize(14);
        statusText.setPadding(0, 12, 0, 12);
        root.addView(statusText);

        emailInput = new EditText(this);
        emailInput.setSingleLine(true);
        emailInput.setHint("Technician email");
        emailInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        root.addView(emailInput);

        passwordInput = new EditText(this);
        passwordInput.setSingleLine(true);
        passwordInput.setHint("Password");
        passwordInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        root.addView(passwordInput);

        signInButton = new Button(this);
        signInButton.setText("Secure Sign In");
        root.addView(signInButton);
        signInButton.setOnClickListener(v -> signIn());

        recoveryButton = new Button(this);
        recoveryButton.setText("Forgot password? Send reset email");
        recoveryButton.setAllCaps(false);
        root.addView(recoveryButton);
        recoveryButton.setOnClickListener(v -> requestPasswordRecovery());

        profileSpinner = new Spinner(this);
        root.addView(profileSpinner);
        profileSpinner.setVisibility(View.GONE);

        loadCallsButton = new Button(this);
        loadCallsButton.setText("Load My Assigned Calls");
        root.addView(loadCallsButton);
        loadCallsButton.setVisibility(View.GONE);
        loadCallsButton.setOnClickListener(v -> loadCalls());

        selfEnteredCallButton = new Button(this);
        selfEnteredCallButton.setText("＋  ADD MY OWN SERVICE CALL");
        selfEnteredCallButton.setTextSize(16);
        selfEnteredCallButton.setAllCaps(false);
        selfEnteredCallButton.setVisibility(View.GONE);
        selfEnteredCallButton.setOnClickListener(v -> showSelfEnteredCallForm());

        loadPartsButton = new Button(this);
        loadPartsButton.setText("My Parts — Rental / Return");
        root.addView(loadPartsButton, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        loadPartsButton.setVisibility(View.GONE);
        loadPartsButton.setOnClickListener(v -> loadMyParts());

        myEarningsButton = new Button(this);
        myEarningsButton.setText("My Earnings & Settlement");
        root.addView(myEarningsButton);
        myEarningsButton.setVisibility(View.GONE);
        myEarningsButton.setOnClickListener(v -> loadMyEarnings());

        helpdeskButton = new Button(this);
        helpdeskButton.setText("Helpdesk — My Tickets");
        root.addView(helpdeskButton);
        helpdeskButton.setVisibility(View.GONE);
        helpdeskButton.setOnClickListener(v -> loadHelpdesk());

        notificationsButton = new Button(this);
        notificationsButton.setText("Notifications");
        root.addView(notificationsButton);
        notificationsButton.setVisibility(View.GONE);
        notificationsButton.setOnClickListener(v -> loadNotifications());

        followupsButton = new Button(this);
        followupsButton.setText("Call Follow-up Requests");
        root.addView(followupsButton);
        followupsButton.setVisibility(View.GONE);
        followupsButton.setOnClickListener(v -> loadCallFollowups());

        signOutButton = new Button(this);
        signOutButton.setText("Sign Out");
        root.addView(signOutButton);
        signOutButton.setVisibility(View.GONE);
        signOutButton.setOnClickListener(v -> signOut());

        ScrollView scroll = new ScrollView(this);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        // Blueprint requirement: keep technician self-entered calls as a distinct,
        // prominent bottom action, separate from the assigned-call list.
        LinearLayout.LayoutParams bottomCallParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 64);
        bottomCallParams.topMargin = 8;
        root.addView(selfEnteredCallButton, bottomCallParams);
        setContentView(root);
    }

    private void requestPasswordRecovery() {
        String email = emailInput.getText().toString().trim();
        if (email.isEmpty() || !email.contains("@")) {
            statusText.setText("Enter your technician account email first.");
            return;
        }
        setBusy(true, "Requesting a secure password reset email…");
        executor.execute(() -> {
            try {
                api.sendPasswordRecovery(email);
                runOnUiThread(() -> setBusy(false,
                        "If this email belongs to an active account, Supabase has sent a password reset link. Check Inbox and Spam, then return here to sign in with the new password."));
            } catch (Exception error) {
                runOnUiThread(() -> setBusy(false,
                        "Password reset request could not be completed: " + safeMessage(error)));
            }
        });
    }

    private void signIn() {
        String email = emailInput.getText().toString().trim();
        String password = passwordInput.getText().toString();
        if (email.isEmpty() || password.isEmpty()) {
            statusText.setText("Email and password are required.");
            return;
        }
        setBusy(true, "Signing in securely…");
        executor.execute(() -> {
            try {
                api.signIn(email, password);
                JSONArray result = api.getMyTechnicianProfiles();
                runOnUiThread(() -> {
                    passwordInput.setText("");
                    showProfiles(result);
                    setBusy(false, "Signed in. Select your business profile and load assigned calls.");
                });
            } catch (Exception error) {
                try { api.signOut(); } catch (Exception ignored) { }
                runOnUiThread(() -> {
                    setBusy(false, "Sign in or technician access failed: " + safeMessage(error));
                });
            }
        });
    }

    private void restoreSession() {
        setBusy(true, "Restoring secure session…");
        executor.execute(() -> {
            try {
                JSONArray result = api.getMyTechnicianProfiles();
                runOnUiThread(() -> {
                    showProfiles(result);
                    setBusy(false, "Secure session restored.");
                });
            } catch (Exception error) {
                try { api.signOut(); } catch (Exception ignored) { }
                runOnUiThread(() -> {
                    setBusy(false, "Session could not be restored: " + safeMessage(error));
                });
            }
        });
    }

    private void showProfiles(JSONArray result) {
        profiles = result;
        ArrayList<String> labels = new ArrayList<>();
        for (int i = 0; i < profiles.length(); i++) {
            JSONObject profile = profiles.optJSONObject(i);
            labels.add(profile == null ? "Business profile" :
                    profile.optString("name", "Technician") + " — " + profile.optString("business_id"));
        }
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, labels);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        profileSpinner.setAdapter(adapter);
        profileSpinner.setVisibility(profiles.length() > 1 ? View.VISIBLE : View.GONE);
        selectedProfile = profiles.optJSONObject(0);
        selfEnteredCallButton.setVisibility(View.GONE);
        refreshFeatureAccess();
        retryPendingActions();
        profileSpinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                selectedProfile = profiles.optJSONObject(position);
                content.removeAllViews();
                refreshFeatureAccess();
                retryPendingActions();
            }
            @Override public void onNothingSelected(android.widget.AdapterView<?> parent) { selectedProfile = null; }
        });
        signInButton.setVisibility(View.GONE);
        recoveryButton.setVisibility(View.GONE);
        emailInput.setVisibility(View.GONE);
        passwordInput.setVisibility(View.GONE);
        loadCallsButton.setVisibility(View.VISIBLE);
        selfEnteredCallButton.setVisibility(View.VISIBLE);
        signOutButton.setVisibility(View.VISIBLE);
    }

    private JSONObject queuedAction(String id, String type, JSONObject profile, JSONObject details,
                                    JSONObject call, String requestKey) throws Exception {
        JSONObject item = new JSONObject();
        item.put("id", id);
        item.put("type", type);
        item.put("business_id", profile.optString("business_id"));
        item.put("profile", new JSONObject(profile.toString()));
        item.put("details", new JSONObject(details.toString()));
        item.put("call", call == null ? JSONObject.NULL : new JSONObject(call.toString()));
        item.put("request_key", requestKey);
        item.put("queued_at_ms", System.currentTimeMillis());
        return item;
    }

    /** Replays encrypted, idempotent writes after a valid technician profile is selected. */
    private void retryPendingActions() {
        if (pendingActionStore == null || selectedProfile == null || retryInProgress) return;
        retryInProgress = true;
        JSONObject profileSnapshot = selectedProfile;
        executor.execute(() -> {
            try {
                JSONArray actions = pendingActionStore.list();
                int sent = 0;
                int waiting = 0;
                for (int i = 0; i < actions.length(); i++) {
                    JSONObject item = actions.optJSONObject(i);
                    if (item == null || !profileSnapshot.optString("business_id").equals(item.optString("business_id"))) continue;
                    String id = item.optString("id");
                    String type = item.optString("type");
                    String key = item.optString("request_key");
                    JSONObject details = item.optJSONObject("details");
                    JSONObject call = item.optJSONObject("call");
                    if (details == null || key.isEmpty()) { waiting++; continue; }
                    JSONObject storedProfile = item.optJSONObject("profile");
                    if (storedProfile == null || !profileSnapshot.optString("id").equals(storedProfile.optString("id"))) continue;
                    if ("self_call".equals(type)) {
                        api.createSelfEnteredCall(profileSnapshot, details, key);
                    } else if ("job_report".equals(type) && call != null) {
                        api.submitJobReport(profileSnapshot, call, details, key);
                    } else if ("collection".equals(type) && call != null) {
                        api.recordCustomerCollection(profileSnapshot, call, details.getDouble("amount"),
                                details.getString("payment_method"), details.optString("payment_reference"),
                                key, details.optString("notes"));
                    } else if ("helpdesk_reply".equals(type)) {
                        api.addHelpdeskReply(profileSnapshot, details.getString("ticket_id"),
                                details.getString("message"), key);
                    } else if ("followup".equals(type) && call != null) {
                        api.requestCallFollowup(profileSnapshot, call.getString("id"),
                                details.getString("requested_for"), details.optString("reason"),
                                details.optBoolean("customer_confirmed"), key);
                    } else {
                        waiting++;
                        continue;
                    }
                    pendingActionStore.remove(id);
                    sent++;
                }
                final int synced = sent;
                final int remaining = Math.max(0, actions.length() - sent);
                runOnUiThread(() -> {
                    if (synced > 0) statusText.setText(synced + " saved action(s) synced. " + remaining + " remain queued.");
                    else if (remaining > 0) statusText.setText(remaining + " saved action(s) waiting for connection, matching profile, or server permission. They remain encrypted.");
                });
            } catch (Exception retryError) {
                runOnUiThread(() -> statusText.setText("Saved actions remain encrypted and queued. Sync will retry when the connection returns or the app is reopened."));
            } finally {
                retryInProgress = false;
            }
        });
    }

    private void refreshFeatureAccess() {
        if (selectedProfile == null || api == null) {
            selfEnteredCallButton.setVisibility(View.GONE);
            loadCallsButton.setVisibility(View.GONE);
            canAttachWorkMedia = false;
            canCollectPayments = false;
            canViewEarnings = false;
            canViewHelpdesk = false;
            canCreateHelpdesk = false;
            canViewNotifications = false;
            canMarkNotificationsRead = false;
            canViewFollowups = false;
            canCreateFollowups = false;
            myEarningsButton.setVisibility(View.GONE);
            followupsButton.setVisibility(View.GONE);
            helpdeskButton.setVisibility(View.GONE);
            notificationsButton.setVisibility(View.GONE);
            return;
        }
        JSONObject profileSnapshot = selectedProfile;
        selfEnteredCallButton.setVisibility(View.GONE);
        loadCallsButton.setVisibility(View.GONE);
        loadPartsButton.setVisibility(View.GONE);
        canAttachWorkMedia = false;
        canReturnParts = false;
        canStartCalls = false;
        canSubmitJobReports = false;
        canCollectPayments = false;
        canViewEarnings = false;
        canViewHelpdesk = false;
        canCreateHelpdesk = false;
        canViewNotifications = false;
        canMarkNotificationsRead = false;
        canViewFollowups = false;
        canCreateFollowups = false;
        myEarningsButton.setVisibility(View.GONE);
        followupsButton.setVisibility(View.GONE);
        helpdeskButton.setVisibility(View.GONE);
        notificationsButton.setVisibility(View.GONE);
        executor.execute(() -> {
            boolean canAdd = false;
            boolean canViewAssigned = false;
            boolean canUpload = false;
            boolean canViewParts = false;
            boolean canReturn = false;
            boolean canStart = false;
            boolean canReport = false;
            boolean canCollect = false;
            boolean canEarnings = false;
            boolean canHelpdeskView = false;
            boolean canHelpdeskCreate = false;
            boolean canNotificationsView = false;
            boolean canNotificationsEdit = false;
            boolean canFollowupView = false;
            boolean canFollowupCreate = false;
            try {
                canAdd = api.isModuleActionAllowed(profileSnapshot, "add_call", "create");
            } catch (Exception ignored) {
                // Fail closed: feature remains hidden when permission lookup fails.
            }
            try {
                canViewAssigned = api.isModuleActionAllowed(profileSnapshot, "assigned_calls", "view");
                canStart = api.isModuleActionAllowed(profileSnapshot, "assigned_calls", "edit");
            } catch (Exception ignored) {
                // Fail closed: job start controls remain hidden.
            }
            try {
                canReport = api.isModuleActionAllowed(profileSnapshot, "job_reports", "create");
            } catch (Exception ignored) {
                // Fail closed: job report controls remain hidden.
            }
            try {
                canViewParts = api.isModuleActionAllowed(profileSnapshot, "parts_rental_return", "view");
                canReturn = api.isModuleActionAllowed(profileSnapshot, "parts_rental_return", "create");
            } catch (Exception ignored) {
                // Fail closed: parts custody controls remain hidden or read-only.
            }
            try {
                canCollect = api.isModuleActionAllowed(profileSnapshot, "payment_collection", "create");
            } catch (Exception ignored) {
                // Fail closed: collection controls remain hidden.
            }
            try {
                canEarnings = api.isModuleActionAllowed(profileSnapshot, "earnings_ledger", "view");
            } catch (Exception ignored) {
                // Fail closed: earnings remain hidden.
            }
            try {
                canHelpdeskView = api.isModuleActionAllowed(profileSnapshot, "helpdesk", "view");
                canHelpdeskCreate = api.isModuleActionAllowed(profileSnapshot, "helpdesk", "create");
            } catch (Exception ignored) {
                // Fail closed: Helpdesk remains hidden.
            }
            try {
                canNotificationsView = api.isModuleActionAllowed(profileSnapshot, "notifications", "view");
                canNotificationsEdit = api.isModuleActionAllowed(profileSnapshot, "notifications", "edit");
            } catch (Exception ignored) {
                // Fail closed: Notifications remain hidden.
            }
            try {
                canFollowupView = api.isModuleActionAllowed(profileSnapshot, "call_followup", "view");
                canFollowupCreate = api.isModuleActionAllowed(profileSnapshot, "call_followup", "create");
            } catch (Exception ignored) {
                // Fail closed: follow-up requests remain hidden.
            }
            try {
                canUpload = api.isModuleActionAllowed(profileSnapshot, "work_media", "create");
            } catch (Exception ignored) {
                // Fail closed: upload controls remain hidden when permission lookup fails.
            }
            final boolean allowAdd = canAdd;
            final boolean allowViewAssigned = canViewAssigned;
            final boolean allowUpload = canUpload;
            final boolean allowViewParts = canViewParts;
            final boolean allowReturn = canReturn;
            final boolean allowStart = canStart;
            final boolean allowReport = canReport;
            final boolean allowCollect = canCollect;
            final boolean allowEarnings = canEarnings;
            final boolean allowHelpdeskView = canHelpdeskView;
            final boolean allowHelpdeskCreate = canHelpdeskCreate;
            final boolean allowNotificationsView = canNotificationsView;
            final boolean allowNotificationsEdit = canNotificationsEdit;
            final boolean allowFollowupView = canFollowupView;
            final boolean allowFollowupCreate = canFollowupCreate;
            runOnUiThread(() -> {
                if (selectedProfile != null
                        && selectedProfile.optString("id").equals(profileSnapshot.optString("id"))) {
                    selfEnteredCallButton.setVisibility(allowAdd ? View.VISIBLE : View.GONE);
                    loadCallsButton.setVisibility(allowViewAssigned ? View.VISIBLE : View.GONE);
                    canAttachWorkMedia = allowUpload;
                    canReturnParts = allowReturn;
                    canStartCalls = allowStart;
                    canSubmitJobReports = allowReport;
                    canCollectPayments = allowCollect;
                    canViewEarnings = allowEarnings;
                    myEarningsButton.setVisibility(allowEarnings ? View.VISIBLE : View.GONE);
                    canViewHelpdesk = allowHelpdeskView;
                    canCreateHelpdesk = allowHelpdeskCreate;
                    canViewNotifications = allowNotificationsView;
                    canMarkNotificationsRead = allowNotificationsEdit;
                    helpdeskButton.setVisibility(allowHelpdeskView || allowHelpdeskCreate ? View.VISIBLE : View.GONE);
                    notificationsButton.setVisibility(allowNotificationsView ? View.VISIBLE : View.GONE);
                    canViewFollowups = allowFollowupView;
                    canCreateFollowups = allowFollowupCreate;
                    followupsButton.setVisibility(allowFollowupView || allowFollowupCreate ? View.VISIBLE : View.GONE);
                    loadPartsButton.setVisibility(allowViewParts ? View.VISIBLE : View.GONE);
                }
            });
        });
    }


    private void loadMyParts() {
        if (selectedProfile == null) return;
        JSONObject profileSnapshot = selectedProfile;
        setBusy(true, "Loading your issued parts…");
        executor.execute(() -> {
            try {
                JSONArray parts = api.getOwnPartCustody(profileSnapshot);
                runOnUiThread(() -> {
                    renderParts(parts);
                    setBusy(false, parts.length() + " issued part record(s) loaded.");
                });
            } catch (Exception error) {
                runOnUiThread(() -> setBusy(false, "Parts custody unavailable: " + safeMessage(error)));
            }
        });
    }


    private void startAssignedCall(JSONObject call) {
        if (selectedProfile == null) return;
        JSONObject profileSnapshot = selectedProfile;
        setBusy(true, "Starting assigned job…");
        executor.execute(() -> {
            try {
                api.startAssignedCall(profileSnapshot, call);
                runOnUiThread(() -> {
                    setBusy(false, "Job started. Status updated to In Progress.");
                    loadCalls();
                });
            } catch (Exception error) {
                runOnUiThread(() -> setBusy(false, "Job could not be started: " + safeMessage(error)));
            }
        });
    }

    private void renderParts(JSONArray parts) {
        content.removeAllViews();
        if (parts.length() == 0) {
            TextView empty = new TextView(this);
            empty.setText("No parts have been issued to you.");
            empty.setPadding(0, 18, 0, 18);
            content.addView(empty);
            return;
        }
        for (int i = 0; i < parts.length(); i++) {
            JSONObject part = parts.optJSONObject(i);
            if (part == null) continue;
            double outstanding = part.optDouble("outstanding_quantity", 0);
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setPadding(16, 14, 16, 14);
            item.setBackgroundColor(0xfff1f5f9);
            TextView details = new TextView(this);
            details.setText(part.optString("part_name", "Issued part")
                    + (part.optString("part_code").isEmpty() ? "" : " · " + part.optString("part_code"))
                    + "\nIssued: " + part.optString("issued_quantity", "0")
                    + "   Returned: " + part.optString("returned_quantity", "0")
                    + "   Used: " + part.optString("consumed_quantity", "0")
                    + "\nRemaining with you: " + part.optString("outstanding_quantity", "0")
                    + "\nTechnician rate: ₹" + part.optString("unit_rate", "0"));
            details.setTextSize(14);
            details.setTextColor(0xff203247);
            item.addView(details);
            if (canReturnParts && outstanding > 0) {
                Button usedButton = new Button(this);
                usedButton.setText("Mark part as used");
                usedButton.setOnClickListener(v -> showPartConsumedDialog(part));
                item.addView(usedButton);

                Button returnButton = new Button(this);
                returnButton.setText("Return unused part");
                returnButton.setOnClickListener(v -> showPartReturnDialog(part));
                item.addView(returnButton);
            }
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            params.bottomMargin = 12;
            content.addView(item, params);
        }
    }


    private void showPartConsumedDialog(JSONObject part) {
        EditText quantity = new EditText(this);
        quantity.setHint("Quantity used");
        quantity.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText notes = new EditText(this);
        notes.setHint("Work / usage remarks (optional)");
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(20, 8, 20, 8);
        form.addView(quantity);
        form.addView(notes);
        new AlertDialog.Builder(this)
                .setTitle("Report used " + part.optString("part_name", "part"))
                .setMessage("Remaining with you: " + part.optString("outstanding_quantity", "0")
                        + ". Admin will verify and post the parts finance entry.")
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Submit usage", (dialog, which) -> {
                    try {
                        double amount = Double.parseDouble(fieldValue(quantity));
                        double outstanding = part.optDouble("outstanding_quantity", 0);
                        if (amount <= 0 || amount > outstanding) {
                            statusText.setText("Used quantity must be above zero and no more than remaining quantity.");
                            return;
                        }
                        JSONObject profileSnapshot = selectedProfile;
                        String issueId = part.getString("issue_id");
                        String callId = part.optString("service_call_id", "");
                        String usageNotes = fieldValue(notes);
                        setBusy(true, "Recording used parts…");
                        executor.execute(() -> {
                            try {
                                api.reportConsumedPart(profileSnapshot, issueId, amount, callId, usageNotes);
                                runOnUiThread(() -> {
                                    setBusy(false, "Part usage reported. Admin verification is required for finance posting.");
                                    loadMyParts();
                                });
                            } catch (Exception error) {
                                runOnUiThread(() -> setBusy(false, "Part usage could not be reported: " + safeMessage(error)));
                            }
                        });
                    } catch (Exception invalid) {
                        statusText.setText("Enter a valid used quantity.");
                    }
                })
                .show();
    }

    private void showPartReturnDialog(JSONObject part) {
        EditText quantity = new EditText(this);
        quantity.setHint("Quantity to return");
        quantity.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText notes = new EditText(this);
        notes.setHint("Return remarks (optional)");
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(20, 8, 20, 8);
        form.addView(quantity);
        form.addView(notes);
        new AlertDialog.Builder(this)
                .setTitle("Return " + part.optString("part_name", "part"))
                .setMessage("Remaining with you: " + part.optString("outstanding_quantity", "0"))
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Confirm return", (dialog, which) -> {
                    try {
                        double amount = Double.parseDouble(fieldValue(quantity));
                        double outstanding = part.optDouble("outstanding_quantity", 0);
                        if (amount <= 0 || amount > outstanding) {
                            statusText.setText("Return quantity must be above zero and no more than remaining quantity.");
                            return;
                        }
                        JSONObject profileSnapshot = selectedProfile;
                        String issueId = part.getString("issue_id");
                        String returnNotes = fieldValue(notes);
                        setBusy(true, "Recording returned parts in the stock ledger…");
                        executor.execute(() -> {
                            try {
                                api.returnIssuedPart(profileSnapshot, issueId, amount, returnNotes);
                                runOnUiThread(() -> {
                                    setBusy(false, "Unused part return recorded.");
                                    loadMyParts();
                                });
                            } catch (Exception error) {
                                runOnUiThread(() -> setBusy(false, "Part return failed: " + safeMessage(error)));
                            }
                        });
                    } catch (Exception invalid) {
                        statusText.setText("Enter a valid return quantity.");
                    }
                })
                .show();
    }


    private void loadMyEarnings() {
        if (selectedProfile == null || !canViewEarnings) return;
        JSONObject profileSnapshot = selectedProfile;
        setBusy(true, "Loading your earnings and settlement ledger…");
        executor.execute(() -> {
            try {
                JSONArray entries = api.getOwnFinancialEntries(profileSnapshot);
                runOnUiThread(() -> {
                    renderEarnings(entries);
                    setBusy(false, entries.length() + " financial entry/entries loaded.");
                });
            } catch (Exception error) {
                runOnUiThread(() -> setBusy(false, "Earnings unavailable: " + safeMessage(error)));
            }
        });
    }

    private void renderEarnings(JSONArray entries) {
        content.removeAllViews();
        double technicianOwes = 0;
        double businessOwes = 0;
        for (int i = 0; i < entries.length(); i++) {
            JSONObject entry = entries.optJSONObject(i);
            if (entry == null) continue;
            String type = entry.optString("entry_type");
            double amount = entry.optDouble("amount", 0);
            if ("technician_remittance".equals(type) || "technician_payout".equals(type)) amount = -amount;
            String side = entry.optString("balance_side");
            if ("technician_owes_business".equals(side)) technicianOwes += amount;
            else if ("business_owes_technician".equals(side)) businessOwes += amount;
        }
        TextView summary = new TextView(this);
        summary.setText("MY SETTLEMENT SUMMARY\nTechnician owes business: ₹"
                + String.format(java.util.Locale.US, "%.2f", Math.max(0, technicianOwes))
                + "\nBusiness owes technician: ₹"
                + String.format(java.util.Locale.US, "%.2f", Math.max(0, businessOwes))
                + "\nNet balance: " + (technicianOwes - businessOwes >= 0 ? "You owe business ₹" : "Business owes you ₹")
                + String.format(java.util.Locale.US, "%.2f", Math.abs(technicianOwes - businessOwes)));
        summary.setTextSize(16);
        summary.setTextColor(0xff15304f);
        summary.setPadding(16, 16, 16, 16);
        content.addView(summary);
        TextView heading = new TextView(this);
        heading.setText("Transaction history (read-only)");
        heading.setTextSize(15);
        heading.setPadding(4, 16, 4, 8);
        content.addView(heading);
        if (entries.length() == 0) {
            TextView empty = new TextView(this);
            empty.setText("No earnings or settlement entries have been posted yet.");
            content.addView(empty);
            return;
        }
        for (int i = 0; i < entries.length(); i++) {
            JSONObject entry = entries.optJSONObject(i);
            if (entry == null) continue;
            String type = entry.optString("entry_type", "entry").replace("_", " ");
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(14, 12, 14, 12);
            row.setBackgroundColor(0xfff1f5f9);
            TextView details = new TextView(this);
            details.setText(type.toUpperCase(java.util.Locale.ROOT)
                    + "\n₹" + String.format(java.util.Locale.US, "%.2f", entry.optDouble("amount", 0))
                    + " · " + entry.optString("balance_side", "").replace("_", " ")
                    + "\n" + entry.optString("created_at", "")
                    + (entry.optString("payment_method").isEmpty() ? "" : "\nMethod: " + entry.optString("payment_method"))
                    + (entry.optString("payment_reference").isEmpty() ? "" : " · Ref: " + entry.optString("payment_reference"))
                    + (entry.optString("notes").isEmpty() ? "" : "\n" + entry.optString("notes")));
            details.setTextSize(13);
            details.setTextColor(0xff203247);
            row.addView(details);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            params.bottomMargin = 8;
            content.addView(row, params);
        }
    }

    private void showCustomerCollectionForm(JSONObject call) {
        if (selectedProfile == null || !canCollectPayments || !"completed".equals(call.optString("status"))) return;
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(20, 8, 20, 8);
        EditText amount = formField(form, "Amount actually received from customer (₹)", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        Spinner method = new Spinner(this);
        String[] methods = {"cash", "upi", "bank_transfer", "cheque", "other"};
        method.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item,
                new String[]{"Cash", "UPI", "Bank transfer", "Cheque", "Other"}));
        form.addView(method);
        EditText reference = formField(form, "UPI / transaction reference (optional)", InputType.TYPE_CLASS_TEXT);
        EditText notes = formField(form, "Notes (optional)", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        new AlertDialog.Builder(this)
                .setTitle("Customer collection — " + call.optString("call_number", "Service Call"))
                .setMessage("Only enter money you actually received. This is reported to the Business Admin for reconciliation; it does not mean the business has received the cash.")
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Submit collection", (dialog, which) -> {
                    try {
                        double value = Double.parseDouble(fieldValue(amount));
                        if (value <= 0) throw new NumberFormatException();
                        JSONObject profileSnapshot = selectedProfile;
                        JSONObject callSnapshot = call;
                        String paymentMethod = methods[method.getSelectedItemPosition()];
                        String paymentReference = fieldValue(reference);
                        String noteValue = fieldValue(notes);
                        if (!call.getString("id").equals(pendingCollectionCallId) || pendingCollectionRequestKey == null) {
                            pendingCollectionCallId = call.getString("id");
                            pendingCollectionRequestKey = UUID.randomUUID().toString();
                        }
                        String requestKey = pendingCollectionRequestKey;
                        setBusy(true, "Saving collection securely for Admin reconciliation…");
                        executor.execute(() -> {
                            String queueId = "collection:" + requestKey;
                            try {
                                JSONObject queuedDetails = new JSONObject();
                                queuedDetails.put("amount", value);
                                queuedDetails.put("payment_method", paymentMethod);
                                queuedDetails.put("payment_reference", paymentReference);
                                queuedDetails.put("notes", noteValue);
                                pendingActionStore.save(queuedAction(queueId, "collection", profileSnapshot,
                                        queuedDetails, callSnapshot, requestKey));
                                api.recordCustomerCollection(profileSnapshot, callSnapshot, value,
                                        paymentMethod, paymentReference, requestKey, noteValue);
                                pendingActionStore.remove(queueId);
                                runOnUiThread(() -> {
                                    pendingCollectionCallId = null;
                                    pendingCollectionRequestKey = null;
                                    setBusy(false, "Customer collection reported. Business Admin must reconcile the amount.");
                                    loadCalls();
                                });
                            } catch (Exception error) {
                                runOnUiThread(() -> setBusy(false, "Collection is saved encrypted and will retry with the same request ID when online. " + safeMessage(error)));
                            }
                        });
                    } catch (Exception invalid) {
                        statusText.setText("Enter a valid amount greater than zero.");
                    }
                }).show();
    }


    private void loadHelpdesk() {
        if (selectedProfile == null || !canViewHelpdesk) {
            if (canCreateHelpdesk) showCreateHelpdeskTicketForm();
            return;
        }
        JSONObject profileSnapshot = selectedProfile;
        setBusy(true, "Loading your helpdesk tickets…");
        executor.execute(() -> {
            try {
                JSONArray tickets = api.getOwnHelpdeskTickets(profileSnapshot);
                runOnUiThread(() -> {
                    renderHelpdesk(tickets);
                    setBusy(false, tickets.length() + " helpdesk ticket(s) loaded.");
                });
            } catch (Exception error) {
                runOnUiThread(() -> setBusy(false, "Helpdesk unavailable: " + safeMessage(error)));
            }
        });
    }

    private void renderHelpdesk(JSONArray tickets) {
        content.removeAllViews();
        if (canCreateHelpdesk) {
            Button create = new Button(this);
            create.setText("＋ Create Helpdesk Ticket");
            create.setOnClickListener(v -> showCreateHelpdeskTicketForm());
            content.addView(create);
        }
        if (tickets.length() == 0) {
            TextView empty = new TextView(this);
            empty.setText("No helpdesk tickets yet.");
            content.addView(empty);
            return;
        }
        for (int i = 0; i < tickets.length(); i++) {
            JSONObject ticket = tickets.optJSONObject(i);
            if (ticket == null) continue;
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(14, 12, 14, 12);
            card.setBackgroundColor(0xfff1f5f9);
            TextView details = new TextView(this);
            details.setText(ticket.optString("ticket_code") + " · " + ticket.optString("status").toUpperCase(java.util.Locale.ROOT)
                    + "\\n" + ticket.optString("subject")
                    + "\\nCategory: " + ticket.optString("category") + " · Priority: " + ticket.optString("priority")
                    + "\\n" + ticket.optString("description")
                    + "\\nUpdated: " + ticket.optString("updated_at"));
            details.setTextSize(14);
            details.setTextColor(0xff203247);
            card.addView(details);
            if (canCreateHelpdesk && !"closed".equals(ticket.optString("status"))) {
                Button reply = new Button(this);
                reply.setText("Add Reply / Update");
                reply.setOnClickListener(v -> showHelpdeskReplyForm(ticket));
                card.addView(reply);
            }
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            params.bottomMargin = 10;
            content.addView(card, params);
        }
    }

    private void showCreateHelpdeskTicketForm() {
        if (selectedProfile == null || !canCreateHelpdesk) return;
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(20, 8, 20, 8);
        EditText subject = formField(form, "Ticket subject", InputType.TYPE_CLASS_TEXT);
        EditText description = formField(form, "Describe the issue (minimum 10 characters)", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        Spinner category = new Spinner(this);
        String[] categories = {"general","app_access","service_call","parts","payment","account","technical_issue","other"};
        category.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item,
                new String[]{"General","App access","Service call","Parts","Payment","Account","Technical issue","Other"}));
        form.addView(category);
        Spinner priority = new Spinner(this);
        String[] priorities = {"low","normal","high","urgent"};
        priority.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item,
                new String[]{"Low","Normal","High","Urgent"}));
        form.addView(priority);
        new AlertDialog.Builder(this)
                .setTitle("Create Helpdesk Ticket")
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Submit", (dialog, which) -> {
                    String subjectValue = fieldValue(subject);
                    String descriptionValue = fieldValue(description);
                    if (subjectValue.length() < 4 || descriptionValue.length() < 10) {
                        statusText.setText("Enter a subject and a clear description.");
                        return;
                    }
                    JSONObject profileSnapshot = selectedProfile;
                    setBusy(true, "Creating helpdesk ticket…");
                    executor.execute(() -> {
                        try {
                            JSONObject result = api.createHelpdeskTicket(profileSnapshot, subjectValue, descriptionValue,
                                    categories[category.getSelectedItemPosition()], priorities[priority.getSelectedItemPosition()], null);
                            runOnUiThread(() -> {
                                setBusy(false, "Ticket " + result.optString("ticket_code") + " created.");
                                loadHelpdesk();
                            });
                        } catch (Exception error) {
                            runOnUiThread(() -> setBusy(false, "Ticket could not be created: " + safeMessage(error)));
                        }
                    });
                }).show();
    }

    private void showHelpdeskReplyForm(JSONObject ticket) {
        EditText message = new EditText(this);
        message.setHint("Your reply or additional information");
        message.setMinLines(3);
        new AlertDialog.Builder(this)
                .setTitle("Reply — " + ticket.optString("ticket_code"))
                .setView(message)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Send Reply", (dialog, which) -> {
                    String value = fieldValue(message);
                    if (value.isEmpty()) {
                        statusText.setText("Reply cannot be empty.");
                        return;
                    }
                    JSONObject profileSnapshot = selectedProfile;
                    String ticketId = ticket.optString("id");
                    if (!ticketId.equals(pendingHelpdeskReplyTicketId) || pendingHelpdeskReplyRequestKey == null) {
                        pendingHelpdeskReplyTicketId = ticketId;
                        pendingHelpdeskReplyRequestKey = UUID.randomUUID().toString();
                    }
                    String requestKey = pendingHelpdeskReplyRequestKey;
                    setBusy(true, "Saving helpdesk reply securely…");
                    executor.execute(() -> {
                        String queueId = "helpdesk_reply:" + requestKey;
                        try {
                            JSONObject replyDetails = new JSONObject();
                            replyDetails.put("ticket_id", ticketId);
                            replyDetails.put("message", value);
                            pendingActionStore.save(queuedAction(queueId, "helpdesk_reply", profileSnapshot,
                                    replyDetails, null, requestKey));
                            api.addHelpdeskReply(profileSnapshot, ticketId, value, requestKey);
                            pendingActionStore.remove(queueId);
                            runOnUiThread(() -> {
                                pendingHelpdeskReplyTicketId = null;
                                pendingHelpdeskReplyRequestKey = null;
                                setBusy(false, "Reply sent.");
                                loadHelpdesk();
                            });
                        } catch (Exception error) {
                            runOnUiThread(() -> setBusy(false, "Reply is saved encrypted and will retry with the same request ID when online. " + safeMessage(error)));
                        }
                    });
                }).show();
    }

    private void loadNotifications() {
        if (selectedProfile == null || !canViewNotifications) return;
        JSONObject profileSnapshot = selectedProfile;
        setBusy(true, "Loading notifications…");
        executor.execute(() -> {
            try {
                JSONArray notifications = api.getOwnNotifications(profileSnapshot);
                runOnUiThread(() -> {
                    renderNotifications(notifications);
                    int unread = 0;
                    for (int i = 0; i < notifications.length(); i++) {
                        if (!notifications.optJSONObject(i).optBoolean("is_read", false)) unread++;
                    }
                    setBusy(false, notifications.length() + " notification(s), " + unread + " unread.");
                });
            } catch (Exception error) {
                runOnUiThread(() -> setBusy(false, "Notifications unavailable: " + safeMessage(error)));
            }
        });
    }

    private void renderNotifications(JSONArray notifications) {
        content.removeAllViews();
        if (notifications.length() == 0) {
            TextView empty = new TextView(this);
            empty.setText("You have no notifications.");
            content.addView(empty);
            return;
        }
        for (int i = 0; i < notifications.length(); i++) {
            JSONObject item = notifications.optJSONObject(i);
            if (item == null) continue;
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(14, 12, 14, 12);
            card.setBackgroundColor(item.optBoolean("is_read", false) ? 0xfff1f5f9 : 0xffe7f0fb);
            TextView details = new TextView(this);
            details.setText((item.optBoolean("is_read", false) ? "" : "● UNREAD\\n")
                    + item.optString("title") + "\\n" + item.optString("body")
                    + "\\n" + item.optString("created_at"));
            details.setTextSize(14);
            details.setTextColor(0xff203247);
            card.addView(details);
            if (!item.optBoolean("is_read", false) && canMarkNotificationsRead) {
                Button markRead = new Button(this);
                markRead.setText("Mark as read");
                markRead.setOnClickListener(v -> {
                    JSONObject profileSnapshot = selectedProfile;
                    setBusy(true, "Updating notification…");
                    executor.execute(() -> {
                        try {
                            api.markNotificationRead(profileSnapshot, item.getString("id"));
                            runOnUiThread(() -> {
                                setBusy(false, "Notification marked as read.");
                                loadNotifications();
                            });
                        } catch (Exception error) {
                            runOnUiThread(() -> setBusy(false, "Could not update notification: " + safeMessage(error)));
                        }
                    });
                });
                card.addView(markRead);
            }
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            params.bottomMargin = 10;
            content.addView(card, params);
        }
    }


    private void loadCallFollowups() {
        if (selectedProfile == null || !canViewFollowups) {
            if (canCreateFollowups) statusText.setText("Open an assigned service call to request a customer follow-up.");
            return;
        }
        JSONObject profileSnapshot = selectedProfile;
        setBusy(true, "Loading your call follow-up requests…");
        executor.execute(() -> {
            try {
                JSONArray requests = api.getOwnCallFollowups(profileSnapshot);
                runOnUiThread(() -> {
                    renderCallFollowups(requests);
                    setBusy(false, requests.length() + " follow-up request(s) loaded.");
                });
            } catch (Exception error) {
                runOnUiThread(() -> setBusy(false, "Follow-up history unavailable: " + safeMessage(error)));
            }
        });
    }

    private void renderCallFollowups(JSONArray requests) {
        content.removeAllViews();
        if (requests.length() == 0) {
            TextView empty = new TextView(this);
            empty.setText("No follow-up requests yet. Open an assigned call to request one.");
            content.addView(empty);
            return;
        }
        for (int i = 0; i < requests.length(); i++) {
            JSONObject item = requests.optJSONObject(i);
            if (item == null) continue;
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(14, 12, 14, 12);
            card.setBackgroundColor(0xfff1f5f9);
            TextView details = new TextView(this);
            details.setText("Follow-up · " + item.optString("status").toUpperCase(Locale.ROOT)
                    + "\\nRequested for: " + item.optString("requested_for")
                    + "\\nReason: " + item.optString("reason")
                    + (item.optString("admin_notes").isEmpty() ? "" : "\\nAdmin: " + item.optString("admin_notes"))
                    + "\\nSubmitted: " + item.optString("created_at"));
            details.setTextSize(14);
            details.setTextColor(0xff203247);
            card.addView(details);
            content.addView(card);
        }
    }

    private void showCallFollowupForm(JSONObject call) {
        if (selectedProfile == null || !canCreateFollowups) return;
        Calendar calendar = Calendar.getInstance();
        calendar.add(Calendar.DAY_OF_MONTH, 1);
        calendar.set(Calendar.HOUR_OF_DAY, 10);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        TextView selectedDate = new TextView(this);
        selectedDate.setTextSize(14);
        selectedDate.setPadding(0, 12, 0, 12);
        Runnable updateDate = () -> selectedDate.setText("Requested visit: "
                + new SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(calendar.getTime()));
        updateDate.run();
        Button chooseDate = new Button(this);
        chooseDate.setText("Choose follow-up date and time");
        chooseDate.setOnClickListener(v -> new DatePickerDialog(this,
                (view, year, month, day) -> {
                    calendar.set(Calendar.YEAR, year);
                    calendar.set(Calendar.MONTH, month);
                    calendar.set(Calendar.DAY_OF_MONTH, day);
                    new TimePickerDialog(this, (timeView, hour, minute) -> {
                        calendar.set(Calendar.HOUR_OF_DAY, hour);
                        calendar.set(Calendar.MINUTE, minute);
                        updateDate.run();
                    }, calendar.get(Calendar.HOUR_OF_DAY), calendar.get(Calendar.MINUTE), false).show();
                }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show());
        EditText reason = new EditText(this);
        reason.setHint("Why is another visit needed? (minimum 5 characters)");
        reason.setMinLines(3);
        CheckBox customerConfirmed = new CheckBox(this);
        customerConfirmed.setText("Customer agreed to the proposed follow-up visit");
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(20, 8, 20, 8);
        form.addView(selectedDate);
        form.addView(chooseDate);
        form.addView(reason);
        form.addView(customerConfirmed);
        new AlertDialog.Builder(this)
                .setTitle("Request Customer Follow-up")
                .setMessage("Your request goes to Business Admin for approval. It does not automatically schedule or assign another visit.")
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Submit request", (dialog, which) -> {
                    String reasonValue = fieldValue(reason);
                    if (reasonValue.length() < 5 || calendar.getTimeInMillis() <= System.currentTimeMillis()) {
                        statusText.setText("Enter a reason and a future follow-up date.");
                        return;
                    }
                    String requestedFor = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US).format(calendar.getTime());
                    String requestKey = UUID.randomUUID().toString();
                    boolean customerAccepted = customerConfirmed.isChecked();
                    JSONObject profileSnapshot = selectedProfile;
                    JSONObject callSnapshot = call;
                    setBusy(true, "Saving follow-up request securely…");
                    executor.execute(() -> {
                        String queueId = "followup:" + requestKey;
                        try {
                            JSONObject followupDetails = new JSONObject();
                            followupDetails.put("requested_for", requestedFor);
                            followupDetails.put("reason", reasonValue);
                            followupDetails.put("customer_confirmed", customerAccepted);
                            pendingActionStore.save(queuedAction(queueId, "followup", profileSnapshot,
                                    followupDetails, callSnapshot, requestKey));
                            JSONObject result = api.requestCallFollowup(profileSnapshot, callSnapshot.getString("id"),
                                    requestedFor, reasonValue, customerAccepted, requestKey);
                            pendingActionStore.remove(queueId);
                            runOnUiThread(() -> {
                                setBusy(false, "Follow-up request submitted: " + result.optString("status", "pending review")
                                        + ". Admin approval is required.");
                                if (canViewFollowups) loadCallFollowups();
                            });
                        } catch (Exception error) {
                            runOnUiThread(() -> setBusy(false, "Follow-up request is saved encrypted and will retry with the same request ID when online. " + safeMessage(error)));
                        }
                    });
                }).show();
    }

    private void loadCalls() {
        if (selectedProfile == null) {
            statusText.setText("Select a technician business profile first.");
            return;
        }
        JSONObject profileSnapshot = selectedProfile;
        setBusy(true, "Loading assigned calls…");
        executor.execute(() -> {
            try {
                JSONArray calls = api.getAssignedCalls(profileSnapshot);
                JSONObject reportMap = new JSONObject();
                String reportWarning = "";
                if (canSubmitJobReports) {
                    try {
                        JSONArray reports = api.getOwnJobReports(profileSnapshot);
                        for (int i = 0; i < reports.length(); i++) {
                            JSONObject report = reports.optJSONObject(i);
                            if (report == null) continue;
                            String callId = report.optString("service_call_id", "");
                            if (!callId.isEmpty() && !reportMap.has(callId)) reportMap.put(callId, report);
                        }
                    } catch (Exception reportError) {
                        reportWarning = " Job report status unavailable; submission is temporarily disabled.";
                    }
                }
                final JSONObject finalReportMap = reportMap;
                final String finalReportWarning = reportWarning;
                runOnUiThread(() -> {
                    latestJobReportsByCall = finalReportMap;
                    if (!finalReportWarning.isEmpty()) canSubmitJobReports = false;
                    renderCalls(calls);
                    setBusy(false, calls.length() + " assigned call(s) loaded." + finalReportWarning);
                });
            } catch (Exception error) {
                runOnUiThread(() -> setBusy(false,
                        "Assigned calls unavailable: " + safeMessage(error)));
            }
        });
    }


    private void showSelfEnteredCallForm() {
        if (selectedProfile == null) {
            statusText.setText("Select your technician business profile first.");
            return;
        }
        ScrollView scroll = new ScrollView(this);
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(20, 8, 20, 8);
        scroll.addView(form);

        EditText customerName = formField(form, "Customer name", InputType.TYPE_CLASS_TEXT);
        EditText customerPhone = formField(form, "Customer phone number", InputType.TYPE_CLASS_PHONE);
        EditText customerAddress = formField(form, "Full customer address", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        EditText appliance = formField(form, "Appliance (AC / Refrigerator / Washing Machine…)", InputType.TYPE_CLASS_TEXT);
        EditText brand = formField(form, "Brand", InputType.TYPE_CLASS_TEXT);
        EditText model = formField(form, "Model number", InputType.TYPE_CLASS_TEXT);
        EditText serial = formField(form, "Serial number", InputType.TYPE_CLASS_TEXT);
        EditText problem = formField(form, "Customer complaint / problem", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        EditText remarks = formField(form, "Technician remarks", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);

        TextView warrantyLabel = new TextView(this);
        warrantyLabel.setText("Warranty / service type");
        warrantyLabel.setTextSize(13);
        form.addView(warrantyLabel);
        Spinner warranty = new Spinner(this);
        String[] warrantyValues = {"unknown", "in_warranty", "out_of_warranty", "paid_service"};
        warranty.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item,
                new String[]{"Not confirmed", "In warranty", "Out of warranty", "Paid service"}));
        form.addView(warranty);

        TextView paymentTitle = new TextView(this);
        paymentTitle.setText("OW payment details (optional; reported only, Admin verification required)");
        paymentTitle.setTextSize(13);
        paymentTitle.setPadding(0, 14, 0, 4);
        form.addView(paymentTitle);
        EditText paymentAmount = formField(form, "OW amount received (₹)", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        Spinner paymentMethod = new Spinner(this);
        paymentMethod.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item,
                new String[]{"Not specified", "Cash", "UPI", "Bank transfer", "Cheque", "Other"}));
        form.addView(paymentMethod);
        EditText paymentReference = formField(form, "Payment reference / UPI transaction ID", InputType.TYPE_CLASS_TEXT);

        new AlertDialog.Builder(this)
                .setTitle("Add my service call")
                .setView(scroll)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Submit call", (dialog, which) -> {
                    String name = fieldValue(customerName);
                    String phone = fieldValue(customerPhone);
                    String address = fieldValue(customerAddress);
                    String applianceValue = fieldValue(appliance);
                    String problemValue = fieldValue(problem);
                    if (name.length() < 2 || phone.length() < 8 || address.length() < 5
                            || applianceValue.length() < 2 || problemValue.length() < 5) {
                        statusText.setText("Please complete customer, address, appliance and problem details.");
                        return;
                    }
                    JSONObject details = new JSONObject();
                    try {
                        details.put("p_customer_name", name);
                        details.put("p_customer_phone", phone);
                        details.put("p_customer_address", address);
                        details.put("p_appliance_name", applianceValue);
                        details.put("p_brand", fieldValue(brand));
                        details.put("p_model", fieldValue(model));
                        details.put("p_serial_number", fieldValue(serial));
                        details.put("p_problem", problemValue);
                        details.put("p_remarks", fieldValue(remarks));
                        details.put("p_warranty_type", warrantyValues[warranty.getSelectedItemPosition()]);
                        String amount = fieldValue(paymentAmount);
                        String[] methods = {null, "cash", "upi", "bank_transfer", "cheque", "other"};
                        String method = methods[paymentMethod.getSelectedItemPosition()];
                        if (!amount.isEmpty()) {
                            double parsedAmount = Double.parseDouble(amount);
                            if (!Double.isFinite(parsedAmount) || parsedAmount <= 0) {
                                statusText.setText("OW payment amount must be a valid amount greater than ₹0.");
                                return;
                            }
                            if (method == null) {
                                statusText.setText("Please select how the OW payment was received.");
                                return;
                            }
                            details.put("p_ow_payment_amount", parsedAmount);
                        } else {
                            if (method != null || !fieldValue(paymentReference).isEmpty()) {
                                statusText.setText("Enter the received amount before adding payment method or reference.");
                                return;
                            }
                            details.put("p_ow_payment_amount", JSONObject.NULL);
                        }
                        if (method != null) details.put("p_ow_payment_method", method);
                        else details.put("p_ow_payment_method", JSONObject.NULL);
                        details.put("p_ow_payment_reference", fieldValue(paymentReference));
                    } catch (Exception invalid) {
                        statusText.setText("Please check the payment amount and entered details.");
                        return;
                    }
                    submitSelfEnteredCall(details);
                })
                .show();
    }

    private EditText formField(LinearLayout parent, String hint, int inputType) {
        EditText field = new EditText(this);
        field.setSingleLine(false);
        field.setHint(hint);
        field.setInputType(inputType);
        field.setTextSize(14);
        parent.addView(field, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        return field;
    }

    private static String fieldValue(EditText field) {
        return field.getText().toString().trim();
    }

    private void submitSelfEnteredCall(JSONObject details) {
        JSONObject profileSnapshot = selectedProfile;
        if (pendingSelfCallRequestKey == null) pendingSelfCallRequestKey = UUID.randomUUID().toString();
        String requestKey = pendingSelfCallRequestKey;
        setBusy(true, "Saving call securely and submitting…");
        executor.execute(() -> {
            String queueId = "self_call:" + requestKey;
            try {
                JSONObject queued = queuedAction(queueId, "self_call", profileSnapshot, details, null, requestKey);
                pendingActionStore.save(queued);
                JSONObject result = api.createSelfEnteredCall(profileSnapshot, details, requestKey);
                pendingActionStore.remove(queueId);
                String callNumber = result.optString("call_number", "Service call");
                runOnUiThread(() -> {
                    pendingSelfCallRequestKey = null;
                    setBusy(false, "Call " + callNumber + " submitted successfully.");
                    loadCalls();
                });
            } catch (Exception error) {
                runOnUiThread(() -> setBusy(false, "Network/server response unavailable. Call is encrypted on this device and will retry with the same request ID when online. " + safeMessage(error)));
            }
        });
    }


    private void showJobReportForm(JSONObject call) {
        if (selectedProfile == null) return;
        ScrollView scroll = new ScrollView(this);
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(20, 8, 20, 8);
        scroll.addView(form);

        EditText diagnosis = formField(form, "Diagnosis / fault found (minimum 5 characters)", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        EditText workDone = formField(form, "Work performed / repair details", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        TextView resultLabel = new TextView(this);
        resultLabel.setText("Job result");
        resultLabel.setTextSize(13);
        form.addView(resultLabel);
        Spinner result = new Spinner(this);
        String[] resultCodes = {"resolved", "follow_up_required", "parts_required", "unable_to_repair"};
        result.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item,
                new String[]{"Resolved — ready for Admin completion review", "Follow-up required", "Parts required", "Unable to repair"}));
        form.addView(result);
        EditText parts = formField(form, "Parts used / usage report (quantities are recorded separately in My Parts)", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        EditText customerNote = formField(form, "Customer confirmation / feedback (optional)", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        CheckBox customerConfirmed = new CheckBox(this);
        customerConfirmed.setText("Customer confirmed the reported job result (technician-recorded)");
        form.addView(customerConfirmed);
        CheckBox requestCompletion = new CheckBox(this);
        requestCompletion.setText("Request Admin to verify and complete this service call");
        requestCompletion.setTextSize(14);
        form.addView(requestCompletion);

        new AlertDialog.Builder(this)
                .setTitle("Job Report — " + call.optString("call_number", "Service Call"))
                .setMessage("Your report will be sent to the Business Admin. The call will not be marked Completed until Admin approval.")
                .setView(scroll)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Submit Report", (dialog, which) -> {
                    String diagnosisValue = fieldValue(diagnosis);
                    String workValue = fieldValue(workDone);
                    String resultCode = resultCodes[result.getSelectedItemPosition()];
                    boolean completion = requestCompletion.isChecked();
                    boolean confirmed = customerConfirmed.isChecked();
                    if (diagnosisValue.length() < 5 || workValue.length() < 5) {
                        statusText.setText("Diagnosis and work performed details are required.");
                        return;
                    }
                    if (completion && (!"resolved".equals(resultCode) || !confirmed)) {
                        statusText.setText("To request completion, select Resolved and confirm the customer-confirmation checkbox.");
                        return;
                    }
                    JSONObject details = new JSONObject();
                    try {
                        details.put("p_diagnosis", diagnosisValue);
                        details.put("p_work_performed", workValue);
                        details.put("p_result_code", resultCode);
                        details.put("p_parts_usage_summary", fieldValue(parts));
                        details.put("p_customer_confirmation", fieldValue(customerNote));
                        details.put("p_customer_confirmed", confirmed);
                        details.put("p_completion_requested", completion);
                    } catch (Exception invalid) {
                        statusText.setText("Please check the report details.");
                        return;
                    }
                    submitJobReport(call, details);
                })
                .show();
    }

    private void submitJobReport(JSONObject call, JSONObject details) {
        if (selectedProfile == null) return;
        JSONObject profileSnapshot = selectedProfile;
        JSONObject callSnapshot = call;
        if (pendingJobReportRequestKey == null) pendingJobReportRequestKey = UUID.randomUUID().toString();
        String requestKey = pendingJobReportRequestKey;
        setBusy(true, "Saving report securely and submitting for Admin review…");
        executor.execute(() -> {
            String queueId = "job_report:" + requestKey;
            try {
                pendingActionStore.save(queuedAction(queueId, "job_report", profileSnapshot, details, callSnapshot, requestKey));
                JSONObject result = api.submitJobReport(profileSnapshot, callSnapshot, details, requestKey);
                pendingActionStore.remove(queueId);
                String review = result.optString("review_status", "pending_review");
                runOnUiThread(() -> {
                    pendingJobReportRequestKey = null;
                    setBusy(false, "Job report submitted. Status: " + review.replace("_", " ")
                            + ". Admin approval is required before completion.");
                    loadCalls();
                });
            } catch (Exception error) {
                runOnUiThread(() -> setBusy(false, "Job report is encrypted in the retry queue. It will retry with the same request ID when online. " + safeMessage(error)));
            }
        });
    }

    private void renderCalls(JSONArray calls) {
        content.removeAllViews();
        if (calls.length() == 0) {
            TextView empty = new TextView(this);
            empty.setText("No assigned calls at the moment.");
            empty.setPadding(0, 18, 0, 18);
            content.addView(empty);
            return;
        }
        for (int i = 0; i < calls.length(); i++) {
            JSONObject call = calls.optJSONObject(i);
            if (call == null) continue;
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(16, 14, 16, 14);
            card.setBackgroundColor(0xfff1f5f9);
            TextView item = new TextView(this);
            item.setText(
                    call.optString("call_number", "Service Call") + "\n"
                    + "Status: " + call.optString("status", "—") + "\n"
                    + "Issue: " + call.optString("problem", "—") + "\n"
                    + "Created: " + call.optString("created_at", "—"));
            item.setTextSize(15);
            item.setTextColor(0xff203247);
            card.addView(item);

            String callStatus = call.optString("status", "");
            JSONObject latestReport = latestJobReportsByCall.optJSONObject(call.optString("id", ""));
            String reportStatus = latestReport == null ? "" : latestReport.optString("review_status", "");
            if ("pending_review".equals(reportStatus)) {
                TextView pending = new TextView(this);
                pending.setText("Job report submitted — waiting for Admin review.");
                pending.setTextColor(0xff92400e);
                pending.setTextSize(13);
                card.addView(pending);
            } else if ("rejected".equals(reportStatus)) {
                TextView rejected = new TextView(this);
                rejected.setText("Admin returned report: " + latestReport.optString("admin_review_notes", "Please review and resubmit."));
                rejected.setTextColor(0xff991b1b);
                rejected.setTextSize(13);
                card.addView(rejected);
            }
            if (canCreateFollowups && ("assigned".equals(callStatus) || "pending".equals(callStatus) || "in_progress".equals(callStatus))) {
                Button followup = new Button(this);
                followup.setText("Request Customer Follow-up");
                followup.setOnClickListener(v -> showCallFollowupForm(call));
                card.addView(followup);
            }

            if (canCollectPayments && "completed".equals(callStatus)) {
                Button collect = new Button(this);
                collect.setText("Record Customer Payment Received");
                collect.setOnClickListener(v -> showCustomerCollectionForm(call));
                card.addView(collect);
            }

            if (canStartCalls && ("pending".equals(callStatus) || "assigned".equals(callStatus))) {
                Button start = new Button(this);
                start.setText("Start Job");
                start.setOnClickListener(v -> startAssignedCall(call));
                card.addView(start);
            }

            if (canSubmitJobReports && "in_progress".equals(callStatus) && !"pending_review".equals(reportStatus)) {
                Button report = new Button(this);
                report.setText("Submit Job Report / Request Completion");
                report.setOnClickListener(v -> showJobReportForm(call));
                card.addView(report);
            }

            if (canAttachWorkMedia) {
            CheckBox consent = new CheckBox(this);
            consent.setText("Customer has agreed to share this work photo/video");
            consent.setTextSize(12);
            consent.setTextColor(0xff334155);
            card.addView(consent);

            Button attach = new Button(this);
            attach.setText("Attach Photo / Short Video");
            attach.setOnClickListener(v -> {
                if (!consent.isChecked()) {
                    statusText.setText("Please confirm customer consent before attaching media.");
                    return;
                }
                pendingMediaCall = call;
                pendingCustomerConsent = true;
                Intent picker = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                picker.addCategory(Intent.CATEGORY_OPENABLE);
                picker.setType("*/*");
                picker.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"image/jpeg","image/png","image/webp","video/mp4","video/quicktime"});
                startActivityForResult(picker, REQUEST_WORK_MEDIA);
            });
            card.addView(attach);
            }

            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            params.bottomMargin = 12;
            content.addView(card, params);
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_WORK_MEDIA || resultCode != RESULT_OK || data == null || data.getData() == null) {
            return;
        }
        if (api == null || selectedProfile == null || pendingMediaCall == null || !pendingCustomerConsent) {
            statusText.setText("Select an assigned call and confirm customer consent first.");
            return;
        }
        Uri selectedUri = data.getData();
        JSONObject profileSnapshot = selectedProfile;
        JSONObject callSnapshot = pendingMediaCall;
        setBusy(true, "Uploading customer-consented work media securely…");
        executor.execute(() -> {
            try {
                JSONObject uploaded = api.uploadWorkMedia(profileSnapshot, callSnapshot, selectedUri, "", true);
                runOnUiThread(() -> setBusy(false,
                        "Media uploaded and recorded. It will appear to the customer after moderation approval."));
            } catch (Exception error) {
                runOnUiThread(() -> setBusy(false, "Media upload failed: " + safeMessage(error)));
            } finally {
                pendingMediaCall = null;
                pendingCustomerConsent = false;
            }
        });
    }

    private void signOut() {
        setBusy(true, "Signing out…");
        executor.execute(() -> {
            try {
                api.signOut();
            } catch (Exception ignored) {
                // Local encrypted session is cleared in the API finally block.
            }
            runOnUiThread(() -> {
                profiles = new JSONArray();
                selectedProfile = null;
                content.removeAllViews();
                emailInput.setVisibility(View.VISIBLE);
                passwordInput.setVisibility(View.VISIBLE);
                signInButton.setVisibility(View.VISIBLE);
                recoveryButton.setVisibility(View.VISIBLE);
                loadCallsButton.setVisibility(View.GONE);
                selfEnteredCallButton.setVisibility(View.GONE);
                loadPartsButton.setVisibility(View.GONE);
                myEarningsButton.setVisibility(View.GONE);
                helpdeskButton.setVisibility(View.GONE);
                notificationsButton.setVisibility(View.GONE);
                followupsButton.setVisibility(View.GONE);
                canViewFollowups = false;
                canCreateFollowups = false;
                canViewHelpdesk = false;
                canCreateHelpdesk = false;
                canViewNotifications = false;
                canMarkNotificationsRead = false;
                canCollectPayments = false;
                canViewEarnings = false;
                canAttachWorkMedia = false;
                canReturnParts = false;
                canStartCalls = false;
                canSubmitJobReports = false;
                signOutButton.setVisibility(View.GONE);
                profileSpinner.setVisibility(View.GONE);
                setBusy(false, "Signed out.");
            });
        });
    }

    private void setBusy(boolean busy, String message) {
        statusText.setText(message);
        signInButton.setEnabled(!busy);
        if (recoveryButton != null) recoveryButton.setEnabled(!busy);
        loadCallsButton.setEnabled(!busy);
        selfEnteredCallButton.setEnabled(!busy);
        loadPartsButton.setEnabled(!busy);
        myEarningsButton.setEnabled(!busy);
        helpdeskButton.setEnabled(!busy);
        notificationsButton.setEnabled(!busy);
        followupsButton.setEnabled(!busy);
        signOutButton.setEnabled(!busy);
    }

    private static String safeMessage(Exception error) {
        String message = error.getMessage();
        if (message == null || message.trim().isEmpty()) return "Please contact your business administrator.";
        return message.length() > 220 ? message.substring(0, 220) : message;
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (selectedProfile != null) retryPendingActions();
    }

    @Override
    protected void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }
}
