package com.krishigyan.LeadManagement.ui.common;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.krishigyan.LeadManagement.R;
import com.google.android.material.appbar.MaterialToolbar;

public abstract class BaseActivity extends AppCompatActivity {

    private MaterialToolbar toolbar;
    private boolean topLevelScreen = true;

    protected void bindToolbar(@NonNull MaterialToolbar toolbar) {
        this.toolbar = toolbar;
        setSupportActionBar(toolbar);
        toolbar.setNavigationOnClickListener(view -> {
            if (topLevelScreen) {
                onTopLevelNavigationClicked();
            } else {
                onInnerNavigationClicked();
            }
        });
    }

    protected void setToolbarState(@NonNull String title, boolean isTopLevelScreen) {
        topLevelScreen = isTopLevelScreen;

        if (toolbar == null) {
            return;
        }

        toolbar.setTitle(title);
        toolbar.setNavigationIcon(isTopLevelScreen
                ? R.drawable.ic_menu_24
                : R.drawable.ic_arrow_back_24);
        toolbar.setNavigationContentDescription(isTopLevelScreen
                ? getString(R.string.navigation_drawer_open)
                : getString(R.string.navigation_back));
    }

    protected boolean isTopLevelScreen() {
        return topLevelScreen;
    }

    protected abstract void onTopLevelNavigationClicked();

    protected void onInnerNavigationClicked() {
        getOnBackPressedDispatcher().onBackPressed();
    }
}
