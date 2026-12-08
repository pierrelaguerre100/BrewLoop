package com.doubleshotdevs.brewloop;

import android.app.Application;

/**
 * Custom Application class for BrewLoop. Configures Firebase environment and database access
 * upon app startup.
 */
public class BrewLoopApplication extends Application {

    /**
     * Selects the Firebase backend for this build variant and initializes the database instance.
     * In the {@code emulator} variant, this routes Authentication and Realtime Database to local emulators.
     */
    @Override
    public void onCreate() {
        super.onCreate();
        FirebaseEnvironment.configure(this);
        FirebaseAccess.database();
    }
}
