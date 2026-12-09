package com.doubleshotdevs.brewloop;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.MutableData;
import com.google.firebase.database.Transaction;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;

/**
 * Displays the live staff order queue and coordinates order updates with Firebase.
 * Loads order details only after the staff-access check succeeds.
 */
public class StaffOrdersFragment extends Fragment {
    private final List<Order> orders = new ArrayList<>();
    private final Map<String, List<OrderItem>> itemsByOrder = new HashMap<>();
    private final Map<String, String> menuNames = new HashMap<>();

    private StaffOrderAdapter adapter;
    private TextView activeCount, readyCount, connectionText, greetingStaff;
    private DatabaseReference ordersRef, itemsRef, menuRef, profileRef;
    private ValueEventListener ordersListener, itemsListener, menuListener, profileListener;
    private boolean ordersLoaded, itemsLoaded, menuLoaded, authorized;
    private String staffId;
    private final Set<String> pendingOrders = new HashSet<>();

    /** Displays the staff dashboard XML layout. */
    public StaffOrdersFragment() {

        super(R.layout.fragment_staff_orders);
    }

    /**
     * Connects the dashboard views, sign-out button, adapter, and database references.
     *
     * @param view root view of the fragment
     * @param savedInstanceState previously saved state, if available
     */
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        // Find the views that will show the greeting, counts, and connection state.
        activeCount = view.findViewById(R.id.textStaffActiveCount);
        readyCount = view.findViewById(R.id.textStaffReadyCount);
        connectionText = view.findViewById(R.id.textStaffConnection);
        greetingStaff = view.findViewById(R.id.textGreetingStaff);

        /**
         * Signs out the current staff member when the
         * Sign Out button is clicked.
         */
        view.findViewById(R.id.buttonStaffSignOut)
                .setOnClickListener(v -> {
                    Session.signOut(requireActivity());
                });
        // Use a vertical RecyclerView and delegate status button taps to this fragment.
        RecyclerView recyclerView = view.findViewById(R.id.recyclerStaffOrders);
        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));

        adapter = new StaffOrderAdapter(this::updateOrderStatus);
        recyclerView.setAdapter(adapter);
        // Prepare references to the three related database nodes.
        FirebaseDatabase database = FirebaseAccess.database();
        ordersRef = database.getReference("Orders");
        itemsRef = database.getReference("OrderItems");
        menuRef = database.getReference("MenuItems");
    }

    /**
     * Checks the signed-in profile and starts the live listeners when staff access is allowed.
     */
    @Override
    public void onStart() {
        super.onStart();
        // Use the authenticated UID instead of trusting an ID supplied by another screen.
        staffId = Session.requireSignedInUid(requireActivity());
        if (staffId == null) {
            requireActivity().finish();
            return;
        }
        connectionText.setText("Checking staff access...");
        profileRef = FirebaseAccess.userProfile(FirebaseAccess.database(), staffId);
        profileListener = new ValueEventListener() {
            /**
             * Checks the current account and role, updates the greeting, and starts loading orders.
             *
             * @param snapshot current user profile from Firebase
             */
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                // Ignore callbacks from a listener that is no longer active.
                if (profileListener != this || adapter == null) return;
                if (FirebaseAccess.auth().getCurrentUser() == null ||
                        !staffId.equals(FirebaseAccess.auth().getCurrentUser().getUid())) {
                    denyAccess();
                    return;
                }
                // Show the staff member’s name, or a fallback when it is missing.
                String role = snapshot.child(User.FIELD_ROLE).getValue(String.class);
                UserRole userRole = UserRole.fromDatabaseValue(role);
                if (userRole == null || !userRole.hasStaffAccess()) {
                    denyAccess();
                    return;
                }
                String name = snapshot.child(User.FIELD_FULL_NAME).getValue(String.class);
                greetingStaff.setText("Hi, " + (name == null || name.trim().isEmpty() ? "Staff" : name) + "!");
                // Attach order listeners only once for this authorized session.
                if (!authorized) {
                    authorized = true;
                    connectionText.setText("Loading orders...");
                    loadOrders();
                    loadOrderItems();
                    loadMenuNames();
                    // Retry reward awards for previously completed orders.
                    RewardsHelper.awardPendingPoints((awarded, message) -> {
                        if (!awarded && isAdded() && authorized && adapter != null) {
                            showError(message);
                        }
                    });
                }
            }

            /**
             * Closes the dashboard if the profile read is cancelled.
             *
             * @param error reason the profile could not be read
             */
            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                if (profileListener == this) denyAccess();
            }
        };
        profileRef.addValueEventListener(profileListener);
    }

    /** Clears protected data and closes the dashboard when access is denied. */
    private void denyAccess() {
        // Stop reading protected data before closing the screen.
        stopOrderListeners();
        if (isAdded()) {
            Toast.makeText(requireContext(), "Staff access required", Toast.LENGTH_SHORT).show();
            requireActivity().finish();
        }
    }

    /** Listens to Orders and keeps only active orders in the staff queue. */
    private void loadOrders() {
        ordersListener = new ValueEventListener() {
            /**
             * Rebuilds the active order list from the latest database snapshot.
             *
             * @param snapshot current Orders data
             */
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                // Ignore callbacks after the listener has been detached.
                if (ordersListener != this || adapter == null) return;
                // Replace the old queue rather than appending duplicate rows.
                orders.clear();
                for (DataSnapshot child : snapshot.getChildren()) {
                    Order order = child.getValue(Order.class);
                    // Keep only Received, Preparing, and Ready orders; use the Firebase key as the ID.
                    if (order != null && child.getKey() != null && OrderStatus.isActive(order.status)) {
                        order.orderID = child.getKey();
                        orders.add(order);
                    }
                }
                // Mark the order data ready and update the screen.
                ordersLoaded = true;
                refreshScreen();
            }
            /**
             * Clears the order list and disables actions after a failed read.
             *
             * @param error reason the order read failed
             */
            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                // Ignore a stale callback and clear data that could not be refreshed.
                if (ordersListener != this) return;
                ordersLoaded = false;
                orders.clear();
                refreshScreen();
                showError("Unable to read orders: " + error.getMessage());
            }
        };
        ordersRef.addValueEventListener(ordersListener);
    }

    /** Reads each order's items, including quantities and customization choices. */
    private void loadOrderItems() {
        itemsListener = new ValueEventListener() {
            /**
             * Rebuilds the map of order IDs to purchased items.
             *
             * @param snapshot current OrderItems data
             */
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                // Ignore stale callbacks and rebuild the item map from scratch.
                if (itemsListener != this || adapter == null) return;
                itemsByOrder.clear();
                for (DataSnapshot child : snapshot.getChildren()) {
                    OrderItem item = child.getValue(OrderItem.class);
                    if (item == null || item.orderID == null) continue;
                    // Create one list per order ID and add each purchased line to it.
                    String orderId = item.orderID;
                    if (!itemsByOrder.containsKey(orderId)) {
                        itemsByOrder.put(orderId, new ArrayList<>());
                    }
                    itemsByOrder.get(orderId).add(item);
                }
                // Refresh the cards now that order item details are available.
                itemsLoaded = true;
                refreshScreen();
            }
            /**
             * Clears item details and disables actions after a failed read.
             *
             * @param error reason the item read failed
             */
            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                // Remove stale item data and show the database error.
                if (itemsListener != this) return;
                itemsLoaded = false;
                itemsByOrder.clear();
                refreshScreen();
                showError("Unable to read order items: " + error.getMessage());
            }
        };
        itemsRef.addValueEventListener(itemsListener);
    }

    /** Listens to MenuItems to look up readable product names. */
    private void loadMenuNames() {
        menuListener = new ValueEventListener() {
            /**
             * Rebuilds the map of menu item IDs to names.
             *
             * @param snapshot current MenuItems data
             */
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                // Ignore stale callbacks and refresh the product-name lookup.
                if (menuListener != this || adapter == null) return;
                menuNames.clear();
                for (DataSnapshot child : snapshot.getChildren()) {
                    String name = child.child("name").getValue(String.class);
                    if (name != null && child.getKey() != null) {
                        menuNames.put(child.getKey(), name);
                    }
                }
                // Mark the menu lookup ready so cards can display product names.
                menuLoaded = true;
                refreshScreen();
            }
            /**
             * Clears menu names and disables actions after a failed read.
             *
             * @param error reason the menu read failed
             */
            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                // Clear stale names and report the failed menu read.
                if (menuListener != this) return;
                menuLoaded = false;
                menuNames.clear();
                refreshScreen();
                showError("Unable to read menu: " + error.getMessage());
            }
        };
        menuRef.addValueEventListener(menuListener);
    }

    /**
     * Sorts orders by pickup date and time,
     * refreshes the order list, and updates the counters.
     */
    private void refreshScreen() {
        if (adapter == null) return;
        // Sort by pickup date, then pickup time, then order ID.
        Collections.sort(orders, new StaffPickupOrder());
        // Enable status actions only after authorization and all three reads succeed.
        adapter.setData(orders, itemsByOrder, menuNames);
        adapter.setActionState(authorized && ordersLoaded && itemsLoaded && menuLoaded, pendingOrders);
        if (ordersLoaded && itemsLoaded && menuLoaded) {
            connectionText.setText(orders.isEmpty() ? "No active orders."
                    : "Active queue: " + orders.size() + " orders");
        }
        // Count all unfinished orders and the subset that are ready for pickup.
        int active = 0;
        int ready = 0;
        for (Order order : orders) {
            if (OrderStatus.isActive(order.status)) active++;
            if (OrderStatus.READY.equals(order.status)) ready++;
        }
        activeCount.setText(String.valueOf(active));
        readyCount.setText(String.valueOf(ready));
    }

    /**
     * Requests a one-step status change and asks RewardsHelper to award points after completion.
     *
     * @param order selected order from the staff queue
     */
    private void updateOrderStatus(Order order) {
        // Reject requests until data is ready or while the selected order is already updating.
        if (!authorized || !ordersLoaded || !itemsLoaded || !menuLoaded
                || ordersRef == null || order.orderID == null
                || pendingOrders.contains(order.orderID)) return;
        // Determine the next allowed status; completed or invalid orders cannot advance.
        String next = OrderStatus.next(order.status);
        if (next == null) return;
        // Disable the selected card until the transaction finishes.
        pendingOrders.add(order.orderID);
        refreshScreen();
        final String expectedStatus = order.status;
        // Use a Firebase transaction to compare and update the shared status safely.
        ordersRef.child(order.orderID).child("status")
                .runTransaction(new Transaction.Handler() {
                    /**
                     * Writes the next status only if the stored status still matches the expected value.
                     *
                     * @param current mutable Firebase status value
                     * @return success with the updated value, or abort if another update changed it
                     */
                    @NonNull
                    @Override
                    public Transaction.Result doTransaction(@NonNull MutableData current) {
                        String latest = current.getValue(String.class);
                        // Only advance if the current value still matches the button.
                        if (!expectedStatus.equals(latest)) return Transaction.abort();
                        current.setValue(next);
                        return Transaction.success(current);
                    }
                    /**
                     * Handles the transaction result, starts the completion reward request, and unlocks the card.
                     *
                     * @param error database error, or null on success
                     * @param committed whether the transaction was committed
                     * @param snapshot resulting database snapshot, if available
                     */
                    @Override
                    public void onComplete(@Nullable DatabaseError error,
                                           boolean committed,
                                           @Nullable DataSnapshot snapshot) {

                        // Award points only when the status was successfully changed to Completed.
                        if (error == null && committed &&
                                OrderStatus.COMPLETED.equals(next)) {

                            RewardsHelper.awardPoints(order.orderID, (awarded, message) -> {
                                if(!awarded && isAdded()) {
                                    showError(message);
                                }
                            });
                        }
                        // Remove the pending marker and refresh only if the dashboard is still usable.
                        pendingOrders.remove(order.orderID);
                        if (!isAdded() || adapter == null || !authorized) return;
                        refreshScreen();
                        // Report failure, success, or a conflicting update from another device.
                        if (error != null) {
                            showError("Status update failed: " + error.getMessage());
                        } else if (committed) {
                            Toast.makeText(requireContext(), "Changed to " + next,
                                    Toast.LENGTH_SHORT).show();
                        } else {
                            Toast.makeText(requireContext(),
                                    "Order changed elsewhere. Try again.",
                                    Toast.LENGTH_SHORT).show();
                        }
                    }
                }, false); // Wait for the server result instead of showing speculative status changes.
    }


    /**
     * Shows a message in the dashboard connection/status text.
     *
     * @param message message to display
     */
    private void showError(String message) {
        if (connectionText != null) connectionText.setText(message);
        if (isAdded() && adapter != null && authorized) {
            Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();
        }
    }

    /** Removes the order, item, and menu listeners and clears their cached data. */
    private void stopOrderListeners() {
        // Reset authorization before removing the listeners.
        authorized = false;
        if (ordersRef != null && ordersListener != null) ordersRef.removeEventListener(ordersListener);
        if (itemsRef != null && itemsListener != null) itemsRef.removeEventListener(itemsListener);
        if (menuRef != null && menuListener != null) menuRef.removeEventListener(menuListener);
        ordersListener = itemsListener = menuListener = null;
        ordersLoaded = itemsLoaded = menuLoaded = false;
        orders.clear();
        itemsByOrder.clear();
        menuNames.clear();
        refreshScreen();
    }

    /** Stops profile and order listeners when the fragment is no longer visible. */
    @Override
    public void onStop() {
        // Detach the profile listener as well as all order listeners.
        if (profileRef != null && profileListener != null) profileRef.removeEventListener(profileListener);
        profileListener = null;
        stopOrderListeners();
        super.onStop();
    }

    /** Releases view references after the dashboard view is destroyed. */
    @Override
    public void onDestroyView() {
        // Clear references to views that Android has destroyed.
        adapter = null;
        activeCount = readyCount = connectionText = greetingStaff = null;
        super.onDestroyView();
    }
}