package com.krishigyan.LeadManagement.ui.tasks;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.krishigyan.LeadManagement.R;
import com.krishigyan.LeadManagement.data.local.entity.TaskEntity;
import com.krishigyan.LeadManagement.utils.DateUtils;
import com.krishigyan.LeadManagement.utils.UserRoles;
import com.krishigyan.LeadManagement.viewmodel.TasksViewModel;

import java.util.ArrayList;
import java.util.List;

public class TaskListPageFragment extends Fragment {

    private static final String ARG_TAB_TYPE = "arg_tab_type";

    static final int TAB_TODAY = 0;
    static final int TAB_UPCOMING = 1;
    static final int TAB_COMPLETED = 2;

    private int tabType;
    private TasksViewModel tasksViewModel;
    private TaskListAdapter taskListAdapter;
    private View emptyStateLayout;
    private TextView emptyTitleText;
    private TextView emptyMessageText;

    private final List<TaskEntity> sourceTasks = new ArrayList<>();

    public static TaskListPageFragment newInstance(int tabType) {
        TaskListPageFragment fragment = new TaskListPageFragment();
        Bundle args = new Bundle();
        args.putInt(ARG_TAB_TYPE, tabType);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        tabType = getArguments() != null ? getArguments().getInt(ARG_TAB_TYPE, TAB_TODAY) : TAB_TODAY;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_task_list_page, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        tasksViewModel = new ViewModelProvider(requireActivity()).get(TasksViewModel.class);

        RecyclerView recyclerView = view.findViewById(R.id.recycler_tasks);
        emptyStateLayout = view.findViewById(R.id.layout_empty_state);
        emptyTitleText = view.findViewById(R.id.tv_empty_title);
        emptyMessageText = view.findViewById(R.id.tv_empty_message);

        taskListAdapter = new TaskListAdapter(new TaskListAdapter.TaskActionListener() {
            @Override
            public void onTaskClicked(@NonNull TaskEntity taskEntity) {
                if (getParentFragment() instanceof TaskListAdapter.TaskActionListener) {
                    ((TaskListAdapter.TaskActionListener) getParentFragment()).onTaskClicked(taskEntity);
                }
            }

            @Override
            public void onTaskPrimaryAction(@NonNull TaskEntity taskEntity) {
                if (getParentFragment() instanceof TaskListAdapter.TaskActionListener) {
                    ((TaskListAdapter.TaskActionListener) getParentFragment()).onTaskPrimaryAction(taskEntity);
                }
            }
        });

        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        recyclerView.setAdapter(taskListAdapter);
        taskListAdapter.setAllowStartActions(
                UserRoles.FIELD_STAFF.equals(tasksViewModel.getCurrentUserRole())
        );

        observeSource();
        tasksViewModel.getLeadCountMap().observe(getViewLifecycleOwner(), counts ->
                taskListAdapter.updateLeadCounts(counts == null ? java.util.Collections.emptyMap() : counts));
    }

    private void observeSource() {
        LiveData<List<TaskEntity>> source;
        String today = DateUtils.todayIsoDate();

        if (tabType == TAB_UPCOMING) {
            source = tasksViewModel.getUpcomingTasks(today);
        } else if (tabType == TAB_COMPLETED) {
            source = tasksViewModel.getCompletedTasks();
        } else {
            source = tasksViewModel.getTodayTasks(today);
        }

        source.observe(getViewLifecycleOwner(), taskEntities -> {
            sourceTasks.clear();
            if (taskEntities != null) {
                sourceTasks.addAll(taskEntities);
            }
            taskListAdapter.submitList(new ArrayList<>(sourceTasks));
            tasksViewModel.refreshLeadCounts(sourceTasks);
            updateEmptyState(sourceTasks.isEmpty());
        });
    }

    private void updateEmptyState(boolean isEmpty) {
        if (emptyStateLayout == null) {
            return;
        }
        emptyStateLayout.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        if (emptyTitleText != null) {
            emptyTitleText.setText(R.string.empty_tasks_title);
        }
        if (emptyMessageText == null) {
            return;
        }
        if (tabType == TAB_COMPLETED) {
            emptyMessageText.setText(R.string.empty_tasks_completed_message);
        } else if (tabType == TAB_UPCOMING) {
            emptyMessageText.setText(R.string.empty_tasks_upcoming_message);
        } else {
            emptyMessageText.setText(R.string.empty_tasks_today_message);
        }
    }
}
