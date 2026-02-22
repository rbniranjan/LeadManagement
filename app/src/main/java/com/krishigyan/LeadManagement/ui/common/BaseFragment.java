package com.krishigyan.LeadManagement.ui.common;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.LayoutRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.fragment.app.Fragment;

import com.krishigyan.LeadManagement.R;

public abstract class BaseFragment extends Fragment {

    @LayoutRes
    protected int getLayoutResId() {
        return R.layout.fragment_placeholder;
    }

    @StringRes
    protected abstract int getTitleResId();

    protected boolean isTopLevelScreen() {
        return true;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(getLayoutResId(), container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        TextView titleView = view.findViewById(R.id.tv_section_title);
        if (titleView != null) {
            titleView.setText(getTitleResId());
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        updateToolbar();
    }

    public final void updateToolbar() {
        if (getActivity() instanceof ToolbarHost) {
            ToolbarHost toolbarHost = (ToolbarHost) getActivity();
            toolbarHost.configureToolbar(getString(getTitleResId()), isTopLevelScreen());
        }
    }
}
