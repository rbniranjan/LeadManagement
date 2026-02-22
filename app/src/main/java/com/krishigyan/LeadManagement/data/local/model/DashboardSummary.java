package com.krishigyan.LeadManagement.data.local.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.krishigyan.LeadManagement.data.local.entity.TaskEntity;

public class DashboardSummary {

    @NonNull
    private String userName = "";

    @NonNull
    private String role = "";

    private int totalLeadsAllTime;
    private int dueToday;
    private int overdue;
    private int convertedThisMonth;
    private int followUpsDoneToday;
    private int leadsAddedToday;
    private int myTasksToday;

    @Nullable
    private TaskEntity activeTask;

    @NonNull
    public String getUserName() {
        return userName;
    }

    public void setUserName(@NonNull String userName) {
        this.userName = userName;
    }

    @NonNull
    public String getRole() {
        return role;
    }

    public void setRole(@NonNull String role) {
        this.role = role;
    }

    public int getTotalLeadsAllTime() {
        return totalLeadsAllTime;
    }

    public void setTotalLeadsAllTime(int totalLeadsAllTime) {
        this.totalLeadsAllTime = totalLeadsAllTime;
    }

    public int getDueToday() {
        return dueToday;
    }

    public void setDueToday(int dueToday) {
        this.dueToday = dueToday;
    }

    public int getOverdue() {
        return overdue;
    }

    public void setOverdue(int overdue) {
        this.overdue = overdue;
    }

    public int getConvertedThisMonth() {
        return convertedThisMonth;
    }

    public void setConvertedThisMonth(int convertedThisMonth) {
        this.convertedThisMonth = convertedThisMonth;
    }

    public int getFollowUpsDoneToday() {
        return followUpsDoneToday;
    }

    public void setFollowUpsDoneToday(int followUpsDoneToday) {
        this.followUpsDoneToday = followUpsDoneToday;
    }

    public int getLeadsAddedToday() {
        return leadsAddedToday;
    }

    public void setLeadsAddedToday(int leadsAddedToday) {
        this.leadsAddedToday = leadsAddedToday;
    }

    public int getMyTasksToday() {
        return myTasksToday;
    }

    public void setMyTasksToday(int myTasksToday) {
        this.myTasksToday = myTasksToday;
    }

    @Nullable
    public TaskEntity getActiveTask() {
        return activeTask;
    }

    public void setActiveTask(@Nullable TaskEntity activeTask) {
        this.activeTask = activeTask;
    }
}
