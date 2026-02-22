package com.krishigyan.LeadManagement.ui.tasks;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.krishigyan.LeadManagement.R;
import com.krishigyan.LeadManagement.data.local.entity.TaskStatusLogEntity;
import com.krishigyan.LeadManagement.utils.DateUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class TaskStatusLogAdapter extends RecyclerView.Adapter<TaskStatusLogAdapter.LogViewHolder> {

    private final List<TaskStatusLogEntity> logs = new ArrayList<>();

    public void submitList(@NonNull List<TaskStatusLogEntity> logEntities) {
        logs.clear();
        logs.addAll(logEntities);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public LogViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View itemView = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_task_status_log, parent, false);
        return new LogViewHolder(itemView);
    }

    @Override
    public void onBindViewHolder(@NonNull LogViewHolder holder, int position) {
        TaskStatusLogEntity logEntity = logs.get(position);

        holder.statusText.setText(logEntity.getStatus().toUpperCase(Locale.US));
        holder.changedAtText.setText(DateUtils.formatTimestamp(logEntity.getChangedAt()));
        holder.locationText.setText(resolveLocationText(holder, logEntity));
        holder.capturedLabel.setVisibility(isLocationCaptured(logEntity) ? View.VISIBLE : View.GONE);
    }

    @Override
    public int getItemCount() {
        return logs.size();
    }

    @NonNull
    private String resolveLocationText(@NonNull LogViewHolder holder,
                                       @NonNull TaskStatusLogEntity logEntity) {
        Double lat = logEntity.getLat();
        Double lng = logEntity.getLng();
        Float accuracy = logEntity.getAccuracyMeters();

        if (accuracy != null && accuracy < 0f) {
            return holder.itemView.getContext()
                    .getString(R.string.task_location_not_captured_permission);
        }
        if (lat == null || lng == null || (lat == 0.0d && lng == 0.0d)) {
            return holder.itemView.getContext()
                    .getString(R.string.task_location_not_captured);
        }
        if (accuracy != null && accuracy > 0f) {
            return holder.itemView.getContext().getString(
                    R.string.task_location_value_with_accuracy,
                    lat,
                    lng,
                    accuracy
            );
        }
        return holder.itemView.getContext().getString(
                R.string.task_location_value,
                lat,
                lng
        );
    }

    private boolean isLocationCaptured(@NonNull TaskStatusLogEntity logEntity) {
        Double lat = logEntity.getLat();
        Double lng = logEntity.getLng();
        Float accuracy = logEntity.getAccuracyMeters();
        return lat != null
                && lng != null
                && !(lat == 0.0d && lng == 0.0d)
                && (accuracy == null || accuracy >= 0f);
    }

    static class LogViewHolder extends RecyclerView.ViewHolder {

        private final TextView statusText;
        private final TextView changedAtText;
        private final TextView locationText;
        private final TextView capturedLabel;

        LogViewHolder(@NonNull View itemView) {
            super(itemView);
            statusText = itemView.findViewById(R.id.tv_log_status);
            changedAtText = itemView.findViewById(R.id.tv_log_changed_at);
            locationText = itemView.findViewById(R.id.tv_log_location);
            capturedLabel = itemView.findViewById(R.id.tv_log_captured_label);
        }
    }
}
