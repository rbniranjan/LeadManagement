package com.krishigyan.LeadManagement.ui.diagnostics;

import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.krishigyan.LeadManagement.MainActivity;
import com.krishigyan.LeadManagement.R;
import com.krishigyan.LeadManagement.data.local.db.AppDatabase;
import com.krishigyan.LeadManagement.data.local.entity.UserEntity;
import com.krishigyan.LeadManagement.ui.common.BaseFragment;
import com.krishigyan.LeadManagement.utils.DateUtils;
import com.krishigyan.LeadManagement.utils.PhoneUtils;
import com.krishigyan.LeadManagement.utils.SyncManager;
import com.krishigyan.LeadManagement.utils.SyncResult;
import com.krishigyan.LeadManagement.utils.SyncStatus;
import com.krishigyan.LeadManagement.utils.UserRoles;
import com.krishigyan.LeadManagement.utils.UserSession;
import com.google.android.gms.tasks.Tasks;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.SetOptions;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class DiagnosticsFragment extends BaseFragment {

    private static final String COLLECTION_USERS = "users";
    private static final String COLLECTION_DIAGNOSTICS_PINGS = "diagnosticsPings";

    private static final int CHECK_FIREBASE_INITIALIZED = 1;
    private static final int CHECK_AUTH_SIGNED_IN = 2;
    private static final int CHECK_SESSION_LOADED = 3;
    private static final int CHECK_FIRESTORE_READ = 4;
    private static final int CHECK_FIRESTORE_WRITE = 5;
    private static final int CHECK_ROOM_CRUD = 6;
    private static final int CHECK_SYNC_MANAGER = 7;
    private static final int CHECK_RULES_SANITY = 8;

    private final ExecutorService ioExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final List<DiagnosticCheckItem> checks = new ArrayList<>();

    private DiagnosticsAdapter adapter;
    private MaterialButton runAllButton;
    private MaterialButton syncNowButton;
    private TextView lastRunText;
    private ProgressBar runProgress;
    @Nullable
    private Context appContext;

    private boolean runInProgress;
    private long lastRunAt;
    private boolean accessRedirected;

    @Override
    protected int getLayoutResId() {
        return R.layout.fragment_diagnostics;
    }

    @Override
    protected int getTitleResId() {
        return R.string.title_diagnostics;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        if (!enforceAdminAccess()) {
            return;
        }

        runAllButton = view.findViewById(R.id.btn_diagnostics_run_all);
        syncNowButton = view.findViewById(R.id.btn_diagnostics_sync_now);
        lastRunText = view.findViewById(R.id.tv_diagnostics_last_run);
        runProgress = view.findViewById(R.id.progress_diagnostics);
        appContext = requireContext().getApplicationContext();
        runAllButton.setText(R.string.diagnostics_run_verification);
        syncNowButton.setText(R.string.dashboard_sync_now);

        RecyclerView recyclerView = view.findViewById(R.id.recycler_diagnostics_checks);
        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new DiagnosticsAdapter();
        recyclerView.setAdapter(adapter);

        runAllButton.setOnClickListener(v -> runAllChecks());
        syncNowButton.setOnClickListener(v -> runSyncOnly());

        initializeChecks();
        renderChecks();
        updateLastRunText();
        renderRunningState();
    }

    @Override
    public void onResume() {
        super.onResume();
        enforceAdminAccess();
    }

    private void initializeChecks() {
        checks.clear();
        checks.add(new DiagnosticCheckItem(
                CHECK_FIREBASE_INITIALIZED,
                getString(R.string.diagnostics_check_firebase_initialized),
                s(R.string.diagnostics_status_not_run),
                DiagnosticCheckItem.STATUS_PENDING
        ));
        checks.add(new DiagnosticCheckItem(
                CHECK_AUTH_SIGNED_IN,
                getString(R.string.diagnostics_check_auth_signed_in),
                s(R.string.diagnostics_status_not_run),
                DiagnosticCheckItem.STATUS_PENDING
        ));
        checks.add(new DiagnosticCheckItem(
                CHECK_SESSION_LOADED,
                getString(R.string.diagnostics_check_session_loaded),
                s(R.string.diagnostics_status_not_run),
                DiagnosticCheckItem.STATUS_PENDING
        ));
        checks.add(new DiagnosticCheckItem(
                CHECK_FIRESTORE_READ,
                getString(R.string.diagnostics_check_firestore_read),
                s(R.string.diagnostics_status_not_run),
                DiagnosticCheckItem.STATUS_PENDING
        ));
        checks.add(new DiagnosticCheckItem(
                CHECK_FIRESTORE_WRITE,
                getString(R.string.diagnostics_check_firestore_write),
                s(R.string.diagnostics_status_not_run),
                DiagnosticCheckItem.STATUS_PENDING
        ));
        checks.add(new DiagnosticCheckItem(
                CHECK_ROOM_CRUD,
                getString(R.string.diagnostics_check_room_crud),
                s(R.string.diagnostics_status_not_run),
                DiagnosticCheckItem.STATUS_PENDING
        ));
        checks.add(new DiagnosticCheckItem(
                CHECK_SYNC_MANAGER,
                getString(R.string.diagnostics_check_sync_manager),
                s(R.string.diagnostics_status_not_run),
                DiagnosticCheckItem.STATUS_PENDING
        ));
        checks.add(new DiagnosticCheckItem(
                CHECK_RULES_SANITY,
                getString(R.string.diagnostics_check_rules_sanity),
                s(R.string.diagnostics_rules_manual_message),
                DiagnosticCheckItem.STATUS_MANUAL
        ));
    }

    private void runAllChecks() {
        if (runInProgress) {
            return;
        }
        initializeChecks();
        renderChecks();
        runInProgress = true;
        renderRunningState();
        ioExecutor.execute(() -> {
            performFirebaseInitializedCheck();
            performAuthSignedInCheck();
            performSessionLoadedCheck();
            performFirestoreReadCheck();
            performFirestoreWriteCheck();
            performRoomCrudCheck();
            performSyncManagerCheck();
            markRulesSanityManual();
            completeRun();
        });
    }

    private void runSyncOnly() {
        if (runInProgress) {
            return;
        }
        runInProgress = true;
        renderRunningState();
        ioExecutor.execute(() -> {
            performSyncManagerCheck();
            completeRun();
        });
    }

    private void performFirebaseInitializedCheck() {
        updateCheck(
                CHECK_FIREBASE_INITIALIZED,
                DiagnosticCheckItem.STATUS_RUNNING,
                s(R.string.diagnostics_status_running)
        );
        boolean initialized = appContext != null && !FirebaseApp.getApps(appContext).isEmpty();
        updateCheck(
                CHECK_FIREBASE_INITIALIZED,
                initialized ? DiagnosticCheckItem.STATUS_PASS : DiagnosticCheckItem.STATUS_FAIL,
                initialized
                        ? s(R.string.diagnostics_firebase_initialized_pass)
                        : s(R.string.diagnostics_firebase_initialized_fail)
        );
    }

    private void performAuthSignedInCheck() {
        updateCheck(
                CHECK_AUTH_SIGNED_IN,
                DiagnosticCheckItem.STATUS_RUNNING,
                s(R.string.diagnostics_status_running)
        );
        if (appContext == null || FirebaseApp.getApps(appContext).isEmpty()) {
            updateCheck(
                    CHECK_AUTH_SIGNED_IN,
                    DiagnosticCheckItem.STATUS_FAIL,
                    s(R.string.diagnostics_auth_not_available)
            );
            return;
        }
        FirebaseUser firebaseUser = FirebaseAuth.getInstance().getCurrentUser();
        boolean signedIn = firebaseUser != null && !TextUtils.isEmpty(firebaseUser.getUid());
        String detail = signedIn
                ? s(R.string.diagnostics_auth_signed_in_format, firebaseUser.getUid())
                : s(R.string.diagnostics_auth_not_signed_in);
        updateCheck(
                CHECK_AUTH_SIGNED_IN,
                signedIn ? DiagnosticCheckItem.STATUS_PASS : DiagnosticCheckItem.STATUS_FAIL,
                detail
        );
    }

    private void performSessionLoadedCheck() {
        updateCheck(
                CHECK_SESSION_LOADED,
                DiagnosticCheckItem.STATUS_RUNNING,
                s(R.string.diagnostics_status_running)
        );
        String role = UserSession.getCurrentUserRole();
        String name = UserSession.getCurrentUserName();
        String phone = UserSession.getCurrentUserPhone();
        boolean ok = !TextUtils.isEmpty(role)
                && !TextUtils.isEmpty(name)
                && !TextUtils.isEmpty(phone);
        String detail = ok
                ? s(
                R.string.diagnostics_session_loaded_format,
                role,
                name,
                phone
        )
                : s(R.string.diagnostics_session_missing_fail);
        updateCheck(
                CHECK_SESSION_LOADED,
                ok ? DiagnosticCheckItem.STATUS_PASS : DiagnosticCheckItem.STATUS_FAIL,
                detail
        );
    }

    private void performFirestoreReadCheck() {
        updateCheck(
                CHECK_FIRESTORE_READ,
                DiagnosticCheckItem.STATUS_RUNNING,
                s(R.string.diagnostics_status_running)
        );
        if (appContext == null || FirebaseApp.getApps(appContext).isEmpty()) {
            updateCheck(
                    CHECK_FIRESTORE_READ,
                    DiagnosticCheckItem.STATUS_FAIL,
                    s(R.string.diagnostics_firestore_unavailable)
            );
            return;
        }
        FirebaseUser firebaseUser = FirebaseAuth.getInstance().getCurrentUser();
        if (firebaseUser == null || TextUtils.isEmpty(firebaseUser.getUid())) {
            updateCheck(
                    CHECK_FIRESTORE_READ,
                    DiagnosticCheckItem.STATUS_FAIL,
                    s(R.string.diagnostics_auth_not_signed_in)
            );
            return;
        }

        try {
            FirebaseFirestore firestore = FirebaseFirestore.getInstance();
            DocumentSnapshot matchedDoc = null;

            QuerySnapshot byFirebaseUid = Tasks.await(
                    firestore.collection(COLLECTION_USERS)
                            .whereEqualTo("firebaseUid", firebaseUser.getUid())
                            .limit(1)
                            .get()
            );
            if (!byFirebaseUid.isEmpty()) {
                matchedDoc = byFirebaseUid.getDocuments().get(0);
            }

            if (matchedDoc == null) {
                String sessionPhone = PhoneUtils.normalizeIndianPhone(UserSession.getCurrentUserPhone());
                if (!TextUtils.isEmpty(sessionPhone)) {
                    QuerySnapshot byPhone = Tasks.await(
                            firestore.collection(COLLECTION_USERS)
                                    .whereEqualTo("phone", sessionPhone)
                                    .limit(1)
                                    .get()
                    );
                    if (!byPhone.isEmpty()) {
                        matchedDoc = byPhone.getDocuments().get(0);
                    }
                    if (matchedDoc == null) {
                        String e164Phone = PhoneUtils.toE164ForIndia(sessionPhone);
                        if (!TextUtils.isEmpty(e164Phone)) {
                            QuerySnapshot byPhoneE164 = Tasks.await(
                                    firestore.collection(COLLECTION_USERS)
                                            .whereEqualTo("phoneE164", e164Phone)
                                            .limit(1)
                                            .get()
                            );
                            if (!byPhoneE164.isEmpty()) {
                                matchedDoc = byPhoneE164.getDocuments().get(0);
                            }
                        }
                    }
                }
            }

            if (matchedDoc == null) {
                String userId = UserSession.getCurrentUserId();
                if (!TextUtils.isEmpty(userId)) {
                    DocumentSnapshot byId = Tasks.await(
                            firestore.collection(COLLECTION_USERS)
                                    .document(userId)
                                    .get()
                    );
                    if (byId.exists()) {
                        matchedDoc = byId;
                    }
                }
            }

            boolean pass = matchedDoc != null
                    && matchedDoc.exists()
                    && !Boolean.TRUE.equals(matchedDoc.getBoolean("isDeleted"));
            if (pass) {
                updateCheck(
                        CHECK_FIRESTORE_READ,
                        DiagnosticCheckItem.STATUS_PASS,
                        s(R.string.diagnostics_firestore_read_pass_format, matchedDoc.getId())
                );
            } else {
                updateCheck(
                        CHECK_FIRESTORE_READ,
                        DiagnosticCheckItem.STATUS_FAIL,
                        s(R.string.diagnostics_firestore_read_fail)
                );
            }
        } catch (Exception exception) {
            updateCheck(
                    CHECK_FIRESTORE_READ,
                    DiagnosticCheckItem.STATUS_FAIL,
                    formatException(exception)
            );
        }
    }

    private void performFirestoreWriteCheck() {
        updateCheck(
                CHECK_FIRESTORE_WRITE,
                DiagnosticCheckItem.STATUS_RUNNING,
                s(R.string.diagnostics_status_running)
        );
        if (appContext == null || FirebaseApp.getApps(appContext).isEmpty()) {
            updateCheck(
                    CHECK_FIRESTORE_WRITE,
                    DiagnosticCheckItem.STATUS_FAIL,
                    s(R.string.diagnostics_firestore_unavailable)
            );
            return;
        }

        FirebaseUser firebaseUser = FirebaseAuth.getInstance().getCurrentUser();
        if (firebaseUser == null || TextUtils.isEmpty(firebaseUser.getUid())) {
            updateCheck(
                    CHECK_FIRESTORE_WRITE,
                    DiagnosticCheckItem.STATUS_FAIL,
                    s(R.string.diagnostics_auth_not_signed_in)
            );
            return;
        }

        try {
            FirebaseFirestore firestore = FirebaseFirestore.getInstance();
            long now = System.currentTimeMillis();
            String documentId = firebaseUser.getUid() + "_" + now;
            DocumentReference pingRef = firestore.collection(COLLECTION_DIAGNOSTICS_PINGS)
                    .document(documentId);

            Map<String, Object> payload = new HashMap<>();
            payload.put("uid", firebaseUser.getUid());
            payload.put("createdAt", now);
            payload.put("updatedAt", now);
            payload.put("isDeleted", false);

            Tasks.await(pingRef.set(payload, SetOptions.merge()));
            Tasks.await(pingRef.delete());
            updateCheck(
                    CHECK_FIRESTORE_WRITE,
                    DiagnosticCheckItem.STATUS_PASS,
                    s(R.string.diagnostics_firestore_write_pass)
            );
        } catch (Exception exception) {
            updateCheck(
                    CHECK_FIRESTORE_WRITE,
                    DiagnosticCheckItem.STATUS_FAIL,
                    formatException(exception)
            );
        }
    }

    private void performSyncManagerCheck() {
        updateCheck(
                CHECK_SYNC_MANAGER,
                DiagnosticCheckItem.STATUS_RUNNING,
                s(R.string.diagnostics_status_running)
        );
        try {
            if (appContext == null) {
                updateCheck(
                        CHECK_SYNC_MANAGER,
                        DiagnosticCheckItem.STATUS_FAIL,
                        s(R.string.diagnostics_sync_message_default)
                );
                return;
            }
            SyncManager syncManager = new SyncManager(appContext);
            SyncResult syncResult = syncManager.syncNow(UserSession.getCurrentUserId());
            String detail = s(
                    R.string.diagnostics_sync_result_format,
                    syncResult.getUploadedCount(),
                    syncResult.getDownloadedCount(),
                    syncResult.getFailedCount(),
                    TextUtils.isEmpty(syncResult.getMessage())
                            ? s(R.string.diagnostics_sync_message_default)
                            : syncResult.getMessage()
            );
            boolean pass = syncResult.isSuccess() && syncResult.getFailedCount() == 0;
            updateCheck(
                    CHECK_SYNC_MANAGER,
                    pass ? DiagnosticCheckItem.STATUS_PASS : DiagnosticCheckItem.STATUS_FAIL,
                    detail
            );
        } catch (Exception exception) {
            updateCheck(
                    CHECK_SYNC_MANAGER,
                    DiagnosticCheckItem.STATUS_FAIL,
                    formatException(exception)
            );
        }
    }

    private void performRoomCrudCheck() {
        updateCheck(
                CHECK_ROOM_CRUD,
                DiagnosticCheckItem.STATUS_RUNNING,
                s(R.string.diagnostics_status_running)
        );
        if (appContext == null) {
            updateCheck(
                    CHECK_ROOM_CRUD,
                    DiagnosticCheckItem.STATUS_FAIL,
                    s(R.string.diagnostics_status_fail_generic)
            );
            return;
        }

        try {
            AppDatabase database = AppDatabase.getInstance(appContext);
            String currentUserId = UserSession.getCurrentUserId();
            if (TextUtils.isEmpty(currentUserId)) {
                currentUserId = "diagnostics";
            }
            long now = System.currentTimeMillis();
            String probeId = "diag_room_" + now;

            UserEntity probe = new UserEntity();
            probe.setUserId(probeId);
            probe.setServerId(probeId);
            probe.setName("Diagnostics Probe");
            probe.setPhone("diag_" + now);
            probe.setRole(UserRoles.SCHOOL_STAFF);
            probe.setActive(true);
            probe.setCreatedAt(now);
            probe.setUpdatedAt(now);
            probe.setCreatedByUserId(currentUserId);
            probe.setUpdatedByUserId(currentUserId);
            probe.setSyncStatus(SyncStatus.SYNCED);
            probe.setLastSyncedAt(now);
            probe.setDeleted(false);

            final String updatedBy = currentUserId;
            database.runInTransaction(() -> {
                database.userDao().upsert(probe);
                UserEntity inserted = database.userDao().getByUserIdSync(probeId);
                if (inserted == null) {
                    throw new IllegalStateException("Room create/query failed.");
                }

                database.userDao().markDeleted(
                        probeId,
                        SyncStatus.SYNCED,
                        now + 1L,
                        updatedBy
                );

                UserEntity visibleAfterCleanup = database.userDao().getByUserIdSync(probeId);
                if (visibleAfterCleanup != null) {
                    throw new IllegalStateException("Room cleanup failed.");
                }
            });

            updateCheck(
                    CHECK_ROOM_CRUD,
                    DiagnosticCheckItem.STATUS_PASS,
                    s(R.string.diagnostics_room_crud_pass)
            );
        } catch (Exception exception) {
            updateCheck(
                    CHECK_ROOM_CRUD,
                    DiagnosticCheckItem.STATUS_FAIL,
                    formatException(exception)
            );
        }
    }

    private void markRulesSanityManual() {
        updateCheck(
                CHECK_RULES_SANITY,
                DiagnosticCheckItem.STATUS_MANUAL,
                s(R.string.diagnostics_rules_manual_message)
        );
    }

    private void completeRun() {
        mainHandler.post(() -> {
            runInProgress = false;
            lastRunAt = System.currentTimeMillis();
            updateLastRunText();
            renderRunningState();
            if (isAdded()) {
                Toast.makeText(requireContext(), R.string.diagnostics_run_completed, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void updateCheck(int checkId, int status, @NonNull String detail) {
        mainHandler.post(() -> {
            for (DiagnosticCheckItem item : checks) {
                if (item.getId() == checkId) {
                    item.setStatus(status);
                    item.setDetail(detail);
                    break;
                }
            }
            renderChecks();
        });
    }

    private void renderChecks() {
        if (adapter == null) {
            return;
        }
        adapter.submitList(new ArrayList<>(checks));
    }

    private void renderRunningState() {
        if (runAllButton == null || syncNowButton == null || runProgress == null) {
            return;
        }
        runAllButton.setEnabled(!runInProgress);
        syncNowButton.setEnabled(!runInProgress);
        runProgress.setVisibility(runInProgress ? View.VISIBLE : View.GONE);
    }

    private void updateLastRunText() {
        if (lastRunText == null) {
            return;
        }
        if (lastRunAt <= 0L) {
            lastRunText.setText(getString(R.string.diagnostics_last_run_never));
            return;
        }
        lastRunText.setText(getString(
                R.string.diagnostics_last_run_format,
                DateUtils.formatTimestamp(lastRunAt)
        ));
    }

    @NonNull
    private String formatException(@NonNull Exception exception) {
        String message = exception.getMessage();
        if (TextUtils.isEmpty(message)) {
            return s(R.string.diagnostics_status_fail_generic);
        }
        return message;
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

    @NonNull
    private String s(int resId) {
        if (appContext == null) {
            return "";
        }
        return appContext.getString(resId);
    }

    @NonNull
    private String s(int resId, Object... args) {
        if (appContext == null) {
            return "";
        }
        return appContext.getString(resId, args);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        runAllButton = null;
        syncNowButton = null;
        lastRunText = null;
        runProgress = null;
        adapter = null;
        appContext = null;
    }

    @Override
    public void onDestroy() {
        ioExecutor.shutdownNow();
        super.onDestroy();
    }
}
