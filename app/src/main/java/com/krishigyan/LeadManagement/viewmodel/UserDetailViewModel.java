package com.krishigyan.LeadManagement.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;

import com.krishigyan.LeadManagement.data.local.entity.LeadEntity;
import com.krishigyan.LeadManagement.data.local.entity.UserEntity;
import com.krishigyan.LeadManagement.data.repository.UserRepository;

import java.util.List;

public class UserDetailViewModel extends AndroidViewModel {

    private final UserRepository userRepository;
    private final MutableLiveData<String> userIdLiveData = new MutableLiveData<>();
    private final LiveData<UserEntity> user;
    private final LiveData<List<LeadEntity>> leads;

    public UserDetailViewModel(@NonNull Application application) {
        super(application);
        userRepository = new UserRepository(application);
        user = Transformations.switchMap(
                userIdLiveData,
                userId -> userRepository.getUserById(userId)
        );
        leads = Transformations.switchMap(
                userIdLiveData,
                userId -> userRepository.getLeadsByCreatedByUserId(userId)
        );
    }

    public void load(@NonNull String userId) {
        userIdLiveData.setValue(userId);
    }

    public LiveData<UserEntity> getUser() {
        return user;
    }

    public LiveData<List<LeadEntity>> getLeads() {
        return leads;
    }
}
