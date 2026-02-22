package com.krishigyan.LeadManagement.utils;

import android.content.Context;

import androidx.annotation.NonNull;

import com.krishigyan.LeadManagement.BuildConfig;
import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreSettings;

public final class FirebaseEmulatorConfigurator {

    private static final String HOST = "10.0.2.2";
    private static final int AUTH_PORT = 9099;
    private static final int FIRESTORE_PORT = 8080;

    private static volatile boolean configured;

    private FirebaseEmulatorConfigurator() {
        // Utility class.
    }

    public static synchronized void configureIfEnabled(@NonNull Context context) {
        if (!BuildConfig.USE_FIREBASE_EMULATOR || configured) {
            return;
        }

        Context appContext = context.getApplicationContext();
        if (FirebaseApp.getApps(appContext).isEmpty()) {
            FirebaseApp.initializeApp(appContext);
        }

        FirebaseAuth.getInstance().useEmulator(HOST, AUTH_PORT);

        FirebaseFirestore firestore = FirebaseFirestore.getInstance();
        firestore.useEmulator(HOST, FIRESTORE_PORT);
        FirebaseFirestoreSettings settings = new FirebaseFirestoreSettings.Builder()
                .setPersistenceEnabled(false)
                .build();
        firestore.setFirestoreSettings(settings);

        configured = true;
    }
}
