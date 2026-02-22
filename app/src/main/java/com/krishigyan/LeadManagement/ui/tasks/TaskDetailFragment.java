package com.krishigyan.LeadManagement.ui.tasks;

import android.content.Context;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.krishigyan.LeadManagement.MainActivity;
import com.krishigyan.LeadManagement.R;
import com.krishigyan.LeadManagement.data.local.entity.TaskEntity;
import com.krishigyan.LeadManagement.data.local.entity.TaskStatusLogEntity;
import com.krishigyan.LeadManagement.ui.common.BaseFragment;
import com.krishigyan.LeadManagement.utils.DateUtils;
import com.krishigyan.LeadManagement.utils.LocationProvider;
import com.krishigyan.LeadManagement.utils.LocationSnapshot;
import com.krishigyan.LeadManagement.utils.PermissionUxHelper;
import com.krishigyan.LeadManagement.utils.TaskStatus;
import com.krishigyan.LeadManagement.utils.UserRoles;
import com.krishigyan.LeadManagement.viewmodel.TasksViewModel;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;

import java.util.Collections;
import java.util.List;

public class TaskDetailFragment extends BaseFragment {

    private static final String ARG_TASK_LOCAL_ID = "arg_task_local_id";
    private static final long ACTION_LOADER_DELAY_MS = 350L;

    private TasksViewModel tasksViewModel;
    private LocationProvider locationProvider;
    private TaskStatusLogAdapter taskStatusLogAdapter;

    private TextView areaPlaceText;
    private TextView statusText;
    private TextView dateTimeText;
    private TextView assignedToText;
    private TextView notesText;
    private TextView leadCountText;

    private MaterialButton startButton;
    private MaterialButton completeButton;
    private MaterialButton doneButton;

    private View emptyLogsLayout;
    private TextView emptyLogsTitle;
    private TextView emptyLogsMessage;
    private View loadingView;
    private TextView loadingMessageText;
    private View errorStateView;
    private TextView errorTitleText;
    private TextView errorMessageText;
    private MaterialButton errorRetryButton;

    @Nullable
    private TaskEntity currentTask;

    @Nullable
    private MaterialToolbar toolbar;

    private boolean isLocationDialogVisible;
    private boolean taskActionInFlight;
    private final Handler uiHandler = new Handler(Looper.getMainLooper());
    private final Runnable showActionLoaderRunnable = () -> {
        if (taskActionInFlight && loadingView != null) {
            loadingView.setVisibility(View.VISIBLE);
        }
    };

    public static TaskDetailFragment newInstance(long taskLocalId) {
        TaskDetailFragment fragment = new TaskDetailFragment();
        Bundle args = new Bundle();
        args.putLong(ARG_TASK_LOCAL_ID, taskLocalId);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    protected int getLayoutResId() {
        return R.layout.fragment_task_detail;
    }

    @Override
    protected int getTitleResId() {
        return R.string.title_task_detail;
    }

    @Override
    protected boolean isTopLevelScreen() {
        return false;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        tasksViewModel = new ViewModelProvider(requireActivity()).get(TasksViewModel.class);
        locationProvider = new LocationProvider(this);
        toolbar = requireActivity().findViewById(R.id.toolbar);

        bindViews(view);
        setupRecycler(view);
        setupActions();
        observeTask();
        observeLeadCount();
    }

    @Override
    public void onResume() {
        super.onResume();
        setupToolbarMenu();
    }

    @Override
    public void onDestroyView() {
        uiHandler.removeCallbacks(showActionLoaderRunnable);
        clearToolbarMenu();
        toolbar = null;
        super.onDestroyView();
    }

    private void bindViews(@NonNull View root) {
        areaPlaceText = root.findViewById(R.id.tv_task_area_place);
        statusText = root.findViewById(R.id.tv_task_status_badge);
        dateTimeText = root.findViewById(R.id.tv_task_date_time);
        assignedToText = root.findViewById(R.id.tv_task_assigned_to);
        notesText = root.findViewById(R.id.tv_task_notes);
        leadCountText = root.findViewById(R.id.tv_task_lead_count);

        startButton = root.findViewById(R.id.btn_task_start);
        completeButton = root.findViewById(R.id.btn_task_complete);
        doneButton = root.findViewById(R.id.btn_task_done);

        emptyLogsLayout = root.findViewById(R.id.layout_empty_logs);
        emptyLogsTitle = root.findViewById(R.id.tv_empty_title);
        emptyLogsMessage = root.findViewById(R.id.tv_empty_message);
        emptyLogsTitle.setText(R.string.empty_task_logs_title);
        emptyLogsMessage.setText(R.string.empty_task_logs_message);

        loadingView = root.findViewById(R.id.progress_task_detail);
        loadingMessageText = root.findViewById(R.id.tv_loading_message);
        errorStateView = root.findViewById(R.id.layout_task_detail_error);
        errorTitleText = root.findViewById(R.id.tv_error_title);
        errorMessageText = root.findViewById(R.id.tv_error_message);
        errorRetryButton = root.findViewById(R.id.btn_error_retry);
        if (loadingMessageText != null) {
            loadingMessageText.setText(R.string.loading_task_action);
        }
        if (errorRetryButton != null) {
            errorRetryButton.setText(R.string.label_retry);
            errorRetryButton.setOnClickListener(v -> hideError());
        }
        renderTaskActionLoading(false);
        hideError();
    }

    private void setupRecycler(@NonNull View root) {
        RecyclerView logsRecycler = root.findViewById(R.id.recycler_task_logs);
        taskStatusLogAdapter = new TaskStatusLogAdapter();
        logsRecycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        logsRecycler.setAdapter(taskStatusLogAdapter);
    }

    private void setupActions() {
        startButton.setOnClickListener(v -> {
            if (currentTask == null || taskActionInFlight) {
                return;
            }
            captureLocationThenStart(false, null);
        });
        completeButton.setOnClickListener(v -> {
            if (currentTask == null || taskActionInFlight) {
                return;
            }
            captureLocationThenComplete();
        });
        doneButton.setOnClickListener(v -> {
            if (currentTask == null || taskActionInFlight) {
                return;
            }
            captureLocationThenDone();
        });
    }

    private void observeTask() {
        long taskId = getTaskLocalId();
        if (taskId <= 0) {
            return;
        }

        tasksViewModel.getTaskByLocalId(taskId).observe(getViewLifecycleOwner(), taskEntity -> {
            currentTask = taskEntity;
            if (taskEntity == null) {
                return;
            }
            bindTask(taskEntity);
            tasksViewModel.refreshLeadCounts(Collections.singletonList(taskEntity));
        });

        tasksViewModel.getTaskStatusLogs(taskId).observe(getViewLifecycleOwner(), this::bindLogs);
    }

    private void observeLeadCount() {
        tasksViewModel.getLeadCountMap().observe(getViewLifecycleOwner(), leadCounts -> {
            if (currentTask == null || leadCounts == null) {
                return;
            }
            int count = leadCounts.containsKey(currentTask.getLocalId())
                    ? leadCounts.get(currentTask.getLocalId())
                    : 0;
            leadCountText.setText(getString(R.string.task_leads_added_line, count));
        });
    }

    private void bindTask(@NonNull TaskEntity taskEntity) {
        areaPlaceText.setText(TextUtils.isEmpty(taskEntity.getAreaPlace())
                ? getString(R.string.task_area_fallback)
                : taskEntity.getAreaPlace());

        String status = TextUtils.isEmpty(taskEntity.getStatus())
                ? TaskStatus.PENDING
                : taskEntity.getStatus().toUpperCase();
        statusText.setText(status);
        ViewCompat.setBackgroundTintList(
                statusText,
                ColorStateList.valueOf(resolveStatusColor(status))
        );
        dateTimeText.setText(getString(
                R.string.task_date_time_line,
                DateUtils.formatIsoDate(taskEntity.getDate()),
                buildTimeWindow(taskEntity)
        ));

        String assignedTo = TextUtils.isEmpty(taskEntity.getAssignedToUserId())
                ? getString(R.string.task_unassigned)
                : taskEntity.getAssignedToUserId();
        assignedToText.setText(getString(R.string.task_assigned_to_line, assignedTo));
        notesText.setText(TextUtils.isEmpty(taskEntity.getNotes())
                ? getString(R.string.task_notes_fallback)
                : taskEntity.getNotes());

        boolean isFieldStaff = UserRoles.FIELD_STAFF.equals(tasksViewModel.getCurrentUserRole());
        startButton.setVisibility(isFieldStaff && TaskStatus.PENDING.equals(status)
                ? View.VISIBLE
                : View.GONE);
        completeButton.setVisibility(isFieldStaff && TaskStatus.STARTED.equals(status)
                ? View.VISIBLE
                : View.GONE);
        doneButton.setVisibility(tasksViewModel.isAdmin() && TaskStatus.COMPLETED.equals(status)
                ? View.VISIBLE
                : View.GONE);
    }

    private void bindLogs(@Nullable List<TaskStatusLogEntity> logs) {
        if (logs == null || logs.isEmpty()) {
            taskStatusLogAdapter.submitList(Collections.emptyList());
            emptyLogsLayout.setVisibility(View.VISIBLE);
            return;
        }

        taskStatusLogAdapter.submitList(logs);
        emptyLogsLayout.setVisibility(View.GONE);
    }

    private void captureLocationThenStart(boolean force,
                                          @Nullable LocationSnapshot existingSnapshot) {
        if (currentTask == null) {
            return;
        }
        renderTaskActionLoading(true);

        if (existingSnapshot != null) {
            startTaskWithLocation(existingSnapshot, force);
            return;
        }

        if (!locationProvider.hasLocationPermission()) {
            handleMissingLocationPermission(() ->
                    startTaskWithLocation(LocationSnapshot.missingPermission(), force));
            return;
        }

        locationProvider.fetchBestEffortLocation(locationSnapshot ->
                startTaskWithLocation(locationSnapshot, force));
    }

    private void startTaskWithLocation(@NonNull LocationSnapshot snapshot, boolean force) {
        if (currentTask == null) {
            return;
        }

        tasksViewModel.startTask(currentTask.getLocalId(), snapshot, force,
                new TasksViewModel.TaskActionListener() {
                    @Override
                    public void onSuccess() {
                        if (!isViewActive()) {
                            taskActionInFlight = false;
                            return;
                        }
                        renderTaskActionLoading(false);
                        hideError();
                        showToastSafely(R.string.message_task_started);
                    }

                    @Override
                    public void onConflict(@NonNull TaskEntity activeTask) {
                        Context context = getAttachedContext();
                        if (!isViewActive() || context == null) {
                            taskActionInFlight = false;
                            return;
                        }
                        renderTaskActionLoading(false);
                        new AlertDialog.Builder(context)
                                .setTitle(R.string.dialog_task_switch_title)
                                .setMessage(R.string.dialog_task_switch_message)
                                .setNegativeButton(R.string.label_cancel, (dialog, which) -> dialog.dismiss())
                                .setPositiveButton(R.string.label_start, (dialog, which) ->
                                        captureLocationThenStart(true, snapshot))
                                .show();
                    }

                    @Override
                    public void onError(@NonNull String message) {
                        if (!isViewActive()) {
                            taskActionInFlight = false;
                            return;
                        }
                        renderTaskActionLoading(false);
                        showError(message);
                        showToastSafely(message);
                    }
                });
    }

    private void captureLocationThenComplete() {
        if (currentTask == null) {
            return;
        }
        renderTaskActionLoading(true);

        if (!locationProvider.hasLocationPermission()) {
            handleMissingLocationPermission(() ->
                    completeTaskWithLocation(LocationSnapshot.missingPermission()));
            return;
        }
        locationProvider.fetchBestEffortLocation(this::completeTaskWithLocation);
    }

    private void completeTaskWithLocation(@NonNull LocationSnapshot snapshot) {
        if (currentTask == null) {
            return;
        }
        tasksViewModel.completeTask(currentTask.getLocalId(), snapshot,
                new TasksViewModel.BasicActionListener() {
                    @Override
                    public void onSuccess() {
                        if (!isViewActive()) {
                            taskActionInFlight = false;
                            return;
                        }
                        renderTaskActionLoading(false);
                        hideError();
                        showToastSafely(R.string.message_task_completed);
                    }

                    @Override
                    public void onError(@NonNull String message) {
                        if (!isViewActive()) {
                            taskActionInFlight = false;
                            return;
                        }
                        renderTaskActionLoading(false);
                        showError(message);
                        showToastSafely(message);
                    }
                });
    }

    private void captureLocationThenDone() {
        if (currentTask == null) {
            return;
        }
        renderTaskActionLoading(true);

        if (!locationProvider.hasLocationPermission()) {
            handleMissingLocationPermission(() ->
                    markDoneWithLocation(LocationSnapshot.missingPermission()));
            return;
        }
        locationProvider.fetchBestEffortLocation(this::markDoneWithLocation);
    }

    private void markDoneWithLocation(@NonNull LocationSnapshot snapshot) {
        if (currentTask == null) {
            return;
        }
        tasksViewModel.markTaskDone(currentTask.getLocalId(), snapshot,
                new TasksViewModel.BasicActionListener() {
                    @Override
                    public void onSuccess() {
                        if (!isViewActive()) {
                            taskActionInFlight = false;
                            return;
                        }
                        renderTaskActionLoading(false);
                        hideError();
                        showToastSafely(R.string.message_task_done);
                    }

                    @Override
                    public void onError(@NonNull String message) {
                        if (!isViewActive()) {
                            taskActionInFlight = false;
                            return;
                        }
                        renderTaskActionLoading(false);
                        showError(message);
                        showToastSafely(message);
                    }
                });
    }

    @Nullable
    private Context getAttachedContext() {
        return isAdded() ? getContext() : null;
    }

    private boolean isViewActive() {
        return isAdded() && getView() != null;
    }

    private void showToastSafely(@StringRes int messageRes) {
        Context context = getAttachedContext();
        if (context == null) {
            return;
        }
        Toast.makeText(context, messageRes, Toast.LENGTH_SHORT).show();
    }

    private void showToastSafely(@NonNull String message) {
        Context context = getAttachedContext();
        if (context == null) {
            return;
        }
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show();
    }

    private void setupToolbarMenu() {
        if (toolbar == null) {
            return;
        }
        toolbar.getMenu().clear();
        if (!tasksViewModel.isAdmin()) {
            toolbar.setOnMenuItemClickListener(null);
            return;
        }
        toolbar.inflateMenu(R.menu.menu_task_detail);
        toolbar.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.action_edit_task) {
                openTaskEdit();
                return true;
            }
            return false;
        });
    }

    private void clearToolbarMenu() {
        if (toolbar == null) {
            return;
        }
        toolbar.getMenu().clear();
        toolbar.setOnMenuItemClickListener(null);
    }

    private void openTaskEdit() {
        if (!tasksViewModel.isAdmin()) {
            return;
        }
        if (requireActivity() instanceof MainActivity) {
            ((MainActivity) requireActivity()).navigateToInnerScreen(
                    CreateTaskFragment.newEditInstance(getTaskLocalId()),
                    getString(R.string.title_edit_task)
            );
        }
    }

    private long getTaskLocalId() {
        return getArguments() != null ? getArguments().getLong(ARG_TASK_LOCAL_ID, -1L) : -1L;
    }

    @NonNull
    private String buildTimeWindow(@NonNull TaskEntity taskEntity) {
        Long startTime = taskEntity.getStartTime();
        Long endTime = taskEntity.getEndTime();
        if (startTime == null && endTime == null) {
            return getString(R.string.task_time_not_set);
        }
        if (startTime != null && endTime != null) {
            return DateUtils.formatTime(startTime) + " - " + DateUtils.formatTime(endTime);
        }
        if (startTime != null) {
            return DateUtils.formatTime(startTime);
        }
        return DateUtils.formatTime(endTime);
    }

    private void handleMissingLocationPermission(@NonNull Runnable continueWithFallback) {
        if (PermissionUxHelper.shouldShowLocationRationale(requireContext())) {
            PermissionUxHelper.markLocationRationaleShown(requireContext());
            showLocationRationaleDialog();
        } else {
            showLocationSettingsDialog();
        }
        continueWithFallback.run();
    }

    private void showLocationRationaleDialog() {
        if (isLocationDialogVisible) {
            return;
        }
        isLocationDialogVisible = true;
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.dialog_location_permission_rationale_title)
                .setMessage(R.string.dialog_location_permission_rationale_message)
                .setPositiveButton(R.string.label_allow, (dialog, which) -> {
                    isLocationDialogVisible = false;
                    locationProvider.requestCoarseLocationPermission();
                })
                .setNegativeButton(R.string.label_continue, (dialog, which) -> {
                    isLocationDialogVisible = false;
                    dialog.dismiss();
                })
                .setOnDismissListener(dialog -> isLocationDialogVisible = false)
                .show();
    }

    private void showLocationSettingsDialog() {
        if (isLocationDialogVisible) {
            return;
        }
        isLocationDialogVisible = true;
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.dialog_location_title)
                .setMessage(R.string.dialog_location_permission_settings_message)
                .setPositiveButton(R.string.label_open_settings, (dialog, which) -> {
                    isLocationDialogVisible = false;
                    PermissionUxHelper.openAppSettings(requireContext());
                })
                .setNegativeButton(R.string.label_continue, (dialog, which) -> {
                    isLocationDialogVisible = false;
                    dialog.dismiss();
                })
                .setOnDismissListener(dialog -> isLocationDialogVisible = false)
                .show();
    }

    private void renderTaskActionLoading(boolean loading) {
        taskActionInFlight = loading;
        uiHandler.removeCallbacks(showActionLoaderRunnable);
        if (loading) {
            uiHandler.postDelayed(showActionLoaderRunnable, ACTION_LOADER_DELAY_MS);
        } else if (loadingView != null) {
            loadingView.setVisibility(View.GONE);
        }
        if (startButton != null) {
            startButton.setEnabled(!loading);
        }
        if (completeButton != null) {
            completeButton.setEnabled(!loading);
        }
        if (doneButton != null) {
            doneButton.setEnabled(!loading);
        }
    }

    private void showError(@NonNull String message) {
        if (errorStateView == null) {
            return;
        }
        errorStateView.setVisibility(View.VISIBLE);
        if (errorTitleText != null) {
            errorTitleText.setText(R.string.error_title_generic);
        }
        if (errorMessageText != null) {
            errorMessageText.setText(message);
        }
    }

    private void hideError() {
        if (errorStateView != null) {
            errorStateView.setVisibility(View.GONE);
        }
    }

    private int resolveStatusColor(@NonNull String status) {
        if (TaskStatus.STARTED.equals(status)) {
            return ContextCompat.getColor(requireContext(), R.color.primaryGreen);
        }
        if (TaskStatus.COMPLETED.equals(status) || TaskStatus.DONE.equals(status)) {
            return ContextCompat.getColor(requireContext(), R.color.darkGreen);
        }
        return ContextCompat.getColor(requireContext(), R.color.textSecondary);
    }
}
