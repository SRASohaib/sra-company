package com.sracompany.godda.service;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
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

import java.util.ArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * First native, read-only technician session screen. The legacy WebView remains
 * available until workflow parity and backend acceptance tests are completed.
 */
public final class TechnicianSecureActivity extends Activity {
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private SupabaseTechnicianApi api;
    private EditText emailInput;
    private EditText passwordInput;
    private Button signInButton;
    private Button loadCallsButton;
    private Button signOutButton;
    private Spinner profileSpinner;
    private TextView statusText;
    private LinearLayout content;
    private JSONArray profiles = new JSONArray();
    private JSONObject selectedProfile;
    private JSONObject pendingMediaCall;
    private boolean pendingCustomerConsent;
    private static final int REQUEST_WORK_MEDIA = 4207;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildScreen();
        try {
            api = new SupabaseTechnicianApi(getApplicationContext());
        } catch (Exception configurationError) {
            statusText.setText(configurationError.getMessage());
            signInButton.setEnabled(false);
            return;
        }
        if (api.hasStoredSession()) restoreSession();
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

        profileSpinner = new Spinner(this);
        root.addView(profileSpinner);
        profileSpinner.setVisibility(View.GONE);

        loadCallsButton = new Button(this);
        loadCallsButton.setText("Load My Assigned Calls");
        root.addView(loadCallsButton);
        loadCallsButton.setVisibility(View.GONE);
        loadCallsButton.setOnClickListener(v -> loadCalls());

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
        setContentView(root);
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
        profileSpinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                selectedProfile = profiles.optJSONObject(position);
                content.removeAllViews();
            }
            @Override public void onNothingSelected(android.widget.AdapterView<?> parent) { selectedProfile = null; }
        });
        signInButton.setVisibility(View.GONE);
        emailInput.setVisibility(View.GONE);
        passwordInput.setVisibility(View.GONE);
        loadCallsButton.setVisibility(View.VISIBLE);
        signOutButton.setVisibility(View.VISIBLE);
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
                runOnUiThread(() -> {
                    renderCalls(calls);
                    setBusy(false, calls.length() + " assigned call(s) loaded.");
                });
            } catch (Exception error) {
                runOnUiThread(() -> setBusy(false,
                        "Assigned calls unavailable: " + safeMessage(error)));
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
                loadCallsButton.setVisibility(View.GONE);
                signOutButton.setVisibility(View.GONE);
                profileSpinner.setVisibility(View.GONE);
                setBusy(false, "Signed out.");
            });
        });
    }

    private void setBusy(boolean busy, String message) {
        statusText.setText(message);
        signInButton.setEnabled(!busy);
        loadCallsButton.setEnabled(!busy);
        signOutButton.setEnabled(!busy);
    }

    private static String safeMessage(Exception error) {
        String message = error.getMessage();
        if (message == null || message.trim().isEmpty()) return "Please contact your business administrator.";
        return message.length() > 220 ? message.substring(0, 220) : message;
    }

    @Override
    protected void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }
}
