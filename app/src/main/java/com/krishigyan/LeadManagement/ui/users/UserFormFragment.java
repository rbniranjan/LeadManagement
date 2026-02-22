package com.krishigyan.LeadManagement.ui.users;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.SwitchCompat;
import androidx.lifecycle.ViewModelProvider;

import com.krishigyan.LeadManagement.MainActivity;
import com.krishigyan.LeadManagement.R;
import com.krishigyan.LeadManagement.data.local.entity.UserEntity;
import com.krishigyan.LeadManagement.ui.common.BaseFragment;
import com.krishigyan.LeadManagement.utils.PhoneAuthMapper;
import com.krishigyan.LeadManagement.utils.UserRoles;
import com.krishigyan.LeadManagement.utils.UserSession;
import com.krishigyan.LeadManagement.utils.ValidationUtils;
import com.krishigyan.LeadManagement.viewmodel.CreateEditUserMode;
import com.krishigyan.LeadManagement.viewmodel.UserFormViewModel;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

public class UserFormFragment extends BaseFragment {

    private static final String ARG_MODE = "arg_mode";
    private static final String ARG_USER_ID = "arg_user_id";
    private String mode = CreateEditUserMode.CREATE;
    @Nullable
    private String userIdArg;
    @Nullable
    private UserEntity existingUser;
    private boolean accessRedirected;

    private UserFormViewModel userFormViewModel;

    private TextInputLayout fullNameLayout;
    private TextInputLayout phoneLayout;
    private TextInputLayout roleLayout;
    private TextInputLayout passwordLayout;
    private TextInputLayout confirmPasswordLayout;
    private TextInputEditText fullNameInput;
    private TextInputEditText phoneInput;
    private TextInputEditText passwordInput;
    private TextInputEditText confirmPasswordInput;
    private AutoCompleteTextView roleDropdown;
    private SwitchCompat activeSwitch;
    private MaterialButton cancelButton;
    private MaterialButton saveButton;
    private View loadingView;
    private TextView loadingMessageText;
    private boolean isSaving;

    public static UserFormFragment newCreateInstance() {
        Bundle args = new Bundle();
        args.putString(ARG_MODE, CreateEditUserMode.CREATE);
        UserFormFragment fragment = new UserFormFragment();
        fragment.setArguments(args);
        return fragment;
    }

    public static UserFormFragment newEditInstance(@NonNull String userId) {
        Bundle args = new Bundle();
        args.putString(ARG_MODE, CreateEditUserMode.EDIT);
        args.putString(ARG_USER_ID, userId);
        UserFormFragment fragment = new UserFormFragment();
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            String parsedMode = getArguments().getString(ARG_MODE, CreateEditUserMode.CREATE);
            mode = CreateEditUserMode.EDIT.equals(parsedMode)
                    ? CreateEditUserMode.EDIT
                    : CreateEditUserMode.CREATE;
            userIdArg = getArguments().getString(ARG_USER_ID);
        }
    }

    @Override
    protected int getLayoutResId() {
        return R.layout.fragment_user_form;
    }

    @Override
    protected int getTitleResId() {
        return CreateEditUserMode.EDIT.equals(mode)
                ? R.string.title_edit_user
                : R.string.title_add_user;
    }

    @Override
    protected boolean isTopLevelScreen() {
        return false;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        if (!enforceAdminAccess()) {
            return;
        }

        userFormViewModel = new ViewModelProvider(this).get(UserFormViewModel.class);
        bindViews(view);
        setupModeUi();
        setupRoleDropdown();
        setupActions(view);
        observeSavingState();
        observeEvents();

        if (CreateEditUserMode.EDIT.equals(mode)) {
            loadExistingUser();
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        enforceAdminAccess();
    }

    private void bindViews(@NonNull View root) {
        fullNameLayout = root.findViewById(R.id.til_user_full_name);
        phoneLayout = root.findViewById(R.id.til_user_phone);
        roleLayout = root.findViewById(R.id.til_user_role);
        passwordLayout = root.findViewById(R.id.til_user_password);
        confirmPasswordLayout = root.findViewById(R.id.til_user_confirm_password);
        fullNameInput = root.findViewById(R.id.et_user_full_name);
        phoneInput = root.findViewById(R.id.et_user_phone);
        passwordInput = root.findViewById(R.id.et_user_password);
        confirmPasswordInput = root.findViewById(R.id.et_user_confirm_password);
        roleDropdown = root.findViewById(R.id.actv_user_role);
        activeSwitch = root.findViewById(R.id.switch_user_active);
        loadingView = root.findViewById(R.id.progress_user_form);
        loadingMessageText = root.findViewById(R.id.tv_loading_message);
    }

    private void setupModeUi() {
        boolean isCreateMode = CreateEditUserMode.CREATE.equals(mode);
        int visibility = isCreateMode ? View.VISIBLE : View.GONE;
        passwordLayout.setVisibility(visibility);
        confirmPasswordLayout.setVisibility(visibility);
        if (!isCreateMode) {
            passwordInput.setText(null);
            confirmPasswordInput.setText(null);
        }
    }

    private void setupRoleDropdown() {
        ArrayAdapter<CharSequence> roleAdapter = ArrayAdapter.createFromResource(
                requireContext(),
                R.array.user_role_options,
                android.R.layout.simple_list_item_1
        );
        roleDropdown.setAdapter(roleAdapter);
        roleDropdown.setText(getResources().getStringArray(R.array.user_role_options)[0], false);
    }

    private void setupActions(@NonNull View root) {
        cancelButton = root.findViewById(R.id.btn_user_cancel);
        saveButton = root.findViewById(R.id.btn_user_save);
        if (loadingMessageText != null) {
            loadingMessageText.setText(R.string.loading_saving);
        }
        renderSaving(false);
        cancelButton.setOnClickListener(v ->
                requireActivity().getOnBackPressedDispatcher().onBackPressed());
        saveButton.setOnClickListener(v -> onSaveClicked());
    }

    private void observeSavingState() {
        userFormViewModel.getSaving().observe(getViewLifecycleOwner(), this::renderSaving);
    }

    private void observeEvents() {
        userFormViewModel.getSaveEvent().observe(getViewLifecycleOwner(), saveEvent -> {
            if (saveEvent == null) {
                return;
            }
            if (saveEvent.getType() == UserFormViewModel.SaveEvent.TYPE_PHONE_EXISTS) {
                phoneLayout.setError(getString(R.string.message_user_phone_exists));
                showUserExistsDialog();
            } else if (saveEvent.getType() == UserFormViewModel.SaveEvent.TYPE_SAVED) {
                Toast.makeText(requireContext(), R.string.message_user_saved, Toast.LENGTH_SHORT).show();
                requireActivity().getOnBackPressedDispatcher().onBackPressed();
            } else {
                String message = saveEvent.getMessage();
                Toast.makeText(
                        requireContext(),
                        TextUtils.isEmpty(message)
                                ? getString(R.string.message_user_action_failed)
                                : message,
                        Toast.LENGTH_SHORT
                ).show();
            }
            userFormViewModel.clearSaveEvent();
        });
    }

    private void loadExistingUser() {
        if (TextUtils.isEmpty(userIdArg)) {
            Toast.makeText(requireContext(), R.string.message_user_action_failed, Toast.LENGTH_SHORT).show();
            return;
        }
        userFormViewModel.loadUser(userIdArg).observe(getViewLifecycleOwner(), userEntity -> {
            if (userEntity == null) {
                return;
            }
            existingUser = userEntity;
            fullNameInput.setText(userEntity.getName());
            phoneInput.setText(userEntity.getPhone());
            roleDropdown.setText(userEntity.getRole(), false);
            activeSwitch.setChecked(userEntity.isActive());
        });
    }

    private void onSaveClicked() {
        if (isSaving) {
            return;
        }
        clearErrors();

        String fullName = textOf(fullNameInput);
        String phone = textOf(phoneInput);
        String role = roleDropdown.getText() == null
                ? ""
                : roleDropdown.getText().toString().trim();
        String password = textOf(passwordInput);
        String confirmPassword = textOf(confirmPasswordInput);
        boolean isActive = activeSwitch.isChecked();
        boolean isCreateMode = CreateEditUserMode.CREATE.equals(mode);

        boolean hasError = false;
        if (TextUtils.isEmpty(fullName)) {
            fullNameLayout.setError(getString(R.string.message_validation_required));
            hasError = true;
        } else if (ValidationUtils.exceedsMaxLength(fullName, ValidationUtils.MAX_SHORT_TEXT)) {
            fullNameLayout.setError(getString(
                    R.string.message_validation_max_length,
                    ValidationUtils.MAX_SHORT_TEXT
            ));
            hasError = true;
        }
        String normalizedPhone = PhoneAuthMapper.normalizePhone(phone);
        if (TextUtils.isEmpty(phone)) {
            phoneLayout.setError(getString(R.string.message_validation_required));
            hasError = true;
        } else if (TextUtils.isEmpty(normalizedPhone)) {
            phoneLayout.setError(getString(R.string.message_validation_phone_invalid));
            hasError = true;
        }
        if (TextUtils.isEmpty(role)) {
            roleLayout.setError(getString(R.string.message_validation_required));
            hasError = true;
        }
        if (isCreateMode) {
            if (TextUtils.isEmpty(password)) {
                passwordLayout.setError(getString(R.string.message_validation_password_required));
                hasError = true;
            } else if (password.length() < 6) {
                passwordLayout.setError(getString(R.string.message_validation_password_min_length));
                hasError = true;
            }
            if (TextUtils.isEmpty(confirmPassword)) {
                confirmPasswordLayout.setError(getString(R.string.message_validation_password_confirm_required));
                hasError = true;
            } else if (!TextUtils.equals(password, confirmPassword)) {
                confirmPasswordLayout.setError(getString(R.string.message_validation_password_mismatch));
                hasError = true;
            }
        }
        if (hasError) {
            return;
        }

        userFormViewModel.saveUser(
                mode,
                existingUser,
                fullName,
                normalizedPhone == null ? phone : normalizedPhone,
                role,
                isActive,
                password,
                confirmPassword
        );
    }

    private void renderSaving(@Nullable Boolean saving) {
        isSaving = Boolean.TRUE.equals(saving);
        if (loadingView != null) {
            loadingView.setVisibility(isSaving ? View.VISIBLE : View.GONE);
        }
        if (saveButton != null) {
            saveButton.setEnabled(!isSaving);
        }
        if (cancelButton != null) {
            cancelButton.setEnabled(!isSaving);
        }
    }

    private void clearErrors() {
        fullNameLayout.setError(null);
        phoneLayout.setError(null);
        roleLayout.setError(null);
        if (passwordLayout != null) {
            passwordLayout.setError(null);
        }
        if (confirmPasswordLayout != null) {
            confirmPasswordLayout.setError(null);
        }
    }

    @NonNull
    private String textOf(@Nullable TextInputEditText textInputEditText) {
        if (textInputEditText == null) {
            return "";
        }
        return textInputEditText.getText() == null
                ? ""
                : textInputEditText.getText().toString().trim();
    }

    private void showUserExistsDialog() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.dialog_user_exists_title)
                .setMessage(R.string.dialog_user_exists_message)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> dialog.dismiss())
                .show();
    }

    private boolean enforceAdminAccess() {
        if (accessRedirected || UserRoles.ADMIN.equals(UserSession.getCurrentUserRole())) {
            return true;
        }
        accessRedirected = true;
        if (isAdded()) {
            Toast.makeText(requireContext(), R.string.message_access_denied, Toast.LENGTH_SHORT).show();
        }
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).navigateToTopLevelScreen(R.id.nav_dashboard);
        }
        return false;
    }
}
