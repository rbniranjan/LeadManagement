package com.krishigyan.LeadManagement.ui.diagnostics;

import androidx.annotation.NonNull;

public class DiagnosticCheckItem {

    public static final int STATUS_PENDING = 0;
    public static final int STATUS_RUNNING = 1;
    public static final int STATUS_PASS = 2;
    public static final int STATUS_FAIL = 3;
    public static final int STATUS_MANUAL = 4;

    private final int id;
    @NonNull
    private final String title;
    @NonNull
    private String detail;
    private int status;

    public DiagnosticCheckItem(int id,
                               @NonNull String title,
                               @NonNull String detail,
                               int status) {
        this.id = id;
        this.title = title;
        this.detail = detail;
        this.status = status;
    }

    public int getId() {
        return id;
    }

    @NonNull
    public String getTitle() {
        return title;
    }

    @NonNull
    public String getDetail() {
        return detail;
    }

    public void setDetail(@NonNull String detail) {
        this.detail = detail;
    }

    public int getStatus() {
        return status;
    }

    public void setStatus(int status) {
        this.status = status;
    }
}
