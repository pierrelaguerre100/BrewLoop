package com.doubleshotdevs.brewloop;

import android.os.Bundle;
import android.content.Context;
import android.content.Intent;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import java.util.ArrayList;
import java.util.List;
import java.util.Collections;
import androidx.appcompat.app.AppCompatActivity;


import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.Query;
import com.google.firebase.database.ValueEventListener;

/**
 * Lists only the signed-in customer’s unfinished orders and opens their live tracking screen.
 */
public class MyActiveOrdersActivity extends AppCompatActivity {
    private LinearLayout listContainer;
    private TextView messageText;
    private Query myOrdersQuery;
    private ValueEventListener myOrdersListener;
    private String customerId;
    private Button backHomeButton;

    /**
     * Opens the active-orders list.
     *
     * @param context caller opening this Activity
     * @param userID compatibility argument; Firebase Auth supplies the actual UID
     */
    public static void open(Context context, String userID) {
        Intent intent = new Intent(context, MyActiveOrdersActivity.class);
        intent.putExtra("customerID", userID);
        context.startActivity(intent);
    }

    /**
     * Creates the active-orders page and gets the logged-in customer's UID.
     *
     * @param savedInstanceState previous Activity state, if any
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_my_active_orders);

        // Find the views and connect the Back to Home button.
        listContainer = findViewById(R.id.activeOrdersList);
        messageText = findViewById(R.id.textActiveOrdersMessage);
        backHomeButton = findViewById(R.id.buttonBackHome);
        backHomeButton.setOnClickListener(v -> {

            Intent intent = new Intent(MyActiveOrdersActivity.this, HomeActivity.class);

            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP |
                    Intent.FLAG_ACTIVITY_SINGLE_TOP);

            startActivity(intent);
            finish();
        });

        // Use the authenticated customer ID, not the ID passed in the Intent.
        customerId = Session.requireSignedInUid(this);

        if (customerId == null) {
            Toast.makeText(this, "Please sign in first", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        // Only the current customer's orders belong in this list.
        DatabaseReference orders = FirebaseAccess.database().getReference("Orders");
        myOrdersQuery = orders.orderByChild("userID").equalTo(customerId);
    }

    /** Starts listening to the current customer’s orders while the screen is visible. */
    @Override
    protected void onStart() {
        super.onStart();
        // Stop if the query is missing or the signed-in account has changed.
        if (myOrdersQuery == null) return;
        if (FirebaseAccess.auth().getCurrentUser() == null ||
                !customerId.equals(FirebaseAccess.auth().getCurrentUser().getUid())) {
            finish();
            return;
        }
        // Clear old views and show a loading message before listening.
        listContainer.removeAllViews();
        messageText.setText("Loading active orders...");
        myOrdersListener = new ValueEventListener() {

            /**
             * Filters, sorts, and displays the customer’s active orders.
             *
             * @param snapshot latest results from the customer-specific Firebase query
             */
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                // Ignore old callbacks and rebuild the list instead of adding duplicate buttons.
                if (myOrdersListener != this) return;
                listContainer.removeAllViews();
                List<Order> active = new ArrayList<>();
                // Keep only records owned by this customer with an active status.
                for (DataSnapshot child : snapshot.getChildren()) {
                    Order order = child.getValue(Order.class);
                    if (order == null || child.getKey() == null ||
                            !customerId.equals(order.userID) || !OrderStatus.isActive(order.status)) continue;
                    order.orderID = child.getKey();
                    active.add(order);
                }
                // Sort chronologically and create one tracking button per order.
                Collections.sort(active, new StaffPickupOrder());
                for (Order order : active) {
                    addOrderButton(order.orderID, order.status, order.pickupDate, order.pickupTime);
                }
                // Show either an empty-state message or instructions for selecting an order.
                messageText.setText(active.isEmpty()
                        ? "You have no active orders. Past orders are in Order History."
                        : "Tap an order to see its live progress.");
            }

            /**
             * Clears the list and displays the read error.
             *
             * @param error reason the order query failed
             */
            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                // Ignore stale errors and clear the list on failure.
                if (myOrdersListener != this) return;
                listContainer.removeAllViews();
                messageText.setText("Unable to load orders: " + error.getMessage());
            }
        };
        myOrdersQuery.addValueEventListener(myOrdersListener);
    }

    /** Removes the listener to avoid duplicate callbacks when returning to the screen. */
    @Override
    protected void onStop() {
        // Detach the query listener to avoid callbacks when the screen is hidden.
        if (myOrdersQuery != null && myOrdersListener != null) {
            myOrdersQuery.removeEventListener(myOrdersListener);
            myOrdersListener = null;
        }
        super.onStop();
    }

    /**
     * Creates a clickable button with an order’s ID, status, and pickup information.
     *
     * @param orderId Firebase key of the selected order
     * @param status current order status
     * @param pickupDate stored pickup date
     * @param pickupTime stored pickup time
     */
    private void addOrderButton(String orderId, String status, String pickupDate, String pickupTime) {
        // Create the button text using the shared status and pickup formatting helpers.
        Button button = new Button(this);
        button.setText("Order #" + orderId + "  •  "
                + OrderStatus.displayName(status) + "\nPickup "
                + PickupDateTimeFormatter.format(pickupDate, pickupTime));
        button.setAllCaps(false);
        // Open tracking for this order when the customer taps its button.
        button.setOnClickListener(v -> {OrderTrackingActivity.open(this, orderId, customerId);
        });
        listContainer.addView(button);
    }
}
