package com.krishigyan.LeadManagement.ui.auth;

import android.content.Intent;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.splashscreen.SplashScreen;
import androidx.fragment.app.Fragment;

import com.krishigyan.LeadManagement.MainActivity;
import com.krishigyan.LeadManagement.R;
import com.krishigyan.LeadManagement.utils.FirebaseEmulatorConfigurator;
import com.krishigyan.LeadManagement.utils.UserSession;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;

public class AuthActivity extends AppCompatActivity {

    private MaterialToolbar toolbar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        SplashScreen.installSplashScreen(this);
        super.onCreate(savedInstanceState);
        FirebaseEmulatorConfigurator.configureIfEnabled(getApplicationContext());
        UserSession.initialize(getApplicationContext());
        if (isSessionReadyForMain()) {
            openMainAndFinish();
            return;
        }

        setContentView(R.layout.activity_auth);
        toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        toolbar.setNavigationOnClickListener(v ->
                getOnBackPressedDispatcher().onBackPressed());
        getSupportFragmentManager().addOnBackStackChangedListener(this::updateToolbarForCurrentScreen);

        if (savedInstanceState == null) {
            showPhoneLoginScreen();
        } else {
            updateToolbarForCurrentScreen();
        }
    }

    public void showPhoneLoginScreen() {
        getSupportFragmentManager().popBackStackImmediate();
        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.auth_fragment_container, new PasswordLoginFragment())
                .commit();
        setToolbarState(R.string.title_login, false);
    }

    public void showOtpScreen(@NonNull String verificationId,
                              @NonNull String phoneE164,
                              @NonNull String userDocId) {
        getSupportFragmentManager()
                .beginTransaction()
                .replace(
                        R.id.auth_fragment_container,
                        OtpVerifyFragment.newInstance(verificationId, phoneE164, userDocId)
                )
                .addToBackStack(OtpVerifyFragment.class.getSimpleName())
                .commit();
        setToolbarState(R.string.title_verify_otp, true);
    }

    public void openMainAndFinish() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void updateToolbarForCurrentScreen() {
        Fragment fragment = getSupportFragmentManager().findFragmentById(R.id.auth_fragment_container);
        if (fragment instanceof ToolbarConfig) {
            ToolbarConfig config = (ToolbarConfig) fragment;
            setToolbarState(config.getToolbarTitleRes(), config.showBackArrow());
            return;
        }
        boolean showBack = getSupportFragmentManager().getBackStackEntryCount() > 0;
        setToolbarState(showBack ? R.string.title_verify_otp : R.string.title_login, showBack);
    }

    private void setToolbarState(@StringRes int titleRes, boolean showBackArrow) {
        if (toolbar == null) {
            return;
        }
        toolbar.setTitle(titleRes);
        if (showBackArrow) {
            toolbar.setNavigationIcon(R.drawable.ic_arrow_back_24);
            toolbar.setNavigationContentDescription(R.string.navigation_back);
        } else {
            toolbar.setNavigationIcon(null);
        }
    }

    private boolean isSessionReadyForMain() {
        if (!UserSession.isLoggedIn()) {
            return false;
        }

        if (FirebaseApp.getApps(this).isEmpty()) {
            return true;
        }
        FirebaseAuth firebaseAuth = FirebaseAuth.getInstance();
        if (firebaseAuth.getCurrentUser() != null) {
            return true;
        }

        UserSession.clear(this);
        return false;
    }

    public interface ToolbarConfig {
        @StringRes
        int getToolbarTitleRes();

        boolean showBackArrow();
    }
}
