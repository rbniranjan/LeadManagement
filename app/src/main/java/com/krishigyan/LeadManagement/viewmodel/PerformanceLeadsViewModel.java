package com.krishigyan.LeadManagement.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.krishigyan.LeadManagement.data.local.entity.LeadEntity;
import com.krishigyan.LeadManagement.data.repository.PerformanceRepository;

import java.util.Collections;
import java.util.List;

public class PerformanceLeadsViewModel extends AndroidViewModel {

    private final PerformanceRepository performanceRepository;
    private final MutableLiveData<List<LeadEntity>> leads = new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);

    public PerformanceLeadsViewModel(@NonNull Application application) {
        super(application);
        performanceRepository = new PerformanceRepository(application);
    }

    public LiveData<List<LeadEntity>> getLeads() {
        return leads;
    }

    public LiveData<Boolean> getLoading() {
        return loading;
    }

    public void loadLeads(@NonNull String filterType,
                          long fromMillis,
                          long toMillis,
                          @Nullable String userId,
                          @Nullable String areaQuery) {
        loading.setValue(true);
        performanceRepository.loadLeadsForFilter(
                filterType,
                fromMillis,
                toMillis,
                userId,
                areaQuery,
                new PerformanceRepository.LeadsCallback() {
                    @Override
                    public void onLoaded(@NonNull List<LeadEntity> results) {
                        leads.postValue(results);
                        loading.postValue(false);
                    }

                    @Override
                    public void onError(@NonNull String message) {
                        leads.postValue(Collections.emptyList());
                        loading.postValue(false);
                    }
                }
        );
    }
}
