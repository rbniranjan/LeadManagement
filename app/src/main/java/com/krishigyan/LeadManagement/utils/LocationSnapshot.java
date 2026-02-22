package com.krishigyan.LeadManagement.utils;

import androidx.annotation.Nullable;

public class LocationSnapshot {

    private final double lat;
    private final double lng;
    @Nullable
    private final Float accuracyMeters;
    private final boolean permissionMissing;

    public LocationSnapshot(double lat,
                            double lng,
                            @Nullable Float accuracyMeters,
                            boolean permissionMissing) {
        this.lat = lat;
        this.lng = lng;
        this.accuracyMeters = accuracyMeters;
        this.permissionMissing = permissionMissing;
    }

    public static LocationSnapshot missingPermission() {
        return new LocationSnapshot(0.0d, 0.0d, -1f, true);
    }

    public static LocationSnapshot notCaptured() {
        return new LocationSnapshot(0.0d, 0.0d, null, false);
    }

    public double getLat() {
        return lat;
    }

    public double getLng() {
        return lng;
    }

    @Nullable
    public Float getAccuracyMeters() {
        return accuracyMeters;
    }

    public boolean isPermissionMissing() {
        return permissionMissing;
    }
}
