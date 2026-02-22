package com.krishigyan.LeadManagement.ui.performance;

import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.krishigyan.LeadManagement.R;
import com.krishigyan.LeadManagement.data.local.model.StaffPerformanceItem;
import com.krishigyan.LeadManagement.utils.UserRoles;
import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.List;

public class PerformanceStaffAdapter
        extends RecyclerView.Adapter<PerformanceStaffAdapter.StaffPerformanceViewHolder> {

    public interface OnStaffActionListener {
        void onViewLeads(@NonNull StaffPerformanceItem item);
    }

    private final OnStaffActionListener listener;
    private final List<StaffPerformanceItem> items = new ArrayList<>();

    public PerformanceStaffAdapter(@NonNull OnStaffActionListener listener) {
        this.listener = listener;
    }

    public void submitList(@NonNull List<StaffPerformanceItem> newItems) {
        items.clear();
        items.addAll(newItems);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public StaffPerformanceViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View itemView = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_staff_performance, parent, false);
        return new StaffPerformanceViewHolder(itemView);
    }

    @Override
    public void onBindViewHolder(@NonNull StaffPerformanceViewHolder holder, int position) {
        StaffPerformanceItem item = items.get(position);
        holder.staffNameText.setText(item.getName());
        holder.roleBadgeText.setText(item.getRole());
        ViewCompat.setBackgroundTintList(
                holder.roleBadgeText,
                ColorStateList.valueOf(resolveRoleColor(item.getRole(), holder))
        );
        holder.leadsCountText.setText(holder.itemView.getContext().getString(
                R.string.performance_staff_leads_format,
                item.getLeadsCreatedCount()
        ));
        holder.followUpsCountText.setText(holder.itemView.getContext().getString(
                R.string.performance_staff_followups_format,
                item.getFollowUpsLoggedCount()
        ));
        holder.convertedCountText.setText(holder.itemView.getContext().getString(
                R.string.performance_staff_converted_format,
                item.getConvertedCount()
        ));
        holder.viewLeadsButton.setText(R.string.performance_view_leads);
        holder.viewLeadsButton.setOnClickListener(v -> listener.onViewLeads(item));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    @ColorInt
    private int resolveRoleColor(@NonNull String role, @NonNull StaffPerformanceViewHolder holder) {
        if (UserRoles.ADMIN.equals(role)) {
            return ContextCompat.getColor(holder.itemView.getContext(), R.color.darkGreen);
        }
        if (UserRoles.FIELD_STAFF.equals(role)) {
            return ContextCompat.getColor(holder.itemView.getContext(), R.color.primaryGreen);
        }
        return ContextCompat.getColor(holder.itemView.getContext(), R.color.textSecondary);
    }

    static class StaffPerformanceViewHolder extends RecyclerView.ViewHolder {

        private final TextView staffNameText;
        private final TextView roleBadgeText;
        private final TextView leadsCountText;
        private final TextView followUpsCountText;
        private final TextView convertedCountText;
        private final MaterialButton viewLeadsButton;

        StaffPerformanceViewHolder(@NonNull View itemView) {
            super(itemView);
            staffNameText = itemView.findViewById(R.id.tv_staff_name);
            roleBadgeText = itemView.findViewById(R.id.tv_staff_role_badge);
            leadsCountText = itemView.findViewById(R.id.tv_staff_leads_count);
            followUpsCountText = itemView.findViewById(R.id.tv_staff_followups_count);
            convertedCountText = itemView.findViewById(R.id.tv_staff_converted_count);
            viewLeadsButton = itemView.findViewById(R.id.btn_staff_view_leads);
        }
    }
}
