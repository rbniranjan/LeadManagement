package com.krishigyan.LeadManagement.ui.leads;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.viewpager2.adapter.FragmentStateAdapter;

public class LeadTabsPagerAdapter extends FragmentStateAdapter {

    public LeadTabsPagerAdapter(@NonNull Fragment fragment) {
        super(fragment);
    }

    @NonNull
    @Override
    public Fragment createFragment(int position) {
        if (position == LeadListPageFragment.TAB_OVERDUE) {
            return LeadListPageFragment.newInstance(LeadListPageFragment.TAB_OVERDUE);
        }
        if (position == LeadListPageFragment.TAB_DUE_TODAY) {
            return LeadListPageFragment.newInstance(LeadListPageFragment.TAB_DUE_TODAY);
        }
        return LeadListPageFragment.newInstance(LeadListPageFragment.TAB_ALL);
    }

    @Override
    public int getItemCount() {
        return 3;
    }
}
