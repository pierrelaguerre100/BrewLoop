package com.doubleshotdevs.brewloop;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

/**
 * The Fragment can be placed in the team's final navigation later.
 */
public class StaffOrdersActivity extends AppCompatActivity {

    /** Loads the staff screen or redirects to staff sign-in. */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_staff_orders);

        // Check the signed-in user's profile and role.
        UserRepository userRepository = new UserRepository();

        userRepository.loadCurrentUserProfile(result -> {

            if (!result.isSuccess() ||
                    result.getUser() == null ||
                    !result.getUser().hasStaffAccess()) {

                Toast.makeText(this,
                        "Staff access required",
                        Toast.LENGTH_SHORT).show();

                finish();
                return;
            }

            // Open the Staff Dashboard for staff or managers.
            if (savedInstanceState == null) {
                getSupportFragmentManager()
                        .beginTransaction()
                        .replace( R.id.staffFragmentContainer, new StaffOrdersFragment())
                        .commit();
            }
        });
    }
}