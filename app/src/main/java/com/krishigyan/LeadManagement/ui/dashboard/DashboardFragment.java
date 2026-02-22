package com.krishigyan.LeadManagement.ui.dashboard;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.lifecycle.ViewModelProvider;

import com.krishigyan.LeadManagement.MainActivity;
import com.krishigyan.LeadManagement.R;
import com.krishigyan.LeadManagement.data.local.entity.TaskEntity;
import com.krishigyan.LeadManagement.data.local.model.DashboardSummary;
import com.krishigyan.LeadManagement.ui.common.BaseFragment;
import com.krishigyan.LeadManagement.ui.leads.LeadListPageFragment;
import com.krishigyan.LeadManagement.ui.leads.LeadsFragment;
import com.krishigyan.LeadManagement.utils.DateUtils;
import com.krishigyan.LeadManagement.utils.SyncResult;
import com.krishigyan.LeadManagement.utils.UserRoles;
import com.krishigyan.LeadManagement.utils.UserSession;
import com.krishigyan.LeadManagement.viewmodel.DashboardViewModel;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

public class DashboardFragment extends BaseFragment {

    private DashboardViewModel dashboardViewModel;

    private TextView greetingText;
    private TextView roleBadgeText;
    private TextView kpiLabel1;
    private TextView kpiLabel2;
    private TextView kpiLabel3;
    private TextView kpiLabel4;
    private TextView kpiValue1;
    private TextView kpiValue2;
    private TextView kpiValue3;
    private TextView kpiValue4;
    private TextView lastSyncText;
    private TextView loadingMessageText;
    private TextView errorTitleText;
    private TextView errorMessageText;
    private View progressView;
    private View errorStateView;

    private MaterialCardView kpiCard1;
    private MaterialCardView kpiCard2;
    private MaterialCardView kpiCard3;
    private MaterialCardView kpiCard4;

    private MaterialButton leadsActionButton;
    private MaterialButton tasksActionButton;
    private MaterialButton usersActionButton;
    private MaterialButton performanceActionButton;
    private MaterialButton syncNowButton;
    private MaterialButton errorRetryButton;

    @Override
    protected int getLayoutResId() {
        return R.layout.fragment_dashboard;
    }

    @Override
    protected int getTitleResId() {
        return R.string.title_dashboard;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        dashboardViewModel = new ViewModelProvider(this).get(DashboardViewModel.class);
        bindViews(view);
        bindQuickActions();
        observeViewModel();
    }

    @Override
    public void onResume() {
        super.onResume();
        dashboardViewModel.refreshDashboard();
    }

    private void bindViews(@NonNull View root) {
        greetingText = root.findViewById(R.id.tv_dashboard_greeting);
        roleBadgeText = root.findViewById(R.id.tv_dashboard_role_badge);
        kpiLabel1 = root.findViewById(R.id.tv_dashboard_kpi_label_1);
        kpiLabel2 = root.findViewById(R.id.tv_dashboard_kpi_label_2);
        kpiLabel3 = root.findViewById(R.id.tv_dashboard_kpi_label_3);
        kpiLabel4 = root.findViewById(R.id.tv_dashboard_kpi_label_4);
        kpiValue1 = root.findViewById(R.id.tv_dashboard_kpi_value_1);
        kpiValue2 = root.findViewById(R.id.tv_dashboard_kpi_value_2);
        kpiValue3 = root.findViewById(R.id.tv_dashboard_kpi_value_3);
        kpiValue4 = root.findViewById(R.id.tv_dashboard_kpi_value_4);
        lastSyncText = root.findViewById(R.id.tv_dashboard_last_sync);
        loadingMessageText = root.findViewById(R.id.tv_loading_message);
        errorStateView = root.findViewById(R.id.layout_dashboard_error);
        errorTitleText = root.findViewById(R.id.tv_error_title);
        errorMessageText = root.findViewById(R.id.tv_error_message);
        progressView = root.findViewById(R.id.progress_dashboard);

        kpiCard1 = root.findViewById(R.id.card_dashboard_kpi_1);
        kpiCard2 = root.findViewById(R.id.card_dashboard_kpi_2);
        kpiCard3 = root.findViewById(R.id.card_dashboard_kpi_3);
        kpiCard4 = root.findViewById(R.id.card_dashboard_kpi_4);

        leadsActionButton = root.findViewById(R.id.btn_dashboard_action_leads);
        tasksActionButton = root.findViewById(R.id.btn_dashboard_action_tasks);
        usersActionButton = root.findViewById(R.id.btn_dashboard_action_users);
        performanceActionButton = root.findViewById(R.id.btn_dashboard_action_performance);
        syncNowButton = root.findViewById(R.id.btn_dashboard_sync_now);
        errorRetryButton = root.findViewById(R.id.btn_error_retry);
    }

    private void bindQuickActions() {
        leadsActionButton.setText(R.string.menu_leads);
        tasksActionButton.setText(R.string.menu_tasks);
        usersActionButton.setText(R.string.menu_users);
        performanceActionButton.setText(R.string.menu_performance);
        syncNowButton.setText(R.string.dashboard_sync_now);
        if (loadingMessageText != null) {
            loadingMessageText.setText(R.string.loading_sync);
        }
        if (errorRetryButton != null) {
            errorRetryButton.setText(R.string.label_retry);
            errorRetryButton.setOnClickListener(v -> {
                hideDashboardError();
                dashboardViewModel.syncNow();
            });
        }

        leadsActionButton.setOnClickListener(v -> openLeadsTab(LeadListPageFragment.TAB_ALL));
        tasksActionButton.setOnClickListener(v -> openTopLevel(R.id.nav_tasks));
        usersActionButton.setOnClickListener(v -> openTopLevel(R.id.nav_users));
        performanceActionButton.setOnClickListener(v -> openTopLevel(R.id.nav_performance));
        syncNowButton.setOnClickListener(v -> dashboardViewModel.syncNow());
    }

    private void observeViewModel() {
        dashboardViewModel.getDashboardSummary().observe(getViewLifecycleOwner(), this::bindDashboardSummary);
        dashboardViewModel.getActiveTask().observe(getViewLifecycleOwner(), this::bindActiveTask);
        dashboardViewModel.getLastSyncTime().observe(getViewLifecycleOwner(), this::bindLastSyncTime);
        dashboardViewModel.getSyncResult().observe(getViewLifecycleOwner(), this::showSyncSummary);
        dashboardViewModel.getLoading().observe(getViewLifecycleOwner(), this::renderLoadingState);
    }

    private void bindDashboardSummary(@Nullable DashboardSummary summary) {
        if (summary == null) {
            return;
        }

        greetingText.setText(getString(R.string.dashboard_greeting, summary.getUserName()));
        roleBadgeText.setText(summary.getRole());
        ViewCompat.setBackgroundTintList(
                roleBadgeText,
                ColorStateList.valueOf(resolveRoleColor(summary.getRole()))
        );

        updateQuickActionVisibility(summary.getRole());
        updateRoleSpecificKpis(summary);
    }

    private void bindActiveTask(@Nullable TaskEntity activeTask) {
        if (!UserRoles.FIELD_STAFF.equals(UserSession.getCurrentUserRole())) {
            return;
        }
        kpiValue3.setText(activeTask != null
                ? getString(R.string.dashboard_active_task_started)
                : getString(R.string.dashboard_active_task_none));
    }

    private void bindLastSyncTime(@Nullable Long timeMillis) {
        String value = (timeMillis == null || timeMillis <= 0L)
                ? getString(R.string.dashboard_sync_never)
                : DateUtils.formatTimestamp(timeMillis);
        lastSyncText.setText(getString(R.string.dashboard_last_sync_format, value));
    }

    private void showSyncSummary(@Nullable SyncResult result) {
        if (result == null || !isAdded()) {
            return;
        }
        hideDashboardError();
        if (result.isSkippedBecauseBusy()) {
            Toast.makeText(requireContext(), R.string.dashboard_sync_in_progress, Toast.LENGTH_SHORT).show();
            return;
        }
        if (result.isSkippedBecauseNoNetwork()) {
            showDashboardError(getString(R.string.error_message_sync), getString(R.string.message_no_network_sync));
            Toast.makeText(requireContext(), R.string.message_no_network_sync, Toast.LENGTH_SHORT).show();
            return;
        }
        if (result.isUnavailable()) {
            showDashboardError(getString(R.string.error_message_sync), getString(R.string.message_sync_unavailable));
            Toast.makeText(requireContext(), R.string.message_sync_unavailable, Toast.LENGTH_SHORT).show();
            return;
        }
        if (!result.isSuccess()) {
            String message = !TextUtils.isEmpty(result.getMessage())
                    ? result.getMessage()
                    : getString(R.string.message_sync_failed_try_again);
            showDashboardError(getString(R.string.error_message_sync), message);
        }
        String message = getString(
                R.string.dashboard_sync_summary,
                result.getUploadedCount(),
                result.getDownloadedCount(),
                result.getFailedCount()
        );
        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
    }

    private void renderLoadingState(@Nullable Boolean loading) {
        boolean isLoading = Boolean.TRUE.equals(loading);
        progressView.setVisibility(isLoading ? View.VISIBLE : View.GONE);
        syncNowButton.setEnabled(!isLoading);
    }

    private void showDashboardError(@NonNull String title, @NonNull String message) {
        if (errorStateView == null) {
            return;
        }
        errorStateView.setVisibility(View.VISIBLE);
        if (errorTitleText != null) {
            errorTitleText.setText(title);
        }
        if (errorMessageText != null) {
            errorMessageText.setText(message);
        }
    }

    private void hideDashboardError() {
        if (errorStateView != null) {
            errorStateView.setVisibility(View.GONE);
        }
    }

    private void updateRoleSpecificKpis(@NonNull DashboardSummary summary) {
        String role = summary.getRole();
        if (UserRoles.ADMIN.equals(role)) {
            bindAdminKpis(summary);
            return;
        }
        if (UserRoles.SCHOOL_STAFF.equals(role)) {
            bindSchoolKpis(summary);
            return;
        }
        bindFieldKpis(summary);
    }

    private void bindAdminKpis(@NonNull DashboardSummary summary) {
        kpiLabel1.setText(R.string.dashboard_kpi_total_leads);
        kpiValue1.setText(String.valueOf(summary.getTotalLeadsAllTime()));
        kpiLabel2.setText(R.string.dashboard_kpi_due_today);
        kpiValue2.setText(String.valueOf(summary.getDueToday()));
        kpiLabel3.setText(R.string.dashboard_kpi_overdue);
        kpiValue3.setText(String.valueOf(summary.getOverdue()));
        kpiLabel4.setText(R.string.dashboard_kpi_converted_month);
        kpiValue4.setText(String.valueOf(summary.getConvertedThisMonth()));

        kpiCard1.setOnClickListener(v -> openLeadsTab(LeadListPageFragment.TAB_ALL));
        kpiCard2.setOnClickListener(v -> openLeadsTab(LeadListPageFragment.TAB_DUE_TODAY));
        kpiCard3.setOnClickListener(v -> openLeadsTab(LeadListPageFragment.TAB_OVERDUE));
        kpiCard4.setOnClickListener(v -> openTopLevel(R.id.nav_performance));
    }

    private void bindSchoolKpis(@NonNull DashboardSummary summary) {
        kpiLabel1.setText(R.string.dashboard_kpi_due_today);
        kpiValue1.setText(String.valueOf(summary.getDueToday()));
        kpiLabel2.setText(R.string.dashboard_kpi_overdue);
        kpiValue2.setText(String.valueOf(summary.getOverdue()));
        kpiLabel3.setText(R.string.dashboard_kpi_followups_today);
        kpiValue3.setText(String.valueOf(summary.getFollowUpsDoneToday()));
        kpiLabel4.setText(R.string.dashboard_kpi_converted_month_my);
        kpiValue4.setText(String.valueOf(summary.getConvertedThisMonth()));

        kpiCard1.setOnClickListener(v -> openLeadsTab(LeadListPageFragment.TAB_DUE_TODAY));
        kpiCard2.setOnClickListener(v -> openLeadsTab(LeadListPageFragment.TAB_OVERDUE));
        kpiCard3.setOnClickListener(v -> openLeadsTab(LeadListPageFragment.TAB_ALL));
        kpiCard4.setOnClickListener(v -> openLeadsTab(LeadListPageFragment.TAB_ALL));
    }

    private void bindFieldKpis(@NonNull DashboardSummary summary) {
        kpiLabel1.setText(R.string.dashboard_kpi_leads_added_today);
        kpiValue1.setText(String.valueOf(summary.getLeadsAddedToday()));
        kpiLabel2.setText(R.string.dashboard_kpi_my_tasks_today);
        kpiValue2.setText(String.valueOf(summary.getMyTasksToday()));
        kpiLabel3.setText(R.string.dashboard_kpi_active_task);
        kpiValue3.setText(summary.getActiveTask() != null
                ? getString(R.string.dashboard_active_task_started)
                : getString(R.string.dashboard_active_task_none));
        kpiLabel4.setText(R.string.dashboard_kpi_overdue_all);
        kpiValue4.setText(String.valueOf(summary.getOverdue()));

        kpiCard1.setOnClickListener(v -> openLeadsTab(LeadListPageFragment.TAB_ALL));
        kpiCard2.setOnClickListener(v -> openTopLevel(R.id.nav_tasks));
        kpiCard3.setOnClickListener(v -> openTopLevel(R.id.nav_tasks));
        kpiCard4.setOnClickListener(v -> openLeadsTab(LeadListPageFragment.TAB_OVERDUE));
    }

    private void updateQuickActionVisibility(@NonNull String role) {
        leadsActionButton.setVisibility(View.VISIBLE);
        if (UserRoles.ADMIN.equals(role)) {
            tasksActionButton.setVisibility(View.VISIBLE);
            usersActionButton.setVisibility(View.VISIBLE);
            performanceActionButton.setVisibility(View.VISIBLE);
            return;
        }
        if (UserRoles.FIELD_STAFF.equals(role)) {
            tasksActionButton.setVisibility(View.VISIBLE);
            usersActionButton.setVisibility(View.GONE);
            performanceActionButton.setVisibility(View.GONE);
            return;
        }
        tasksActionButton.setVisibility(View.GONE);
        usersActionButton.setVisibility(View.GONE);
        performanceActionButton.setVisibility(View.GONE);
    }

    private void openLeadsTab(int tabType) {
        if (!(requireActivity() instanceof MainActivity)) {
            return;
        }
        Bundle args = new Bundle();
        args.putInt(LeadsFragment.ARG_INITIAL_TAB, tabType);
        ((MainActivity) requireActivity()).navigateToTopLevelScreen(R.id.nav_leads, args);
    }

    private void openTopLevel(int menuItemId) {
        if (requireActivity() instanceof MainActivity) {
            ((MainActivity) requireActivity()).navigateToTopLevelScreen(menuItemId);
        }
    }

    @ColorInt
    private int resolveRoleColor(@NonNull String role) {
        if (UserRoles.ADMIN.equals(role)) {
            return ContextCompat.getColor(requireContext(), R.color.darkGreen);
        }
        if (UserRoles.FIELD_STAFF.equals(role)) {
            return ContextCompat.getColor(requireContext(), R.color.primaryGreen);
        }
        return ContextCompat.getColor(requireContext(), R.color.textSecondary);
    }
}
