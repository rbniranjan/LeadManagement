package com.krishigyan.LeadManagement.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.krishigyan.LeadManagement.data.local.entity.UserEntity;
import com.krishigyan.LeadManagement.data.local.model.PerformanceFilters;
import com.krishigyan.LeadManagement.data.local.model.PerformanceKpi;
import com.krishigyan.LeadManagement.data.local.model.PerformanceReport;
import com.krishigyan.LeadManagement.data.local.model.StaffPerformanceItem;
import com.krishigyan.LeadManagement.data.repository.PerformanceRepository;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;

public class PerformanceViewModel extends AndroidViewModel {

    private final PerformanceRepository performanceRepository;

    private final MutableLiveData<PerformanceFilters> filterState = new MutableLiveData<>();
    private final MutableLiveData<PerformanceKpi> kpi = new MutableLiveData<>();
    private final MutableLiveData<List<StaffPerformanceItem>> staffPerformance =
            new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<List<UserEntity>> staffOptions =
            new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);

    public PerformanceViewModel(@NonNull Application application) {
        super(application);
        performanceRepository = new PerformanceRepository(application);
        kpi.setValue(new PerformanceKpi());
        resetFilters();
    }

    public LiveData<PerformanceFilters> getFilterState() {
        return filterState;
    }

    public LiveData<PerformanceKpi> getKpi() {
        return kpi;
    }

    public LiveData<List<StaffPerformanceItem>> getStaffPerformance() {
        return staffPerformance;
    }

    public LiveData<List<UserEntity>> getStaffOptions() {
        return staffOptions;
    }

    public LiveData<Boolean> getLoading() {
        return loading;
    }

    public void loadStaffOptions(@NonNull String roleFilter) {
        performanceRepository.loadStaffOptions(roleFilter, users ->
                staffOptions.postValue(new ArrayList<>(users)));
    }

    public void applyFilters(@NonNull PerformanceFilters filters) {
        PerformanceFilters sanitizedFilters = sanitize(filters);
        filterState.setValue(sanitizedFilters);
        loadStaffOptions(sanitizedFilters.getRole());
        loading.setValue(true);

        performanceRepository.loadReport(sanitizedFilters, new PerformanceRepository.ReportCallback() {
            @Override
            public void onLoaded(@NonNull PerformanceReport report) {
                kpi.postValue(report.getKpi());
                staffPerformance.postValue(report.getStaffPerformanceItems());
                loading.postValue(false);
            }

            @Override
            public void onError(@NonNull String message) {
                kpi.postValue(new PerformanceKpi());
                staffPerformance.postValue(Collections.emptyList());
                loading.postValue(false);
            }
        });
    }

    public void resetFilters() {
        PerformanceFilters filters = new PerformanceFilters();
        long todayStart = startOfDay(System.currentTimeMillis());
        long todayEnd = endOfDay(todayStart);
        long sevenDayStart = todayStart - (6L * 24L * 60L * 60L * 1000L);

        filters.setFromMillis(sevenDayStart);
        filters.setToMillis(todayEnd);
        filters.setRole(PerformanceFilters.ROLE_ALL);
        filters.setStaffUserId(null);
        filters.setAreaQuery(null);
        applyFilters(filters);
    }

    @NonNull
    private PerformanceFilters sanitize(@NonNull PerformanceFilters filters) {
        PerformanceFilters copy = new PerformanceFilters();
        copy.setFromMillis(Math.min(filters.getFromMillis(), filters.getToMillis()));
        copy.setToMillis(Math.max(filters.getFromMillis(), filters.getToMillis()));
        copy.setRole(filters.getRole() == null ? PerformanceFilters.ROLE_ALL : filters.getRole());
        copy.setStaffUserId(filters.getStaffUserId());
        copy.setAreaQuery(filters.getAreaQuery());
        return copy;
    }

    private long startOfDay(long timeMillis) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(timeMillis);
        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        return calendar.getTimeInMillis();
    }

    private long endOfDay(long startOfDayMillis) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(startOfDayMillis);
        calendar.add(Calendar.DAY_OF_MONTH, 1);
        calendar.add(Calendar.MILLISECOND, -1);
        return calendar.getTimeInMillis();
    }
}
