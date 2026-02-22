package com.krishigyan.LeadManagement;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.MenuItem;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;

import com.krishigyan.LeadManagement.ui.auth.AuthActivity;
import com.krishigyan.LeadManagement.ui.common.BaseActivity;
import com.krishigyan.LeadManagement.ui.common.BaseFragment;
import com.krishigyan.LeadManagement.ui.common.ToolbarHost;
import com.krishigyan.LeadManagement.ui.dashboard.DashboardFragment;
import com.krishigyan.LeadManagement.ui.leads.LeadListPageFragment;
import com.krishigyan.LeadManagement.ui.leads.LeadsFragment;
import com.krishigyan.LeadManagement.ui.performance.PerformanceFragment;
import com.krishigyan.LeadManagement.ui.diagnostics.DiagnosticsFragment;
import com.krishigyan.LeadManagement.ui.profile.ProfileFragment;
import com.krishigyan.LeadManagement.ui.tasks.TasksFragment;
import com.krishigyan.LeadManagement.ui.users.UsersFragment;
import com.krishigyan.LeadManagement.utils.FollowUpReminderScheduler;
import com.krishigyan.LeadManagement.utils.FirebaseEmulatorConfigurator;
import com.krishigyan.LeadManagement.utils.NotificationHelper;
import com.krishigyan.LeadManagement.utils.PermissionUxHelper;
import com.krishigyan.LeadManagement.utils.SyncManager;
import com.krishigyan.LeadManagement.utils.UserRoles;
import com.krishigyan.LeadManagement.utils.UserSession;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.navigation.NavigationView;
import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;

public class MainActivity extends BaseActivity
        implements NavigationView.OnNavigationItemSelectedListener, ToolbarHost {

    private static final long INNER_NAV_DEBOUNCE_MS = 450L;
    private static final int REQ_POST_NOTIFICATIONS = 3031;

    private DrawerLayout drawerLayout;
    private NavigationView navigationView;
    private SyncManager syncManager;
    private boolean notificationPermissionRequestInFlight;
    private boolean notificationPermissionDialogVisible;
    private long lastInnerNavigationAt;
    @Nullable
    private String lastInnerNavigationTag;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        FirebaseEmulatorConfigurator.configureIfEnabled(getApplicationContext());
        UserSession.initialize(getApplicationContext());
        if (!ensureLoggedInSession()) {
            return;
        }
        setContentView(R.layout.activity_main);

        drawerLayout = findViewById(R.id.drawer_layout);
        navigationView = findViewById(R.id.nav_view);
        MaterialToolbar toolbar = findViewById(R.id.toolbar);

        bindToolbar(toolbar);
        navigationView.setNavigationItemSelectedListener(this);
        applyDrawerRoleVisibility();
        syncManager = new SyncManager(getApplicationContext());
        syncManager.setNetworkObserver(UserSession.getCurrentUserId());
        NotificationHelper.ensureReminderChannel(this);
        configureFollowUpReminders(false);
        syncManager.syncNowAsync(
                UserSession.getCurrentUserId(),
                result -> runOnUiThread(() -> configureFollowUpReminders(false))
        );

        getSupportFragmentManager().addOnBackStackChangedListener(this::syncToolbarWithCurrentFragment);

        if (savedInstanceState == null) {
            if (!handleReminderIntent(getIntent())) {
                navigationView.setCheckedItem(R.id.nav_dashboard);
                switchToTopLevelFragment(R.id.nav_dashboard);
            }
        } else {
            syncToolbarWithCurrentFragment();
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleReminderIntent(intent);
    }

    @Override
    protected void onResume() {
        super.onResume();
        ensureLoggedInSession();
    }

    private void switchToTopLevelFragment(int menuItemId) {
        switchToTopLevelFragment(menuItemId, null);
    }

    private void switchToTopLevelFragment(int menuItemId, @Nullable Bundle args) {
        Fragment fragment;
        @StringRes int titleRes;
        boolean canAccessTasks = canAccessTasks();
        boolean canAccessPerformance = canAccessPerformance();
        boolean canAccessUsers = canAccessUsers();
        boolean canAccessDiagnostics = canAccessDiagnostics();
        boolean usersAccessDenied = false;
        boolean diagnosticsAccessDenied = false;
        int resolvedMenuItemId = menuItemId;
        if (menuItemId == R.id.nav_tasks && !canAccessTasks) {
            resolvedMenuItemId = R.id.nav_dashboard;
        } else if (menuItemId == R.id.nav_performance && !canAccessPerformance) {
            resolvedMenuItemId = R.id.nav_dashboard;
        } else if (menuItemId == R.id.nav_users && !canAccessUsers) {
            resolvedMenuItemId = R.id.nav_dashboard;
            usersAccessDenied = true;
        } else if (menuItemId == R.id.nav_diagnostics && !canAccessDiagnostics) {
            resolvedMenuItemId = R.id.nav_dashboard;
            diagnosticsAccessDenied = true;
        }

        if (resolvedMenuItemId == R.id.nav_leads) {
            if (args != null && args.containsKey(LeadsFragment.ARG_INITIAL_TAB)) {
                fragment = LeadsFragment.newInstance(
                        args.getInt(LeadsFragment.ARG_INITIAL_TAB, 0)
                );
            } else {
                fragment = new LeadsFragment();
            }
            titleRes = R.string.title_leads;
        } else if (resolvedMenuItemId == R.id.nav_tasks) {
            fragment = new TasksFragment();
            titleRes = R.string.title_tasks;
        } else if (resolvedMenuItemId == R.id.nav_users) {
            fragment = new UsersFragment();
            titleRes = R.string.title_users;
        } else if (resolvedMenuItemId == R.id.nav_performance) {
            fragment = new PerformanceFragment();
            titleRes = R.string.title_performance;
        } else if (resolvedMenuItemId == R.id.nav_diagnostics) {
            fragment = new DiagnosticsFragment();
            titleRes = R.string.title_diagnostics;
        } else if (resolvedMenuItemId == R.id.nav_profile) {
            fragment = new ProfileFragment();
            titleRes = R.string.title_profile;
        } else {
            fragment = new DashboardFragment();
            titleRes = R.string.title_dashboard;
        }

        getSupportFragmentManager().popBackStack(
                null,
                FragmentManager.POP_BACK_STACK_INCLUSIVE
        );

        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.fragment_container, fragment)
                .commit();

        if (navigationView.getMenu().findItem(resolvedMenuItemId) != null) {
            navigationView.setCheckedItem(resolvedMenuItemId);
        }
        configureToolbar(getString(titleRes), true);
        lastInnerNavigationTag = null;
        if (usersAccessDenied) {
            Toast.makeText(this, R.string.message_access_denied, Toast.LENGTH_SHORT).show();
        } else if (diagnosticsAccessDenied) {
            Toast.makeText(this, R.string.message_access_denied, Toast.LENGTH_SHORT).show();
        }
    }

    public void navigateToTopLevelScreen(int menuItemId) {
        navigateToTopLevelScreen(menuItemId, null);
    }

    public void navigateToTopLevelScreen(int menuItemId, @Nullable Bundle args) {
        switchToTopLevelFragment(menuItemId, args);
        drawerLayout.closeDrawer(GravityCompat.START);
    }

    public void navigateToInnerScreen(@NonNull Fragment fragment, @NonNull String title) {
        FragmentManager fragmentManager = getSupportFragmentManager();
        String navTag = buildInnerNavigationTag(fragment);
        long now = System.currentTimeMillis();
        Fragment currentFragment = fragmentManager.findFragmentById(R.id.fragment_container);
        if ((now - lastInnerNavigationAt) < INNER_NAV_DEBOUNCE_MS
                && navTag.equals(lastInnerNavigationTag)) {
            return;
        }
        if (currentFragment != null && navTag.equals(currentFragment.getTag())) {
            return;
        }

        lastInnerNavigationAt = now;
        lastInnerNavigationTag = navTag;

        fragmentManager
                .beginTransaction()
                .replace(R.id.fragment_container, fragment, navTag)
                .addToBackStack(title)
                .commit();

        configureToolbar(title, false);
    }

    @Override
    public void configureToolbar(@NonNull String title, boolean topLevelScreen) {
        setToolbarState(title, topLevelScreen);
    }

    @Override
    protected void onTopLevelNavigationClicked() {
        drawerLayout.openDrawer(GravityCompat.START);
    }

    @Override
    public boolean onNavigationItemSelected(@NonNull MenuItem item) {
        switchToTopLevelFragment(item.getItemId());
        drawerLayout.closeDrawer(GravityCompat.START);
        return true;
    }

    private void syncToolbarWithCurrentFragment() {
        Fragment currentFragment = getSupportFragmentManager().findFragmentById(R.id.fragment_container);
        if (currentFragment instanceof BaseFragment) {
            ((BaseFragment) currentFragment).updateToolbar();
            return;
        }

        if (getSupportFragmentManager().getBackStackEntryCount() == 0) {
            configureToolbar(getString(getCurrentTopLevelTitleRes()), true);
        } else {
            configureToolbar(getString(R.string.app_name), false);
        }
    }

    @StringRes
    private int getCurrentTopLevelTitleRes() {
        if (navigationView.getCheckedItem() == null) {
            return R.string.title_dashboard;
        }

        int menuItemId = navigationView.getCheckedItem().getItemId();
        if (menuItemId == R.id.nav_leads) {
            return R.string.title_leads;
        }
        if (menuItemId == R.id.nav_tasks) {
            return R.string.title_tasks;
        }
        if (menuItemId == R.id.nav_users) {
            return R.string.title_users;
        }
        if (menuItemId == R.id.nav_performance) {
            return R.string.title_performance;
        }
        if (menuItemId == R.id.nav_diagnostics) {
            return R.string.title_diagnostics;
        }
        if (menuItemId == R.id.nav_profile) {
            return R.string.title_profile;
        }
        return R.string.title_dashboard;
    }

    private void applyDrawerRoleVisibility() {
        MenuItem taskItem = navigationView.getMenu().findItem(R.id.nav_tasks);
        if (taskItem != null) {
            taskItem.setVisible(canAccessTasks());
        }
        MenuItem performanceItem = navigationView.getMenu().findItem(R.id.nav_performance);
        if (performanceItem != null) {
            performanceItem.setVisible(canAccessPerformance());
        }
        MenuItem usersItem = navigationView.getMenu().findItem(R.id.nav_users);
        if (usersItem != null) {
            usersItem.setVisible(canAccessUsers());
        }
        MenuItem diagnosticsItem = navigationView.getMenu().findItem(R.id.nav_diagnostics);
        if (diagnosticsItem != null) {
            diagnosticsItem.setVisible(canAccessDiagnostics());
        }
    }

    private boolean canAccessTasks() {
        String role = UserSession.getCurrentUserRole();
        return UserRoles.ADMIN.equals(role) || UserRoles.FIELD_STAFF.equals(role);
    }

    private boolean canAccessPerformance() {
        return UserRoles.ADMIN.equals(UserSession.getCurrentUserRole());
    }

    private boolean canAccessUsers() {
        return UserRoles.ADMIN.equals(UserSession.getCurrentUserRole());
    }

    private boolean canAccessDiagnostics() {
        return UserRoles.ADMIN.equals(UserSession.getCurrentUserRole());
    }

    private boolean ensureLoggedInSession() {
        if (!UserSession.isLoggedIn()) {
            redirectToAuth();
            return false;
        }
        FirebaseAuth firebaseAuth = null;
        if (!FirebaseApp.getApps(this).isEmpty()) {
            firebaseAuth = FirebaseAuth.getInstance();
        }
        if (firebaseAuth != null && firebaseAuth.getCurrentUser() != null) {
            return true;
        }
        UserSession.clear(this);
        redirectToAuth();
        return false;
    }

    private void redirectToAuth() {
        Intent intent = new Intent(this, AuthActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    @Override
    public void onBackPressed() {
        if (drawerLayout.isDrawerOpen(GravityCompat.START)) {
            drawerLayout.closeDrawer(GravityCompat.START);
            return;
        }

        super.onBackPressed();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode,
                                           @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQ_POST_NOTIFICATIONS) {
            return;
        }

        notificationPermissionRequestInFlight = false;
        boolean granted = grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED;
        if (granted) {
            configureFollowUpReminders(false);
        } else {
            FollowUpReminderScheduler.cancelScheduledReminder(this);
            showNotificationSettingsDialog();
            Toast.makeText(this, R.string.followup_notification_permission_denied, Toast.LENGTH_SHORT)
                    .show();
        }
    }

    private void configureFollowUpReminders(boolean showPermissionDeniedMessage) {
        String currentRole = UserSession.getCurrentUserRole();
        boolean isEligible = FollowUpReminderScheduler.isEligibleRole(currentRole);
        boolean enabled = FollowUpReminderScheduler.isReminderEnabled(this, currentRole);

        if (!isEligible || !enabled) {
            FollowUpReminderScheduler.cancelScheduledReminder(this);
            return;
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
        ) != PackageManager.PERMISSION_GRANTED) {
            FollowUpReminderScheduler.cancelScheduledReminder(this);
            if (notificationPermissionRequestInFlight || notificationPermissionDialogVisible) {
                return;
            }
            if (PermissionUxHelper.shouldShowNotificationRationale(this)) {
                showNotificationRationaleDialog();
            } else if (showPermissionDeniedMessage
                    || FollowUpReminderScheduler.hasRequestedNotificationPermission(this)) {
                showNotificationSettingsDialog();
            }
            return;
        }

        FollowUpReminderScheduler.scheduleDailyReminder(this);
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            configureFollowUpReminders(false);
            return;
        }
        FollowUpReminderScheduler.markNotificationPermissionRequested(this);
        notificationPermissionRequestInFlight = true;
        requestPermissions(
                new String[]{Manifest.permission.POST_NOTIFICATIONS},
                REQ_POST_NOTIFICATIONS
        );
    }

    private void showNotificationRationaleDialog() {
        notificationPermissionDialogVisible = true;
        PermissionUxHelper.markNotificationRationaleShown(this);
        new AlertDialog.Builder(this)
                .setTitle(R.string.dialog_notification_permission_title)
                .setMessage(R.string.dialog_notification_permission_message)
                .setPositiveButton(R.string.label_allow, (dialog, which) -> {
                    notificationPermissionDialogVisible = false;
                    requestNotificationPermission();
                })
                .setNegativeButton(R.string.label_continue, (dialog, which) -> {
                    notificationPermissionDialogVisible = false;
                    FollowUpReminderScheduler.cancelScheduledReminder(this);
                })
                .setOnDismissListener(dialog -> notificationPermissionDialogVisible = false)
                .show();
    }

    private void showNotificationSettingsDialog() {
        if (notificationPermissionDialogVisible) {
            return;
        }
        notificationPermissionDialogVisible = true;
        new AlertDialog.Builder(this)
                .setTitle(R.string.dialog_notification_settings_title)
                .setMessage(R.string.dialog_notification_settings_message)
                .setPositiveButton(R.string.label_open_settings, (dialog, which) -> {
                    notificationPermissionDialogVisible = false;
                    PermissionUxHelper.openAppSettings(this);
                })
                .setNegativeButton(R.string.label_continue, (dialog, which) -> {
                    notificationPermissionDialogVisible = false;
                    dialog.dismiss();
                })
                .setOnDismissListener(dialog -> notificationPermissionDialogVisible = false)
                .show();
    }

    @NonNull
    private String buildInnerNavigationTag(@NonNull Fragment fragment) {
        Bundle args = fragment.getArguments();
        String argsPart = args == null ? "no_args" : args.toString();
        return fragment.getClass().getName() + "|" + argsPart;
    }

    private boolean handleReminderIntent(@Nullable Intent intent) {
        if (intent == null
                || !intent.getBooleanExtra(NotificationHelper.EXTRA_OPEN_LEADS_FROM_REMINDER, false)) {
            return false;
        }

        int initialTab = intent.getIntExtra(
                NotificationHelper.EXTRA_LEADS_INITIAL_TAB,
                LeadListPageFragment.TAB_DUE_TODAY
        );
        if (initialTab < LeadListPageFragment.TAB_ALL
                || initialTab > LeadListPageFragment.TAB_DUE_TODAY) {
            initialTab = LeadListPageFragment.TAB_DUE_TODAY;
        }

        Bundle args = new Bundle();
        args.putInt(LeadsFragment.ARG_INITIAL_TAB, initialTab);
        navigationView.setCheckedItem(R.id.nav_leads);
        switchToTopLevelFragment(R.id.nav_leads, args);

        intent.removeExtra(NotificationHelper.EXTRA_OPEN_LEADS_FROM_REMINDER);
        intent.removeExtra(NotificationHelper.EXTRA_LEADS_INITIAL_TAB);
        return true;
    }

    @Override
    protected void onDestroy() {
        if (syncManager != null) {
            syncManager.clearNetworkObserver();
        }
        super.onDestroy();
    }
}
