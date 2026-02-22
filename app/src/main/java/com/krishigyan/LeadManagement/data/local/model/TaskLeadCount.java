package com.krishigyan.LeadManagement.data.local.model;

public class TaskLeadCount {

    private Long taskLocalId;
    private int leadCount;

    public Long getTaskLocalId() {
        return taskLocalId;
    }

    public void setTaskLocalId(Long taskLocalId) {
        this.taskLocalId = taskLocalId;
    }

    public int getLeadCount() {
        return leadCount;
    }

    public void setLeadCount(int leadCount) {
        this.leadCount = leadCount;
    }
}
