package com.doubleshotdevs.brewloop;

import android.os.Bundle;
import androidx.appcompat.app.AppCompatActivity;

/** Hosts the staff dashboard; the fragment verifies the role before loading any orders. */
public class StaffOrdersActivity extends AppCompatActivity {
    /** Requires an authenticated session and attaches the dashboard once. */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_staff_orders);
        if (Session.requireSignedInUid(this) == null) {
            finish();
            return;
        }
        if (getSupportFragmentManager().findFragmentById(R.id.staffFragmentContainer) == null) {
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.staffFragmentContainer, new StaffOrdersFragment())
                    .commit();
        }
    }
}