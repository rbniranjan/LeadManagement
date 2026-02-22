package com.krishigyan.LeadManagement.smoke;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.krishigyan.LeadManagement.data.local.db.AppDatabase;
import com.krishigyan.LeadManagement.data.local.entity.UserEntity;
import com.krishigyan.LeadManagement.data.repository.UserRepository;
import com.krishigyan.LeadManagement.utils.SyncStatus;
import com.krishigyan.LeadManagement.utils.UserRoles;
import com.krishigyan.LeadManagement.utils.UserSession;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

@RunWith(AndroidJUnit4.class)
public class UsersCrudTest {

    private Application app;
    private AppDatabase database;
    private UserRepository userRepository;
    private String adminUid;

    @Before
    public void setUp() throws Exception {
        SmokeTestSupport.assertEmulatorModeEnabled();
        app = SmokeTestSupport.app();
        database = AppDatabase.getInstance(app);
        userRepository = new UserRepository(app);
        adminUid = SmokeTestSupport.seedAndLoginAdmin();
    }

    @Test
    public void createEditSoftDeleteUser_keepsRoomAndFirestoreConsistent() throws Exception {
        String userId = "user_smoke_" + UUID.randomUUID().toString().replace("-", "");
        long now = System.currentTimeMillis();

        UserEntity user = new UserEntity();
        user.setUserId(userId);
        user.setServerId(userId);
        user.setName("Smoke Field");
        user.setPhone("+919000000001");
        user.setRole(UserRoles.FIELD_STAFF);
        user.setActive(true);
        user.setCreatedAt(now);
        user.setUpdatedAt(now);
        user.setCreatedByUserId(adminUid);
        user.setUpdatedByUserId(adminUid);
        user.setSyncStatus(SyncStatus.PENDING);
        user.setLastSyncedAt(0L);
        user.setDeleted(false);

        awaitAction(callback -> userRepository.saveUser(user, callback));
        SmokeTestSupport.assertSyncNowWorks();

        UserEntity localCreated = database.userDao().getByIdSync(userId);
        assertNotNull(localCreated);
        assertEquals("Smoke Field", localCreated.getName());
        assertFalse(localCreated.isDeleted());

        DocumentSnapshot createdDoc = Tasks.await(
                FirebaseFirestore.getInstance()
                        .collection("users")
                        .document(userId)
                        .get(),
                20,
                TimeUnit.SECONDS
        );
        assertTrue(createdDoc.exists());
        assertEquals("Smoke Field", createdDoc.getString("name"));
        assertEquals(UserRoles.FIELD_STAFF, createdDoc.getString("role"));

        user.setName("Smoke School");
        user.setRole(UserRoles.SCHOOL_STAFF);
        user.setUpdatedAt(System.currentTimeMillis());
        user.setUpdatedByUserId(adminUid);
        user.setSyncStatus(SyncStatus.PENDING);
        awaitAction(callback -> userRepository.saveUser(user, callback));
        SmokeTestSupport.assertSyncNowWorks();

        UserEntity localEdited = database.userDao().getByIdSync(userId);
        assertNotNull(localEdited);
        assertEquals("Smoke School", localEdited.getName());
        assertEquals(UserRoles.SCHOOL_STAFF, localEdited.getRole());

        DocumentSnapshot editedDoc = Tasks.await(
                FirebaseFirestore.getInstance()
                        .collection("users")
                        .document(userId)
                        .get(),
                20,
                TimeUnit.SECONDS
        );
        assertEquals("Smoke School", editedDoc.getString("name"));
        assertEquals(UserRoles.SCHOOL_STAFF, editedDoc.getString("role"));

        awaitAction(callback -> userRepository.softDelete(userId, UserSession.getCurrentUserId(), callback));
        SmokeTestSupport.assertSyncNowWorks();

        UserEntity localDeleted = database.userDao().getByIdSync(userId);
        assertNotNull(localDeleted);
        assertTrue(localDeleted.isDeleted());

        DocumentSnapshot deletedDoc = Tasks.await(
                FirebaseFirestore.getInstance()
                        .collection("users")
                        .document(userId)
                        .get(),
                20,
                TimeUnit.SECONDS
        );
        assertEquals(Boolean.TRUE, deletedDoc.getBoolean("isDeleted"));

        List<UserEntity> visibleUsers = SmokeTestSupport.getOrAwaitValue(
                userRepository.getAllUsers(),
                10L
        );
        assertNotNull(visibleUsers);
    }

    private void awaitAction(@NonNull ActionStarter starter) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Throwable> errorRef = new AtomicReference<>();
        starter.start(new UserRepository.ActionCallback() {
            @Override
            public void onSuccess() {
                latch.countDown();
            }

            @Override
            public void onError(@NonNull Throwable throwable) {
                errorRef.set(throwable);
                latch.countDown();
            }
        });
        assertTrue("UserRepository action timed out", latch.await(20, TimeUnit.SECONDS));
        if (errorRef.get() != null) {
            throw new AssertionError("UserRepository action failed", errorRef.get());
        }
    }

    private interface ActionStarter {
        void start(@NonNull UserRepository.ActionCallback callback);
    }
}
