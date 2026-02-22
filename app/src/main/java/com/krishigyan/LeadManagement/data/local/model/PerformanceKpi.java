package com.krishigyan.LeadManagement.data.local.model;

public class PerformanceKpi {

    private int totalLeadsCreated;
    private int totalFollowUpsLogged;
    private int totalConversions;
    private int totalOverdueFollowUps;

    public int getTotalLeadsCreated() {
        return totalLeadsCreated;
    }

    public void setTotalLeadsCreated(int totalLeadsCreated) {
        this.totalLeadsCreated = totalLeadsCreated;
    }

    public int getTotalFollowUpsLogged() {
        return totalFollowUpsLogged;
    }

    public void setTotalFollowUpsLogged(int totalFollowUpsLogged) {
        this.totalFollowUpsLogged = totalFollowUpsLogged;
    }

    public int getTotalConversions() {
        return totalConversions;
    }

    public void setTotalConversions(int totalConversions) {
        this.totalConversions = totalConversions;
    }

    public int getTotalOverdueFollowUps() {
        return totalOverdueFollowUps;
    }

    public void setTotalOverdueFollowUps(int totalOverdueFollowUps) {
        this.totalOverdueFollowUps = totalOverdueFollowUps;
    }
}
