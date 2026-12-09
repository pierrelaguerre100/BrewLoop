package com.doubleshotdevs.brewloop;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.Button;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.ValueEventListener;

import java.util.Locale;

/**
 * Shows one customer's order and updates automatically when staff change it.
 * This screen only reads order data; customers cannot advance statuses.
 */
public class OrderTrackingActivity extends AppCompatActivity {
    public static final String EXTRA_ORDER_ID = "com.example.brewloop.ORDER_ID";

    private TextView orderIdText;
    private TextView pickupText;
    private TextView totalText;
    private TextView statusText;
    private TextView messageText;
    private TextView stepReceived;
    private TextView stepPreparing;
    private TextView stepReady;
    private TextView stepCompleted;
    private Button backMyActiveOrders;

    private DatabaseReference orderRef;
    private ValueEventListener orderListener;
    private String customerId;

    /**
     * Opens the tracking page for a specific saved order.
     * Call after checkout successfully saves the order, or from order history.
     *
     * @param context the Activity opening the tracking screen
     * @param orderId Firebase key of the customer's order
     * @param customerId retained for compatibility; Firebase Auth determines identity
     */
    public static void open(Context context, String orderId, String customerId) {
        Intent intent = new Intent(context, OrderTrackingActivity.class);
        intent.putExtra(EXTRA_ORDER_ID, orderId);
        intent.putExtra("customerID", customerId);
        context.startActivity(intent);
    }

    /**
     * Finds the screen views and prepares the Firebase reference.
     *
     * @param savedInstanceState previous Activity state, if any
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_order_tracking);
        // Connect the details and progress labels from the XML layout.
        orderIdText = findViewById(R.id.textTrackingOrderId);
        pickupText = findViewById(R.id.textTrackingPickup);
        totalText = findViewById(R.id.textTrackingTotal);
        statusText = findViewById(R.id.textTrackingStatus);
        messageText = findViewById(R.id.textTrackingMessage);
        stepReceived = findViewById(R.id.textStepReceived);
        stepPreparing = findViewById(R.id.textStepPreparing);
        stepReady = findViewById(R.id.textStepReady);
        stepCompleted = findViewById(R.id.textStepCompleted);
        // Back button that returns to the active orders list.
        backMyActiveOrders = findViewById(R.id.buttonBackMyActiveOrders);

        // Return to the My Active Orders screen when clicked.
        backMyActiveOrders.setOnClickListener(v -> {

            Intent intent = new Intent(OrderTrackingActivity.this, MyActiveOrdersActivity.class);

            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(intent);
            finish();
        });

        // Always use the authenticated UID, not a caller-supplied ID.
        customerId = Session.requireSignedInUid(this);
        // Stop if there is no usable authenticated customer ID.
        if (customerId == null || customerId.trim().isEmpty()) {
            Toast.makeText(this, "Missing customer ID", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        // Read the selected order ID and stop if it is missing.
        String orderId = getIntent().getStringExtra(EXTRA_ORDER_ID);
        if (orderId == null || orderId.trim().isEmpty()) {
            Toast.makeText(this, "Missing order ID", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        // Reject invalid Realtime Database path characters before calling child().
        if (orderId.contains(".") || orderId.contains("#") || orderId.contains("$")
                || orderId.contains("[") || orderId.contains("]") || orderId.contains("/")) {
            Toast.makeText(this, "Invalid order ID", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        // Show the order number and point Firebase at the individual order record.
        orderIdText.setText("Order #" + orderId);
        messageText.setText("Loading order information...");
        orderRef = FirebaseAccess.database().getReference("Orders").child(orderId);
    }

    /** Starts listening whenever the tracking screen becomes visible. */
    @Override
    protected void onStart() {
        super.onStart();
        // Check that the same user is still signed in before reading the order.
        if (orderRef == null) return;
        if (FirebaseAccess.auth().getCurrentUser() == null ||
                !customerId.equals(FirebaseAccess.auth().getCurrentUser().getUid())) {
            finish();
            return;
        }
        // Clear the old screen before waiting for the next Firebase result.
        clearOrder("Loading order information...");

        orderListener = new ValueEventListener() {

            /**
             * Refreshes the order details and progress after checking ownership.
             *
             * @param snapshot latest record for the selected order
             */
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                // Ignore callbacks from an old listener and handle a missing record.
                if (orderListener != this) return;
                if (!snapshot.exists()) {
                    clearOrder("Order not found. Check the order ID.");
                    return;
                }

                // Display only this customer's order
                String ownerId = snapshot.child("userID").getValue(String.class);
                if (!customerId.equals(ownerId)) {
                    clearOrder("This order is not available to your account.");
                    return;
                }
                // Read pickup date, time, status, and the saved final total.
                String pickupDate = snapshot.child("pickupDate").getValue(String.class);
                String pickupTime = snapshot.child("pickupTime").getValue(String.class);
                String status = snapshot.child("status").getValue(String.class);
                Double total = snapshot.child("totalPrice").getValue(Double.class);
                // Format the saved values for display and refresh the progress steps.
                pickupText.setText(PickupDateTimeFormatter.format(pickupDate, pickupTime));
                totalText.setText(total == null ? "Not set"
                        : String.format(Locale.US, "$%.2f", total));
                statusText.setText(OrderStatus.displayName(status));
                messageText.setText("Order updates automatically when staff make changes.");
                updateProgress(status);
            }

            /**
             * Clears the order display if Firebase cannot read the record.
             *
             * @param error reason the database read failed
             */
            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                // Ignore stale errors and remove any previously displayed details.
                if (orderListener != this) return;
                clearOrder("Unable to load order: " + error.getMessage());
            }
        };
        orderRef.addValueEventListener(orderListener);
    }

    /** Stops the listener when the user leaves the tracking screen. */
    @Override
    protected void onStop() {
        if (orderRef != null && orderListener != null) {
            orderRef.removeEventListener(orderListener);
            orderListener = null;
        }
        super.onStop();
    }

    /**
     * Highlights every step the order has already reached.
     *
     * @param status latest status received from Firebase
     */
    private void updateProgress(String status) {
        // Map each valid status to its progress index; unknown statuses use -1.
        int current = -1;
        if (OrderStatus.RECEIVED.equals(status)) current = 0;
        else if (OrderStatus.PREPARING.equals(status)) current = 1;
        else if (OrderStatus.READY.equals(status)) current = 2;
        else if (OrderStatus.COMPLETED.equals(status)) current = 3;
        // Mark the current step and every earlier step as reached.
        updateStep(stepReceived, 0 <= current, "1. Received");
        updateStep(stepPreparing, 1 <= current, "2. Preparing");
        updateStep(stepReady, 2 <= current, "3. Ready for Pickup");
        updateStep(stepCompleted, 3 <= current, "4. Completed");

        // Display a status-specific message to the customer
        if (OrderStatus.READY.equals(status)) {
            messageText.setText("Your order is Ready for Pickup! Please show this screen to one of our staff member to pick up your order!");
        } else if (OrderStatus.COMPLETED.equals(status)) {
            messageText.setText("Order completed. Thank you for ordering from BrewLoop!");
        } else if (current < 0) {
            messageText.setText("Order status is unavailable.");
        }
    }

    /**
     * Clears stale details and progress, then displays the supplied message.
     *
     * @param message reason the order details are unavailable
     */
    private void clearOrder(String message) {
        // Reset the visible fields and progress before showing the error.
        pickupText.setText("—");
        totalText.setText("—");
        statusText.setText("Unavailable");
        updateProgress(null);
        messageText.setText(message);
    }

    /**
     * Updates the text and color of an order tracking step.
     *
     * @param view the TextView to update
     * @param done true if the step is completed
     * @param label the name of the order status
     */
    private void updateStep(TextView view, boolean done, String label) {

        if (done) {

            // Display a check mark for a completed step.
            view.setText("✓  " + label);

            // Change the text color to green.
            view.setTextColor(Color.rgb(39, 92, 74));

        } else {

            // Display an empty circle for an incomplete step.
            view.setText("○  " + label);

            // Change the text color to gray.
            view.setTextColor(Color.rgb(131, 120, 111));
        }
    }
}
