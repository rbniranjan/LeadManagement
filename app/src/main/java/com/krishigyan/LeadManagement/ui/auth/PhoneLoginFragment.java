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
import com.krishigyan.LeadManagement.utils.FirebaseLog;
import com.krishigyan.LeadManagement.utils.ValidationUtils;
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
import com.google.firebase.FirebaseException;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;

import java.util.concurrent.TimeUnit;

public class PhoneLoginFragment extends Fragment implements AuthActivity.ToolbarConfig {

    private static final String COLLECTION_USERS = "users";

    private TextInputLayout phoneLayout;
    private TextInputEditText phoneInput;
    private MaterialButton sendOtpButton;
    private ProgressBar sendProgress;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_phone_login, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        phoneLayout = view.findViewById(R.id.til_phone);
        phoneInput = view.findViewById(R.id.et_phone);
        sendOtpButton = view.findViewById(R.id.btn_send_otp);
        sendProgress = view.findViewById(R.id.progress_send_otp);

        sendOtpButton.setOnClickListener(v -> onSendOtpClicked());
    }

    @Override
    public int getToolbarTitleRes() {
        return R.string.title_login;
    }

    @Override
    public boolean showBackArrow() {
        return false;
    }

    private void onSendOtpClicked() {
        clearErrors();
        String rawPhone = textOf(phoneInput);
        String phoneE164 = ValidationUtils.normalizePhoneE164(rawPhone);
        String normalizedIndianPhone = ValidationUtils.normalizeIndianPhone(rawPhone);
        final String phoneLookupValue = TextUtils.isEmpty(normalizedIndianPhone)
                ? phoneE164
                : normalizedIndianPhone;
        FirebaseLog.trigger(
                "PhoneLogin.onSendOtpClicked",
                "phone=" + FirebaseLog.maskPhone(rawPhone)
        );
        if (TextUtils.isEmpty(phoneE164)) {
            phoneLayout.setError(getString(R.string.message_validation_phone_invalid));
            FirebaseLog.responseFailure(
                    "PhoneLogin.validatePhone",
                    "Invalid phone format",
                    null
            );
            Toast.makeText(requireContext(), R.string.message_validation_phone_invalid, Toast.LENGTH_SHORT).show();
            return;
        }
        if (!isFirebaseConfigured()) {
            FirebaseLog.responseFailure(
                    "PhoneLogin.firebaseConfigured",
                    "Firebase config missing",
                    null
            );
            showBlockingErrorDialog(getString(R.string.message_auth_not_configured));
            return;
        }

        setLoading(true);
        findActiveAccount(phoneLookupValue, phoneE164, new AccountLookupCallback() {
            @Override
            public void onFound(@NonNull String userDocumentId) {
                FirebaseLog.responseSuccess(
                        "PhoneLogin.findActiveAccount",
                        "docId=" + FirebaseLog.maskDocId(userDocumentId)
                );
                sendOtp(phoneLookupValue, phoneE164, userDocumentId);
            }

            @Override
            public void onNotFound() {
                FirebaseLog.responseFailure(
                        "PhoneLogin.findActiveAccount",
                        "No active account for phone=" + FirebaseLog.maskPhone(phoneLookupValue),
                        null
                );
                setLoading(false);
                showAccountMissingDialog();
            }

            @Override
            public void onError(@NonNull Exception exception) {
                FirebaseLog.responseFailure(
                        "PhoneLogin.findActiveAccount",
                        "phone=" + FirebaseLog.maskPhone(phoneLookupValue),
                        exception
                );
                setLoading(false);
                if (isPermissionDenied(exception)) {
                    showLookupBlockedDialog(phoneLookupValue, phoneE164);
                    return;
                }
                showBlockingErrorDialog(fallbackMessage(exception.getMessage()));
            }
        });
    }

    private void sendOtp(@NonNull String phoneLocal,
                         @NonNull String phoneE164,
                         @NonNull String userDocumentId) {
        FirebaseLog.request(
                "Auth.sendOtp",
                "phone=" + FirebaseLog.maskPhone(phoneLocal)
                        + ", userDoc=" + FirebaseLog.maskDocId(userDocumentId)
        );
        FirebaseAuth firebaseAuth = FirebaseAuth.getInstance();
        PhoneAuthOptions options = PhoneAuthOptions.newBuilder(firebaseAuth)
                .setPhoneNumber(phoneE164)
                .setTimeout(60L, TimeUnit.SECONDS)
                .setActivity(requireActivity())
                .setCallbacks(new PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
                    @Override
                    public void onVerificationCompleted(@NonNull PhoneAuthCredential phoneAuthCredential) {
                        // Auto verification may complete in background; explicit OTP verify screen is kept for UX consistency.
                        FirebaseLog.responseSuccess(
                                "Auth.sendOtp.onVerificationCompleted",
                                "phone=" + FirebaseLog.maskPhone(phoneE164)
                        );
                    }

                    @Override
                    public void onVerificationFailed(@NonNull FirebaseException exception) {
                        FirebaseLog.responseFailure(
                                "Auth.sendOtp.onVerificationFailed",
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
                    public void onCodeSent(@NonNull String verificationId,
                                           @NonNull PhoneAuthProvider.ForceResendingToken token) {
                        FirebaseLog.responseSuccess(
                                "Auth.sendOtp.onCodeSent",
                                "phone=" + FirebaseLog.maskPhone(phoneE164)
                        );
                        setLoading(false);
                        if (!(getActivity() instanceof AuthActivity)) {
                            return;
                        }
                        Toast.makeText(requireContext(), R.string.message_otp_sent, Toast.LENGTH_SHORT).show();
                        ((AuthActivity) getActivity()).showOtpScreen(
                                verificationId,
                                phoneE164,
                                userDocumentId
                        );
                    }
                })
                .build();
        PhoneAuthProvider.verifyPhoneNumber(options);
    }

    private void findActiveAccount(@NonNull String phoneLocal,
                                   @NonNull String phoneE164,
                                   @NonNull AccountLookupCallback callback) {
        FirebaseLog.request(
                "Firestore.users.lookupByPhone",
                "phone=" + FirebaseLog.maskPhone(phoneLocal)
        );
        FirebaseFirestore.getInstance()
                .collection(COLLECTION_USERS)
                .whereEqualTo("phone", phoneLocal)
                .whereEqualTo("isActive", true)
                .limit(1)
                .get()
                .addOnCompleteListener(task -> handleAccountLookupResult(
                        phoneLocal,
                        phoneE164,
                        callback,
                        task
                ));
    }

    private void handleAccountLookupResult(@NonNull String phoneLocal,
                                           @NonNull String phoneE164,
                                           @NonNull AccountLookupCallback callback,
                                           @NonNull Task<QuerySnapshot> task) {
        if (!task.isSuccessful()) {
            Exception exception = task.getException() == null
                    ? new IllegalStateException("User lookup failed.")
                    : task.getException();
            FirebaseLog.responseFailure(
                    "Firestore.users.lookupByPhone",
                    "phone=" + FirebaseLog.maskPhone(phoneLocal),
                    exception
            );
            callback.onError(exception);
            return;
        }
        QuerySnapshot snapshot = task.getResult();
        if (snapshot != null && !snapshot.isEmpty()) {
            DocumentSnapshot userDoc = snapshot.getDocuments().get(0);
            if (Boolean.TRUE.equals(userDoc.getBoolean("isDeleted"))) {
                callback.onNotFound();
                return;
            }
            FirebaseLog.responseSuccess(
                    "Firestore.users.lookupByPhone",
                    "foundDoc=" + FirebaseLog.maskDocId(userDoc.getId())
            );
            callback.onFound(userDoc.getId());
            return;
        }
        FirebaseLog.responseSuccess(
                "Firestore.users.lookupByPhone",
                "No doc found, trying phoneE164 field"
        );
        findActiveAccountLegacy(phoneLocal, phoneE164, callback);
    }

    private void findActiveAccountLegacy(@NonNull String phoneLocal,
                                         @NonNull String phoneE164,
                                         @NonNull AccountLookupCallback callback) {
        FirebaseLog.request(
                "Firestore.users.lookupByPhoneE164",
                "phone=" + FirebaseLog.maskPhone(phoneLocal)
        );
        FirebaseFirestore.getInstance()
                .collection(COLLECTION_USERS)
                .whereEqualTo("phoneE164", phoneE164)
                .whereEqualTo("isActive", true)
                .limit(1)
                .get()
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful()) {
                        Exception exception = task.getException() == null
                                ? new IllegalStateException("User lookup failed.")
                                : task.getException();
                        FirebaseLog.responseFailure(
                                "Firestore.users.lookupByPhoneE164",
                                "phone=" + FirebaseLog.maskPhone(phoneLocal),
                                exception
                        );
                        callback.onError(exception);
                        return;
                    }
                    QuerySnapshot snapshot = task.getResult();
                    if (snapshot == null || snapshot.isEmpty()) {
                        FirebaseLog.responseSuccess(
                                "Firestore.users.lookupByPhoneE164",
                                "No active account found"
                        );
                        callback.onNotFound();
                        return;
                    }
                    DocumentSnapshot userDoc = snapshot.getDocuments().get(0);
                    if (Boolean.TRUE.equals(userDoc.getBoolean("isDeleted"))) {
                        FirebaseLog.responseFailure(
                                "Firestore.users.lookupByPhoneE164",
                                "Matched deleted account",
                                null
                        );
                        callback.onNotFound();
                        return;
                    }
                    FirebaseLog.responseSuccess(
                            "Firestore.users.lookupByPhoneE164",
                            "foundDoc=" + FirebaseLog.maskDocId(userDoc.getId())
                    );
                    callback.onFound(userDoc.getId());
                });
    }

    private void showAccountMissingDialog() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.dialog_account_missing_title)
                .setMessage(R.string.dialog_account_missing_message)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> dialog.dismiss())
                .show();
    }

    private void showLookupBlockedDialog(@NonNull String phoneLocal, @NonNull String phoneE164) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.title_login)
                .setMessage(R.string.message_login_lookup_blocked)
                .setNegativeButton(R.string.label_cancel, (dialog, which) -> dialog.dismiss())
                .setPositiveButton(R.string.label_continue, (dialog, which) -> {
                    FirebaseLog.trigger(
                            "PhoneLogin.lookupBlockedContinue",
                            "phone=" + FirebaseLog.maskPhone(phoneLocal)
                    );
                    setLoading(true);
                    sendOtp(phoneLocal, phoneE164, "");
                })
                .show();
    }

    private void showBlockingErrorDialog(@NonNull String message) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.title_login)
                .setMessage(message)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> dialog.dismiss())
                .show();
    }

    private boolean isPermissionDenied(@NonNull Exception exception) {
        if (exception instanceof FirebaseFirestoreException) {
            FirebaseFirestoreException firestoreException = (FirebaseFirestoreException) exception;
            return firestoreException.getCode() == FirebaseFirestoreException.Code.PERMISSION_DENIED;
        }
        String message = exception.getMessage();
        return message != null && message.toLowerCase().contains("permission_denied");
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

    @NonNull
    private String fallbackMessage(@Nullable String message) {
        return TextUtils.isEmpty(message)
                ? getString(R.string.message_auth_generic_error)
                : message;
    }

    private void setLoading(boolean loading) {
        sendOtpButton.setEnabled(!loading);
        sendProgress.setVisibility(loading ? View.VISIBLE : View.GONE);
    }

    private void clearErrors() {
        phoneLayout.setError(null);
    }

    @NonNull
    private String textOf(@NonNull TextInputEditText inputEditText) {
        return inputEditText.getText() == null
                ? ""
                : inputEditText.getText().toString().trim();
    }

    private interface AccountLookupCallback {
        void onFound(@NonNull String userDocumentId);

        void onNotFound();

        void onError(@NonNull Exception exception);
    }
}
