package com.doubleshotdevs.brewloop;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.auth.FirebaseUser;

public class HomeActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_home);

        findViewById(R.id.homeSignOut).setOnClickListener(v -> Session.signOut(this));
        findViewById(R.id.homeExploreButton).setOnClickListener(v -> openMenu());
        findViewById(R.id.homeBrowseMenu).setOnClickListener(v -> openMenu());
        findViewById(R.id.homeSeeAll).setOnClickListener(v -> openMenu());
        findViewById(R.id.homeOrderNow).setOnClickListener(v -> openMenu());
        findViewById(R.id.homeNavMenu).setOnClickListener(v -> openMenu());
        findViewById(R.id.homeNavHome).setOnClickListener(v -> {
            // Already on Home.
        });
        findViewById(R.id.homeFavorites).setOnClickListener(v -> openFavorites());
        findViewById(R.id.homeNavFavorites).setOnClickListener(v -> openFavorites());
        findViewById(R.id.homeViewCart).setOnClickListener(v -> openCart());
        findViewById(R.id.homeNavCart).setOnClickListener(v -> openCart());
        findViewById(R.id.homeOffers).setOnClickListener(v ->
                Toast.makeText(this, "No active offers right now", Toast.LENGTH_SHORT).show());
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
        CheckoutActivity.addCartItem(new CheckoutActivity.CartItem(name, price, ""));
        FavoriteActivity.addFavorite(name);
        Toast.makeText(this, name + " added to cart", Toast.LENGTH_SHORT).show();
    }
}
