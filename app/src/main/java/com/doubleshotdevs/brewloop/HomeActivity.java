package com.doubleshotdevs.brewloop;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;
import android.widget.TextView;
import android.widget.ProgressBar;
import android.widget.Button;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.ValueEventListener;

import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.auth.FirebaseUser;

/**
 * Main dashboard activity for signed-in customers. Displays greeting, loyalty reward points,
 * featured drinks with real-time pricing and availability, and bottom navigation.
 */
public class HomeActivity extends AppCompatActivity {
    private TextView homeGreeting;
    private TextView homePointsText;
    private ProgressBar homePointsProgress;
    private DatabaseReference profileReference;
    private ValueEventListener profileListener;
    // Featured drink views
    private ImageView homeCappuccinoImage;
    private ImageView homeGreenTeaImage;
    private ImageView homeChocolateImage;

    private TextView homeCappuccinoName;
    private TextView homeGreenTeaName;
    private TextView homeChocolateName;

    private TextView homeCappuccinoPrice;
    private TextView homeGreenTeaPrice;
    private TextView homeChocolatePrice;

    private Button homeAddCappuccino;
    private Button homeAddGreenTea;
    private Button homeAddChocolate;

    /**
     * Initializes the home dashboard, validates session, binds views, and sets up click listeners.
     *
     * @param savedInstanceState saved instance state bundle
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String customerId = Session.requireSignedInUid(this);
        if (customerId == null) {
            return;
        }
        Session.claimCartFor(customerId);
        setContentView(R.layout.activity_home);
        // Featured drink views
        homeCappuccinoImage = findViewById(R.id.homeCappuccinoImage);
        homeGreenTeaImage = findViewById(R.id.homeGreenTeaImage);
        homeChocolateImage = findViewById(R.id.homeChocolateImage);

        homeCappuccinoName = findViewById(R.id.homeCappuccinoName);
        homeGreenTeaName = findViewById(R.id.homeGreenTeaName);
        homeChocolateName = findViewById(R.id.homeChocolateName);

        homeCappuccinoPrice = findViewById(R.id.homeCappuccinoPrice);
        homeGreenTeaPrice = findViewById(R.id.homeGreenTeaPrice);
        homeChocolatePrice = findViewById(R.id.homeChocolatePrice);

        homeAddCappuccino = findViewById(R.id.homeAddCappuccino);
        homeAddGreenTea = findViewById(R.id.homeAddGreenTea);
        homeAddChocolate = findViewById(R.id.homeAddChocolate);
        loadFeaturedDrinks();

        homeGreeting = findViewById(R.id.homeGreeting);
        homePointsText = findViewById(R.id.homePointsText);
        homePointsProgress = findViewById(R.id.homePointsProgress);
        homePointsProgress.setMax(RewardsHelper.POINTS_FOR_FREE_DRINK);
        profileReference = FirebaseAccess.userProfile(FirebaseAccess.database(), customerId);

        findViewById(R.id.homeSignOut).setOnClickListener(v -> Session.signOut(this));
        findViewById(R.id.homeExploreButton).setOnClickListener(v -> openMenu());
        findViewById(R.id.homeSeeAll).setOnClickListener(v ->
                startActivity(new Intent(this, MenuActivity.class)
                        .putExtra(MenuActivity.EXTRA_OPEN_FEATURED, true)));
        findViewById(R.id.homeOrderNow).setOnClickListener(v -> openMenu());
        CustomerNavigation.bind(this, R.id.customerNavHome);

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

    /** Loads featured drinks from Firebase and updates their UI cards. */
    private void loadFeaturedDrinks() {
        DatabaseReference menuReference =
                FirebaseAccess.node(FirebaseNodes.MENU_ITEMS);

        menuReference.addValueEventListener(new ValueEventListener() {

            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {

                updateFeaturedCard(snapshot, "Cappuccino",
                        homeCappuccinoImage, homeCappuccinoName,
                        homeCappuccinoPrice, homeAddCappuccino);

                updateFeaturedCard(snapshot, "Green Tea",
                        homeGreenTeaImage, homeGreenTeaName,
                        homeGreenTeaPrice, homeAddGreenTea);

                updateFeaturedCard(snapshot, "Hot Chocolate",
                        homeChocolateImage, homeChocolateName,
                        homeChocolatePrice, homeAddChocolate);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Toast.makeText(HomeActivity.this,
                        "Unable to load featured drinks",
                        Toast.LENGTH_SHORT).show();
            }
        });
    }

    /**
     * Updates an individual featured drink card view from Firebase data.
     *
     * @param snapshot    Firebase data snapshot of menu items
     * @param productName name of the product to find
     * @param imageView   image view for product artwork
     * @param nameView    text view for product name
     * @param priceView   text view for product price
     * @param addButton   button to add product to cart
     */
    private void updateFeaturedCard(
            DataSnapshot snapshot,
            String productName,
            ImageView imageView,
            TextView nameView,
            TextView priceView,
            Button addButton) {

        for (DataSnapshot child : snapshot.getChildren()) {

            MenuProduct item = child.getValue(MenuProduct.class);

            if (item == null || item.getName() == null) {
                continue;
            }

            if (item.getName().equalsIgnoreCase(productName)) {

                nameView.setText(item.getName());

                priceView.setText(String.format(
                        java.util.Locale.US,
                        "$%.2f",
                        item.getBasePrice()
                ));

                addButton.setEnabled(item.isAvailable());

                addButton.setText(
                        item.isAvailable() ? "Add +" : "Sold Out"
                );

                int imageResource = getFeaturedImageResource(
                        item.getImageName()
                );

                imageView.setImageResource(imageResource);

                return;
            }
        }

        // Product was not found in Firebase.
        nameView.setText(productName);
        priceView.setText("Unavailable");
        addButton.setEnabled(false);
        addButton.setText("Unavailable");
    }

    /**
     * Resolves local drawable resource ID for a featured image name.
     *
     * @param imageName identifier string of the image
     * @return drawable resource ID
     */
    private int getFeaturedImageResource(String imageName) {
        if ("cappuccino".equalsIgnoreCase(imageName)) {
            return R.drawable.cappuccino;
        } else if ("green_tea".equalsIgnoreCase(imageName)) {
            return R.drawable.green_tea;
        } else if ("iced_coffee".equalsIgnoreCase(imageName)) {
            return R.drawable.iced_coffee;
        } else if ("hot_tea".equalsIgnoreCase(imageName)) {
            return R.drawable.hot_tea;
        } else if ("croissant".equalsIgnoreCase(imageName)) {
            return R.drawable.croissant;
        } else if ("blueberry_muffin".equalsIgnoreCase(imageName)) {
            return R.drawable.blueberry_muffin;
        }

        return R.drawable.cappuccino;
    }

    /** Opens the full MenuActivity. */
    private void openMenu() {
        startActivity(new Intent(this, MenuActivity.class));
    }

    /** Opens the FavoriteActivity. */
    private void openFavorites() {
        startActivity(new Intent(this, FavoriteActivity.class));
    }

    /** Opens the CheckoutActivity / cart. */
    private void openCart() {
        startActivity(new Intent(this, CheckoutActivity.class));
    }

    /** Opens active orders tracking. */
    private void openActivityOrder() {
        startActivity(new Intent(this, MyActiveOrdersActivity.class));
    }
    
    /** Opens loyalty rewards activity. */
    private void openRewards() {
        FirebaseUser user = FirebaseAccess.auth().getCurrentUser();
        if (user == null) return;
        startActivity(new Intent(this, RewardsActivity.class)
                .putExtra(RewardsActivity.EXTRA_USER_ID, user.getUid()));
    }

    /** Opens order history activity. */
    private void openOrderHistory() {
        FirebaseUser user = FirebaseAccess.auth().getCurrentUser();
        if (user == null) return;
        startActivity(new Intent(this, OrderHistoryActivity.class)
                .putExtra(OrderHistoryActivity.EXTRA_USER_ID, user.getUid()));
    }

    /**
     * Adds a featured item by querying Firebase and opening CustomizationActivity.
     *
     * @param name  product name
     * @param price base price
     */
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
                homePointsText.setText(points + " / " + goal + " points toward a reward");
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
