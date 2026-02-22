package com.krishigyan.LeadManagement.ui.diagnostics;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.krishigyan.LeadManagement.R;

import java.util.ArrayList;
import java.util.List;

public class DiagnosticsAdapter extends RecyclerView.Adapter<DiagnosticsAdapter.DiagnosticsViewHolder> {

    private final List<DiagnosticCheckItem> items = new ArrayList<>();

    public void submitList(@NonNull List<DiagnosticCheckItem> checks) {
        items.clear();
        items.addAll(checks);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public DiagnosticsViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_diagnostics_check, parent, false);
        return new DiagnosticsViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull DiagnosticsViewHolder holder, int position) {
        DiagnosticCheckItem item = items.get(position);
        holder.titleText.setText(item.getTitle());
        holder.detailText.setText(item.getDetail());

        @ColorInt int tintColor;
        int iconRes;
        if (item.getStatus() == DiagnosticCheckItem.STATUS_PASS) {
            iconRes = android.R.drawable.presence_online;
            tintColor = ContextCompat.getColor(holder.itemView.getContext(), R.color.primaryGreen);
        } else if (item.getStatus() == DiagnosticCheckItem.STATUS_FAIL) {
            iconRes = android.R.drawable.presence_busy;
            tintColor = ContextCompat.getColor(holder.itemView.getContext(), R.color.accentRed);
        } else if (item.getStatus() == DiagnosticCheckItem.STATUS_RUNNING) {
            iconRes = android.R.drawable.presence_away;
            tintColor = ContextCompat.getColor(holder.itemView.getContext(), R.color.primaryGreen);
        } else if (item.getStatus() == DiagnosticCheckItem.STATUS_MANUAL) {
            iconRes = android.R.drawable.ic_menu_info_details;
            tintColor = ContextCompat.getColor(holder.itemView.getContext(), R.color.textSecondary);
        } else {
            iconRes = android.R.drawable.presence_invisible;
            tintColor = ContextCompat.getColor(holder.itemView.getContext(), R.color.textSecondary);
        }

        holder.statusIcon.setImageResource(iconRes);
        holder.statusIcon.setColorFilter(tintColor);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class DiagnosticsViewHolder extends RecyclerView.ViewHolder {

        private final ImageView statusIcon;
        private final TextView titleText;
        private final TextView detailText;

        DiagnosticsViewHolder(@NonNull View itemView) {
            super(itemView);
            statusIcon = itemView.findViewById(R.id.iv_check_status);
            titleText = itemView.findViewById(R.id.tv_check_title);
            detailText = itemView.findViewById(R.id.tv_check_detail);
        }
    }
}
