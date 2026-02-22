package com.krishigyan.LeadManagement.ui.leads;

import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.krishigyan.LeadManagement.R;
import com.krishigyan.LeadManagement.data.local.entity.FollowUpEntity;
import com.krishigyan.LeadManagement.utils.DateUtils;

import java.util.ArrayList;
import java.util.List;

public class FollowUpTimelineAdapter extends RecyclerView.Adapter<FollowUpTimelineAdapter.FollowUpViewHolder> {

    private final List<FollowUpEntity> items = new ArrayList<>();

    public void submitList(@NonNull List<FollowUpEntity> followUps) {
        items.clear();
        items.addAll(followUps);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public FollowUpViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View itemView = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_followup_timeline, parent, false);
        return new FollowUpViewHolder(itemView);
    }

    @Override
    public void onBindViewHolder(@NonNull FollowUpViewHolder holder, int position) {
        FollowUpEntity followUpEntity = items.get(position);

        holder.followUpTimeText.setText(
                DateUtils.formatTimestamp(followUpEntity.getCreatedAt())
        );
        holder.followUpTypeText.setText(
                holder.itemView.getContext().getString(
                        R.string.follow_up_timeline_item_type,
                        fallback(followUpEntity.getType())
                )
        );
        holder.followUpOutcomeText.setText(
                holder.itemView.getContext().getString(
                        R.string.follow_up_timeline_item_outcome,
                        fallback(followUpEntity.getOutcome())
                )
        );

        if (!TextUtils.isEmpty(followUpEntity.getNotes())) {
            holder.followUpNotesText.setVisibility(View.VISIBLE);
            holder.followUpNotesText.setText(followUpEntity.getNotes());
        } else {
            holder.followUpNotesText.setVisibility(View.GONE);
            holder.followUpNotesText.setText(null);
        }

        String nextFollowUpText = followUpEntity.getNextFollowUpAt() > 0
                ? DateUtils.formatTimestamp(followUpEntity.getNextFollowUpAt())
                : holder.itemView.getContext().getString(R.string.label_not_scheduled);

        holder.followUpNextText.setText(
                holder.itemView.getContext().getString(R.string.follow_up_next_format, nextFollowUpText)
        );
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    @NonNull
    private String fallback(String value) {
        return TextUtils.isEmpty(value) ? "-" : value;
    }

    static class FollowUpViewHolder extends RecyclerView.ViewHolder {

        private final TextView followUpTimeText;
        private final TextView followUpTypeText;
        private final TextView followUpOutcomeText;
        private final TextView followUpNotesText;
        private final TextView followUpNextText;

        FollowUpViewHolder(@NonNull View itemView) {
            super(itemView);
            followUpTimeText = itemView.findViewById(R.id.tv_follow_up_time);
            followUpTypeText = itemView.findViewById(R.id.tv_follow_up_type);
            followUpOutcomeText = itemView.findViewById(R.id.tv_follow_up_outcome);
            followUpNotesText = itemView.findViewById(R.id.tv_follow_up_notes);
            followUpNextText = itemView.findViewById(R.id.tv_follow_up_next);
        }
    }
}
