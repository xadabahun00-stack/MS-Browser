package com.ms.browser;

import android.os.Bundle;
import android.os.Build;
import android.graphics.Color;
import android.graphics.Bitmap;
import android.net.Uri;
import android.view.View;
import android.view.KeyEvent;
import android.view.inputmethod.EditorInfo;
import android.content.Context;
import android.content.SharedPreferences;
import android.webkit.*;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AlertDialog;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;
import java.net.URL;
import java.util.concurrent.Executor;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import android.util.Base64;

public class MainActivity extends AppCompatActivity {
    private WebView web;
    private EditText address;
    private LinearLayout root, toolbar;
    private boolean dark = true, privateMode = false, unlocked = false;
    private SharedPreferences prefs;
    private final String[] blockedHosts = {
        "doubleclick.net", "googlesyndication.com", "googleadservices.com",
        "googletagmanager.com", "google-analytics.com", "adservice.google.com",
        "facebook.net", "connect.facebook.net", "adnxs.com", "adsrvr.org",
        "scorecardresearch.com", " taboola.com", "outbrain.com"
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("ms_browser", MODE_PRIVATE);
        if (prefs.getBoolean("lock_enabled", false)) { showAppLock(); }
        buildUi();
        if (state == null) web.loadUrl("https://www.google.com");
    }

    private void buildUi() {
        root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(bg());
        toolbar = new LinearLayout(this); toolbar.setPadding(8,8,8,8);
        toolbar.setOrientation(LinearLayout.HORIZONTAL); toolbar.setBackgroundColor(bg());
        address = new EditText(this); address.setSingleLine(true);
        address.setHint("Search or enter website"); address.setTextColor(fg());
        address.setHintTextColor(dark ? 0xFFAAAAAA : 0xFF666666);
        address.setTextSize(15); address.setImeOptions(EditorInfo.IME_ACTION_GO);
        address.setInputType(android.text.InputType.TYPE_TEXT_VARIATION_URI);
        toolbar.addView(address, new LinearLayout.LayoutParams(0, 48, 1));
        addButton(toolbar, "Go", v -> navigate(address.getText().toString()));
        root.addView(toolbar);

        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false); s.setAllowContentAccess(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setSafeBrowsingEnabled(true);
        s.setJavaScriptCanOpenWindowsAutomatically(false);
        s.setSupportMultipleWindows(false);
        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, false);
        web.setBackgroundColor(dark ? Color.BLACK : Color.WHITE);
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest req) {
                Uri u = req.getUrl();
                return !("http".equalsIgnoreCase(u.getScheme()) || "https".equalsIgnoreCase(u.getScheme()));
            }
            @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest req) {
                String host = req.getUrl().getHost();
                if (host != null && isBlocked(host)) {
                    return new WebResourceResponse("text/plain", "utf-8",
                        new java.io.ByteArrayInputStream(new byte[0]));
                }
                return super.shouldInterceptRequest(view, req);
            }
            @Override public void onPageStarted(WebView view, String url, Bitmap icon) {
                address.setText(url);
            }
            @Override public void onReceivedSslError(WebView view, SslErrorHandler handler, android.net.http.SslError error) {
                handler.cancel();
                Toast.makeText(MainActivity.this, "Unsafe certificate: connection blocked", Toast.LENGTH_LONG).show();
            }
            @Override public void onSafeBrowsingHit(WebView view, WebResourceRequest request,
                    SafeBrowsingResponse response, int threatType) {
                if (Build.VERSION.SDK_INT >= 27) response.backToSafety(true);
                else super.onSafeBrowsingHit(view, request, response, threatType);
                Toast.makeText(MainActivity.this, "Potentially dangerous site blocked", Toast.LENGTH_LONG).show();
            }
        });
        root.addView(web, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout bottom = new LinearLayout(this);
        bottom.setPadding(4,4,4,4); bottom.setBackgroundColor(bg());
        addButton(bottom, "Back", v -> { if (web.canGoBack()) web.goBack(); });
        addButton(bottom, "Forward", v -> { if (web.canGoForward()) web.goForward(); });
        addButton(bottom, "Private", v -> togglePrivate());
        addButton(bottom, "Theme", v -> toggleTheme());
        addButton(bottom, "Menu", v -> showMenu());
        root.addView(bottom);
        setContentView(root);
        address.setOnEditorActionListener((v, action, event) -> {
            if (action == EditorInfo.IME_ACTION_GO || (event != null && event.getKeyCode()==KeyEvent.KEYCODE_ENTER)) {
                navigate(address.getText().toString()); return true;
            } return false;
        });
    }

    private boolean isBlocked(String host) {
        String h = host.toLowerCase();
        for (String d : blockedHosts) if (h.equals(d.trim()) || h.endsWith("." + d.trim())) return true;
        return false;
    }
    private void navigate(String raw) {
        String q = raw.trim(); if (q.isEmpty()) return;
        if (!q.matches("(?i)^https?://.*")) {
            if (q.contains(" ") || !q.contains(".")) q = "https://www.google.com/search?q=" + Uri.encode(q);
            else q = "https://" + q;
        }
        web.loadUrl(q);
    }
    private int bg() { return dark ? 0xFF111318 : Color.WHITE; }
    private int fg() { return dark ? Color.WHITE : Color.BLACK; }
    private void addButton(LinearLayout row, String label, View.OnClickListener click) {
        Button b = new Button(this); b.setText(label); b.setTextSize(11);
        b.setAllCaps(false); b.setOnClickListener(click);
        row.addView(b, new LinearLayout.LayoutParams(0, 48, 1));
    }
    private void toggleTheme() {
        dark = !dark; web.setBackgroundColor(dark ? Color.BLACK : Color.WHITE);
        Toast.makeText(this, dark ? "Dark theme" : "Light theme", Toast.LENGTH_SHORT).show();
        buildUi();
        if (web != null && web.getUrl() != null) web.loadUrl(web.getUrl());
    }
    private void togglePrivate() {
        privateMode = !privateMode;
        if (privateMode) {
            web.clearHistory(); web.clearCache(true); web.clearFormData();
            CookieManager.getInstance().removeAllCookies(null);
            CookieManager.getInstance().flush();
            Toast.makeText(this, "Private session started. Existing site data cleared.", Toast.LENGTH_LONG).show();
        } else {
            web.clearHistory(); web.clearCache(true);
            Toast.makeText(this, "Private session ended. Clear site data again if needed.", Toast.LENGTH_LONG).show();
        }
    }
    private void showMenu() {
        String[] items = {"Clear browsing data", "Enable app lock", "Disable app lock", "About MS Browser"};
        new AlertDialog.Builder(this).setTitle("MS Browser").setItems(items, (d, which) -> {
            if (which == 0) clearData();
            if (which == 1) setupPin();
            if (which == 2) { prefs.edit().remove("pin_hash").putBoolean("lock_enabled", false).apply(); Toast.makeText(this,"App lock disabled",0).show(); }
            if (which == 3) new AlertDialog.Builder(this).setMessage("MS Browser 1.0\nPrivacy-focused Android WebView browser.").setPositiveButton("OK",null).show();
        }).show();
    }
    private void clearData() {
        web.clearHistory(); web.clearCache(true); web.clearFormData();
        CookieManager.getInstance().removeAllCookies(v -> Toast.makeText(this,"Browsing data cleared",0).show());
        CookieManager.getInstance().flush();
    }
    private void setupPin() {
        EditText pin = new EditText(this); pin.setHint("Create a PIN (at least 4 digits)");
        pin.setInputType( android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD );
        new AlertDialog.Builder(this).setTitle("Set app PIN").setView(pin)
          .setPositiveButton("Save",(d,w)->{
              String p=pin.getText().toString();
              if(p.length()<4){ Toast.makeText(this,"PIN must be at least 4 digits",0).show(); return; }
              prefs.edit().putString("pin_hash", hash(p)).putBoolean("lock_enabled",true).apply();
              Toast.makeText(this,"App lock enabled",0).show();
          }).setNegativeButton("Cancel",null).show();
    }
    private String hash(String value) {
        try {
            byte[] salt = prefs.getString("salt", "").getBytes(StandardCharsets.UTF_8);
            if (salt.length == 0) { byte[] b=new byte[16]; new SecureRandom().nextBytes(b); String s=Base64.encodeToString(b,Base64.NO_WRAP); prefs.edit().putString("salt",s).apply(); salt=s.getBytes(StandardCharsets.UTF_8); }
            byte[] digest=MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return Base64.encodeToString(digest,Base64.NO_WRAP);
        } catch(Exception e) { return ""; }
    }
    private void showAppLock() {
        Executor executor = ContextCompat.getMainExecutor(this);
        BiometricManager bm = BiometricManager.from(this);
        if (bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK | BiometricManager.Authenticators.DEVICE_CREDENTIAL)
                == BiometricManager.BIOMETRIC_SUCCESS) {
            BiometricPrompt prompt = new BiometricPrompt(this, executor, new BiometricPrompt.AuthenticationCallback() {
                @Override public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result) { unlocked=true; }
                @Override public void onAuthenticationError(int code, CharSequence msg) { showPinDialog(); }
            });
            BiometricPrompt.PromptInfo info = new BiometricPrompt.PromptInfo.Builder()
                .setTitle("Unlock MS Browser").setSubtitle("Verify to continue")
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK | BiometricManager.Authenticators.DEVICE_CREDENTIAL).build();
            prompt.authenticate(info);
        } else showPinDialog();
    }
    private void showPinDialog() {
        EditText pin=new EditText(this); pin.setInputType( android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD );
        new AlertDialog.Builder(this).setTitle("Enter browser PIN").setView(pin).setCancelable(false)
          .setPositiveButton("Unlock",(d,w)->{
              if(hash(pin.getText().toString()).equals(prefs.getString("pin_hash",""))) unlocked=true;
              else { Toast.makeText(this,"Incorrect PIN",0).show(); showPinDialog(); }
          }).show();
    }
    @Override public void onBackPressed() {
        if (web != null && web.canGoBack()) web.goBack(); else super.onBackPressed();
    }
}
