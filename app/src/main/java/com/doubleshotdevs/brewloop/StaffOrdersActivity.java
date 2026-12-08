package com.doubleshotdevs.brewloop;

import android.os.Bundle;
import androidx.appcompat.app.AppCompatActivity;

/** Hosts the staff dashboard; the fragment verifies the role before loading any orders. */
public class StaffOrdersActivity extends AppCompatActivity {
    /**
     * Loads the dashboard container, checks sign-in, and attaches the fragment if needed.
     *
     * @param savedInstanceState previously saved Activity state, if available
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Load the XML container that will hold StaffOrdersFragment.
        setContentView(R.layout.activity_staff_orders);
        // Close this screen if there is no authenticated user.
        if (Session.requireSignedInUid(this) == null) {
            finish();
            return;
        }
        // Avoid adding a second fragment when Android restores an existing one.
        if (getSupportFragmentManager().findFragmentById(R.id.staffFragmentContainer) == null) {
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.staffFragmentContainer, new StaffOrdersFragment())
                    .commit();
        }
    }
}