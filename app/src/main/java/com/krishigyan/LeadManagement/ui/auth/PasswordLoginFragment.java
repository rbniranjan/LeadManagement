package com.krishigyan.LeadManagement.ui.auth;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.krishigyan.LeadManagement.R;
import com.krishigyan.LeadManagement.utils.PhoneEmailMapper;
import com.krishigyan.LeadManagement.utils.UserRoles;
import com.krishigyan.LeadManagement.utils.UserSession;
import com.google.android.gms.tasks.Task;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class PasswordLoginFragment extends Fragment implements AuthActivity.ToolbarConfig {

    private static final String COLLECTION_USERS = "users";
    private static final String COLLECTION_AUTH_LINKS = "authLinks";

    private TextInputLayout phoneLayout;
    private TextInputLayout passwordLayout;
    private TextInputEditText phoneInput;
    private TextInputEditText passwordInput;
    private MaterialButton loginButton;
    private MaterialButton forgotPasswordButton;
    private ProgressBar loginProgress;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_password_login, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        phoneLayout = view.findViewById(R.id.til_phone);
        passwordLayout = view.findViewById(R.id.til_password);
        phoneInput = view.findViewById(R.id.et_phone);
        passwordInput = view.findViewById(R.id.et_password);
        loginButton = view.findViewById(R.id.btn_login);
        forgotPasswordButton = view.findViewById(R.id.btn_forgot_password);
        loginProgress = view.findViewById(R.id.progress_login);

        loginButton.setOnClickListener(v -> onLoginClicked());
        forgotPasswordButton.setOnClickListener(v ->
                Toast.makeText(requireContext(), R.string.message_forgot_password_placeholder, Toast.LENGTH_SHORT)
                        .show());
    }

    @Override
    public int getToolbarTitleRes() {
        return R.string.title_login;
    }

    @Override
    public boolean showBackArrow() {
        return false;
    }

    private void onLoginClicked() {
        clearErrors();

        String rawPhone = textOf(phoneInput);
        String password = textOf(passwordInput);
        PhoneEmailMapper.EmailVariants emailVariants =
                PhoneEmailMapper.buildEmailVariants(rawPhone);

        boolean hasError = false;
        if (emailVariants == null) {
            phoneLayout.setError(getString(R.string.message_validation_phone_invalid));
            hasError = true;
        }
        if (TextUtils.isEmpty(password)) {
            passwordLayout.setError(getString(R.string.message_validation_password_required));
            hasError = true;
        }
        if (hasError) {
            return;
        }

        if (!isFirebaseConfigured()) {
            showBlockingErrorDialog(getString(R.string.message_auth_not_configured));
            return;
        }

        setLoading(true);
        List<String> candidateEmails = buildLoginEmails(emailVariants);
        trySignIn(candidateEmails, 0, password, emailVariants.getNormalizedPhone(), null);
    }

    private void trySignIn(@NonNull List<String> candidateEmails,
                           int index,
                           @NonNull String password,
                           @NonNull String normalizedInputPhone,
                           @Nullable Exception lastException) {
        if (index >= candidateEmails.size()) {
            handleSignInFailure(lastException);
            return;
        }
        String email = candidateEmails.get(index);
        FirebaseAuth.getInstance()
                .signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful()) {
                        trySignIn(
                                candidateEmails,
                                index + 1,
                                password,
                                normalizedInputPhone,
                                task.getException()
                        );
                        return;
                    }

                    FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
                    if (currentUser == null || TextUtils.isEmpty(currentUser.getUid())) {
                        setLoading(false);
                        Toast.makeText(requireContext(), R.string.message_auth_generic_error, Toast.LENGTH_SHORT)
                                .show();
                        return;
                    }

                    fetchProfileAfterLogin(currentUser.getUid(), normalizedInputPhone);
                });
    }

    @NonNull
    private List<String> buildLoginEmails(@NonNull PhoneEmailMapper.EmailVariants emailVariants) {
        Set<String> orderedEmails = new LinkedHashSet<>();
        orderedEmails.add(emailVariants.getPrimaryEmail());
        if (!TextUtils.isEmpty(emailVariants.getFallbackEmail())) {
            orderedEmails.add(emailVariants.getFallbackEmail());
        }
        return new ArrayList<>(orderedEmails);
    }

    private void fetchProfileAfterLogin(@NonNull String firebaseUid, @NonNull String normalizedInputPhone) {
        FirebaseFirestore.getInstance()
                .collection(COLLECTION_AUTH_LINKS)
                .document(firebaseUid)
                .get()
                .addOnCompleteListener(task -> handleAuthLinkResult(task, firebaseUid, normalizedInputPhone));
    }

    private void handleAuthLinkResult(@NonNull Task<DocumentSnapshot> task,
                                      @NonNull String firebaseUid,
                                      @NonNull String normalizedInputPhone) {
        if (!task.isSuccessful()) {
            fetchUserByFirebaseUidDocument(firebaseUid, normalizedInputPhone, task.getException());
            return;
        }
        DocumentSnapshot authLinkDoc = task.getResult();
        if (authLinkDoc != null && authLinkDoc.exists()) {
            String mappedAppUserId = defaultString(
                    authLinkDoc.getString("appUserId"),
                    authLinkDoc.getString("userId")
            );
            if (!TextUtils.isEmpty(mappedAppUserId)) {
                fetchUserByAppUserId(mappedAppUserId, firebaseUid, normalizedInputPhone);
                return;
            }
        }
        fetchUserByFirebaseUidDocument(firebaseUid, normalizedInputPhone, null);
    }

    private void fetchUserByAppUserId(@NonNull String appUserId,
                                      @NonNull String firebaseUid,
                                      @NonNull String normalizedInputPhone) {
        FirebaseFirestore.getInstance()
                .collection(COLLECTION_USERS)
                .document(appUserId)
                .get()
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful()) {
                        handleProfileError(task.getException());
                        return;
                    }
                    DocumentSnapshot userDoc = task.getResult();
                    if (userDoc == null || !userDoc.exists()) {
                        fetchUserByFirebaseUidDocument(firebaseUid, normalizedInputPhone, null);
                        return;
                    }
                    completeLoginFromUserDoc(userDoc, firebaseUid, normalizedInputPhone);
                });
    }

    private void fetchUserByFirebaseUidDocument(@NonNull String firebaseUid,
                                                @NonNull String normalizedInputPhone,
                                                @Nullable Exception fallbackError) {
        FirebaseFirestore.getInstance()
                .collection(COLLECTION_USERS)
                .document(firebaseUid)
                .get()
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful()) {
                        handleProfileError(task.getException() != null ? task.getException() : fallbackError);
                        return;
                    }
                    DocumentSnapshot userDoc = task.getResult();
                    if (userDoc == null || !userDoc.exists()) {
                        handleMissingAccount();
                        return;
                    }
                    completeLoginFromUserDoc(userDoc, firebaseUid, normalizedInputPhone);
                });
    }

    private void handleUserDocumentResult(@NonNull Task<DocumentSnapshot> task,
                                          @NonNull String firebaseUid,
                                          @NonNull String normalizedInputPhone) {
        if (!task.isSuccessful()) {
            handleProfileError(task.getException());
            return;
        }
        DocumentSnapshot userDoc = task.getResult();
        if (userDoc == null || !userDoc.exists()) {
            handleMissingAccount();
            return;
        }
        completeLoginFromUserDoc(userDoc, firebaseUid, normalizedInputPhone);
    }

    private void completeLoginFromUserDoc(@NonNull DocumentSnapshot userDoc,
                                          @NonNull String firebaseUid,
                                          @NonNull String normalizedInputPhone) {
        if (!isAccountActive(userDoc)) {
            handleMissingAccount();
            return;
        }

        String userId = defaultString(userDoc.getString("userId"), userDoc.getId());
        if (TextUtils.isEmpty(userId)) {
            handleMissingAccount();
            return;
        }

        String role = defaultString(userDoc.getString("role"));
        if (!isKnownRole(role)) {
            role = UserRoles.SCHOOL_STAFF;
        }

        String name = defaultString(userDoc.getString("name"));
        String storedPhone = defaultString(
                userDoc.getString("phoneE164"),
                userDoc.getString("phone")
        );
        PhoneEmailMapper.EmailVariants storedPhoneVariants =
                PhoneEmailMapper.buildEmailVariants(storedPhone);
        String resolvedPhone = storedPhoneVariants == null
                ? normalizedInputPhone
                : storedPhoneVariants.getNormalizedPhone();

        UserSession.saveLogin(
                requireContext().getApplicationContext(),
                firebaseUid,
                userId,
                role,
                name,
                resolvedPhone
        );

        setLoading(false);
        if (getActivity() instanceof AuthActivity) {
            ((AuthActivity) getActivity()).openMainAndFinish();
        }
    }

    private void handleMissingAccount() {
        setLoading(false);
        FirebaseAuth.getInstance().signOut();
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.dialog_account_missing_title)
                .setMessage(R.string.dialog_account_missing_message)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> dialog.dismiss())
                .show();
    }

    private void handleProfileError(@Nullable Exception exception) {
        setLoading(false);
        FirebaseAuth.getInstance().signOut();
        if (exception != null && isPermissionDenied(exception)) {
            showBlockingErrorDialog(getString(R.string.message_login_profile_lookup_denied));
            return;
        }
        Toast.makeText(
                requireContext(),
                fallbackMessage(exception == null ? null : exception.getMessage()),
                Toast.LENGTH_SHORT
        ).show();
    }

    private void handleSignInFailure(@Nullable Exception exception) {
        setLoading(false);
        if (isAuthFailure(exception)) {
            Toast.makeText(
                    requireContext(),
                    R.string.message_auth_invalid_phone_password,
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }
        Toast.makeText(
                requireContext(),
                fallbackMessage(exception == null ? null : exception.getMessage()),
                Toast.LENGTH_SHORT
        ).show();
    }

    private boolean isAuthFailure(@Nullable Exception exception) {
        return exception instanceof FirebaseAuthException;
    }

    private void setLoading(boolean loading) {
        loginButton.setEnabled(!loading);
        forgotPasswordButton.setEnabled(!loading);
        loginProgress.setVisibility(loading ? View.VISIBLE : View.GONE);
    }

    private void clearErrors() {
        phoneLayout.setError(null);
        passwordLayout.setError(null);
    }

    private boolean isFirebaseConfigured() {
        if (!FirebaseApp.getApps(requireContext().getApplicationContext()).isEmpty()) {
            return true;
        }
        FirebaseApp initialized = FirebaseApp.initializeApp(requireContext().getApplicationContext());
        if (initialized != null) {
            return true;
        }
        int googleAppIdRes = requireContext().getResources().getIdentifier(
                "google_app_id",
                "string",
                requireContext().getPackageName()
        );
        if (googleAppIdRes == 0) {
            return false;
        }
        String googleAppId = requireContext().getString(googleAppIdRes);
        return !TextUtils.isEmpty(googleAppId);
    }

    private boolean isPermissionDenied(@NonNull Exception exception) {
        if (exception instanceof FirebaseFirestoreException) {
            FirebaseFirestoreException firestoreException = (FirebaseFirestoreException) exception;
            return firestoreException.getCode() == FirebaseFirestoreException.Code.PERMISSION_DENIED;
        }
        String message = exception.getMessage();
        return message != null && message.toLowerCase().contains("permission_denied");
    }

    private boolean isAccountActive(@NonNull DocumentSnapshot snapshot) {
        Boolean active = snapshot.getBoolean("isActive");
        Boolean deleted = snapshot.getBoolean("isDeleted");
        return (active == null || active) && !Boolean.TRUE.equals(deleted);
    }

    private boolean isKnownRole(@Nullable String role) {
        return UserRoles.ADMIN.equals(role)
                || UserRoles.SCHOOL_STAFF.equals(role)
                || UserRoles.FIELD_STAFF.equals(role);
    }

    private void showBlockingErrorDialog(@NonNull String message) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.title_login)
                .setMessage(message)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> dialog.dismiss())
                .show();
    }

    @NonNull
    private String fallbackMessage(@Nullable String message) {
        return TextUtils.isEmpty(message)
                ? getString(R.string.message_auth_generic_error)
                : message;
    }

    @NonNull
    private String defaultString(@Nullable String primary) {
        return primary == null ? "" : primary.trim();
    }

    @NonNull
    private String defaultString(@Nullable String primary, @Nullable String fallback) {
        String value = defaultString(primary);
        return TextUtils.isEmpty(value) ? defaultString(fallback) : value;
    }

    @NonNull
    private String textOf(@NonNull TextInputEditText inputEditText) {
        return inputEditText.getText() == null
                ? ""
                : inputEditText.getText().toString().trim();
    }
}
