package com.krishigyan.LeadManagement.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;

import com.krishigyan.LeadManagement.data.local.entity.UserEntity;
import com.krishigyan.LeadManagement.data.repository.UserRepository;
import com.krishigyan.LeadManagement.utils.UserRoles;
import com.krishigyan.LeadManagement.utils.UserSession;
import com.krishigyan.LeadManagement.utils.ValidationUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class UsersViewModel extends AndroidViewModel {

    public static final String ROLE_FILTER_ALL = "ALL";
    public static final String ROLE_FILTER_SCHOOL = UserRoles.SCHOOL_STAFF;
    public static final String ROLE_FILTER_FIELD = UserRoles.FIELD_STAFF;

    public static final class ActionEvent {
        public static final int TYPE_DISABLED = 1;
        public static final int TYPE_DELETED = 2;
        public static final int TYPE_ERROR = 3;

        private final int type;
        @Nullable
        private final String message;

        ActionEvent(int type, @Nullable String message) {
            this.type = type;
            this.message = message;
        }

        public int getType() {
            return type;
        }

        @Nullable
        public String getMessage() {
            return message;
        }
    }

    private final UserRepository userRepository;
    private final LiveData<List<UserEntity>> usersSource;
    private final MediatorLiveData<List<UserEntity>> filteredUsers = new MediatorLiveData<>();
    private final MutableLiveData<String> searchQuery = new MutableLiveData<>("");
    private final MutableLiveData<String> roleFilter = new MutableLiveData<>(ROLE_FILTER_ALL);
    private final MutableLiveData<ActionEvent> actionEvent = new MutableLiveData<>();
    private List<UserEntity> cachedUsers = new ArrayList<>();

    public UsersViewModel(@NonNull Application application) {
        super(application);
        userRepository = new UserRepository(application);
        usersSource = userRepository.getAllUsers();

        filteredUsers.addSource(usersSource, users -> {
            cachedUsers = users == null ? new ArrayList<>() : users;
            applyFilters();
        });
        filteredUsers.addSource(searchQuery, query -> applyFilters());
        filteredUsers.addSource(roleFilter, role -> applyFilters());
    }

    public LiveData<List<UserEntity>> getFilteredUsers() {
        return filteredUsers;
    }

    public LiveData<String> getSearchQuery() {
        return searchQuery;
    }

    public LiveData<String> getRoleFilter() {
        return roleFilter;
    }

    public LiveData<ActionEvent> getActionEvent() {
        return actionEvent;
    }

    public void clearActionEvent() {
        actionEvent.setValue(null);
    }

    public void setSearchQuery(@Nullable String query) {
        searchQuery.setValue(ValidationUtils.sanitizeSearchQuery(query));
    }

    public void setRoleFilter(@Nullable String role) {
        if (role == null || role.trim().isEmpty()) {
            roleFilter.setValue(ROLE_FILTER_ALL);
            return;
        }
        roleFilter.setValue(role.trim());
    }

    public void disableUser(@NonNull UserEntity userEntity) {
        userRepository.disableUser(
                userEntity.getUserId(),
                UserSession.getCurrentUserId(),
                new UserRepository.ActionCallback() {
                    @Override
                    public void onSuccess() {
                        actionEvent.setValue(new ActionEvent(ActionEvent.TYPE_DISABLED, null));
                    }

                    @Override
                    public void onError(@NonNull Throwable throwable) {
                        actionEvent.setValue(new ActionEvent(
                                ActionEvent.TYPE_ERROR,
                                throwable.getMessage()
                        ));
                    }
                }
        );
    }

    public void deleteUser(@NonNull UserEntity userEntity) {
        userRepository.softDelete(
                userEntity.getUserId(),
                UserSession.getCurrentUserId(),
                new UserRepository.ActionCallback() {
                    @Override
                    public void onSuccess() {
                        actionEvent.setValue(new ActionEvent(ActionEvent.TYPE_DELETED, null));
                    }

                    @Override
                    public void onError(@NonNull Throwable throwable) {
                        actionEvent.setValue(new ActionEvent(
                                ActionEvent.TYPE_ERROR,
                                throwable.getMessage()
                        ));
                    }
                }
        );
    }

    private void applyFilters() {
        String query = searchQuery.getValue();
        String role = roleFilter.getValue();
        String needle = query == null ? "" : query.toLowerCase(Locale.US);
        boolean hasQuery = !needle.isEmpty();
        boolean allRoles = role == null || ROLE_FILTER_ALL.equals(role);

        List<UserEntity> result = new ArrayList<>();
        for (UserEntity userEntity : cachedUsers) {
            if (!allRoles && !role.equals(userEntity.getRole())) {
                continue;
            }
            if (hasQuery && !matchesQuery(userEntity, needle)) {
                continue;
            }
            result.add(userEntity);
        }
        filteredUsers.setValue(result);
    }

    private boolean matchesQuery(@NonNull UserEntity userEntity, @NonNull String needle) {
        return contains(userEntity.getName(), needle) || contains(userEntity.getPhone(), needle);
    }

    private boolean contains(@Nullable String value, @NonNull String needle) {
        return value != null && value.toLowerCase(Locale.US).contains(needle);
    }

    public LiveData<List<UserEntity>> getPendingUploads() {
        return userRepository.getPendingUploads();
    }
}
