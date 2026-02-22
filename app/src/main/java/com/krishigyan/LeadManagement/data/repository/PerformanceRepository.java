package com.krishigyan.LeadManagement.data.repository;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.krishigyan.LeadManagement.data.local.dao.FollowUpDao;
import com.krishigyan.LeadManagement.data.local.dao.LeadDao;
import com.krishigyan.LeadManagement.data.local.dao.UserDao;
import com.krishigyan.LeadManagement.data.local.db.AppDatabase;
import com.krishigyan.LeadManagement.data.local.entity.LeadEntity;
import com.krishigyan.LeadManagement.data.local.entity.UserEntity;
import com.krishigyan.LeadManagement.data.local.model.PerformanceFilters;
import com.krishigyan.LeadManagement.data.local.model.PerformanceKpi;
import com.krishigyan.LeadManagement.data.local.model.PerformanceReport;
import com.krishigyan.LeadManagement.data.local.model.StaffPerformanceItem;
import com.krishigyan.LeadManagement.utils.PerformanceLeadFilterType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class PerformanceRepository {

    public interface StaffOptionsCallback {
        void onLoaded(@NonNull List<UserEntity> users);
    }

    public interface ReportCallback {
        void onLoaded(@NonNull PerformanceReport report);

        void onError(@NonNull String message);
    }

    public interface LeadsCallback {
        void onLoaded(@NonNull List<LeadEntity> leads);

        void onError(@NonNull String message);
    }

    private final LeadDao leadDao;
    private final FollowUpDao followUpDao;
    private final UserDao userDao;
    private final ExecutorService ioExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public PerformanceRepository(@NonNull Application application) {
        AppDatabase database = AppDatabase.getInstance(application);
        leadDao = database.leadDao();
        followUpDao = database.followUpDao();
        userDao = database.userDao();
    }

    public void loadStaffOptions(@NonNull String roleFilter, @NonNull StaffOptionsCallback callback) {
        ioExecutor.execute(() -> {
            List<UserEntity> users = getUsersForRole(roleFilter);
            mainHandler.post(() -> callback.onLoaded(users));
        });
    }

    public void loadReport(@NonNull PerformanceFilters filters, @NonNull ReportCallback callback) {
        ioExecutor.execute(() -> {
            try {
                PerformanceReport report = buildReport(filters);
                mainHandler.post(() -> callback.onLoaded(report));
            } catch (Throwable throwable) {
                String message = throwable.getMessage() == null
                        ? "Unable to load performance report."
                        : throwable.getMessage();
                mainHandler.post(() -> callback.onError(message));
            }
        });
    }

    public void loadLeadsForFilter(@NonNull String filterType,
                                   long fromMillis,
                                   long toMillis,
                                   @Nullable String userId,
                                   @Nullable String areaQuery,
                                   @NonNull LeadsCallback callback) {
        ioExecutor.execute(() -> {
            try {
                String cleanUserId = emptyToNull(userId);
                String cleanArea = emptyToNull(areaQuery);
                List<LeadEntity> leads;

                if (PerformanceLeadFilterType.FOLLOWED_UP_BY.equals(filterType)) {
                    leads = leadDao.getLeadsWithFollowUps(fromMillis, toMillis, cleanUserId, cleanArea);
                } else if (PerformanceLeadFilterType.CONVERTED.equals(filterType)) {
                    leads = leadDao.getConvertedLeads(fromMillis, toMillis, cleanUserId, cleanArea);
                } else if (PerformanceLeadFilterType.OVERDUE.equals(filterType)) {
                    leads = leadDao.getOverdueLeadsForReport(System.currentTimeMillis(), cleanArea);
                } else {
                    leads = leadDao.getLeadsCreated(fromMillis, toMillis, cleanUserId, cleanArea);
                }

                List<LeadEntity> safeLeads = leads == null ? Collections.emptyList() : leads;
                mainHandler.post(() -> callback.onLoaded(safeLeads));
            } catch (Throwable throwable) {
                String message = throwable.getMessage() == null
                        ? "Unable to load leads."
                        : throwable.getMessage();
                mainHandler.post(() -> callback.onError(message));
            }
        });
    }

    @NonNull
    private PerformanceReport buildReport(@NonNull PerformanceFilters filters) {
        String cleanArea = emptyToNull(filters.getAreaQuery());
        String cleanStaffUserId = emptyToNull(filters.getStaffUserId());

        List<UserEntity> usersByRole = getUsersForRole(filters.getRole());
        List<UserEntity> staffRows = getUsersForRows(usersByRole, cleanStaffUserId);

        PerformanceKpi kpi = new PerformanceKpi();
        kpi.setTotalLeadsCreated(resolveLeadCreatedCount(filters, usersByRole, cleanStaffUserId, cleanArea));
        kpi.setTotalFollowUpsLogged(resolveFollowUpCount(filters, usersByRole, cleanStaffUserId));
        kpi.setTotalConversions(resolveConversionCount(filters, usersByRole, cleanStaffUserId, cleanArea));
        kpi.setTotalOverdueFollowUps(leadDao.countOverdue(System.currentTimeMillis(), cleanArea));

        List<StaffPerformanceItem> staffMetrics = new ArrayList<>();
        for (UserEntity user : staffRows) {
            StaffPerformanceItem item = new StaffPerformanceItem();
            item.setUserId(user.getUserId());
            item.setName(user.getName());
            item.setRole(user.getRole());
            item.setLeadsCreatedCount(leadDao.countLeadsCreated(
                    filters.getFromMillis(),
                    filters.getToMillis(),
                    user.getUserId(),
                    cleanArea
            ));
            item.setFollowUpsLoggedCount(followUpDao.countFollowUps(
                    filters.getFromMillis(),
                    filters.getToMillis(),
                    user.getUserId()
            ));
            item.setConvertedCount(leadDao.countConverted(
                    filters.getFromMillis(),
                    filters.getToMillis(),
                    user.getUserId(),
                    cleanArea
            ));
            staffMetrics.add(item);
        }

        staffMetrics.sort(
                Comparator.comparingInt(StaffPerformanceItem::getConvertedCount).reversed()
                        .thenComparing(Comparator.comparingInt(StaffPerformanceItem::getLeadsCreatedCount).reversed())
                        .thenComparing(StaffPerformanceItem::getName)
        );

        PerformanceReport report = new PerformanceReport();
        report.setKpi(kpi);
        report.setStaffPerformanceItems(staffMetrics);
        return report;
    }

    private int resolveLeadCreatedCount(@NonNull PerformanceFilters filters,
                                        @NonNull List<UserEntity> usersByRole,
                                        @Nullable String selectedUserId,
                                        @Nullable String areaQuery) {
        if (selectedUserId != null) {
            return leadDao.countLeadsCreated(
                    filters.getFromMillis(),
                    filters.getToMillis(),
                    selectedUserId,
                    areaQuery
            );
        }
        if (PerformanceFilters.ROLE_ALL.equals(filters.getRole())) {
            return leadDao.countLeadsCreated(
                    filters.getFromMillis(),
                    filters.getToMillis(),
                    null,
                    areaQuery
            );
        }
        int total = 0;
        for (UserEntity user : usersByRole) {
            total += leadDao.countLeadsCreated(
                    filters.getFromMillis(),
                    filters.getToMillis(),
                    user.getUserId(),
                    areaQuery
            );
        }
        return total;
    }

    private int resolveFollowUpCount(@NonNull PerformanceFilters filters,
                                     @NonNull List<UserEntity> usersByRole,
                                     @Nullable String selectedUserId) {
        if (selectedUserId != null) {
            return followUpDao.countFollowUps(filters.getFromMillis(), filters.getToMillis(), selectedUserId);
        }
        if (PerformanceFilters.ROLE_ALL.equals(filters.getRole())) {
            return followUpDao.countFollowUps(filters.getFromMillis(), filters.getToMillis(), null);
        }
        int total = 0;
        for (UserEntity user : usersByRole) {
            total += followUpDao.countFollowUps(filters.getFromMillis(), filters.getToMillis(), user.getUserId());
        }
        return total;
    }

    private int resolveConversionCount(@NonNull PerformanceFilters filters,
                                       @NonNull List<UserEntity> usersByRole,
                                       @Nullable String selectedUserId,
                                       @Nullable String areaQuery) {
        if (selectedUserId != null) {
            return leadDao.countConverted(
                    filters.getFromMillis(),
                    filters.getToMillis(),
                    selectedUserId,
                    areaQuery
            );
        }
        if (PerformanceFilters.ROLE_ALL.equals(filters.getRole())) {
            return leadDao.countConverted(filters.getFromMillis(), filters.getToMillis(), null, areaQuery);
        }
        int total = 0;
        for (UserEntity user : usersByRole) {
            total += leadDao.countConverted(
                    filters.getFromMillis(),
                    filters.getToMillis(),
                    user.getUserId(),
                    areaQuery
            );
        }
        return total;
    }

    @NonNull
    private List<UserEntity> getUsersForRows(@NonNull List<UserEntity> usersByRole,
                                             @Nullable String selectedUserId) {
        if (selectedUserId == null) {
            return usersByRole;
        }
        for (UserEntity user : usersByRole) {
            if (selectedUserId.equals(user.getUserId())) {
                return Collections.singletonList(user);
            }
        }
        UserEntity selectedUser = userDao.getByUserIdSync(selectedUserId);
        if (selectedUser == null) {
            return Collections.emptyList();
        }
        return Collections.singletonList(selectedUser);
    }

    @NonNull
    private List<UserEntity> getUsersForRole(@NonNull String roleFilter) {
        List<UserEntity> users = PerformanceFilters.ROLE_ALL.equals(roleFilter)
                ? userDao.getAllActiveUsersSync()
                : userDao.getUsersByRoleSync(roleFilter);
        return users == null ? Collections.emptyList() : users;
    }

    @Nullable
    private String emptyToNull(@Nullable String value) {
        if (TextUtils.isEmpty(value) || value.trim().isEmpty()) {
            return null;
        }
        return value.trim();
    }
}
