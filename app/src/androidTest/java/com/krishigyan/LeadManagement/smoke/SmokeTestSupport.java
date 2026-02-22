package com.krishigyan.LeadManagement.smoke;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.Application;
import android.content.Context;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Observer;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;

import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;
import com.krishigyan.LeadManagement.BuildConfig;
import com.krishigyan.LeadManagement.data.local.db.AppDatabase;
import com.krishigyan.LeadManagement.data.local.entity.UserEntity;
import com.krishigyan.LeadManagement.utils.FirebaseEmulatorConfigurator;
import com.krishigyan.LeadManagement.utils.SyncResult;
import com.krishigyan.LeadManagement.utils.SyncManager;
import com.krishigyan.LeadManagement.utils.SyncStatus;
import com.krishigyan.LeadManagement.utils.UserRoles;
import com.krishigyan.LeadManagement.utils.UserSession;

import org.junit.Assert;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

public final class SmokeTestSupport {

    public static final String ADMIN_PHONE_INPUT = "2065389847";
    public static final String ADMIN_PHONE_E164 = "+12065389847";
    public static final String ADMIN_PASSWORD = "123456";
    public static final String ADMIN_EMAIL = "u_2065389847@dwps.com";

    private static final long FIREBASE_TIMEOUT_SECONDS = 20L;

    private SmokeTestSupport() {
        // Utility.
    }

    @NonNull
    public static Application app() {
        return (Application) InstrumentationRegistry.getInstrumentation()
                .getTargetContext()
                .getApplicationContext();
    }

    public static void assertEmulatorModeEnabled() {
        assertTrue(
                "Run tests with -PuseFirebaseEmulator=true",
                BuildConfig.USE_FIREBASE_EMULATOR
        );
    }

    @NonNull
    public static String seedAndLoginAdmin() throws Exception {
        Application app = app();
        Context context = app.getApplicationContext();
        UserSession.initialize(context);
        FirebaseEmulatorConfigurator.configureIfEnabled(context);

        FirebaseAuth auth = FirebaseAuth.getInstance();
        auth.signOut();
        try {
            Tasks.await(
                    auth.createUserWithEmailAndPassword(ADMIN_EMAIL, ADMIN_PASSWORD),
                    FIREBASE_TIMEOUT_SECONDS,
                    TimeUnit.SECONDS
            );
        } catch (Throwable ignored) {
            // User may already exist in emulator.
        }

        Tasks.await(
                auth.signInWithEmailAndPassword(ADMIN_EMAIL, ADMIN_PASSWORD),
                FIREBASE_TIMEOUT_SECONDS,
                TimeUnit.SECONDS
        );
        FirebaseUser firebaseUser = auth.getCurrentUser();
        assertNotNull("Admin Firebase user missing after sign-in", firebaseUser);
        String uid = firebaseUser.getUid();

        long now = System.currentTimeMillis();
        Map<String, Object> profile = new HashMap<>();
        profile.put("userId", uid);
        profile.put("serverId", uid);
        profile.put("firebaseUid", uid);
        profile.put("name", "Admin");
        profile.put("phone", ADMIN_PHONE_E164);
        profile.put("phoneE164", ADMIN_PHONE_E164);
        profile.put("role", UserRoles.ADMIN);
        profile.put("isActive", true);
        profile.put("isDeleted", false);
        profile.put("createdAt", now);
        profile.put("updatedAt", now);
        profile.put("createdByUserId", uid);
        profile.put("updatedByUserId", uid);
        Tasks.await(
                FirebaseFirestore.getInstance()
                        .collection("users")
                        .document(uid)
                        .set(profile, SetOptions.merge()),
                FIREBASE_TIMEOUT_SECONDS,
                TimeUnit.SECONDS
        );

        UserSession.saveLogin(context, uid, uid, UserRoles.ADMIN, "Admin", ADMIN_PHONE_E164);

        AppDatabase database = AppDatabase.getInstance(context);
        database.clearAllTables();
        UserEntity admin = new UserEntity();
        admin.setUserId(uid);
        admin.setServerId(uid);
        admin.setName("Admin");
        admin.setPhone(ADMIN_PHONE_E164);
        admin.setRole(UserRoles.ADMIN);
        admin.setActive(true);
        admin.setCreatedAt(now);
        admin.setUpdatedAt(now);
        admin.setCreatedByUserId(uid);
        admin.setUpdatedByUserId(uid);
        admin.setSyncStatus(SyncStatus.SYNCED);
        admin.setLastSyncedAt(now);
        admin.setDeleted(false);
        database.userDao().upsert(admin);
        return uid;
    }

    public static void clearLoginState() {
        Application app = app();
        FirebaseEmulatorConfigurator.configureIfEnabled(app);
        FirebaseAuth.getInstance().signOut();
        UserSession.clear(app.getApplicationContext());
    }

    public static boolean waitUntil(@NonNull Condition condition, long timeoutMs) {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            if (condition.evaluate()) {
                return true;
            }
            try {
                Thread.sleep(150L);
            } catch (InterruptedException interruptedException) {
                Thread.currentThread().interrupt();
                return false;
            }
        }
        return condition.evaluate();
    }

    public static void assertSyncNowWorks() {
        SyncResult result = new SyncManager(app()).syncNow(UserSession.getCurrentUserId());
        assertFalse("Sync unavailable in test run", result.isUnavailable());
        assertFalse("Sync skipped because no network in emulator run", result.isSkippedBecauseNoNetwork());
    }

    @SuppressWarnings("unchecked")
    @NonNull
    public static <T> T getOrAwaitValue(@NonNull LiveData<T> liveData, long timeoutSeconds) throws Exception {
        AtomicReference<T> data = new AtomicReference<>();
        CountDownLatch latch = new CountDownLatch(1);
        Observer<T> observer = new Observer<T>() {
            @Override
            public void onChanged(T value) {
                data.set(value);
                latch.countDown();
                liveData.removeObserver(this);
            }
        };

        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> liveData.observeForever(observer));
        if (!latch.await(timeoutSeconds, TimeUnit.SECONDS)) {
            InstrumentationRegistry.getInstrumentation().runOnMainSync(
                    () -> liveData.removeObserver(observer)
            );
            Assert.fail("LiveData value was never set.");
        }
        return data.get();
    }

    public static Activity getResumedActivity() {
        AtomicReference<Activity> activityReference = new AtomicReference<>();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            Collection<Activity> activities = ActivityLifecycleMonitorRegistry.getInstance()
                    .getActivitiesInStage(Stage.RESUMED);
            if (activities != null && !activities.isEmpty()) {
                activityReference.set(activities.iterator().next());
            }
        });
        return activityReference.get();
    }

    public interface Condition {
        boolean evaluate();
    }
}
