package com.silas.xingji;

import android.animation.ValueAnimator;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.preference.PreferenceManager;

import com.baidu.lbsapi.auth.LBSAuthManager;
import com.silas.xingji.utils.GoUtils;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;

public class WelcomeActivity extends AppCompatActivity {
    public static final String EXTRA_EDIT_KEY = "edit_baidu_key";
    private static final String BAIDU_CONSOLE_URL = "https://lbsyun.baidu.com/apiconsole/key#/home";
    private static final String BAIDU_PRIVACY_URL = "https://lbsyun.baidu.com/index.php?title=openprivacy";
    private static final long AUTH_TIMEOUT_MS = 20000;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private AlertDialog keyDialog;
    private Button startButton;
    private Button verifyButton;
    private TextView keyStatus;
    private int attempt;
    private boolean waiting;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_welcome);
        PreferenceManager.setDefaultValues(this, R.xml.preferences_main, false);
        startButton = findViewById(R.id.startButton);
        startButton.setOnClickListener(view -> openSetup());
        if (savedInstanceState == null) {
            animateWelcome();
        }
        if (GoApplication.hasMapConsent(this)) {
            String key = GoApplication.getSavedBaiduAk(this);
            if (getIntent().getBooleanExtra(EXTRA_EDIT_KEY, false) || key.isEmpty()) {
                showKeySetup();
            } else if (GoApplication.isMapReady(key)) {
                enterMap();
            } else {
                verifyKey(key);
            }
        }
    }

    private void animateWelcome() {
        if (!ValueAnimator.areAnimatorsEnabled()) {
            return;
        }
        View brand = findViewById(R.id.welcome_brand);
        View credit = findViewById(R.id.welcome_credit);
        brand.setAlpha(0f);
        brand.setScaleX(0.92f);
        brand.setScaleY(0.92f);
        credit.setAlpha(0f);
        brand.animate()
                .alpha(1f).scaleX(1f).scaleY(1f)
                .setInterpolator(new DecelerateInterpolator())
                .setDuration(480)
                .start();
        credit.animate().alpha(1f).setStartDelay(160).setDuration(320).start();
    }

    @Override
    protected void onDestroy() {
        attempt++;
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private void openSetup() {
        if (GoApplication.hasMapConsent(this)) {
            showKeySetup();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.map_privacy_title)
                .setMessage(R.string.map_privacy_message)
                .setNeutralButton(R.string.map_sdk_privacy, (dialog, which) -> openLink(BAIDU_PRIVACY_URL))
                .setNegativeButton(R.string.map_privacy_decline, null)
                .setPositiveButton(R.string.map_privacy_accept, (dialog, which) -> {
                    GoApplication.saveMapConsent(this);
                    showKeySetup();
                })
                .show();
    }

    private void showKeySetup() {
        if (keyDialog != null && keyDialog.isShowing()) {
            return;
        }
        View view = getLayoutInflater().inflate(R.layout.ak_setup_dialog, null);
        EditText keyInput = view.findViewById(R.id.et_baidu_ak);
        keyInput.setText(GoApplication.getSavedBaiduAk(this));
        keyInput.setSelection(keyInput.length());
        keyStatus = view.findViewById(R.id.ak_status);
        verifyButton = view.findViewById(R.id.btn_save_ak);
        view.findViewById(R.id.btn_copy_pkg).setOnClickListener(button ->
                copyText("package", getPackageName(), R.string.ak_package_copied));
        view.findViewById(R.id.btn_copy_sha1).setOnClickListener(button -> {
            try {
                copyText("sha1", getSigningSha1(), R.string.ak_sha1_copied);
            } catch (PackageManager.NameNotFoundException | NoSuchAlgorithmException | IllegalStateException error) {
                keyStatus.setText(R.string.ak_sha1_error);
            }
        });
        view.findViewById(R.id.btn_open_baidu).setOnClickListener(button -> openLink(BAIDU_CONSOLE_URL));
        verifyButton.setOnClickListener(button -> verifyKey(keyInput.getText().toString().trim()));
        keyDialog = new AlertDialog.Builder(this)
                .setView(view)
                .setNegativeButton(android.R.string.cancel, null)
                .create();
        keyDialog.setOnDismissListener(dialog -> {
            waiting = false;
            attempt++;
            resetStartButton();
        });
        keyDialog.show();
    }

    private void verifyKey(String key) {
        if (waiting) {
            return;
        }
        if (key.isEmpty()) {
            keyStatus.setText(R.string.ak_empty_error);
            return;
        }
        if (keyDialog != null && keyDialog.isShowing()) {
            keyStatus.setText(R.string.ak_checking);
            verifyButton.setEnabled(false);
        } else {
            startButton.setText(R.string.ak_checking);
        }
        startButton.setEnabled(false);
        waiting = true;
        int request = ++attempt;
        handler.postDelayed(() -> finishVerification(request, key, Integer.MIN_VALUE), AUTH_TIMEOUT_MS);
        try {
            LBSAuthManager auth = LBSAuthManager.getInstance(getApplicationContext());
            auth.setPrivacyMode(true);
            auth.setKey(key);
            auth.authenticate(true, "lbs_androidmapsdk", null,
                    (status, details) -> handler.post(() -> finishVerification(request, key, status)));
        } catch (RuntimeException error) {
            finishVerification(request, key, Integer.MIN_VALUE);
        }
    }

    private void finishVerification(int request, String key, int status) {
        if (request != attempt || !waiting || isFinishing() || isDestroyed()) {
            return;
        }
        if (status == LBSAuthManager.CODE_AUTHENTICATING) {
            return;
        }
        waiting = false;
        resetStartButton();
        if (status != LBSAuthManager.CODE_AUTHENTICATE_SUCC) {
            showKeySetup();
            verifyButton.setEnabled(true);
            if (status == Integer.MIN_VALUE || status == LBSAuthManager.CODE_NETWORK_FAILED
                    || status == LBSAuthManager.CODE_NETWORK_INVALID) {
                keyStatus.setText(R.string.ak_network_error);
            } else {
                keyStatus.setText(getString(R.string.ak_verify_error, status));
            }
            return;
        }
        if (!GoApplication.initBaiduSdkWithAk(this, key)) {
            showKeySetup();
            verifyButton.setEnabled(true);
            keyStatus.setText(R.string.ak_sdk_error);
            return;
        }
        GoApplication.saveBaiduAk(this, key);
        if (keyDialog != null && keyDialog.isShowing()) {
            keyDialog.dismiss();
        }
        enterMap();
    }

    private void resetStartButton() {
        startButton.setText(R.string.welcome_btn_txt);
        startButton.setEnabled(true);
    }

    @SuppressWarnings("deprecation")
    private String getSigningSha1() throws PackageManager.NameNotFoundException, NoSuchAlgorithmException {
        Signature[] signers;
        if (Build.VERSION.SDK_INT >= 28) {
            PackageInfo info = getPackageManager().getPackageInfo(getPackageName(),
                    PackageManager.GET_SIGNING_CERTIFICATES);
            signers = info.signingInfo == null ? null : info.signingInfo.getApkContentsSigners();
        } else {
            signers = getPackageManager().getPackageInfo(getPackageName(), PackageManager.GET_SIGNATURES).signatures;
        }
        if (signers == null || signers.length == 0) {
            throw new IllegalStateException("No APK signing certificate");
        }
        byte[] digest = MessageDigest.getInstance("SHA-1").digest(signers[0].toByteArray());
        StringBuilder result = new StringBuilder();
        for (byte part : digest) {
            if (result.length() > 0) {
                result.append(':');
            }
            result.append(String.format(Locale.ROOT, "%02X", part & 0xff));
        }
        return result.toString();
    }

    private void copyText(String label, String value, int message) {
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard != null) {
            clipboard.setPrimaryClip(ClipData.newPlainText(label, value));
            GoUtils.DisplayToast(this, getString(message));
        }
    }

    private void openLink(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException error) {
            GoUtils.DisplayToast(this, getString(R.string.ak_browser_unavailable));
        }
    }

    private void enterMap() {
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }
}
