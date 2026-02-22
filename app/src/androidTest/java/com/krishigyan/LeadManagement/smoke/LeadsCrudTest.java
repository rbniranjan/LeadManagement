package com.krishigyan.LeadManagement.smoke;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.krishigyan.LeadManagement.data.local.dao.FollowUpDao;
import com.krishigyan.LeadManagement.data.local.dao.LeadDao;
import com.krishigyan.LeadManagement.data.local.dao.StudentDao;
import com.krishigyan.LeadManagement.data.local.db.AppDatabase;
import com.krishigyan.LeadManagement.data.local.entity.FollowUpEntity;
import com.krishigyan.LeadManagement.data.local.entity.LeadEntity;
import com.krishigyan.LeadManagement.data.local.entity.StudentEntity;
import com.krishigyan.LeadManagement.data.repository.LeadRepository;
import com.krishigyan.LeadManagement.utils.DateUtils;
import com.krishigyan.LeadManagement.utils.SyncStatus;
import com.krishigyan.LeadManagement.utils.UserSession;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

@RunWith(AndroidJUnit4.class)
public class LeadsCrudTest {

    private Application app;
    private AppDatabase database;
    private LeadRepository leadRepository;
    private LeadDao leadDao;
    private StudentDao studentDao;
    private FollowUpDao followUpDao;
    private String adminUid;

    @Before
    public void setUp() throws Exception {
        SmokeTestSupport.assertEmulatorModeEnabled();
        app = SmokeTestSupport.app();
        database = AppDatabase.getInstance(app);
        leadRepository = new LeadRepository(app);
        leadDao = database.leadDao();
        studentDao = database.studentDao();
        followUpDao = database.followUpDao();
        adminUid = SmokeTestSupport.seedAndLoginAdmin();
    }

    @Test
    public void createEditAndFollowUp_updatesLeadAndDateBuckets() throws Exception {
        long now = System.currentTimeMillis();
        long startOfDay = DateUtils.todayStartMillis();
        long endOfDay = DateUtils.todayEndMillis();

        String leadPhoneDue = "+919000000101";
        String leadPhoneOverdue = "+919000000102";

        LeadEntity dueLead = createLeadEntity(leadPhoneDue, "Due Parent", startOfDay + 2 * 60_000L, now);
        List<StudentEntity> dueStudents = new ArrayList<>();
        dueStudents.add(createStudent("Student A", "5th", now));
        awaitSaveLead(dueLead, dueStudents);

        LeadEntity overdueLead = createLeadEntity(leadPhoneOverdue, "Overdue Parent", startOfDay - 5_000L, now);
        List<StudentEntity> overdueStudents = new ArrayList<>();
        overdueStudents.add(createStudent("Student B", "6th", now));
        awaitSaveLead(overdueLead, overdueStudents);

        LeadEntity localDue = leadDao.getLeadByPhoneSync(leadPhoneDue);
        LeadEntity localOverdue = leadDao.getLeadByPhoneSync(leadPhoneOverdue);
        assertNotNull(localDue);
        assertNotNull(localOverdue);
        assertEquals(2, leadDao.countAllLeads());
        assertEquals(1, studentDao.getStudentsByLeadPhone(leadPhoneDue).size());

        // Edit same lead (phone immutable business key).
        LeadEntity editDue = createLeadEntity(leadPhoneDue, "Due Parent Edited", startOfDay + 3 * 60_000L, now + 1000L);
        editDue.setAddress("Updated address");
        List<StudentEntity> editedStudents = studentDao.getStudentsByLeadPhone(leadPhoneDue);
        awaitSaveLead(editDue, editedStudents);

        LeadEntity editedLocalDue = leadDao.getLeadByPhoneSync(leadPhoneDue);
        assertNotNull(editedLocalDue);
        assertEquals("Due Parent Edited", editedLocalDue.getParentName());
        assertEquals(2, leadDao.countAllLeads());

        long nextFollowUpAt = startOfDay + 10 * 60_000L;
        awaitAddFollowUp(leadPhoneDue, "Call", "Interested", nextFollowUpAt, "Smoke follow-up");

        LeadEntity followedLead = leadDao.getLeadByPhoneSync(leadPhoneDue);
        assertNotNull(followedLead);
        assertTrue(followedLead.getLastFollowedUpAt() > 0L);
        assertEquals(nextFollowUpAt, followedLead.getNextFollowUpAt());

        List<FollowUpEntity> pendingFollowUps = followUpDao.getPendingUploadsSync();
        boolean foundFollowUp = false;
        for (FollowUpEntity followUpEntity : pendingFollowUps) {
            if (leadPhoneDue.equals(followUpEntity.getLeadPhone())) {
                foundFollowUp = true;
                break;
            }
        }
        assertTrue("Expected follow-up row for edited lead", foundFollowUp);

        int dueTodayCount = leadDao.countDueToday(startOfDay, endOfDay);
        int overdueCount = leadDao.countOverdue(startOfDay);
        assertTrue("Due today count should be >= 1", dueTodayCount >= 1);
        assertTrue("Overdue count should be >= 1", overdueCount >= 1);

        SmokeTestSupport.assertSyncNowWorks();
    }

    private LeadEntity createLeadEntity(@NonNull String phone,
                                        @NonNull String parentName,
                                        long nextFollowUpAt,
                                        long now) {
        LeadEntity lead = new LeadEntity(phone);
        lead.setServerId(phone);
        lead.setParentName(parentName);
        lead.setArea("Smoke Area");
        lead.setAddress("Smoke Address");
        lead.setInterestedIn("SCHOOL");
        lead.setStatus("NEW");
        lead.setNextFollowUpAt(nextFollowUpAt);
        lead.setLastFollowedUpAt(0L);
        lead.setCreatedAt(now);
        lead.setUpdatedAt(now);
        lead.setCreatedByUserId(adminUid);
        lead.setUpdatedByUserId(adminUid);
        lead.setLastFollowedUpByUserId(adminUid);
        lead.setSyncStatus(SyncStatus.PENDING);
        lead.setLastSyncedAt(0L);
        lead.setDeleted(false);
        return lead;
    }

    private StudentEntity createStudent(@NonNull String name, @NonNull String classSeeking, long now) {
        StudentEntity student = new StudentEntity();
        student.setName(name);
        student.setClassSeeking(classSeeking);
        student.setCreatedAt(now);
        student.setUpdatedAt(now);
        student.setCreatedByUserId(adminUid);
        student.setUpdatedByUserId(adminUid);
        student.setSyncStatus(SyncStatus.PENDING);
        student.setLastSyncedAt(0L);
        student.setDeleted(false);
        return student;
    }

    private void awaitSaveLead(@NonNull LeadEntity lead, @NonNull List<StudentEntity> students) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Throwable> errorRef = new AtomicReference<>();
        leadRepository.saveLeadAndStudents(lead, students, new LeadRepository.SaveCallback() {
            @Override
            public void onSuccess() {
                latch.countDown();
            }

            @Override
            public void onError(Throwable throwable) {
                errorRef.set(throwable);
                latch.countDown();
            }
        });
        assertTrue("saveLeadAndStudents timed out", latch.await(20, TimeUnit.SECONDS));
        if (errorRef.get() != null) {
            throw new AssertionError("saveLeadAndStudents failed", errorRef.get());
        }
    }

    private void awaitAddFollowUp(@NonNull String leadPhone,
                                  @NonNull String type,
                                  @NonNull String outcome,
                                  long nextFollowUpAt,
                                  @NonNull String notes) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Throwable> errorRef = new AtomicReference<>();
        leadRepository.addFollowUp(
                leadPhone,
                type,
                outcome,
                nextFollowUpAt,
                notes,
                UserSession.getCurrentUserId(),
                new LeadRepository.ActionCallback() {
                    @Override
                    public void onSuccess() {
                        latch.countDown();
                    }

                    @Override
                    public void onError(Throwable throwable) {
                        errorRef.set(throwable);
                        latch.countDown();
                    }
                }
        );
        assertTrue("addFollowUp timed out", latch.await(20, TimeUnit.SECONDS));
        if (errorRef.get() != null) {
            throw new AssertionError("addFollowUp failed", errorRef.get());
        }
    }
}
