package com.krishigyan.LeadManagement.ui.users;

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
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.krishigyan.LeadManagement.MainActivity;
import com.krishigyan.LeadManagement.R;
import com.krishigyan.LeadManagement.data.local.entity.LeadEntity;
import com.krishigyan.LeadManagement.data.local.entity.UserEntity;
import com.krishigyan.LeadManagement.ui.common.BaseFragment;
import com.krishigyan.LeadManagement.ui.leads.LeadDetailFragment;
import com.krishigyan.LeadManagement.ui.leads.LeadListAdapter;
import com.krishigyan.LeadManagement.utils.UserRoles;
import com.krishigyan.LeadManagement.utils.UserSession;
import com.krishigyan.LeadManagement.viewmodel.UserDetailViewModel;
import com.google.android.material.tabs.TabLayout;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class UserDetailFragment extends BaseFragment implements LeadListAdapter.OnLeadClickListener {

    private static final String ARG_USER_ID = "arg_user_id";
    private static final int TAB_ALL = 0;
    private static final int TAB_CONVERTED = 1;
    private static final int TAB_PENDING = 2;

    @NonNull
    private final List<LeadEntity> allLeads = new ArrayList<>();
    private int selectedTab = TAB_ALL;
    private boolean accessRedirected;

    private UserDetailViewModel userDetailViewModel;
    private LeadListAdapter leadListAdapter;

    private TextView nameText;
    private TextView phoneText;
    private TextView roleBadgeText;
    private TextView activeBadgeText;
    private View emptyStateLayout;
    private TextView emptyTitleText;
    private TextView emptyMessageText;

    public static UserDetailFragment newInstance(@NonNull String userId) {
        UserDetailFragment fragment = new UserDetailFragment();
        Bundle args = new Bundle();
        args.putString(ARG_USER_ID, userId);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    protected int getLayoutResId() {
        return R.layout.fragment_user_detail;
    }

    @Override
    protected int getTitleResId() {
        return R.string.title_user_detail;
    }

    @Override
    protected boolean isTopLevelScreen() {
        return false;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        if (!enforceAdminAccess()) {
            return;
        }

        userDetailViewModel = new ViewModelProvider(this).get(UserDetailViewModel.class);
        bindViews(view);
        setupLeadList(view);
        setupTabs(view);
        observeData();

        String userId = getArguments() != null ? getArguments().getString(ARG_USER_ID) : null;
        if (TextUtils.isEmpty(userId)) {
            Toast.makeText(requireContext(), R.string.message_user_action_failed, Toast.LENGTH_SHORT).show();
            requireActivity().getOnBackPressedDispatcher().onBackPressed();
            return;
        }
        userDetailViewModel.load(userId);
    }

    @Override
    public void onResume() {
        super.onResume();
        enforceAdminAccess();
    }

    private void bindViews(@NonNull View root) {
        nameText = root.findViewById(R.id.tv_user_detail_name);
        phoneText = root.findViewById(R.id.tv_user_detail_phone);
        roleBadgeText = root.findViewById(R.id.tv_user_detail_role_badge);
        activeBadgeText = root.findViewById(R.id.tv_user_detail_active_badge);
        emptyStateLayout = root.findViewById(R.id.layout_user_detail_empty_state);
        emptyTitleText = root.findViewById(R.id.tv_empty_title);
        emptyMessageText = root.findViewById(R.id.tv_empty_message);
        if (emptyTitleText != null) {
            emptyTitleText.setText(R.string.empty_leads_title);
        }
        if (emptyMessageText != null) {
            emptyMessageText.setText(R.string.empty_user_leads_message);
        }
    }

    private void setupLeadList(@NonNull View root) {
        RecyclerView recyclerView = root.findViewById(R.id.recycler_user_detail_leads);
        leadListAdapter = new LeadListAdapter(this);
        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        recyclerView.setAdapter(leadListAdapter);
    }

    private void setupTabs(@NonNull View root) {
        TabLayout tabLayout = root.findViewById(R.id.tab_layout_user_leads);
        tabLayout.removeAllTabs();
        tabLayout.addTab(tabLayout.newTab().setText(R.string.tab_all), true);
        tabLayout.addTab(tabLayout.newTab().setText(R.string.tab_converted));
        tabLayout.addTab(tabLayout.newTab().setText(R.string.tab_pending));
        tabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                selectedTab = tab.getPosition();
                applyLeadFilter();
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {
                // No-op.
            }

            @Override
            public void onTabReselected(TabLayout.Tab tab) {
                // No-op.
            }
        });
    }

    private void observeData() {
        userDetailViewModel.getUser().observe(getViewLifecycleOwner(), this::bindUserHeader);
        userDetailViewModel.getLeads().observe(getViewLifecycleOwner(), leads -> {
            allLeads.clear();
            if (leads != null) {
                allLeads.addAll(leads);
            }
            applyLeadFilter();
        });
    }

    private void bindUserHeader(@Nullable UserEntity userEntity) {
        if (userEntity == null) {
            return;
        }
        String name = TextUtils.isEmpty(userEntity.getName()) ? userEntity.getUserId() : userEntity.getName();
        nameText.setText(name);
        phoneText.setText(userEntity.getPhone());

        String role = TextUtils.isEmpty(userEntity.getRole()) ? UserRoles.SCHOOL_STAFF : userEntity.getRole();
        roleBadgeText.setText(role);
        ViewCompat.setBackgroundTintList(
                roleBadgeText,
                ColorStateList.valueOf(resolveRoleColor(role))
        );

        activeBadgeText.setText(userEntity.isActive()
                ? getString(R.string.user_status_active)
                : getString(R.string.user_status_disabled));
        ViewCompat.setBackgroundTintList(
                activeBadgeText,
                ColorStateList.valueOf(userEntity.isActive()
                        ? ContextCompat.getColor(requireContext(), R.color.primaryGreen)
                        : ContextCompat.getColor(requireContext(), R.color.accentRed))
        );
    }

    private void applyLeadFilter() {
        List<LeadEntity> filtered = new ArrayList<>();
        for (LeadEntity leadEntity : allLeads) {
            if (selectedTab == TAB_CONVERTED && !isConverted(leadEntity)) {
                continue;
            }
            if (selectedTab == TAB_PENDING && !isPending(leadEntity)) {
                continue;
            }
            filtered.add(leadEntity);
        }
        leadListAdapter.submitList(filtered);
        emptyStateLayout.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private boolean isConverted(@NonNull LeadEntity leadEntity) {
        return "CONVERTED".equals(normalizedStatus(leadEntity));
    }

    private boolean isPending(@NonNull LeadEntity leadEntity) {
        String status = normalizedStatus(leadEntity);
        return "NEW".equals(status) || "ACTIVE".equals(status);
    }

    @NonNull
    private String normalizedStatus(@NonNull LeadEntity leadEntity) {
        if (leadEntity.getStatus() == null) {
            return "";
        }
        return leadEntity.getStatus().toUpperCase(Locale.US);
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

    @Override
    public void onLeadClick(@NonNull LeadEntity lead) {
        if (requireActivity() instanceof MainActivity) {
            ((MainActivity) requireActivity()).navigateToInnerScreen(
                    LeadDetailFragment.newInstance(lead.getPhone()),
                    getString(R.string.title_lead_detail)
            );
        }
    }

    private boolean enforceAdminAccess() {
        if (accessRedirected || UserRoles.ADMIN.equals(UserSession.getCurrentUserRole())) {
            return true;
        }
        accessRedirected = true;
        if (isAdded()) {
            Toast.makeText(requireContext(), R.string.message_access_denied, Toast.LENGTH_SHORT).show();
        }
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).navigateToTopLevelScreen(R.id.nav_dashboard);
        }
        return false;
    }
}
