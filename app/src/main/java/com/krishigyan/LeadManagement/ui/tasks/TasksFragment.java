package com.krishigyan.LeadManagement.ui.tasks;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.lifecycle.ViewModelProvider;
import androidx.viewpager2.widget.ViewPager2;

import com.krishigyan.LeadManagement.MainActivity;
import com.krishigyan.LeadManagement.R;
import com.krishigyan.LeadManagement.data.local.entity.TaskEntity;
import com.krishigyan.LeadManagement.ui.common.BaseFragment;
import com.krishigyan.LeadManagement.utils.LocationProvider;
import com.krishigyan.LeadManagement.utils.LocationSnapshot;
import com.krishigyan.LeadManagement.utils.PermissionUxHelper;
import com.krishigyan.LeadManagement.utils.TaskStatus;
import com.krishigyan.LeadManagement.utils.UserRoles;
import com.krishigyan.LeadManagement.viewmodel.TasksViewModel;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.tabs.TabLayoutMediator;

public class TasksFragment extends BaseFragment implements TaskListAdapter.TaskActionListener {

    private static final long ACTION_LOADER_DELAY_MS = 350L;

    private TasksViewModel tasksViewModel;
    private LocationProvider locationProvider;
    private boolean isLocationDialogVisible;
    private boolean taskActionInFlight;
    private View loadingView;
    private TextView loadingMessageText;
    private View errorStateView;
    private TextView errorTitleText;
    private TextView errorMessageText;
    private MaterialButton errorRetryButton;
    private final Handler uiHandler = new Handler(Looper.getMainLooper());
    private final Runnable showActionLoaderRunnable = () -> {
        if (taskActionInFlight && loadingView != null) {
            loadingView.setVisibility(View.VISIBLE);
        }
    };

    @Override
    protected int getLayoutResId() {
        return R.layout.fragment_tasks;
    }

    @Override
    protected int getTitleResId() {
        return R.string.title_tasks;
    }

    @Override
    public void onViewCreated(@NonNull android.view.View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        tasksViewModel = new ViewModelProvider(requireActivity()).get(TasksViewModel.class);
        locationProvider = new LocationProvider(this);

        setupTabs(view);
        setupFab(view);
        setupTransientUi(view);
    }

    @Override
    public void onDestroyView() {
        uiHandler.removeCallbacks(showActionLoaderRunnable);
        super.onDestroyView();
    }

    private void setupTransientUi(@NonNull View root) {
        loadingView = root.findViewById(R.id.progress_tasks);
        loadingMessageText = root.findViewById(R.id.tv_loading_message);
        errorStateView = root.findViewById(R.id.layout_tasks_error);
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

    private void setupTabs(@NonNull android.view.View root) {
        TabLayout tabLayout = root.findViewById(R.id.tab_layout_tasks);
        ViewPager2 viewPager = root.findViewById(R.id.viewpager_tasks);
        viewPager.setAdapter(new TaskTabsPagerAdapter(this));

        new TabLayoutMediator(tabLayout, viewPager, (tab, position) -> {
            if (position == TaskListPageFragment.TAB_UPCOMING) {
                tab.setText(R.string.tab_upcoming);
            } else if (position == TaskListPageFragment.TAB_COMPLETED) {
                tab.setText(R.string.tab_completed);
            } else {
                tab.setText(R.string.tab_today);
            }
        }).attach();
    }

    private void setupFab(@NonNull android.view.View root) {
        FloatingActionButton addTaskFab = root.findViewById(R.id.fab_add_task);
        addTaskFab.setOnClickListener(v -> openCreateTask());
        addTaskFab.setVisibility(tasksViewModel.isAdmin()
                ? android.view.View.VISIBLE
                : android.view.View.GONE);
    }

    @Override
    public void onTaskClicked(@NonNull TaskEntity taskEntity) {
        if (requireActivity() instanceof MainActivity) {
            ((MainActivity) requireActivity()).navigateToInnerScreen(
                    TaskDetailFragment.newInstance(taskEntity.getLocalId()),
                    getString(R.string.title_task_detail)
            );
        }
    }

    @Override
    public void onTaskPrimaryAction(@NonNull TaskEntity taskEntity) {
        if (taskActionInFlight) {
            return;
        }
        boolean isFieldStaff = UserRoles.FIELD_STAFF.equals(tasksViewModel.getCurrentUserRole());
        if (isFieldStaff && TaskStatus.PENDING.equalsIgnoreCase(taskEntity.getStatus())) {
            captureLocationThenStart(taskEntity, false, null);
            return;
        }
        onTaskClicked(taskEntity);
    }

    private void captureLocationThenStart(@NonNull TaskEntity taskEntity,
                                          boolean forceStopExisting,
                                          @Nullable LocationSnapshot existingSnapshot) {
        renderTaskActionLoading(true);
        if (existingSnapshot != null) {
            startTask(taskEntity, existingSnapshot, forceStopExisting);
            return;
        }

        if (!locationProvider.hasLocationPermission()) {
            handleMissingLocationPermission(() ->
                    startTask(taskEntity, LocationSnapshot.missingPermission(), forceStopExisting));
            return;
        }

        locationProvider.fetchBestEffortLocation(locationSnapshot ->
                startTask(taskEntity, locationSnapshot, forceStopExisting)
        );
    }

    private void startTask(@NonNull TaskEntity taskEntity,
                           @NonNull LocationSnapshot locationSnapshot,
                           boolean forceStopExisting) {
        tasksViewModel.startTask(taskEntity.getLocalId(), locationSnapshot, forceStopExisting,
                new TasksViewModel.TaskActionListener() {
                    @Override
                    public void onSuccess() {
                        renderTaskActionLoading(false);
                        hideError();
                        Toast.makeText(requireContext(),
                                R.string.message_task_started,
                                Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onConflict(@NonNull TaskEntity activeTask) {
                        renderTaskActionLoading(false);
                        showStartConflictDialog(taskEntity, locationSnapshot);
                    }

                    @Override
                    public void onError(@NonNull String message) {
                        renderTaskActionLoading(false);
                        showError(message);
                        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void showStartConflictDialog(@NonNull TaskEntity taskToStart,
                                         @NonNull LocationSnapshot locationSnapshot) {
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.dialog_task_switch_title)
                .setMessage(R.string.dialog_task_switch_message)
                .setNegativeButton(R.string.label_cancel, (dialog, which) -> dialog.dismiss())
                .setPositiveButton(R.string.label_start, (dialog, which) ->
                        captureLocationThenStart(taskToStart, true, locationSnapshot))
                .show();
    }

    private void openCreateTask() {
        if (!tasksViewModel.isAdmin()) {
            return;
        }
        if (requireActivity() instanceof MainActivity) {
            ((MainActivity) requireActivity()).navigateToInnerScreen(
                    CreateTaskFragment.newCreateInstance(),
                    getString(R.string.title_create_task)
            );
        }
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
}
