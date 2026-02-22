package com.krishigyan.LeadManagement.ui.tasks;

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
import com.krishigyan.LeadManagement.data.local.entity.TaskEntity;
import com.krishigyan.LeadManagement.utils.DateUtils;
import com.krishigyan.LeadManagement.utils.TaskStatus;
import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class TaskListAdapter extends RecyclerView.Adapter<TaskListAdapter.TaskViewHolder> {

    public interface TaskActionListener {
        void onTaskClicked(@NonNull TaskEntity taskEntity);

        void onTaskPrimaryAction(@NonNull TaskEntity taskEntity);
    }

    private final List<TaskEntity> tasks = new ArrayList<>();
    private final TaskActionListener taskActionListener;
    private Map<Long, Integer> leadCountMap = Collections.emptyMap();
    private boolean allowStartActions = true;

    public TaskListAdapter(@NonNull TaskActionListener taskActionListener) {
        this.taskActionListener = taskActionListener;
    }

    public void submitList(@NonNull List<TaskEntity> taskEntities) {
        tasks.clear();
        tasks.addAll(taskEntities);
        notifyDataSetChanged();
    }

    public void updateLeadCounts(@NonNull Map<Long, Integer> counts) {
        leadCountMap = counts;
        notifyDataSetChanged();
    }

    public void setAllowStartActions(boolean allowStartActions) {
        this.allowStartActions = allowStartActions;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public TaskViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View itemView = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_task, parent, false);
        return new TaskViewHolder(itemView);
    }

    @Override
    public void onBindViewHolder(@NonNull TaskViewHolder holder, int position) {
        TaskEntity taskEntity = tasks.get(position);
        String areaPlace = isBlank(taskEntity.getAreaPlace())
                ? holder.itemView.getContext().getString(R.string.task_area_fallback)
                : taskEntity.getAreaPlace();
        holder.areaPlaceText.setText(areaPlace);

        String dateText = DateUtils.formatIsoDate(taskEntity.getDate());
        String timeText = buildTimeWindow(taskEntity);
        if (timeText.isEmpty()) {
            holder.dateTimeText.setText(holder.itemView.getContext()
                    .getString(R.string.task_date_line, dateText));
        } else {
            holder.dateTimeText.setText(holder.itemView.getContext()
                    .getString(R.string.task_date_time_line, dateText, timeText));
        }

        String notes = isBlank(taskEntity.getNotes())
                ? holder.itemView.getContext().getString(R.string.task_notes_fallback)
                : taskEntity.getNotes();
        holder.notesText.setText(notes);

        String status = isBlank(taskEntity.getStatus())
                ? TaskStatus.PENDING
                : taskEntity.getStatus().toUpperCase(Locale.US);
        holder.statusBadgeText.setText(status);
        ViewCompat.setBackgroundTintList(
                holder.statusBadgeText,
                ColorStateList.valueOf(resolveStatusColor(status, holder))
        );

        int leadCount = leadCountMap.containsKey(taskEntity.getLocalId())
                ? leadCountMap.get(taskEntity.getLocalId())
                : 0;
        holder.leadCountText.setText(holder.itemView.getContext()
                .getString(R.string.task_leads_added_line, leadCount));

        holder.primaryActionButton.setText(allowStartActions && TaskStatus.PENDING.equals(status)
                ? R.string.label_start
                : R.string.label_view);

        holder.itemView.setOnClickListener(v -> taskActionListener.onTaskClicked(taskEntity));
        holder.primaryActionButton.setOnClickListener(v ->
                taskActionListener.onTaskPrimaryAction(taskEntity));
    }

    @Override
    public int getItemCount() {
        return tasks.size();
    }

    @ColorInt
    private int resolveStatusColor(@NonNull String status, @NonNull TaskViewHolder holder) {
        if (TaskStatus.STARTED.equals(status)) {
            return ContextCompat.getColor(holder.itemView.getContext(), R.color.primaryGreen);
        }
        if (TaskStatus.COMPLETED.equals(status) || TaskStatus.DONE.equals(status)) {
            return ContextCompat.getColor(holder.itemView.getContext(), R.color.darkGreen);
        }
        return ContextCompat.getColor(holder.itemView.getContext(), R.color.textSecondary);
    }

    @NonNull
    private String buildTimeWindow(@NonNull TaskEntity taskEntity) {
        Long startTime = taskEntity.getStartTime();
        Long endTime = taskEntity.getEndTime();
        if (startTime == null && endTime == null) {
            return "";
        }
        if (startTime != null && endTime != null) {
            return DateUtils.formatTime(startTime) + " - " + DateUtils.formatTime(endTime);
        }
        if (startTime != null) {
            return DateUtils.formatTime(startTime);
        }
        return DateUtils.formatTime(endTime);
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    static class TaskViewHolder extends RecyclerView.ViewHolder {

        private final TextView areaPlaceText;
        private final TextView statusBadgeText;
        private final TextView dateTimeText;
        private final TextView notesText;
        private final TextView leadCountText;
        private final MaterialButton primaryActionButton;

        TaskViewHolder(@NonNull View itemView) {
            super(itemView);
            areaPlaceText = itemView.findViewById(R.id.tv_task_area_place);
            statusBadgeText = itemView.findViewById(R.id.tv_task_status_badge);
            dateTimeText = itemView.findViewById(R.id.tv_task_date_time);
            notesText = itemView.findViewById(R.id.tv_task_notes);
            leadCountText = itemView.findViewById(R.id.tv_task_lead_count);
            primaryActionButton = itemView.findViewById(R.id.btn_task_primary_action);
        }
    }
}
