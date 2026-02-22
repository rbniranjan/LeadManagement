package com.krishigyan.LeadManagement.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.krishigyan.LeadManagement.data.local.entity.LeadEntity;
import com.krishigyan.LeadManagement.data.local.entity.StudentEntity;
import com.krishigyan.LeadManagement.data.repository.LeadRepository;
import com.krishigyan.LeadManagement.utils.SyncManager;
import com.krishigyan.LeadManagement.utils.UserSession;

import java.util.List;

public class CreateEditLeadViewModel extends AndroidViewModel {

    public static final class SaveEvent {
        public static final int TYPE_SAVED = 1;
        public static final int TYPE_LEAD_EXISTS = 2;
        public static final int TYPE_ERROR = 3;

        private final int type;
        private final String leadPhone;
        private final String message;

        SaveEvent(int type, @Nullable String leadPhone, @Nullable String message) {
            this.type = type;
            this.leadPhone = leadPhone;
            this.message = message;
        }

        public int getType() {
            return type;
        }

        @Nullable
        public String getLeadPhone() {
            return leadPhone;
        }

        @Nullable
        public String getMessage() {
            return message;
        }
    }

    private final LeadRepository leadRepository;
    private final SyncManager syncManager;
    private final MutableLiveData<SaveEvent> saveEvent = new MutableLiveData<>();
    private final MutableLiveData<Boolean> saving = new MutableLiveData<>(false);

    public CreateEditLeadViewModel(@NonNull Application application) {
        super(application);
        leadRepository = new LeadRepository(application);
        syncManager = new SyncManager(application);
    }

    public LiveData<LeadEntity> loadLead(@NonNull String leadPhone) {
        return leadRepository.getLeadByPhone(leadPhone);
    }

    public LiveData<List<StudentEntity>> loadStudents(@NonNull String leadPhone) {
        return leadRepository.getStudentsByLeadPhone(leadPhone);
    }

    public LiveData<SaveEvent> getSaveEvent() {
        return saveEvent;
    }

    public LiveData<Boolean> getSaving() {
        return saving;
    }

    public void clearSaveEvent() {
        saveEvent.setValue(null);
    }

    public void saveLeadAndStudents(@NonNull String mode,
                                    @NonNull LeadEntity lead,
                                    @NonNull List<StudentEntity> students) {
        saving.setValue(true);
        if (CreateEditLeadMode.CREATE.equals(mode)) {
            leadRepository.findLeadByPhone(lead.getPhone(), existingLead -> {
                if (existingLead != null) {
                    saving.setValue(false);
                    saveEvent.setValue(new SaveEvent(
                            SaveEvent.TYPE_LEAD_EXISTS,
                            existingLead.getPhone(),
                            null
                    ));
                } else {
                    persistLeadAndStudents(lead, students, true);
                }
            });
            return;
        }

        persistLeadAndStudents(lead, students, false);
    }

    private void persistLeadAndStudents(@NonNull LeadEntity lead,
                                        @NonNull List<StudentEntity> students,
                                        boolean autoTagActiveTask) {
        leadRepository.saveLeadAndStudents(lead, students, autoTagActiveTask, new LeadRepository.SaveCallback() {
            @Override
            public void onSuccess() {
                syncManager.syncNowAsync(UserSession.getCurrentUserId(), null);
                saving.setValue(false);
                saveEvent.setValue(new SaveEvent(SaveEvent.TYPE_SAVED, lead.getPhone(), null));
            }

            @Override
            public void onError(Throwable throwable) {
                saving.setValue(false);
                saveEvent.setValue(new SaveEvent(
                        SaveEvent.TYPE_ERROR,
                        lead.getPhone(),
                        throwable != null ? throwable.getMessage() : null
                ));
            }
        });
    }
}
