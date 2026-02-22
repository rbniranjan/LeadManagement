package com.krishigyan.LeadManagement.ui.tasks;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.viewpager2.adapter.FragmentStateAdapter;

public class TaskTabsPagerAdapter extends FragmentStateAdapter {

    public TaskTabsPagerAdapter(@NonNull Fragment fragment) {
        super(fragment);
    }

    @NonNull
    @Override
    public Fragment createFragment(int position) {
        if (position == TaskListPageFragment.TAB_UPCOMING) {
            return TaskListPageFragment.newInstance(TaskListPageFragment.TAB_UPCOMING);
        }
        if (position == TaskListPageFragment.TAB_COMPLETED) {
            return TaskListPageFragment.newInstance(TaskListPageFragment.TAB_COMPLETED);
        }
        return TaskListPageFragment.newInstance(TaskListPageFragment.TAB_TODAY);
    }

    @Override
    public int getItemCount() {
        return 3;
    }
}
