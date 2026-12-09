package com.doubleshotdevs.brewloop;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

/**
 * Main entry activity that immediately transitions to {@link HomeActivity}.
 */
public class MainActivity extends AppCompatActivity {
    /**
     * Called when the activity is starting. Launches {@link HomeActivity} and finishes this activity.
     *
     * @param savedInstanceState if the activity is being re-initialized, this bundle contains the most recent data
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        startActivity(new Intent(this, HomeActivity.class));
        finish();
    }
}
