package com.krishigyan.LeadManagement.utils;

public class SyncResult {

    private int uploadedCount;
    private int downloadedCount;
    private int failedCount;
    private boolean success;
    private boolean skippedBecauseBusy;
    private boolean skippedBecauseNoNetwork;
    private boolean unavailable;
    private String message;

    public int getUploadedCount() {
        return uploadedCount;
    }

    public void setUploadedCount(int uploadedCount) {
        this.uploadedCount = uploadedCount;
    }

    public void incrementUploadedCount() {
        this.uploadedCount++;
    }

    public int getDownloadedCount() {
        return downloadedCount;
    }

    public void setDownloadedCount(int downloadedCount) {
        this.downloadedCount = downloadedCount;
    }

    public void incrementDownloadedCount() {
        this.downloadedCount++;
    }

    public int getFailedCount() {
        return failedCount;
    }

    public void setFailedCount(int failedCount) {
        this.failedCount = failedCount;
    }

    public void incrementFailedCount() {
        this.failedCount++;
    }

    public boolean isSuccess() {
        return success;
    }

    public void setSuccess(boolean success) {
        this.success = success;
    }

    public boolean isSkippedBecauseBusy() {
        return skippedBecauseBusy;
    }

    public void setSkippedBecauseBusy(boolean skippedBecauseBusy) {
        this.skippedBecauseBusy = skippedBecauseBusy;
    }

    public boolean isSkippedBecauseNoNetwork() {
        return skippedBecauseNoNetwork;
    }

    public void setSkippedBecauseNoNetwork(boolean skippedBecauseNoNetwork) {
        this.skippedBecauseNoNetwork = skippedBecauseNoNetwork;
    }

    public boolean isUnavailable() {
        return unavailable;
    }

    public void setUnavailable(boolean unavailable) {
        this.unavailable = unavailable;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }
}
