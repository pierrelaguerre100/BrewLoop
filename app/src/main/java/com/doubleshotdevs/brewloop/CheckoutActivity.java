package com.doubleshotdevs.brewloop;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.CheckBox;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.ValueEventListener;

/** Cart screen with pickup date/time validation before order submission. */
public class CheckoutActivity extends AppCompatActivity {
    private static final int OPEN_HOUR = 8;
    private static final int CLOSE_HOUR = 20; // Closing time is not a valid pickup time.
    private static final List<CartItem> CART = new ArrayList<>();

    private final Calendar pickup = Calendar.getInstance();
    private TextView validationMessage;

    private CheckBox rewardCheckbox;

    public static synchronized void addCartItem(CartItem item) {
        CART.add(item);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_checkout);

        validationMessage = findViewById(R.id.pickupValidationMessage);
        rewardCheckbox = findViewById(R.id.useRewardCheckbox);
        rewardCheckbox.setOnCheckedChangeListener((button, checked) -> renderCart());
        loadPointsBalance();
        Calendar suggested = Calendar.getInstance();
        suggested.add(Calendar.MINUTE, 30);
        if (suggested.get(Calendar.HOUR_OF_DAY) < OPEN_HOUR)
            suggested.set(Calendar.HOUR_OF_DAY, OPEN_HOUR);
        if (suggested.get(Calendar.HOUR_OF_DAY) >= CLOSE_HOUR) {
            suggested.add(Calendar.DAY_OF_YEAR, 1);
            suggested.set(Calendar.HOUR_OF_DAY, OPEN_HOUR);
        }
        suggested.set(Calendar.MINUTE, 0);
        suggested.set(Calendar.SECOND, 0);
        suggested.set(Calendar.MILLISECOND, 0);
        pickup.setTimeInMillis(suggested.getTimeInMillis());

        Button dateButton = findViewById(R.id.pickupDateButton);
        Button timeButton = findViewById(R.id.pickupTimeButton);
        dateButton.setOnClickListener(v -> chooseDate());
        timeButton.setOnClickListener(v -> chooseTime());
        findViewById(R.id.placeOrderButton).setOnClickListener(v -> placeOrder());
        findViewById(R.id.checkoutBackButton).setOnClickListener(v -> finish());
        findViewById(R.id.checkoutMenuButton).setOnClickListener(v ->
                startActivity(new Intent(this, MenuActivity.class)));
        findViewById(R.id.checkoutCancelButton).setOnClickListener(v -> finish());
        findViewById(R.id.clearCartButton).setOnClickListener(v -> {
            synchronized (CheckoutActivity.class) {
                CART.clear();
            }
            renderCart();
        });
        updatePickupLabels();
        renderCart();
    }

    private void renderCart() {
        LinearLayout cartItems = findViewById(R.id.cartItems);
        cartItems.removeAllViews();
        double total = 0;
        synchronized (CheckoutActivity.class) {
            for (CartItem item : CART) {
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

                ImageView image = new ImageView(this);
                image.setLayoutParams(new LinearLayout.LayoutParams(76, 76));
                image.setScaleType(ImageView.ScaleType.CENTER_CROP);
                String lowerName = item.name.toLowerCase(Locale.US);
                image.setImageResource(lowerName.contains("tea") ? R.drawable.pdf_artwork_4
                        : lowerName.contains("chocolate") ? R.drawable.pdf_artwork_3
                          : R.drawable.pdf_artwork_2);

                LinearLayout details = new LinearLayout(this);
                details.setOrientation(LinearLayout.VERTICAL);
                details.setPadding(12, 0, 8, 0);
                details.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                TextView name = new TextView(this);
                name.setText(item.name);
                name.setTextColor(getColor(R.color.menu_text_primary));
                name.setTextSize(16);
                name.setTypeface(name.getTypeface(), android.graphics.Typeface.BOLD);
                TextView price = new TextView(this);
                price.setText(String.format(Locale.US, "$%.2f", item.price));
                price.setTextColor(getColor(R.color.menu_accent));
                details.addView(name);
                details.addView(price);

                Button minus = new Button(this);
                minus.setText("-");
                minus.setTextSize(16);
                minus.setTextColor(getColor(R.color.menu_text_primary));
                minus.setBackgroundTintList(android.content.res.ColorStateList.valueOf(getColor(R.color.menu_surface_highlight)));
                minus.setOnClickListener(v -> {
                    synchronized (CheckoutActivity.class) {
                        if (item.quantity > 1) item.quantity--;
                        else CART.remove(item);
                    }
                    renderCart();
                });

                TextView quantity = new TextView(this);
                quantity.setText(String.valueOf(item.quantity));
                quantity.setGravity(android.view.Gravity.CENTER);
                quantity.setMinWidth(44);
                quantity.setTextColor(getColor(R.color.menu_text_primary));
                quantity.setTextSize(16);

                Button plus = new Button(this);
                plus.setText("+");
                plus.setTextSize(16);
                plus.setTextColor(getColor(R.color.menu_text_primary));
                plus.setBackgroundTintList(android.content.res.ColorStateList.valueOf(getColor(R.color.menu_surface_highlight)));
                plus.setOnClickListener(v -> {
                    item.quantity++;
                    renderCart();
                });

                Button remove = new Button(this);
                remove.setText("Remove");
                remove.setTextSize(11);
                remove.setTextColor(getColor(R.color.menu_text_primary));
                remove.setBackgroundTintList(android.content.res.ColorStateList.valueOf(getColor(R.color.menu_surface)));
                remove.setOnClickListener(v -> {
                    synchronized (CheckoutActivity.class) {
                        CART.remove(item);
                    }
                    renderCart();
                });

                row.addView(image);
                row.addView(details);
                row.addView(minus);
                row.addView(quantity);
                row.addView(plus);
                row.addView(remove);
                cartItems.addView(row);
                total += item.price * item.quantity;
            }
        }
        double discount = rewardCheckbox.isChecked() ? Math.min(total, rewardDiscountForCart()) : 0;
        double tax = total * 0.10;
        ((TextView) findViewById(R.id.cartSubtotal)).setText(String.format(Locale.US, "Subtotal: $%.2f", total));
        TextView discountView = findViewById(R.id.cartDiscount);
        discountView.setVisibility(discount > 0 ? View.VISIBLE : View.GONE);
        discountView.setText(String.format(Locale.US, "Reward: -$%.2f", discount));
        ((TextView) findViewById(R.id.cartTax)).setText(String.format(Locale.US, "Tax (10%%): $%.2f", tax));
        ((TextView) findViewById(R.id.cartTotal)).setText(String.format(Locale.US, "Total: $%.2f", total + tax));
        if (total == 0) {
            TextView empty = new TextView(this);
            empty.setText("Your cart is empty.");
            empty.setTextSize(16);
            cartItems.addView(empty, 0);
        }
    }

    private void loadPointsBalance() {
        FirebaseUser user = FirebaseAccess.auth().getCurrentUser();
        if (user == null) return;
        FirebaseAccess.userProfile(FirebaseAccess.database(), user.getUid()).child("pointsBalance")
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        Integer balance = snapshot.getValue(Integer.class);
                        if (balance != null && balance >= RewardsHelper.POINTS_FOR_FREE_DRINK) {
                            rewardCheckbox.setVisibility(View.VISIBLE);
                        }
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {

                    }
                });
    }

        private double rewardDiscountForCart() {
            double mostExpensive = 0;
            synchronized (CheckoutActivity.class) {
                for (CartItem item : CART) mostExpensive = Math.max(mostExpensive, item.price);
            }
            return RewardsHelper.rewardDiscount(mostExpensive);
        }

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

    private void chooseTime() {
        new TimePickerDialog(this, (view, hour, minute) -> {
            pickup.set(Calendar.HOUR_OF_DAY, hour);
            pickup.set(Calendar.MINUTE, minute);
            pickup.set(Calendar.SECOND, 0);
            updatePickupLabels();
            validatePickup();
        }, pickup.get(Calendar.HOUR_OF_DAY), pickup.get(Calendar.MINUTE), false).show();
    }

    private void updatePickupLabels() {
        SimpleDateFormat dateFormat = new SimpleDateFormat("EEE, MMM d, yyyy", Locale.getDefault());
        SimpleDateFormat timeFormat = new SimpleDateFormat("h:mm a", Locale.getDefault());
        ((Button) findViewById(R.id.pickupDateButton)).setText("Date: " + dateFormat.format(pickup.getTime()));
        ((Button) findViewById(R.id.pickupTimeButton)).setText("Time: " + timeFormat.format(pickup.getTime()));
    }

    private boolean validatePickup() {
        Calendar now = Calendar.getInstance();
        if (pickup.getTimeInMillis() <= now.getTimeInMillis()) {
            validationMessage.setText("Choose a pickup time in the future.");
            return false;
        }
        int hour = pickup.get(Calendar.HOUR_OF_DAY);
        if (hour < OPEN_HOUR || hour >= CLOSE_HOUR) {
            validationMessage.setText("Pickup must be between 8:00 AM and 8:00 PM.");
            return false;
        }
        validationMessage.setText("");
        return true;
    }

    private void placeOrder() {
        List<OrderItem> lines = new ArrayList<>();
        synchronized (CheckoutActivity.class) {
            if (CART.isEmpty()) {
                Toast.makeText(this, "Add an item before checking out", Toast.LENGTH_SHORT).show();
                return;
            }
            for (CartItem item : CART) {
                if (item.itemId.isEmpty()) {
                    Toast.makeText(this, item.name + " must be added from the Menu screen", Toast.LENGTH_SHORT).show();
                    return;
                }
                lines.add(new OrderItem("", item.itemId, item.size, item.milk,
                        item.extraShots, item.quantity, item.price * item.quantity));
            }
        }
        if (!validatePickup()) return;

        View placeButton = findViewById(R.id.placeOrderButton);
        placeButton.setEnabled(false);
        String pickupTime = new SimpleDateFormat("HH:mm", Locale.US).format(pickup.getTime());
        OrderRepository repository = new OrderRepository();
        repository.submitOrder(repository.newOrderId(), pickupTime, lines, rewardCheckbox.isChecked(), result ->  {
            if (result.isPlaced()) {
                Toast.makeText(this, "Order placed. Payment can be completed at the counter.", Toast.LENGTH_LONG).show();
                synchronized (CheckoutActivity.class) { CART.clear(); }
                finish();
            } else {
                placeButton.setEnabled(true);
                Toast.makeText(this, "Could not place the order: " + result.getStatus(), Toast.LENGTH_LONG).show();
            }
        });
    }


    /**
     * One cart row; in-memory until a persistent order backend is connected.
     */
    public static final class CartItem {
        final String itemId;
        final String name;
        final double price;
        final String options;
        final String size;
        final String milk;
        final int extraShots;
        int quantity = 1;
        public CartItem(String itemId, String name, double price, String options,
                        String size, String milk, int extraShots) {
            this.itemId = itemId == null ? "" : itemId;
            this.name = name;
            this.price = price;
            this.options = options == null ? "" : options;
            this.size = size == null ? "" : size;
            this.milk = milk == null ? "" : milk;
            this.extraShots = extraShots;
        }
    }
}
