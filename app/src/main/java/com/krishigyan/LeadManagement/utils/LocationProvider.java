package com.krishigyan.LeadManagement.utils;

import android.Manifest;
import android.content.Context;
import android.location.Location;
import android.content.pm.PackageManager;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;

public class LocationProvider {

    public interface Callback {
        void onLocationResolved(@NonNull LocationSnapshot locationSnapshot);
    }

    public static final int REQUEST_COARSE_LOCATION = 9011;

    private final Fragment fragment;
    private final FusedLocationProviderClient fusedLocationProviderClient;

    public LocationProvider(@NonNull Fragment fragment) {
        this.fragment = fragment;
        Context context = fragment.requireContext().getApplicationContext();
        fusedLocationProviderClient = LocationServices.getFusedLocationProviderClient(context);
    }

    public boolean hasLocationPermission() {
        return ContextCompat.checkSelfPermission(
                fragment.requireContext(),
                Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED;
    }

    public void requestCoarseLocationPermission() {
        fragment.requestPermissions(
                new String[]{Manifest.permission.ACCESS_COARSE_LOCATION},
                REQUEST_COARSE_LOCATION
        );
    }

    public void fetchBestEffortLocation(@NonNull Callback callback) {
        if (!hasLocationPermission()) {
            callback.onLocationResolved(LocationSnapshot.missingPermission());
            return;
        }

        try {
            fusedLocationProviderClient
                    .getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null)
                    .addOnSuccessListener(location -> {
                        if (location != null) {
                            callback.onLocationResolved(fromLocation(location));
                        } else {
                            fetchLastKnownLocation(callback);
                        }
                    })
                    .addOnFailureListener(unused -> fetchLastKnownLocation(callback));
        } catch (SecurityException exception) {
            callback.onLocationResolved(LocationSnapshot.missingPermission());
        }
    }

    private void fetchLastKnownLocation(@NonNull Callback callback) {
        try {
            fusedLocationProviderClient
                    .getLastLocation()
                    .addOnSuccessListener(location -> {
                        if (location != null) {
                            callback.onLocationResolved(fromLocation(location));
                        } else {
                            callback.onLocationResolved(LocationSnapshot.notCaptured());
                        }
                    })
                    .addOnFailureListener(unused -> callback.onLocationResolved(LocationSnapshot.notCaptured()));
        } catch (SecurityException exception) {
            callback.onLocationResolved(LocationSnapshot.missingPermission());
        }
    }

    @NonNull
    private LocationSnapshot fromLocation(@NonNull Location location) {
        Float accuracy = location.hasAccuracy() ? location.getAccuracy() : null;
        return new LocationSnapshot(
                location.getLatitude(),
                location.getLongitude(),
                accuracy,
                false
        );
    }
}
