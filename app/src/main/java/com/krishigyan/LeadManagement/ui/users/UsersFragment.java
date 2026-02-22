package com.krishigyan.LeadManagement.ui.users;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.krishigyan.LeadManagement.MainActivity;
import com.krishigyan.LeadManagement.R;
import com.krishigyan.LeadManagement.data.local.entity.UserEntity;
import com.krishigyan.LeadManagement.ui.common.BaseFragment;
import com.krishigyan.LeadManagement.utils.ValidationUtils;
import com.krishigyan.LeadManagement.utils.UserRoles;
import com.krishigyan.LeadManagement.utils.UserSession;
import com.krishigyan.LeadManagement.viewmodel.UsersViewModel;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.textfield.TextInputEditText;

import java.util.ArrayList;
import java.util.List;

public class UsersFragment extends BaseFragment implements UserListAdapter.UserActionListener {

    private static final class RoleFilterOption {
        @NonNull
        private final String label;
        @NonNull
        private final String value;

        private RoleFilterOption(@NonNull String label, @NonNull String value) {
            this.label = label;
            this.value = value;
        }
    }

    private UsersViewModel usersViewModel;
    private UserListAdapter userListAdapter;
    private View emptyStateLayout;
    private TextView emptyTitleText;
    private TextView emptyMessageText;
    private final List<RoleFilterOption> roleOptions = new ArrayList<>();
    private boolean accessRedirected;

    @Override
    protected int getLayoutResId() {
        return R.layout.fragment_users;
    }

    @Override
    protected int getTitleResId() {
        return R.string.title_users;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        if (!enforceAdminAccess()) {
            return;
        }

        usersViewModel = new ViewModelProvider(this).get(UsersViewModel.class);

        setupList(view);
        setupSearch(view);
        setupRoleFilter(view);
        setupFab(view);
        observeData();
    }

    @Override
    public void onResume() {
        super.onResume();
        enforceAdminAccess();
    }

    private void setupList(@NonNull View root) {
        RecyclerView recyclerView = root.findViewById(R.id.recycler_users);
        emptyStateLayout = root.findViewById(R.id.layout_users_empty_state);
        emptyTitleText = root.findViewById(R.id.tv_empty_title);
        emptyMessageText = root.findViewById(R.id.tv_empty_message);
        if (emptyTitleText != null) {
            emptyTitleText.setText(R.string.empty_users_title);
        }
        if (emptyMessageText != null) {
            emptyMessageText.setText(R.string.empty_users_message);
        }

        userListAdapter = new UserListAdapter(this);
        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        recyclerView.setAdapter(userListAdapter);
    }

    private void setupSearch(@NonNull View root) {
        TextInputEditText searchInput = root.findViewById(R.id.et_user_search);
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                // No-op.
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                usersViewModel.setSearchQuery(ValidationUtils.sanitizeSearchQuery(
                        s == null ? "" : s.toString()
                ));
            }

            @Override
            public void afterTextChanged(Editable s) {
                // No-op.
            }
        });
    }

    private void setupRoleFilter(@NonNull View root) {
        roleOptions.clear();
        roleOptions.add(new RoleFilterOption(
                getString(R.string.user_filter_all),
                UsersViewModel.ROLE_FILTER_ALL
        ));
        roleOptions.add(new RoleFilterOption(
                getString(R.string.user_filter_school_staff),
                UsersViewModel.ROLE_FILTER_SCHOOL
        ));
        roleOptions.add(new RoleFilterOption(
                getString(R.string.user_filter_field_staff),
                UsersViewModel.ROLE_FILTER_FIELD
        ));

        AutoCompleteTextView roleDropdown = root.findViewById(R.id.actv_user_role_filter);
        List<String> labels = new ArrayList<>();
        for (RoleFilterOption option : roleOptions) {
            labels.add(option.label);
        }
        roleDropdown.setAdapter(new ArrayAdapter<>(
                requireContext(),
                android.R.layout.simple_list_item_1,
                labels
        ));
        roleDropdown.setText(labels.get(0), false);
        roleDropdown.setOnItemClickListener((parent, view, position, id) -> {
            if (position < 0 || position >= roleOptions.size()) {
                usersViewModel.setRoleFilter(UsersViewModel.ROLE_FILTER_ALL);
                return;
            }
            usersViewModel.setRoleFilter(roleOptions.get(position).value);
        });
    }

    private void setupFab(@NonNull View root) {
        FloatingActionButton addUserFab = root.findViewById(R.id.fab_add_user);
        addUserFab.setOnClickListener(v -> openUserCreateForm());
    }

    private void observeData() {
        usersViewModel.getFilteredUsers().observe(getViewLifecycleOwner(), users -> {
            List<UserEntity> safeUsers = users == null ? new ArrayList<>() : users;
            userListAdapter.submitList(safeUsers);
            if (emptyStateLayout != null) {
                emptyStateLayout.setVisibility(safeUsers.isEmpty() ? View.VISIBLE : View.GONE);
            }
        });

        usersViewModel.getActionEvent().observe(getViewLifecycleOwner(), actionEvent -> {
            if (actionEvent == null) {
                return;
            }
            if (actionEvent.getType() == UsersViewModel.ActionEvent.TYPE_DISABLED) {
                Toast.makeText(requireContext(), R.string.message_user_disabled, Toast.LENGTH_SHORT).show();
            } else if (actionEvent.getType() == UsersViewModel.ActionEvent.TYPE_DELETED) {
                Toast.makeText(requireContext(), R.string.message_user_deleted, Toast.LENGTH_SHORT).show();
            } else {
                String message = actionEvent.getMessage();
                Toast.makeText(
                        requireContext(),
                        message == null || message.trim().isEmpty()
                                ? getString(R.string.message_user_action_failed)
                                : message,
                        Toast.LENGTH_SHORT
                ).show();
            }
            usersViewModel.clearActionEvent();
        });
    }

    @Override
    public void onUserClicked(@NonNull UserEntity userEntity) {
        if (requireActivity() instanceof MainActivity) {
            ((MainActivity) requireActivity()).navigateToInnerScreen(
                    UserDetailFragment.newInstance(userEntity.getUserId()),
                    getString(R.string.title_user_detail)
            );
        }
    }

    @Override
    public void onEditUser(@NonNull UserEntity userEntity) {
        if (requireActivity() instanceof MainActivity) {
            ((MainActivity) requireActivity()).navigateToInnerScreen(
                    UserFormFragment.newEditInstance(userEntity.getUserId()),
                    getString(R.string.title_edit_user)
            );
        }
    }

    @Override
    public void onDisableUser(@NonNull UserEntity userEntity) {
        if (!userEntity.isActive()) {
            return;
        }
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.dialog_disable_user_title)
                .setMessage(R.string.dialog_disable_user_message)
                .setNegativeButton(R.string.label_cancel, (dialog, which) -> dialog.dismiss())
                .setPositiveButton(R.string.label_disable, (dialog, which) ->
                        usersViewModel.disableUser(userEntity))
                .show();
    }

    @Override
    public void onDeleteUser(@NonNull UserEntity userEntity) {
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.dialog_delete_user_title)
                .setMessage(R.string.dialog_delete_user_message)
                .setNegativeButton(R.string.label_cancel, (dialog, which) -> dialog.dismiss())
                .setPositiveButton(R.string.label_delete, (dialog, which) ->
                        usersViewModel.deleteUser(userEntity))
                .show();
    }

    private void openUserCreateForm() {
        if (requireActivity() instanceof MainActivity) {
            ((MainActivity) requireActivity()).navigateToInnerScreen(
                    UserFormFragment.newCreateInstance(),
                    getString(R.string.title_add_user)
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
