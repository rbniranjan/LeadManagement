package com.krishigyan.LeadManagement.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.krishigyan.LeadManagement.data.local.entity.LeadEntity;
import com.krishigyan.LeadManagement.data.repository.LeadRepository;
import com.krishigyan.LeadManagement.utils.ValidationUtils;

import java.util.Calendar;
import java.util.List;

public class LeadsViewModel extends AndroidViewModel {

    public static final String CLASS_FILTER_ALL = "ALL";
    public static final String STATUS_FILTER_ALL = "ALL";

    private final LeadRepository leadRepository;
    private final MutableLiveData<String> searchQuery = new MutableLiveData<>("");
    private final MutableLiveData<String> classFilter = new MutableLiveData<>(CLASS_FILTER_ALL);
    private final MutableLiveData<String> statusFilter = new MutableLiveData<>(STATUS_FILTER_ALL);

    private LiveData<List<LeadEntity>> allLeads;
    private LiveData<List<LeadEntity>> overdueLeads;
    private LiveData<List<LeadEntity>> dueTodayLeads;

    public LeadsViewModel(@NonNull Application application) {
        super(application);
        leadRepository = new LeadRepository(application);
        refreshLeadBuckets();
    }

    public void refreshLeadBuckets() {
        long now = System.currentTimeMillis();
        long[] bounds = getTodayBounds();

        allLeads = leadRepository.getAllLeads();
        overdueLeads = leadRepository.getOverdueLeads(now);
        dueTodayLeads = leadRepository.getDueTodayLeads(bounds[0], bounds[1]);
    }

    public LiveData<List<LeadEntity>> getAllLeads() {
        return allLeads;
    }

    public LiveData<List<LeadEntity>> getOverdueLeads() {
        return overdueLeads;
    }

    public LiveData<List<LeadEntity>> getDueTodayLeads() {
        return dueTodayLeads;
    }

    public LiveData<List<LeadEntity>> searchLeads(String query) {
        return leadRepository.searchLeads(query);
    }

    public LiveData<String> getSearchQuery() {
        return searchQuery;
    }

    public void setSearchQuery(String query) {
        searchQuery.setValue(ValidationUtils.sanitizeSearchQuery(query));
    }

    public LiveData<String> getClassFilter() {
        return classFilter;
    }

    public void setClassFilter(String classValue) {
        if (classValue == null || classValue.trim().isEmpty()) {
            classFilter.setValue(CLASS_FILTER_ALL);
            return;
        }
        classFilter.setValue(classValue.trim());
    }

    public LiveData<String> getStatusFilter() {
        return statusFilter;
    }

    public void setStatusFilter(String statusValue) {
        if (statusValue == null || statusValue.trim().isEmpty()) {
            statusFilter.setValue(STATUS_FILTER_ALL);
            return;
        }
        statusFilter.setValue(statusValue.trim());
    }

    private long[] getTodayBounds() {
        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        long start = calendar.getTimeInMillis();

        calendar.add(Calendar.DAY_OF_MONTH, 1);
        calendar.add(Calendar.MILLISECOND, -1);
        long end = calendar.getTimeInMillis();

        return new long[]{start, end};
    }
}
