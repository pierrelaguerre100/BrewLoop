package com.doubleshotdevs.brewloop;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.view.View;
import android.widget.CheckBox;

import androidx.appcompat.app.AppCompatActivity;
import androidx.annotation.NonNull;


import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.HashMap;
import java.util.Map;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.ValueEventListener;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DatabaseReference;

/**
 * Activity representing the checkout cart screen. Handles cart line item management,
 * reward points redemption, tax rate loading, pickup date/time validation, and order submission.
 */
public class CheckoutActivity extends AppCompatActivity {
    public static final int OPEN_HOUR = 7;
    public static final int CLOSE_HOUR = 18;
    public static final int LEAD_MINUTES = 30;
    private static final String KEY_PENDING_ORDER_ID = "pendingOrderId";

    private final Calendar pickup = Calendar.getInstance();
    private TextView validationMessage;
    private final OrderRepository orderRepository = new OrderRepository();
    private Button placeOrderButton;
    private String customerId;
    private String pendingOrderId;
    private boolean submitting;
    private CheckBox rewardCheckbox;
    private final Map<String, String> menuImages = new HashMap<>();
    private DatabaseReference menuReference;
    private ValueEventListener menuImageListener;

    /**
     * Initializes the checkout screen, validates session, binds UI views, loads points and tax rates,
     * and sets up button click listeners.
     *
     * @param savedInstanceState saved instance state bundle
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        customerId = Session.requireSignedInUid(this);
        if (customerId == null) return;
        Session.claimCartFor(customerId);
        setContentView(R.layout.activity_checkout);
        CustomerNavigation.bind(this, R.id.customerNavCart, () -> !submitting);

        if (savedInstanceState != null) {
            pendingOrderId = savedInstanceState.getString(KEY_PENDING_ORDER_ID);
        }
        validationMessage = findViewById(R.id.pickupValidationMessage);
        placeOrderButton = findViewById(R.id.placeOrderButton);
        rewardCheckbox = findViewById(R.id.useRewardCheckbox);
        rewardCheckbox.setOnCheckedChangeListener((button, checked) -> renderCart());
        loadPointsBalance();
        loadTaxRate();

        if (savedInstanceState != null && savedInstanceState.containsKey("pickupMillis")) {
            pickup.setTimeInMillis(savedInstanceState.getLong("pickupMillis"));
        } else {
            Calendar suggested = Calendar.getInstance();
            suggested.add(Calendar.MINUTE, LEAD_MINUTES + 1);
            if (suggested.get(Calendar.HOUR_OF_DAY) < OPEN_HOUR) {
                suggested.set(Calendar.HOUR_OF_DAY, OPEN_HOUR);
                suggested.set(Calendar.MINUTE, 0);
            }
            suggested.set(Calendar.SECOND, 0);
            suggested.set(Calendar.MILLISECOND, 0);
            pickup.setTimeInMillis(suggested.getTimeInMillis());
        }

        Button dateButton = findViewById(R.id.pickupDateButton);
        Button timeButton = findViewById(R.id.pickupTimeButton);

        dateButton.setOnClickListener(v -> { if (!submitting) chooseDate(); });
        timeButton.setOnClickListener(v -> { if (!submitting) chooseTime(); });
        findViewById(R.id.placeOrderButton).setOnClickListener(v -> placeOrder());
        findViewById(R.id.checkoutBackButton).setOnClickListener(v -> { if (!submitting) finish(); });
        findViewById(R.id.checkoutMenuButton).setOnClickListener(v -> {
            if (!submitting) startActivity(new Intent(this, MenuActivity.class));
        });
        findViewById(R.id.checkoutCancelButton).setOnClickListener(v -> { if (!submitting) finish(); });
        getOnBackPressedDispatcher().addCallback(this,
                new androidx.activity.OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() { if (!submitting) finish(); }
                });
        findViewById(R.id.clearCartButton).setOnClickListener(v -> {
            if (submitting) return;
            Cart.getInstance().clear();
            renderCart();
        });
        updatePickupLabels();
        renderCart();
    }

    /** Reloads points balance and cart view when activity resumes. */
    @Override
    protected void onResume() {
        super.onResume();
        if (rewardCheckbox != null && !submitting) {
            loadPointsBalance();
            renderCart();
        }
    }

    /**
     * Starts listening for product image updates when
     * the Checkout screen becomes visible.
     */
    @Override
    protected void onStart() {

        super.onStart();

        // Load images only after successful initialization.
        if (customerId != null && rewardCheckbox != null) {
            loadMenuImages();
        }
    }

    /**
     * Removes the menu image listener when the Checkout
     * screen is no longer visible.
     */
    @Override
    protected void onStop() {

        // Remove the listener to prevent unnecessary updates.
        if (menuReference != null && menuImageListener != null) {

            menuReference.removeEventListener(menuImageListener);
            menuImageListener = null;
        }

        super.onStop();
    }

    /**
     * Retrieves product image names from Firebase and keeps
     * the cart images synchronized with the current menu.
     */
    private void loadMenuImages() {

        // Avoid registering the same listener more than once.
        if (menuImageListener != null) {
            return;
        }

        menuReference = FirebaseAccess.node(FirebaseNodes.MENU_ITEMS);

        menuImageListener = new ValueEventListener() {

            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {

                // Ignore callbacks from inactive listeners.
                if (menuImageListener != this
                        || isFinishing() || isDestroyed()) {
                    return;
                }

                // Verify that the same customer is still signed in.
                FirebaseUser user = FirebaseAccess.auth().getCurrentUser();

                if (user == null || !user.getUid().equals(customerId)) {
                    return;
                }

                // Remove outdated image information.
                menuImages.clear();

                // Retrieve the image name of every menu product.
                for (DataSnapshot child : snapshot.getChildren()) {

                    String itemId = child.getKey();

                    String imageName = child.child("imageName")
                            .getValue(String.class);

                    // Associate the product ID with its image name.
                    if (itemId != null && imageName != null) {

                        menuImages.put(itemId, imageName);
                    }
                }

                // Refresh the cart with the latest product images.
                if (!submitting) {
                    renderCart();
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {

                // Keep existing images if Firebase cannot load new data.
                android.util.Log.w("CheckoutActivity",
                        "Unable to load menu images: "
                                + error.getMessage());
            }
        };

        // Listen for changes to product information.
        menuReference.addValueEventListener(menuImageListener);
    }

    /**
     * Rebuilds the cart interface using the current cart items.
     *
     * Displays product images, names, unit prices, customization
     * details, quantities, and controls for modifying each item.
     * Enforces the maximum quantity per cart line and prevents
     * cart modifications while an order is being submitted.
     *
     * Updates the subtotal, reward discount, tax amount,
     * and final order total.
     */
    private void renderCart() {
        LinearLayout cartItems = findViewById(R.id.cartItems);
        cartItems.removeAllViews();
        double total = 0;
        synchronized (CheckoutActivity.class) {
            for (CartItem item : new ArrayList<>(Cart.getInstance().getItems())) {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(android.view.Gravity.CENTER_VERTICAL);
                row.setPadding(12, 10, 12, 10);
                row.setBackgroundResource(R.drawable.bg_menu_item);
                LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT);
                rowParams.bottomMargin = 8;
                row.setLayoutParams(rowParams);

                // Create and size the product image.
                ImageView image = new ImageView(this);

                image.setLayoutParams(new LinearLayout.LayoutParams(200, 200));

                image.setScaleType(ImageView.ScaleType.CENTER_CROP);

                // Retrieve the current image name using the Firebase item ID.
                String imageName = menuImages.get(item.getItemId());

                // Use the same product image as Menu and Favorites.
                image.setImageResource(MenuAdapter.imageResourceFor(imageName));

                LinearLayout details = new LinearLayout(this);
                details.setOrientation(LinearLayout.VERTICAL);
                details.setPadding(12, 0, 8, 0);
                details.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                TextView name = new TextView(this);
                name.setText(item.getName());
                name.setTextColor(getColor(R.color.menu_text_primary));
                name.setTextSize(16);
                name.setTypeface(name.getTypeface(), android.graphics.Typeface.BOLD);
                TextView price = new TextView(this);
                price.setText(String.format(Locale.US, "$%.2f", item.getPrice()));
                price.setTextColor(getColor(R.color.menu_accent));
                details.addView(name);
                // Build a description of the selected customization options.
                String description = "";
                if (!Cart.NOT_APPLICABLE.equalsIgnoreCase(item.getSize()))
                    description += item.getSize() + " ";
                if (!Cart.NOT_APPLICABLE.equalsIgnoreCase(item.getMilkType()))
                    description += item.getMilkType() + " ";
                if (item.getExtraShots() > 0) description += item.getExtraShots() + " extra shot(s)";
                // Display customization details only when applicable.
                if (!description.trim().isEmpty()) {
                    TextView optionsView = new TextView(this);
                    optionsView.setText(description.trim());
                    optionsView.setTextSize(12);
                    optionsView.setTextColor(getColor(R.color.menu_text_secondary));
                    details.addView(optionsView);
                }
                details.addView(price);

                Button minus = new Button(this);
                minus.setText("-");
                minus.setTextSize(16);
                minus.setLayoutParams(new LinearLayout.LayoutParams(100, 120));
                minus.setPadding(0, 0, 0, 0);
                minus.setTextColor(getColor(R.color.menu_text_primary));
                minus.setBackgroundTintList(android.content.res.ColorStateList.valueOf(getColor(R.color.menu_surface_highlight)));
                minus.setOnClickListener(v -> {
                    if (submitting) {
                        return;
                    }
                    if (item.getQuantity() > 1) {
                        item.setQuantity(item.getQuantity() - 1);
                    }
                    else {
                        Cart.getInstance().remove(Cart.getInstance().getItems().indexOf(item));
                    }
                    renderCart();
                });

                TextView quantity = new TextView(this);
                quantity.setText(String.valueOf(item.getQuantity()));
                quantity.setGravity(android.view.Gravity.CENTER);
                quantity.setMinWidth(44);
                quantity.setTextColor(getColor(R.color.menu_text_primary));
                quantity.setTextSize(16);

                Button plus = new Button(this);
                plus.setText("+");
                plus.setTextSize(16);
                plus.setLayoutParams(new LinearLayout.LayoutParams(100, 120));
                plus.setPadding(0, 0, 0, 0);
                plus.setTextColor(getColor(R.color.menu_text_primary));
                plus.setBackgroundTintList(android.content.res.ColorStateList.valueOf(getColor(R.color.menu_surface_highlight)));
                plus.setOnClickListener(v -> {
                    if (submitting) return;
                    if (item.getQuantity() >= OrderValidator.MAX_QUANTITY_PER_LINE) {
                        Toast.makeText(this, "Maximum 20 per item", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    item.setQuantity(item.getQuantity() + 1);
                    renderCart();
                });
                plus.setEnabled(!submitting && item.getQuantity() < OrderValidator.MAX_QUANTITY_PER_LINE);
                plus.setAlpha(plus.isEnabled() ? 1f : 0.4f);

                Button remove = new Button(this);
                remove.setText("Remove");
                remove.setTextSize(10);
                remove.setLayoutParams(new LinearLayout.LayoutParams(180, 120));
                remove.setPadding(0, 0, 0, 0);
                remove.setTextColor(getColor(R.color.menu_text_primary));
                remove.setBackgroundTintList(android.content.res.ColorStateList.valueOf(getColor(R.color.menu_surface)));
                remove.setOnClickListener(v -> {
                    if (submitting) return;
                    Cart.getInstance().remove(Cart.getInstance().getItems().indexOf(item));
                    renderCart();
                });

                row.addView(image);
                row.addView(details);
                row.addView(minus);
                row.addView(quantity);
                row.addView(plus);
                row.addView(remove);
                cartItems.addView(row);
            }
            // Calculate the subtotal once after rendering all items.
            total = Cart.getInstance().getTotal();
        }
        double discount = rewardCheckbox.isChecked() ? Math.min(total, rewardDiscountForCart()) : 0;
        double rate = validTaxRate() ? taxRate : 0;
        long taxableCents = Math.round((total - discount) * 100);
        double tax = Math.round(taxableCents * rate) /100.0;
        ((TextView) findViewById(R.id.cartSubtotal)).setText(String.format(Locale.US, "Subtotal: $%.2f", total));
        TextView discountView = findViewById(R.id.cartDiscount);
        discountView.setVisibility(discount > 0 ? View.VISIBLE : View.GONE);
        discountView.setText(String.format(Locale.US, "Reward: -$%.2f", discount));
        ((TextView) findViewById(R.id.cartTax)).setText(!validTaxRate()
                ? "Tax: loading…"
                : String.format(Locale.US, "Tax: $%.2f", tax));
        ((TextView) findViewById(R.id.cartTotal)).setText(validTaxRate()
                ? String.format(Locale.US, "Total: $%.2f", total - discount + tax)
                : "Total: waiting for tax rate");
        placeOrderButton.setEnabled(!submitting && validTaxRate()
                && !Cart.getInstance().getItems().isEmpty());

        if (Cart.getInstance().getItems().isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("Your cart is empty.");
            empty.setTextSize(16);
            cartItems.addView(empty, 0);
        }
    }
    private int balanceRequest;

    /** Loads customer points balance from Firebase to check reward eligibility. */
    private void loadPointsBalance() {
        final int request = ++balanceRequest;
        rewardCheckbox.setVisibility(View.GONE);
        rewardCheckbox.setChecked(false);
        FirebaseAccess.userProfile(FirebaseAccess.database(), customerId)
                .child("pointsBalance")
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        if (request != balanceRequest || submitting || isFinishing() || isDestroyed())
                            return;
                        Integer balance = snapshot.getValue(Integer.class);
                        boolean eligible = balance != null
                                && balance >= RewardsHelper.POINTS_FOR_FREE_DRINK;
                        rewardCheckbox.setVisibility(eligible ? View.VISIBLE : View.GONE);
                        if (!eligible) rewardCheckbox.setChecked(false);
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        if (request != balanceRequest || submitting || isFinishing() || isDestroyed())
                            return;
                        rewardCheckbox.setChecked(false);
                        rewardCheckbox.setVisibility(View.GONE);
                    }
                });
    }

    private Double taxRate;

    private boolean validTaxRate() {
        return taxRate != null && Double.isFinite(taxRate)
                && taxRate >= 0 && taxRate <= 1;
    }

    /** Loads current tax rate settings from Firebase. */
    private void loadTaxRate() {
        taxRate = null;
        renderCart();
        FirebaseAccess.node(FirebaseNodes.SETTINGS).child("taxRate")
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        if (isFinishing() || isDestroyed()) return;
                        Object value = snapshot.getValue();
                        taxRate = value instanceof Number ? ((Number) value).doubleValue() : null;
                        if (!validTaxRate()) validationMessage.setText("Invalid tax rate.");
                        else validationMessage.setText("");
                        renderCart();
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        if (isFinishing() || isDestroyed()) return;
                        taxRate = null;
                        validationMessage.setText("Tax rate unavailable. Reopen Cart to retry. ");
                        renderCart();
                    }
                });
    }

    /**
     * Calculates discount for free drink reward based on the most expensive cart item.
     *
     * @return discount amount
     */
    private double rewardDiscountForCart() {
        double mostExpensive = 0;
        for (CartItem item : Cart.getInstance().getItems()) {
            mostExpensive = Math.max(mostExpensive, item.getPrice());
        }
        return RewardsHelper.rewardDiscount(mostExpensive);
    }

    /** Opens DatePickerDialog to select pickup date. */
    private void chooseDate() {
        DatePickerDialog dialog = new DatePickerDialog(this, (view, year, month, day) -> {
            pickup.set(Calendar.YEAR, year);
            pickup.set(Calendar.MONTH, month);
            pickup.set(Calendar.DAY_OF_MONTH, day);
            updatePickupLabels();
            validatePickup();
        }, pickup.get(Calendar.YEAR), pickup.get(Calendar.MONTH), pickup.get(Calendar.DAY_OF_MONTH));
        dialog.getDatePicker().setMinDate(System.currentTimeMillis());
        dialog.show();
    }

    /** Opens TimePickerDialog to select pickup time. */
    private void chooseTime() {
        new TimePickerDialog(this, (view, hour, minute) -> {
            pickup.set(Calendar.HOUR_OF_DAY, hour);
            pickup.set(Calendar.MINUTE, minute);
            pickup.set(Calendar.SECOND, 0);
            pickup.set(Calendar.MILLISECOND, 0);
            updatePickupLabels();
            validatePickup();
        }, pickup.get(Calendar.HOUR_OF_DAY), pickup.get(Calendar.MINUTE), false).show();
    }

    /** Updates date and time button text with formatted pickup values. */
    private void updatePickupLabels() {
        SimpleDateFormat dateFormat = new SimpleDateFormat("EEE, MMM d, yyyy", Locale.getDefault());
        SimpleDateFormat timeFormat = new SimpleDateFormat("h:mm a", Locale.getDefault());
        ((Button) findViewById(R.id.pickupDateButton)).setText("Date: " + dateFormat.format(pickup.getTime()));
        ((Button) findViewById(R.id.pickupTimeButton)).setText("Time: " + timeFormat.format(pickup.getTime()));
    }

    /**
     * Validates that the selected pickup time is in the future, respects lead time,
     * and falls within store operating hours.
     *
     * @return true if valid
     */
    private boolean validatePickup() {
        Calendar now = Calendar.getInstance();
        if (pickup.getTimeInMillis() <= now.getTimeInMillis()) {
            validationMessage.setText("Choose a pickup time in the future.");
            return false;
        }
        Calendar earliest = (Calendar) now.clone();
        earliest.add(Calendar.MINUTE, LEAD_MINUTES);
        if (pickup.before(earliest)) {
            validationMessage.setText("Please allow at least 30 minutes for preparation.");
            return false;
        }
        int hour = pickup.get(Calendar.HOUR_OF_DAY);
        if (hour < OPEN_HOUR || hour >= CLOSE_HOUR) {
            validationMessage.setText("Pickup must be between 7:00 AM and 6:00 PM.");
            return false;
        }
        validationMessage.setText("");
        return true;
    }

    /** Submits the order to Firebase via OrderRepository. */
    private void placeOrder() {
        if (submitting) return;
        if (Cart.getInstance().getItems().isEmpty()) {
            Toast.makeText(this, "Add an item before checking out", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!validTaxRate()) {
            validationMessage.setText("Please wait for a valid tax rate.");
            return;
        }
        if (!validatePickup()) return;

        if (pendingOrderId == null) pendingOrderId = orderRepository.newOrderId();
        String date = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(pickup.getTime());
        String time = new SimpleDateFormat("HH:mm", Locale.US).format(pickup.getTime());
        List<OrderItem> lines = new ArrayList<>();
        for (CartItem item : Cart.getInstance().getItems()) {
            lines.add(new OrderItem(null, item.getItemId(), item.getSize(),
                    item.getMilkType(), item.getExtraShots(), item.getQuantity(),
                    item.getLineTotal()));
        }
        submitting = true;
        placeOrderButton.setEnabled(false);
        rewardCheckbox.setEnabled(false);
        findViewById(R.id.pickupDateButton).setEnabled(false);
        findViewById(R.id.pickupTimeButton).setEnabled(false);
        orderRepository.submitOrder(pendingOrderId, date, time, lines,
                rewardCheckbox.isChecked(), taxRate, result -> {
            if (isFinishing() || isDestroyed()) return;
            submitting = false;
            rewardCheckbox.setEnabled(true);
            findViewById(R.id.pickupDateButton).setEnabled(true);
            findViewById(R.id.pickupTimeButton).setEnabled(true);
            renderCart();
            if (result.getStatus() == OrderSubmitResult.Status.TAX_CHANGED) {
                Toast.makeText(this, "Tax changed. Review the updated total and try again.",
                        Toast.LENGTH_LONG).show();
                loadTaxRate();
                return;
            }
            if (result.isPlaced()) {
                Session.clearCartIfOwnedBy(customerId);
                Toast.makeText(this, "Order placed! Pay at pickup.", Toast.LENGTH_LONG).show();
                com.google.firebase.auth.FirebaseUser current =
                        com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser();
                if (current == null || !customerId.equals(current.getUid())) return;
                OrderTrackingActivity.open(this, result.getOrderId(), customerId);
                finish();
            } else {
                String error;
                OrderValidator.Problem problem = result.getProblem();
                if (result.getStatus() == OrderSubmitResult.Status.UNCERTAIN) {
                    error = "Order result not confirmed. Retry the same order; do not create a new one.";
                } else if (result.getStatus() == OrderSubmitResult.Status.NOT_ENOUGH_POINTS) {
                    error = "You no longer have enough points for the reward. Review your order.";
                    loadPointsBalance();
                } else if (problem == OrderValidator.Problem.ITEM_UNAVAILABLE) {
                    error = "One or more items in your cart are sold out. Please remove them before placing your order.";
                } else if (problem == OrderValidator.Problem.INVALID_QUANTITY) {
                    error = "One of your items has an invalid quantity. Check the quantities and try again.";
                } else if (problem == OrderValidator.Problem.TOO_MANY_LINES) {
                    error = "Your cart has too many different items. Remove some and try again.";
                } else {
                    error = "Order was not saved: " + result.getStatus();
                    if (problem != null) error += " (" + problem + ")";
                }
                validationMessage.setText(error);
                Toast.makeText(this, error, Toast.LENGTH_LONG).show();
            }
        });
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(KEY_PENDING_ORDER_ID, pendingOrderId);
        outState.putLong("pickupMillis", pickup.getTimeInMillis());
    }
}
