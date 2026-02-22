package com.krishigyan.LeadManagement.ui.profile;

import android.content.Context;
import android.content.Intent;
import android.text.TextUtils;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.krishigyan.LeadManagement.BuildConfig;
import com.krishigyan.LeadManagement.R;
import com.krishigyan.LeadManagement.ui.auth.AuthActivity;
import com.krishigyan.LeadManagement.ui.common.BaseFragment;
import com.krishigyan.LeadManagement.utils.DateUtils;
import com.krishigyan.LeadManagement.utils.SyncManager;
import com.krishigyan.LeadManagement.utils.UserSession;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.FirebaseAuth;

public class ProfileFragment extends BaseFragment {

    private TextView nameValueText;
    private TextView phoneValueText;
    private TextView roleValueText;
    private TextView lastSyncValueText;
    private TextView appVersionValueText;
    private MaterialButton signOutButton;

    @Override
    protected int getLayoutResId() {
        return R.layout.fragment_profile;
    }

    @Override
    protected int getTitleResId() {
        return R.string.title_profile;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable android.os.Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        bindViews(view);
        bindProfileData();
        bindActions();
    }

    private void bindViews(@NonNull View root) {
        nameValueText = root.findViewById(R.id.tv_profile_name_value);
        phoneValueText = root.findViewById(R.id.tv_profile_phone_value);
        roleValueText = root.findViewById(R.id.tv_profile_role_value);
        lastSyncValueText = root.findViewById(R.id.tv_profile_last_sync_value);
        appVersionValueText = root.findViewById(R.id.tv_profile_app_version_value);
        signOutButton = root.findViewById(R.id.btn_profile_sign_out);
    }

    private void bindProfileData() {
        nameValueText.setText(orDash(UserSession.getCurrentUserName()));
        phoneValueText.setText(orDash(UserSession.getCurrentUserPhone()));
        roleValueText.setText(orDash(UserSession.getCurrentUserRole()));

        long lastSyncAt = new SyncManager(requireContext().getApplicationContext()).getLastSyncAt();
        if (lastSyncAt > 0L) {
            lastSyncValueText.setText(DateUtils.formatTimestamp(lastSyncAt));
        } else {
            lastSyncValueText.setText(getString(R.string.dashboard_sync_never));
        }

        appVersionValueText.setText(orDash(BuildConfig.VERSION_NAME));
    }

    private void bindActions() {
        signOutButton.setText(R.string.label_sign_out);
        signOutButton.setOnClickListener(v -> showSignOutConfirmDialog());
    }

    private void showSignOutConfirmDialog() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.dialog_sign_out_title)
                .setMessage(R.string.dialog_sign_out_message)
                .setNegativeButton(R.string.label_cancel, (dialog, which) -> dialog.dismiss())
                .setPositiveButton(R.string.label_sign_out, (dialog, which) -> performSignOut())
                .show();
    }

    private void performSignOut() {
        FirebaseAuth.getInstance().signOut();
        Context appContext = requireContext().getApplicationContext();
        UserSession.clear(appContext);

        Intent intent = new Intent(requireContext(), AuthActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        requireActivity().finish();
    }

    @NonNull
    private String orDash(@Nullable String value) {
        if (TextUtils.isEmpty(value)) {
            return getString(R.string.profile_value_dash);
        }
        return value.trim();
    }
}
