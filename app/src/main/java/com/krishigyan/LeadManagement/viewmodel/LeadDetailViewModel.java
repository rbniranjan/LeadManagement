package com.krishigyan.LeadManagement.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;

import com.krishigyan.LeadManagement.data.local.entity.FollowUpEntity;
import com.krishigyan.LeadManagement.data.local.entity.LeadEntity;
import com.krishigyan.LeadManagement.data.local.entity.StudentEntity;
import com.krishigyan.LeadManagement.data.repository.LeadRepository;
import com.krishigyan.LeadManagement.utils.SyncManager;
import com.krishigyan.LeadManagement.utils.UserSession;

import java.util.List;

public class LeadDetailViewModel extends AndroidViewModel {

    public interface ActionListener {
        void onSuccess();

        void onError(@Nullable String message);
    }

    private final LeadRepository leadRepository;
    private final SyncManager syncManager;
    private final MutableLiveData<String> leadPhoneLiveData = new MutableLiveData<>();

    private final LiveData<LeadEntity> lead;
    private final LiveData<List<StudentEntity>> students;
    private final LiveData<List<FollowUpEntity>> followups;

    public LeadDetailViewModel(@NonNull Application application) {
        super(application);
        leadRepository = new LeadRepository(application);
        syncManager = new SyncManager(application);
        lead = Transformations.switchMap(
                leadPhoneLiveData,
                leadRepositoryPhone -> leadRepository.getLeadByPhone(leadRepositoryPhone)
        );
        students = Transformations.switchMap(
                leadPhoneLiveData,
                leadRepositoryPhone -> leadRepository.getStudentsByLeadPhone(leadRepositoryPhone)
        );
        followups = Transformations.switchMap(
                leadPhoneLiveData,
                leadRepositoryPhone -> leadRepository.getFollowUpsByLeadPhone(leadRepositoryPhone)
        );
    }

    public void loadLeadDetail(@NonNull String leadPhone) {
        leadPhoneLiveData.setValue(leadPhone);
    }

    public LiveData<LeadEntity> getLead() {
        return lead;
    }

    public LiveData<List<StudentEntity>> getStudents() {
        return students;
    }

    public LiveData<List<FollowUpEntity>> getFollowups() {
        return followups;
    }

    public void addFollowUp(@NonNull String leadPhone,
                            @NonNull String followUpType,
                            @NonNull String followUpOutcome,
                            long nextFollowUpAt,
                            @Nullable String notes) {
        addFollowUp(leadPhone, followUpType, followUpOutcome, nextFollowUpAt, notes, null);
    }

    public void addFollowUp(@NonNull String leadPhone,
                            @NonNull String followUpType,
                            @NonNull String followUpOutcome,
                            long nextFollowUpAt,
                            @Nullable String notes,
                            @Nullable ActionListener actionListener) {
        leadRepository.addFollowUp(
                leadPhone,
                followUpType,
                followUpOutcome,
                nextFollowUpAt,
                notes,
                UserSession.getCurrentUserId(),
                new LeadRepository.ActionCallback() {
                    @Override
                    public void onSuccess() {
                        syncManager.syncNowAsync(UserSession.getCurrentUserId(), null);
                        if (actionListener != null) {
                            actionListener.onSuccess();
                        }
                    }

                    @Override
                    public void onError(@Nullable Throwable throwable) {
                        if (actionListener != null) {
                            actionListener.onError(throwable == null ? null : throwable.getMessage());
                        }
                    }
                }
        );
    }

    public void markAdmissionDone(@NonNull String leadPhone,
                                  @Nullable ActionListener actionListener) {
        updateLeadStatus(leadPhone, "CONVERTED", actionListener);
    }

    public void updateLeadStatus(@NonNull String leadPhone,
                                 @NonNull String status,
                                 @Nullable ActionListener actionListener) {
        leadRepository.updateLeadStatus(
                leadPhone,
                status,
                UserSession.getCurrentUserId(),
                new LeadRepository.ActionCallback() {
                    @Override
                    public void onSuccess() {
                        syncManager.syncNowAsync(UserSession.getCurrentUserId(), null);
                        if (actionListener != null) {
                            actionListener.onSuccess();
                        }
                    }

                    @Override
                    public void onError(@Nullable Throwable throwable) {
                        if (actionListener != null) {
                            actionListener.onError(throwable == null ? null : throwable.getMessage());
                        }
                    }
                }
        );
    }
}
