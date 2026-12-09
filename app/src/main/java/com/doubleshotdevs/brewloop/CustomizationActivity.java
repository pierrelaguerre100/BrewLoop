package com.doubleshotdevs.brewloop;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.annotation.NonNull;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Activity that lets the customer customize a selected menu item (choosing size, milk, and extra shots)
 * and calculate dynamic pricing before adding it to the cart.
 */
public class CustomizationActivity extends AppCompatActivity {
    public static final String EXTRA_ITEM_ID = "item_id";
    public static final String EXTRA_ITEM_NAME = "item_name";
    public static final String EXTRA_ITEM_CATEGORY = "item_category";
    public static final String EXTRA_ITEM_PRICE = "item_price";
    public static final String EXTRA_IS_CUSTOMIZABLE = "is_customizable";
    public static final String EXTRA_OPTIONS = "customization_options";

    private double basePrice;
    private int extraShots;
    private double mediumSizePrice = 0.50;
    private double largeSizePrice = 1.00;
    private double milkPrice = 0.60;
    private double extraShotPrice = 0.75;
    private TextView priceView;
    private TextView shotCountView;
    private RadioGroup sizeOptions;
    private Spinner milkOptions;
    private String itemName;
    private String itemId;
    private boolean customizable;
    private List<String> options;

    /**
     * Initializes the customization screen, binds UI views, retrieves extras intent data,
     * sets up listeners, and loads customization prices.
     *
     * @param savedInstanceState saved instance state bundle
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_customization);

        Intent intent = getIntent();
        itemId = intent.getStringExtra(EXTRA_ITEM_ID);
        itemName = intent.getStringExtra(EXTRA_ITEM_NAME);
        if (itemName == null) itemName = "Menu item";
        String category = intent.getStringExtra(EXTRA_ITEM_CATEGORY);
        basePrice = intent.getDoubleExtra(EXTRA_ITEM_PRICE, 0.0);
        customizable = intent.getBooleanExtra(EXTRA_IS_CUSTOMIZABLE, false);
        ArrayList<String> configuredOptions = intent.getStringArrayListExtra(EXTRA_OPTIONS);
        options = configuredOptions != null ? configuredOptions
                : (customizable ? Arrays.asList("size", "milk", "shots") : new ArrayList<>());

        ((TextView) findViewById(R.id.customizationItemName)).setText(itemName);
        TextView description = findViewById(R.id.customizationDescription);
        description.setText(!options.isEmpty() ? "Choose from the options available for this item." :
                (category == null ? "This item has no customization options." : category + " · No custom options for this item."));

        sizeOptions = findViewById(R.id.sizeOptions);
        milkOptions = findViewById(R.id.milkOptions);
        priceView = findViewById(R.id.customizationPrice);
        shotCountView = findViewById(R.id.shotCount);
        findViewById(R.id.sizeSection).setVisibility(hasOption("size") ? View.VISIBLE : View.GONE);
        findViewById(R.id.milkSection).setVisibility(hasOption("milk") ? View.VISIBLE : View.GONE);
        findViewById(R.id.shotsSection).setVisibility(hasOption("shots") ? View.VISIBLE : View.GONE);

        updateMilkSpinnerLabels();

        sizeOptions.setOnCheckedChangeListener((group, checkedId) -> updatePrice());
        milkOptions.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            private boolean firstSelection = true;

            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (view instanceof TextView) {
                    ((TextView) view).setTextColor(getColor(R.color.menu_text_primary));
                }
                updatePrice();
                if (firstSelection) {
                    firstSelection = false; // Do not show a popup at screen startup.
                    return;
                }
                String milk = String.valueOf(parent.getItemAtPosition(position));
                Toast.makeText(CustomizationActivity.this,
                        "Selected: " + milk, Toast.LENGTH_SHORT).show();
            }
            @Override
            public void onNothingSelected(AdapterView<?> parent) {
                updatePrice();
            }
        });
        Button removeShot = findViewById(R.id.removeShot);
        Button addShot = findViewById(R.id.addShot);
        removeShot.setOnClickListener(v -> { if (extraShots > 0) extraShots--; updateShotCount(); updatePrice(); });
        addShot.setOnClickListener(v -> { if (extraShots < 5) extraShots++; updateShotCount(); updatePrice(); });

        findViewById(R.id.addToCartButton).setOnClickListener(v -> checkAvailabilityAndAdd());
        findViewById(R.id.cancelCustomizationButton).setOnClickListener(v -> {

            intent.setClass(CustomizationActivity.this, MenuActivity.class);

            intent.addFlags(
                    Intent.FLAG_ACTIVITY_CLEAR_TOP |
                            Intent.FLAG_ACTIVITY_SINGLE_TOP
            );

            startActivity(intent);
            finish();
        });
        findViewById(R.id.customizationBackButton).setOnClickListener(v -> finish());
        updateShotCount();
        updatePrice();
        loadCustomizationPrices();
    }

    /**
     * Checks the current availability of a product in Firebase before adding it to the cart.
     */
    private void checkAvailabilityAndAdd() {

        // Verify that the product has a Firebase ID.
        if (itemId == null || itemId.isEmpty()) {
            Toast.makeText(this, "Invalid menu item", Toast.LENGTH_SHORT).show();
            return;
        }

        // Verify the signed-in customer.
        String uid = Session.requireSignedInUid(this);

        if (uid == null) {
            return;
        }

        Button addButton =
                findViewById(R.id.addToCartButton);

        addButton.setEnabled(false);

        // Retrieve the latest product information.
        FirebaseAccess.node(FirebaseNodes.MENU_ITEMS)
                .child(itemId)
                .get()
                .addOnCompleteListener(task -> {

                    // Do not update a closed activity.
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }

                    addButton.setEnabled(true);

                    // Verify that the customer has not changed.
                    if (!uid.equals(
                            Session.requireSignedInUid(this))) {
                        return;
                    }

                    // Check whether Firebase returned the item.
                    if (!task.isSuccessful()
                            || task.getResult() == null
                            || !task.getResult().exists()) {

                        Toast.makeText(
                                this,
                                "Unable to verify product availability",
                                Toast.LENGTH_SHORT).show();

                        return;
                    }

                    // Convert Firebase data to a MenuProduct.
                    MenuProduct product =
                            task.getResult().getValue(
                                    MenuProduct.class);

                    // Reject sold-out or missing products.
                    if (product == null || !product.isAvailable()) {

                        Toast.makeText(
                                this,
                                "Sorry, this item is sold out",
                                Toast.LENGTH_SHORT).show();

                        return;
                    }

                    // Product is available. Add it to the cart.
                    addToCart();
                });
    }

    /** Updates milk spinner adapter item labels with current prices. */
    private void updateMilkSpinnerLabels() {
        ArrayAdapter<String> milkAdapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                new String[]{
                        "Whole milk",
                        String.format(Locale.US, "Oat milk · +$%.2f", milkPrice),
                        String.format(Locale.US, "Almond milk · +$%.2f", milkPrice),
                        String.format(Locale.US, "Soy milk · +$%.2f", milkPrice),
                        "No milk"
                }
        );

        milkAdapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );

        milkOptions.setAdapter(milkAdapter);
    }

    /** Loads item-specific customization prices from Firebase. */
    private void loadCustomizationPrices() {

        if (itemId == null || itemId.isEmpty()) {
            return;
        }

        DatabaseReference menuRef =
                FirebaseAccess.node(FirebaseNodes.MENU_ITEMS);

        menuRef.child(itemId)
                .child("customizationPrices")
                .addListenerForSingleValueEvent(new ValueEventListener() {

                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {

                        Double medium = snapshot.child("medium")
                                .getValue(Double.class);

                        Double large = snapshot.child("large")
                                .getValue(Double.class);

                        Double milk = snapshot.child("milk")
                                .getValue(Double.class);

                        Double extraShot = snapshot.child("extraShot")
                                .getValue(Double.class);

                        if (medium != null) mediumSizePrice = medium;
                        if (large != null) largeSizePrice = large;
                        if (milk != null) milkPrice = milk;
                        if (extraShot != null) extraShotPrice = extraShot;
                        updateMilkSpinnerLabels();
                        updatePrice();
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        Toast.makeText(
                                CustomizationActivity.this,
                                "Could not load customization prices",
                                Toast.LENGTH_SHORT
                        ).show();
                    }
                });
    }

    /**
     * Checks whether the item supports a specific option.
     *
     * @param option option name to check
     * @return true if supported
     */
    private boolean hasOption(String option) { return options != null && options.contains(option); }

    /** Updates the displayed extra shot count. */
    private void updateShotCount() { shotCountView.setText(String.valueOf(extraShots)); }

    /**
     * Calculates the total price including base price and selected options.
     *
     * @return calculated item price
     */
    private double getItemPrice() {
        double sizeExtra = 0.0;

        if (hasOption("size")) {
            int selectedSize = sizeOptions.getCheckedRadioButtonId();

            if (selectedSize == R.id.sizeLarge) {
                sizeExtra = largeSizePrice;
            } else if (selectedSize == R.id.sizeMedium) {
                sizeExtra = mediumSizePrice;
            }
        }

        double milkExtra = 0.0;

        if (hasOption("milk")) {
            int selectedMilk = milkOptions.getSelectedItemPosition();

            if (selectedMilk >= 1 && selectedMilk <= 3) {
                milkExtra = milkPrice;
            }
        }

        double shotExtra = hasOption("shots")
                ? extraShots * extraShotPrice
                : 0.0;

        return basePrice + sizeExtra + milkExtra + shotExtra;
    }

    /** Updates the price view text with the current calculated price. */
    private void updatePrice() {
        if (priceView != null) priceView.setText(String.format(Locale.US, "$%.2f", getItemPrice()));
    }

    /**
     * Collects the customer's selected customization options
     * and attempts to add the product to the customer's cart.
     *
     * Verifies the product ID and authenticated customer,
     * normalizes customization values, and checks whether
     * the cart accepts the item.
     *
     * Displays an error if validation fails or a cart limit
     * is reached. Opens the Checkout screen only after the
     * item is successfully added.
     */
    private void addToCart() {
        // Initialize customization values.
        String size = Cart.NOT_APPLICABLE;
        String milk = "";
        // Retrieve the selected drink size if customization supports it.
        if (hasOption("size")) {
            int selected = sizeOptions.getCheckedRadioButtonId();
            size = selected == R.id.sizeLarge ? "Large" : selected == R.id.sizeMedium ? "Medium" : "Small";
        }
        // Retrieve the selected milk type if available.
        if (hasOption("milk")) {
            milk = String.valueOf(milkOptions.getSelectedItem());
        }
        // Reject products without a valid Firebase item ID.
        if (itemId == null || itemId.isEmpty()) {
            Toast.makeText(this, "Select an item from the live Menu", Toast.LENGTH_LONG).show();
            return;
        }

        // Store only the milk name, without the displayed upcharge text.
        int separator = milk.indexOf(" ·");
        if (separator >= 0) milk = milk.substring(0, separator);
        if (milk.isEmpty()) {
            milk = Cart.NOT_APPLICABLE;
        }

        // Check the signed-in customer.
        String customerId = Session.requireSignedInUid(this);
        if (customerId == null) {
            return;
        }
        // Associate the cart with the authenticated customer.
        Session.claimCartFor(customerId);
        if (!Cart.getInstance().add(itemId, itemName, getItemPrice(), size, milk,
                hasOption("shots") ? extraShots : 0)) {
            // Inform the customer if the cart rejects the product.
            Toast.makeText(this, "Cart limit reached or price changed. Remove an older item and try again.",
                    Toast.LENGTH_LONG).show();
            return;
        }
        // Confirm that the item was successfully added.
        Toast.makeText(this, itemName + " added to cart", Toast.LENGTH_SHORT).show();
        // Navigate to Checkout to display the updated cart.
        startActivity(new Intent(this, CheckoutActivity.class));
    }

}
