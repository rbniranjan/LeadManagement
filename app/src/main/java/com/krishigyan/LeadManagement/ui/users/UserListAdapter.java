package com.krishigyan.LeadManagement.ui.users;

import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.krishigyan.LeadManagement.R;
import com.krishigyan.LeadManagement.data.local.entity.UserEntity;
import com.krishigyan.LeadManagement.utils.UserRoles;

import java.util.ArrayList;
import java.util.List;

public class UserListAdapter extends RecyclerView.Adapter<UserListAdapter.UserViewHolder> {

    public interface UserActionListener {
        void onUserClicked(@NonNull UserEntity userEntity);

        void onEditUser(@NonNull UserEntity userEntity);

        void onDisableUser(@NonNull UserEntity userEntity);

        void onDeleteUser(@NonNull UserEntity userEntity);
    }

    private final List<UserEntity> users = new ArrayList<>();
    private final UserActionListener userActionListener;

    public UserListAdapter(@NonNull UserActionListener userActionListener) {
        this.userActionListener = userActionListener;
    }

    public void submitList(@NonNull List<UserEntity> items) {
        users.clear();
        users.addAll(items);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public UserViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View itemView = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_user, parent, false);
        return new UserViewHolder(itemView);
    }

    @Override
    public void onBindViewHolder(@NonNull UserViewHolder holder, int position) {
        UserEntity userEntity = users.get(position);
        String name = isBlank(userEntity.getName()) ? userEntity.getUserId() : userEntity.getName();
        holder.nameText.setText(name);
        holder.phoneText.setText(userEntity.getPhone());

        String role = isBlank(userEntity.getRole()) ? UserRoles.SCHOOL_STAFF : userEntity.getRole();
        holder.roleBadgeText.setText(role);
        ViewCompat.setBackgroundTintList(
                holder.roleBadgeText,
                ColorStateList.valueOf(resolveRoleColor(role, holder))
        );

        holder.activeText.setText(userEntity.isActive()
                ? holder.itemView.getContext().getString(R.string.user_status_active)
                : holder.itemView.getContext().getString(R.string.user_status_disabled));
        ViewCompat.setBackgroundTintList(
                holder.activeText,
                ColorStateList.valueOf(userEntity.isActive()
                        ? ContextCompat.getColor(holder.itemView.getContext(), R.color.primaryGreen)
                        : ContextCompat.getColor(holder.itemView.getContext(), R.color.accentRed))
        );

        holder.itemView.setOnClickListener(v -> userActionListener.onUserClicked(userEntity));
        holder.moreButton.setOnClickListener(v -> showRowMenu(holder.moreButton, userEntity));
    }

    private void showRowMenu(@NonNull View anchorView, @NonNull UserEntity userEntity) {
        androidx.appcompat.widget.PopupMenu popupMenu =
                new androidx.appcompat.widget.PopupMenu(anchorView.getContext(), anchorView);
        popupMenu.inflate(R.menu.menu_user_item_actions);
        if (!userEntity.isActive()) {
            popupMenu.getMenu().findItem(R.id.action_user_disable).setEnabled(false);
        }
        popupMenu.setOnMenuItemClickListener(item -> {
            int itemId = item.getItemId();
            if (itemId == R.id.action_user_edit) {
                userActionListener.onEditUser(userEntity);
                return true;
            }
            if (itemId == R.id.action_user_disable) {
                userActionListener.onDisableUser(userEntity);
                return true;
            }
            if (itemId == R.id.action_user_delete) {
                userActionListener.onDeleteUser(userEntity);
                return true;
            }
            return false;
        });
        popupMenu.show();
    }

    @Override
    public int getItemCount() {
        return users.size();
    }

    @ColorInt
    private int resolveRoleColor(@NonNull String role, @NonNull UserViewHolder holder) {
        if (UserRoles.ADMIN.equals(role)) {
            return ContextCompat.getColor(holder.itemView.getContext(), R.color.darkGreen);
        }
        if (UserRoles.FIELD_STAFF.equals(role)) {
            return ContextCompat.getColor(holder.itemView.getContext(), R.color.primaryGreen);
        }
        return ContextCompat.getColor(holder.itemView.getContext(), R.color.textSecondary);
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    static class UserViewHolder extends RecyclerView.ViewHolder {

        private final TextView nameText;
        private final TextView phoneText;
        private final TextView roleBadgeText;
        private final TextView activeText;
        private final ImageButton moreButton;

        UserViewHolder(@NonNull View itemView) {
            super(itemView);
            nameText = itemView.findViewById(R.id.tv_user_name);
            phoneText = itemView.findViewById(R.id.tv_user_phone);
            roleBadgeText = itemView.findViewById(R.id.tv_user_role_badge);
            activeText = itemView.findViewById(R.id.tv_user_active_badge);
            moreButton = itemView.findViewById(R.id.btn_user_more);
        }
    }
}
