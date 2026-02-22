package com.krishigyan.LeadManagement.smoke;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.krishigyan.LeadManagement.data.local.dao.TaskDao;
import com.krishigyan.LeadManagement.data.local.dao.TaskStatusLogDao;
import com.krishigyan.LeadManagement.data.local.db.AppDatabase;
import com.krishigyan.LeadManagement.data.local.entity.TaskEntity;
import com.krishigyan.LeadManagement.data.local.entity.TaskStatusLogEntity;
import com.krishigyan.LeadManagement.data.repository.TaskRepository;
import com.krishigyan.LeadManagement.utils.DateUtils;
import com.krishigyan.LeadManagement.utils.LocationSnapshot;
import com.krishigyan.LeadManagement.utils.SyncStatus;
import com.krishigyan.LeadManagement.utils.TaskStatus;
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
public class TasksCrudTest {

    private Application app;
    private TaskRepository taskRepository;
    private TaskDao taskDao;
    private TaskStatusLogDao taskStatusLogDao;
    private String adminUid;

    @Before
    public void setUp() throws Exception {
        SmokeTestSupport.assertEmulatorModeEnabled();
        app = SmokeTestSupport.app();
        AppDatabase database = AppDatabase.getInstance(app);
        taskRepository = new TaskRepository(app);
        taskDao = database.taskDao();
        taskStatusLogDao = database.taskStatusLogDao();
        adminUid = SmokeTestSupport.seedAndLoginAdmin();
    }

    @Test
    public void createStartCompleteDoneTask_createsStatusLogsWithLocation() throws Exception {
        String marker = UUID.randomUUID().toString().substring(0, 8);
        long now = System.currentTimeMillis();

        TaskEntity task = new TaskEntity();
        task.setDate(DateUtils.todayIsoDate());
        task.setAreaPlace("Smoke Task " + marker);
        task.setNotes("Task flow smoke test");
        task.setAssignedToUserId(adminUid);
        task.setStatus(TaskStatus.PENDING);
        task.setCreatedAt(now);
        task.setUpdatedAt(now);
        task.setCreatedByUserId(adminUid);
        task.setUpdatedByUserId(adminUid);
        task.setSyncStatus(SyncStatus.PENDING);
        task.setLastSyncedAt(0L);
        task.setDeleted(false);

        awaitBasicCallback(callback -> taskRepository.saveTask(task, callback), "saveTask");

        TaskEntity localTask = findTaskByMarker(marker);
        assertNotNull(localTask);
        long taskLocalId = localTask.getLocalId();

        awaitTaskActionCallback(callback -> taskRepository.startTask(
                taskLocalId,
                adminUid,
                LocationSnapshot.notCaptured(),
                false,
                callback
        ), "startTask");

        awaitBasicCallback(callback -> taskRepository.completeTask(
                taskLocalId,
                adminUid,
                LocationSnapshot.notCaptured(),
                callback
        ), "completeTask");

        awaitBasicCallback(callback -> taskRepository.markTaskDone(
                taskLocalId,
                adminUid,
                LocationSnapshot.missingPermission(),
                callback
        ), "markTaskDone");

        TaskEntity doneTask = taskDao.getTaskByLocalIdSync(taskLocalId);
        assertNotNull(doneTask);
        assertEquals(TaskStatus.DONE, doneTask.getStatus());

        List<TaskStatusLogEntity> logs = taskStatusLogDao.getPendingUploadsSync();
        int matchedLogs = 0;
        boolean hasStarted = false;
        boolean hasCompleted = false;
        boolean hasDone = false;
        for (TaskStatusLogEntity logEntity : logs) {
            if (logEntity.getTaskLocalId() != taskLocalId) {
                continue;
            }
            matchedLogs++;
            assertNotNull("Latitude should be present", logEntity.getLat());
            assertNotNull("Longitude should be present", logEntity.getLng());
            if (TaskStatus.STARTED.equals(logEntity.getStatus())) {
                hasStarted = true;
            } else if (TaskStatus.COMPLETED.equals(logEntity.getStatus())) {
                hasCompleted = true;
            } else if (TaskStatus.DONE.equals(logEntity.getStatus())) {
                hasDone = true;
            }
        }
        assertTrue("Expected at least 3 logs for STARTED/COMPLETED/DONE", matchedLogs >= 3);
        assertTrue("Missing STARTED log", hasStarted);
        assertTrue("Missing COMPLETED log", hasCompleted);
        assertTrue("Missing DONE log", hasDone);

        SmokeTestSupport.assertSyncNowWorks();
    }

    private TaskEntity findTaskByMarker(@NonNull String marker) {
        List<TaskEntity> tasks = taskDao.getTasksForAssigneeSync(adminUid);
        for (TaskEntity taskEntity : tasks) {
            if (taskEntity.getAreaPlace() != null && taskEntity.getAreaPlace().contains(marker)) {
                return taskEntity;
            }
        }
        return null;
    }

    private void awaitBasicCallback(@NonNull BasicStarter starter,
                                    @NonNull String operationName) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<String> errorRef = new AtomicReference<>();
        starter.start(new TaskRepository.BasicCallback() {
            @Override
            public void onSuccess() {
                latch.countDown();
            }

            @Override
            public void onError(@NonNull String message) {
                errorRef.set(message);
                latch.countDown();
            }
        });
        assertTrue(operationName + " timed out", latch.await(20, TimeUnit.SECONDS));
        if (errorRef.get() != null) {
            throw new AssertionError(operationName + " failed: " + errorRef.get());
        }
    }

    private void awaitTaskActionCallback(@NonNull ActionStarter starter,
                                         @NonNull String operationName) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<String> errorRef = new AtomicReference<>();
        starter.start(new TaskRepository.TaskActionCallback() {
            @Override
            public void onSuccess() {
                latch.countDown();
            }

            @Override
            public void onConflict(@NonNull TaskEntity activeTask) {
                errorRef.set("conflict with task " + activeTask.getLocalId());
                latch.countDown();
            }

            @Override
            public void onError(@NonNull String message) {
                errorRef.set(message);
                latch.countDown();
            }
        });
        assertTrue(operationName + " timed out", latch.await(20, TimeUnit.SECONDS));
        if (errorRef.get() != null) {
            throw new AssertionError(operationName + " failed: " + errorRef.get());
        }
    }

    private interface BasicStarter {
        void start(@NonNull TaskRepository.BasicCallback callback);
    }

    private interface ActionStarter {
        void start(@NonNull TaskRepository.TaskActionCallback callback);
    }
}
