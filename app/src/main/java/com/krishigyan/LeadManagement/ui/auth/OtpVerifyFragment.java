package com.krishigyan.LeadManagement.ui.auth;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.krishigyan.LeadManagement.R;
import com.krishigyan.LeadManagement.utils.FirebaseLog;
import com.krishigyan.LeadManagement.utils.PhoneUtils;
import com.krishigyan.LeadManagement.utils.UserRoles;
import com.krishigyan.LeadManagement.utils.UserSession;
import com.google.android.gms.tasks.Task;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.PhoneAuthCredential;
import com.google.firebase.auth.PhoneAuthOptions;
import com.google.firebase.auth.PhoneAuthProvider;
import com.google.firebase.auth.PhoneAuthProvider.OnVerificationStateChangedCallbacks;
import com.google.firebase.FirebaseException;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.SetOptions;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

public class OtpVerifyFragment extends Fragment implements AuthActivity.ToolbarConfig {

    private static final String ARG_VERIFICATION_ID = "arg_verification_id";
    private static final String ARG_PHONE_E164 = "arg_phone_e164";
    private static final String ARG_USER_DOC_ID = "arg_user_doc_id";
    private static final String COLLECTION_USERS = "users";
    private static final String COLLECTION_AUTH_LINKS = "authLinks";

    private String verificationId = "";
    private String phoneE164 = "";
    private String userDocumentId = "";

    private TextInputLayout otpLayout;
    private TextInputEditText otpInput;
    private MaterialButton verifyButton;
    private MaterialButton resendButton;
    private ProgressBar verifyProgress;
    private TextView otpSubtitle;

    public static OtpVerifyFragment newInstance(@NonNull String verificationId,
                                                @NonNull String phoneE164,
                                                @NonNull String userDocumentId) {
        Bundle args = new Bundle();
        args.putString(ARG_VERIFICATION_ID, verificationId);
        args.putString(ARG_PHONE_E164, phoneE164);
        args.putString(ARG_USER_DOC_ID, userDocumentId);

        OtpVerifyFragment fragment = new OtpVerifyFragment();
        fragment.setArguments(args);
        return fragment;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_otp_verify, container, false);
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            verificationId = defaultString(getArguments().getString(ARG_VERIFICATION_ID));
            phoneE164 = defaultString(getArguments().getString(ARG_PHONE_E164));
            userDocumentId = defaultString(getArguments().getString(ARG_USER_DOC_ID));
        }
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        otpLayout = view.findViewById(R.id.til_otp);
        otpInput = view.findViewById(R.id.et_otp);
        verifyButton = view.findViewById(R.id.btn_verify_otp);
        resendButton = view.findViewById(R.id.btn_resend_otp);
        verifyProgress = view.findViewById(R.id.progress_verify_otp);
        otpSubtitle = view.findViewById(R.id.tv_otp_subtitle);

        if (!TextUtils.isEmpty(phoneE164)) {
            otpSubtitle.setText(getString(R.string.login_otp_subtitle_format, phoneE164));
        }

        verifyButton.setOnClickListener(v -> onVerifyClicked());
        resendButton.setOnClickListener(v -> onResendClicked());
    }

    @Override
    public int getToolbarTitleRes() {
        return R.string.title_verify_otp;
    }

    @Override
    public boolean showBackArrow() {
        return true;
    }

    private void onVerifyClicked() {
        otpLayout.setError(null);
        String code = textOf(otpInput);
        FirebaseLog.trigger(
                "OtpVerify.onVerifyClicked",
                "phone=" + FirebaseLog.maskPhone(phoneE164)
        );
        if (code.length() != 6 || !TextUtils.isDigitsOnly(code)) {
            otpLayout.setError(getString(R.string.message_otp_invalid));
            FirebaseLog.responseFailure("OtpVerify.validateCode", "Invalid OTP format", null);
            return;
        }
        if (TextUtils.isEmpty(verificationId)) {
            FirebaseLog.responseFailure("OtpVerify.validateCode", "Missing verificationId", null);
            Toast.makeText(requireContext(), R.string.message_otp_resend_required, Toast.LENGTH_SHORT).show();
            return;
        }
        if (!isFirebaseConfigured()) {
            FirebaseLog.responseFailure("OtpVerify.firebaseConfigured", "Firebase not configured", null);
            Toast.makeText(requireContext(), R.string.message_auth_not_configured, Toast.LENGTH_SHORT).show();
            return;
        }
        setLoading(true);
        FirebaseLog.request(
                "Auth.verifyOtp",
                "phone=" + FirebaseLog.maskPhone(phoneE164)
        );
        PhoneAuthCredential credential = PhoneAuthProvider.getCredential(verificationId, code);
        FirebaseAuth.getInstance()
                .signInWithCredential(credential)
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful()) {
                        FirebaseLog.responseFailure(
                                "Auth.verifyOtp",
                                "phone=" + FirebaseLog.maskPhone(phoneE164),
                                task.getException()
                        );
                        setLoading(false);
                        String errorMessage = task.getException() == null
                                ? getString(R.string.message_otp_invalid)
                                : fallbackMessage(task.getException().getMessage());
                        Toast.makeText(requireContext(), errorMessage, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    String firebaseUid = FirebaseAuth.getInstance().getCurrentUser() == null
                            ? ""
                            : FirebaseAuth.getInstance().getCurrentUser().getUid();
                    FirebaseLog.responseSuccess(
                            "Auth.verifyOtp",
                            "firebaseUid=" + FirebaseLog.maskUid(firebaseUid)
                    );
                    fetchUserProfileAndLogin();
                });
    }

    private void onResendClicked() {
        FirebaseLog.trigger(
                "OtpVerify.onResendClicked",
                "phone=" + FirebaseLog.maskPhone(phoneE164)
        );
        if (!isFirebaseConfigured()) {
            FirebaseLog.responseFailure("OtpVerify.firebaseConfigured", "Firebase not configured", null);
            Toast.makeText(requireContext(), R.string.message_auth_not_configured, Toast.LENGTH_SHORT).show();
            return;
        }
        if (TextUtils.isEmpty(phoneE164)) {
            FirebaseLog.responseFailure("OtpVerify.validatePhone", "Phone missing", null);
            Toast.makeText(requireContext(), R.string.message_validation_phone_invalid, Toast.LENGTH_SHORT).show();
            return;
        }
        setLoading(true);
        validateAccountStillActive(new ActiveAccountCallback() {
            @Override
            public void onAllowed() {
                FirebaseLog.responseSuccess(
                        "OtpVerify.validateAccountStillActive",
                        "Allowed for phone=" + FirebaseLog.maskPhone(phoneE164)
                );
                resendOtp();
            }

            @Override
            public void onDenied() {
                FirebaseLog.responseFailure(
                        "OtpVerify.validateAccountStillActive",
                        "Denied for phone=" + FirebaseLog.maskPhone(phoneE164),
                        null
                );
                setLoading(false);
                showAccountMissingDialog();
            }

            @Override
            public void onError(@NonNull Exception exception) {
                FirebaseLog.responseFailure(
                        "OtpVerify.validateAccountStillActive",
                        "phone=" + FirebaseLog.maskPhone(phoneE164),
                        exception
                );
                setLoading(false);
                Toast.makeText(
                        requireContext(),
                        fallbackMessage(exception.getMessage()),
                        Toast.LENGTH_SHORT
                ).show();
            }
        });
    }

    private void resendOtp() {
        String otpPhoneE164 = PhoneUtils.normalizeToE164(phoneE164);
        if (TextUtils.isEmpty(otpPhoneE164)) {
            setLoading(false);
            Toast.makeText(requireContext(), R.string.message_validation_phone_invalid, Toast.LENGTH_SHORT).show();
            return;
        }
        FirebaseLog.request(
                "Auth.resendOtp",
                "phone=" + FirebaseLog.maskPhone(phoneE164)
        );
        PhoneAuthOptions options = PhoneAuthOptions.newBuilder(FirebaseAuth.getInstance())
                .setPhoneNumber(otpPhoneE164)
                .setTimeout(60L, TimeUnit.SECONDS)
                .setActivity(requireActivity())
                .setCallbacks(new OnVerificationStateChangedCallbacks() {
                    @Override
                    public void onVerificationCompleted(@NonNull PhoneAuthCredential phoneAuthCredential) {
                        // Keep manual verification flow.
                        FirebaseLog.responseSuccess(
                                "Auth.resendOtp.onVerificationCompleted",
                                "phone=" + FirebaseLog.maskPhone(phoneE164)
                        );
                    }

                    @Override
                    public void onVerificationFailed(@NonNull FirebaseException exception) {
                        FirebaseLog.responseFailure(
                                "Auth.resendOtp.onVerificationFailed",
                                "phone=" + FirebaseLog.maskPhone(phoneE164),
                                exception
                        );
                        setLoading(false);
                        Toast.makeText(
                                requireContext(),
                                fallbackMessage(exception.getMessage()),
                                Toast.LENGTH_SHORT
                        ).show();
                    }

                    @Override
                    public void onCodeSent(@NonNull String newVerificationId,
                                           @NonNull PhoneAuthProvider.ForceResendingToken token) {
                        verificationId = newVerificationId;
                        FirebaseLog.responseSuccess(
                                "Auth.resendOtp.onCodeSent",
                                "phone=" + FirebaseLog.maskPhone(phoneE164)
                        );
                        setLoading(false);
                        Toast.makeText(requireContext(), R.string.message_otp_sent, Toast.LENGTH_SHORT).show();
                    }
                })
                .build();
        PhoneAuthProvider.verifyPhoneNumber(options);
    }

    private void validateAccountStillActive(@NonNull ActiveAccountCallback callback) {
        if (TextUtils.isEmpty(userDocumentId)) {
            FirebaseLog.request(
                    "Firestore.users.validateByPhone",
                    "phone=" + FirebaseLog.maskPhone(phoneE164)
            );
            findActiveAccountByPhone(callback);
            return;
        }
        FirebaseLog.request(
                "Firestore.users.validateByDoc",
                "docId=" + FirebaseLog.maskDocId(userDocumentId)
        );
        FirebaseFirestore.getInstance()
                .collection(COLLECTION_USERS)
                .document(userDocumentId)
                .get()
                .addOnCompleteListener(task -> handleAccountValidationResult(task, callback));
    }

    private void findActiveAccountByPhone(@NonNull ActiveAccountCallback callback) {
        FirebaseLog.request(
                "Firestore.users.lookupActive.phone",
                "phone=" + FirebaseLog.maskPhone(phoneE164)
        );
        FirebaseFirestore.getInstance()
                .collection(COLLECTION_USERS)
                .whereEqualTo("phone", phoneE164)
                .whereEqualTo("isActive", true)
                .limit(1)
                .get()
                .addOnCompleteListener(task -> handleActiveAccountPhoneLookup(task, callback, true));
    }

    private void handleActiveAccountPhoneLookup(@NonNull Task<QuerySnapshot> task,
                                                @NonNull ActiveAccountCallback callback,
                                                boolean fromPhoneE164Field) {
        if (!task.isSuccessful()) {
            Exception exception = task.getException() == null
                    ? new IllegalStateException("Account validation failed.")
                    : task.getException();
            FirebaseLog.responseFailure(
                    "Firestore.users.lookupActive.phone",
                    "phone=" + FirebaseLog.maskPhone(phoneE164),
                    exception
            );
            callback.onError(exception);
            return;
        }
        QuerySnapshot snapshot = task.getResult();
        if (snapshot != null && !snapshot.isEmpty()) {
            DocumentSnapshot userDoc = snapshot.getDocuments().get(0);
            if (Boolean.TRUE.equals(userDoc.getBoolean("isDeleted"))) {
                callback.onDenied();
                return;
            }
            userDocumentId = userDoc.getId();
            FirebaseLog.responseSuccess(
                    "Firestore.users.lookupActive.phone",
                    "docId=" + FirebaseLog.maskDocId(userDocumentId)
            );
            callback.onAllowed();
            return;
        }
        if (fromPhoneE164Field) {
            String fallbackE164 = PhoneUtils.normalizeToE164(phoneE164);
            if (TextUtils.isEmpty(fallbackE164)) {
                callback.onDenied();
                return;
            }
            FirebaseLog.request(
                    "Firestore.users.lookupActive.phoneE164",
                    "phone=" + FirebaseLog.maskPhone(phoneE164)
            );
            FirebaseFirestore.getInstance()
                    .collection(COLLECTION_USERS)
                    .whereEqualTo("phoneE164", fallbackE164)
                    .whereEqualTo("isActive", true)
                    .limit(1)
                    .get()
                    .addOnCompleteListener(legacyTask ->
                            handleActiveAccountPhoneLookup(legacyTask, callback, false));
            return;
        }
        FirebaseLog.responseFailure(
                "Firestore.users.lookupActive.phone",
                "No active account",
                null
        );
        callback.onDenied();
    }

    private void handleAccountValidationResult(@NonNull Task<DocumentSnapshot> task,
                                               @NonNull ActiveAccountCallback callback) {
        if (!task.isSuccessful()) {
            Exception exception = task.getException() == null
                    ? new IllegalStateException("Account validation failed.")
                    : task.getException();
            FirebaseLog.responseFailure(
                    "Firestore.users.validateByDoc",
                    "docId=" + FirebaseLog.maskDocId(userDocumentId),
                    exception
            );
            callback.onError(exception);
            return;
        }
        DocumentSnapshot snapshot = task.getResult();
        if (snapshot == null || !snapshot.exists()) {
            FirebaseLog.responseFailure(
                    "Firestore.users.validateByDoc",
                    "User doc not found",
                    null
            );
            callback.onDenied();
            return;
        }
        Boolean active = snapshot.getBoolean("isActive");
        if ((active != null && !active)
                || Boolean.TRUE.equals(snapshot.getBoolean("isDeleted"))) {
            FirebaseLog.responseFailure(
                    "Firestore.users.validateByDoc",
                    "User inactive/deleted",
                    null
            );
            callback.onDenied();
            return;
        }
        FirebaseLog.responseSuccess(
                "Firestore.users.validateByDoc",
                "docId=" + FirebaseLog.maskDocId(snapshot.getId())
        );
        callback.onAllowed();
    }

    private void fetchUserProfileAndLogin() {
        if (TextUtils.isEmpty(userDocumentId)) {
            FirebaseLog.request(
                    "Firestore.users.profileByPhone",
                    "phone=" + FirebaseLog.maskPhone(phoneE164)
            );
            fetchUserProfileByPhone();
            return;
        }
        FirebaseLog.request(
                "Firestore.users.profileByDoc",
                "docId=" + FirebaseLog.maskDocId(userDocumentId)
        );
        FirebaseFirestore.getInstance()
                .collection(COLLECTION_USERS)
                .document(userDocumentId)
                .get()
                .addOnCompleteListener(task -> handleProfileResult(task));
    }

    private void fetchUserProfileByPhone() {
        FirebaseLog.request(
                "Firestore.users.profileByPhone",
                "phone=" + FirebaseLog.maskPhone(phoneE164)
        );
        FirebaseFirestore.getInstance()
                .collection(COLLECTION_USERS)
                .whereEqualTo("phone", phoneE164)
                .whereEqualTo("isActive", true)
                .limit(1)
                .get()
                .addOnCompleteListener(task -> handleProfileLookupByPhone(task, true));
    }

    private void handleProfileLookupByPhone(@NonNull Task<QuerySnapshot> task,
                                            boolean fromPhoneE164Field) {
        if (!task.isSuccessful()) {
            setLoading(false);
            Exception exception = task.getException();
            FirebaseLog.responseFailure(
                    "Firestore.users.profileByPhone",
                    "phone=" + FirebaseLog.maskPhone(phoneE164),
                    exception
            );
            if (exception != null && isPermissionDenied(exception)) {
                showBlockingErrorDialog(getString(R.string.message_login_profile_lookup_denied));
                return;
            }
            Toast.makeText(
                    requireContext(),
                    fallbackMessage(exception == null ? null : exception.getMessage()),
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }
        QuerySnapshot querySnapshot = task.getResult();
        if (querySnapshot != null && !querySnapshot.isEmpty()) {
            DocumentSnapshot snapshot = querySnapshot.getDocuments().get(0);
            userDocumentId = snapshot.getId();
            FirebaseLog.responseSuccess(
                    "Firestore.users.profileByPhone",
                    "docId=" + FirebaseLog.maskDocId(userDocumentId)
            );
            handleResolvedProfileSnapshot(snapshot);
            return;
        }
        if (fromPhoneE164Field) {
            String fallbackE164 = PhoneUtils.normalizeToE164(phoneE164);
            if (TextUtils.isEmpty(fallbackE164)) {
                signOutAndShowMessage(getString(R.string.dialog_account_missing_message));
                return;
            }
            FirebaseLog.request(
                    "Firestore.users.profileByPhoneE164",
                    "phone=" + FirebaseLog.maskPhone(phoneE164)
            );
            FirebaseFirestore.getInstance()
                    .collection(COLLECTION_USERS)
                    .whereEqualTo("phoneE164", fallbackE164)
                    .whereEqualTo("isActive", true)
                    .limit(1)
                    .get()
                    .addOnCompleteListener(legacyTask -> handleProfileLookupByPhone(legacyTask, false));
            return;
        }
        FirebaseLog.responseFailure(
                "Firestore.users.profileByPhone",
                "No profile found for phone",
                null
        );
        signOutAndShowMessage(getString(R.string.dialog_account_missing_message));
    }

    private void handleProfileResult(@NonNull Task<DocumentSnapshot> task) {
        if (!task.isSuccessful()) {
            setLoading(false);
            Exception exception = task.getException();
            FirebaseLog.responseFailure(
                    "Firestore.users.profileByDoc",
                    "docId=" + FirebaseLog.maskDocId(userDocumentId),
                    exception
            );
            Toast.makeText(
                    requireContext(),
                    fallbackMessage(exception == null ? null : exception.getMessage()),
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        DocumentSnapshot snapshot = task.getResult();
        if (snapshot == null || !snapshot.exists()) {
            FirebaseLog.responseFailure(
                    "Firestore.users.profileByDoc",
                    "Profile doc missing",
                    null
            );
            signOutAndShowMessage(getString(R.string.dialog_account_missing_message));
            return;
        }
        FirebaseLog.responseSuccess(
                "Firestore.users.profileByDoc",
                "docId=" + FirebaseLog.maskDocId(snapshot.getId())
        );
        handleResolvedProfileSnapshot(snapshot);
    }

    private void handleResolvedProfileSnapshot(@NonNull DocumentSnapshot snapshot) {
        Boolean active = snapshot.getBoolean("isActive");
        if ((active != null && !active)
                || Boolean.TRUE.equals(snapshot.getBoolean("isDeleted"))) {
            FirebaseLog.responseFailure(
                    "OtpVerify.resolveProfile",
                    "Account inactive/deleted",
                    null
            );
            signOutAndShowMessage(getString(R.string.message_account_disabled));
            return;
        }

        String role = defaultString(snapshot.getString("role"));
        if (TextUtils.isEmpty(role)) {
            role = UserRoles.SCHOOL_STAFF;
        }
        String name = defaultString(snapshot.getString("name"));
        String userId = defaultString(snapshot.getString("userId"));
        if (TextUtils.isEmpty(userId)) {
            userId = snapshot.getId();
        }
        String resolvedPhone = defaultString(snapshot.getString("phone"));
        if (TextUtils.isEmpty(resolvedPhone)) {
            resolvedPhone = defaultString(snapshot.getString("phoneE164"));
        }
        if (TextUtils.isEmpty(resolvedPhone)) {
            resolvedPhone = phoneE164;
        }
        String normalizedPhone = PhoneUtils.normalizeIndianPhone(resolvedPhone);
        if (!TextUtils.isEmpty(normalizedPhone)) {
            resolvedPhone = normalizedPhone;
        }
        String firebaseUid = FirebaseAuth.getInstance().getCurrentUser() == null
                ? ""
                : defaultString(FirebaseAuth.getInstance().getCurrentUser().getUid());
        if (TextUtils.isEmpty(firebaseUid) || TextUtils.isEmpty(userId)) {
            FirebaseLog.responseFailure(
                    "OtpVerify.resolveProfile",
                    "Missing firebaseUid/userId",
                    null
            );
            signOutAndShowMessage(getString(R.string.message_auth_generic_error));
            return;
        }

        UserSession.saveLogin(
                requireContext().getApplicationContext(),
                firebaseUid,
                userId,
                role,
                name,
                resolvedPhone
        );
        upsertAuthLinkAndFinishLogin(userId, firebaseUid, role, resolvedPhone);
    }

    private void upsertAuthLinkAndFinishLogin(@NonNull String appUserId,
                                              @NonNull String firebaseUid,
                                              @NonNull String role,
                                              @NonNull String phoneLocal) {
        long now = System.currentTimeMillis();
        Map<String, Object> updates = new HashMap<>();
        updates.put("firebaseUid", firebaseUid);
        updates.put("appUserId", appUserId);
        updates.put("role", role);
        updates.put("phone", phoneLocal);
        String phoneE164 = PhoneUtils.normalizeToE164(phoneLocal);
        if (!TextUtils.isEmpty(phoneE164)) {
            updates.put("phoneE164", phoneE164);
        }
        updates.put("isActive", true);
        updates.put("isDeleted", false);
        updates.put("createdAt", now);
        updates.put("updatedAt", now);

        FirebaseLog.request(
                "Firestore.authLinks.upsert",
                "firebaseUid=" + FirebaseLog.maskUid(firebaseUid)
        );
        FirebaseFirestore.getInstance()
                .collection(COLLECTION_AUTH_LINKS)
                .document(firebaseUid)
                .set(updates, SetOptions.merge())
                .addOnSuccessListener(unused -> FirebaseLog.responseSuccess(
                        "Firestore.authLinks.upsert",
                        "firebaseUid=" + FirebaseLog.maskUid(firebaseUid)
                ))
                .addOnFailureListener(error -> FirebaseLog.responseFailure(
                        "Firestore.authLinks.upsert",
                        "firebaseUid=" + FirebaseLog.maskUid(firebaseUid),
                        error
                ))
                .addOnCompleteListener(task -> finishLoginAndNavigate(
                        appUserId,
                        firebaseUid,
                        role,
                        phoneLocal
                ));
    }

    private void finishLoginAndNavigate(@NonNull String appUserId,
                                        @NonNull String firebaseUid,
                                        @NonNull String role,
                                        @NonNull String phoneLocal) {
        FirebaseLog.responseSuccess(
                "OtpVerify.loginSuccess",
                "userId=" + FirebaseLog.maskDocId(appUserId)
                        + ", firebaseUid=" + FirebaseLog.maskUid(firebaseUid)
                        + ", role=" + role
                        + ", phone=" + FirebaseLog.maskPhone(phoneLocal)
        );
        setLoading(false);
        if (getActivity() instanceof AuthActivity) {
            ((AuthActivity) getActivity()).openMainAndFinish();
        }
    }

    private void signOutAndShowMessage(@NonNull String message) {
        FirebaseLog.trigger("OtpVerify.signOut", "reason=" + message);
        FirebaseAuth.getInstance().signOut();
        UserSession.clear(requireContext().getApplicationContext());
        setLoading(false);
        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
        if (getActivity() instanceof AuthActivity) {
            ((AuthActivity) getActivity()).showPhoneLoginScreen();
        }
    }

    private void showAccountMissingDialog() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.dialog_account_missing_title)
                .setMessage(R.string.dialog_account_missing_message)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> dialog.dismiss())
                .show();
    }

    private void showBlockingErrorDialog(@NonNull String message) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.title_verify_otp)
                .setMessage(message)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> dialog.dismiss())
                .show();
    }

    private boolean isFirebaseConfigured() {
        if (!FirebaseApp.getApps(requireContext().getApplicationContext()).isEmpty()) {
            FirebaseLog.responseSuccess("Firebase.initCheck", "Already initialized");
            return true;
        }
        FirebaseApp initialized = FirebaseApp.initializeApp(requireContext().getApplicationContext());
        if (initialized != null) {
            FirebaseLog.responseSuccess("Firebase.initCheck", "Initialized via initializeApp");
            return true;
        }
        int googleAppIdRes = requireContext().getResources().getIdentifier(
                "google_app_id",
                "string",
                requireContext().getPackageName()
        );
        if (googleAppIdRes == 0) {
            FirebaseLog.responseFailure("Firebase.initCheck", "google_app_id missing", null);
            return false;
        }
        String googleAppId = requireContext().getString(googleAppIdRes);
        boolean configured = !TextUtils.isEmpty(googleAppId);
        if (configured) {
            FirebaseLog.responseSuccess("Firebase.initCheck", "google_app_id present");
        } else {
            FirebaseLog.responseFailure("Firebase.initCheck", "google_app_id empty", null);
        }
        return configured;
    }

    private void setLoading(boolean loading) {
        verifyButton.setEnabled(!loading);
        resendButton.setEnabled(!loading);
        verifyProgress.setVisibility(loading ? View.VISIBLE : View.GONE);
    }

    @NonNull
    private String textOf(@NonNull TextInputEditText textInputEditText) {
        return textInputEditText.getText() == null
                ? ""
                : textInputEditText.getText().toString().trim();
    }

    @NonNull
    private String defaultString(@Nullable String value) {
        return value == null ? "" : value.trim();
    }

    @NonNull
    private String fallbackMessage(@Nullable String message) {
        return TextUtils.isEmpty(message)
                ? getString(R.string.message_auth_generic_error)
                : message;
    }

    private boolean isPermissionDenied(@NonNull Exception exception) {
        if (exception instanceof FirebaseFirestoreException) {
            FirebaseFirestoreException firestoreException = (FirebaseFirestoreException) exception;
            return firestoreException.getCode() == FirebaseFirestoreException.Code.PERMISSION_DENIED;
        }
        String message = exception.getMessage();
        return message != null && message.toLowerCase().contains("permission_denied");
    }

    private interface ActiveAccountCallback {
        void onAllowed();

        void onDenied();

        void onError(@NonNull Exception exception);
    }
}
