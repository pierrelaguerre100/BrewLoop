package com.doubleshotdevs.brewloop;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;
import android.widget.TextView;
import android.widget.ProgressBar;
import androidx.annotation.NonNull;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.ValueEventListener;

import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.auth.FirebaseUser;

public class HomeActivity extends AppCompatActivity {
    private TextView homeGreeting;
    private TextView homePointsText;
    private ProgressBar homePointsProgress;
    private DatabaseReference profileReference;
    private ValueEventListener profileListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String customerId = Session.requireSignedInUid(this);
        if (customerId == null) {
            return;
        }
        Session.claimCartFor(customerId);
        setContentView(R.layout.activity_home);

        homeGreeting = findViewById(R.id.homeGreeting);
        homePointsText = findViewById(R.id.homePointsText);
        homePointsProgress = findViewById(R.id.homePointsProgress);
        homePointsProgress.setMax(RewardsHelper.POINTS_FOR_FREE_DRINK);
        profileReference = FirebaseAccess.userProfile(FirebaseAccess.database(), customerId);

        findViewById(R.id.homeSignOut).setOnClickListener(v -> Session.signOut(this));
        findViewById(R.id.homeExploreButton).setOnClickListener(v -> openMenu());
        findViewById(R.id.homeSeeAll).setOnClickListener(v -> openMenu());
        findViewById(R.id.homeOrderNow).setOnClickListener(v -> openMenu());
        findViewById(R.id.homeNavMenu).setOnClickListener(v -> openMenu());
        findViewById(R.id.homeNavHome).setOnClickListener(v -> {
            // Already on Home.
        });
        findViewById(R.id.homeNavFavorites).setOnClickListener(v -> openFavorites());
        findViewById(R.id.homeNavCart).setOnClickListener(v -> openCart());
        findViewById(R.id.homeTrackOrder).setOnClickListener(v -> openActivityOrder());
        findViewById(R.id.homeRewards).setOnClickListener(v -> openRewards());
        findViewById(R.id.homeOrderHistory).setOnClickListener(v -> openOrderHistory());
        

        findViewById(R.id.homeAddCappuccino).setOnClickListener(v ->
                addFeatured("Cappuccino", 4.60));
        findViewById(R.id.homeAddGreenTea).setOnClickListener(v ->
                addFeatured("Green Tea", 3.50));
        findViewById(R.id.homeAddChocolate).setOnClickListener(v ->
                addFeatured("Hot Chocolate", 4.80));
    }

    private void openMenu() {
        startActivity(new Intent(this, MenuActivity.class));
    }

    private void openFavorites() {
        startActivity(new Intent(this, FavoriteActivity.class));
    }

    private void openCart() {
        startActivity(new Intent(this, CheckoutActivity.class));
    }
    private void openActivityOrder() {
        startActivity(new Intent(this, MyActiveOrdersActivity.class));
    }
    
    private void openRewards() {
        FirebaseUser user = FirebaseAccess.auth().getCurrentUser();
        if (user == null) return;
        startActivity(new Intent(this, RewardsActivity.class)
                .putExtra(RewardsActivity.EXTRA_USER_ID, user.getUid()));
    }
        private void openOrderHistory() {
            FirebaseUser user = FirebaseAccess.auth().getCurrentUser();
            if (user == null) return;
            startActivity(new Intent(this, OrderHistoryActivity.class)
                    .putExtra(OrderHistoryActivity.EXTRA_USER_ID, user.getUid()));
    }

    private void addFeatured(String name, double price) {
        FirebaseAccess.node(FirebaseNodes.MENU_ITEMS)
                .orderByChild("name")
                .equalTo(name)
                .addListenerForSingleValueEvent(new ValueEventListener() {

                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {

                        for (DataSnapshot child : snapshot.getChildren()) {

                            MenuProduct item = child.getValue(MenuProduct.class);

                            if (item == null || child.getKey() == null) {
                                continue;
                            }

                            if (!item.isAvailable()) {
                                Toast.makeText(HomeActivity.this,
                                        "This drink is unavailable",
                                        Toast.LENGTH_SHORT).show();
                                return;
                            }

                            // Open the customization screen directly.
                            Intent intent = new Intent(HomeActivity.this, CustomizationActivity.class);

                            intent.putExtra(CustomizationActivity.EXTRA_ITEM_ID, child.getKey());

                            intent.putExtra(CustomizationActivity.EXTRA_ITEM_NAME, item.getName());

                            intent.putExtra(CustomizationActivity.EXTRA_ITEM_CATEGORY, item.getCategory());

                            intent.putExtra(CustomizationActivity.EXTRA_ITEM_PRICE, item.getBasePrice());

                            intent.putExtra(CustomizationActivity.EXTRA_IS_CUSTOMIZABLE, item.isCustomizable());

                            if (item.getCustomizationOptions() != null) {
                                intent.putStringArrayListExtra(CustomizationActivity.EXTRA_OPTIONS,
                                        new java.util.ArrayList<>(
                                                item.getCustomizationOptions()
                                        )
                                );
                            }

                            startActivity(intent);
                            return;
                        }

                        Toast.makeText(HomeActivity.this, name + " not found in Firebase", Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        Toast.makeText(HomeActivity.this, "Unable to load drink: " + error.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    // Show the customer's name and reward points while Home is visible.
    @Override
    protected void onStart() {
        super.onStart();
        if (profileReference == null) return;
        profileListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                String name = snapshot.child(User.FIELD_FULL_NAME).getValue(String.class);
                if (name == null || name.trim().isEmpty()) name = "Customer";
                homeGreeting.setText("Hello, " + name + "!");

                Object balanceValue = snapshot.child(User.FIELD_POINTS_BALANCE).getValue();
                int points = 0;
                if (balanceValue instanceof Number) {
                    points = Math.max(0, ((Number) balanceValue).intValue());
                }
                int goal = RewardsHelper.POINTS_FOR_FREE_DRINK;
                homePointsProgress.setProgress(Math.min(points, goal));
                homePointsText.setText(points + " / " + goal + " points toward a free drink");
            }
            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                homePointsText.setText("Points unavailable");
            }
        };
        profileReference.addValueEventListener(profileListener);
    }

    @Override
    protected void onStop() {
        if (profileReference != null && profileListener != null) {
            profileReference.removeEventListener(profileListener);
            profileListener = null;
        }
        super.onStop();
    }
}
