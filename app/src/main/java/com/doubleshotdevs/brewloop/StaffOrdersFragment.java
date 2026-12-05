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
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;

/**
 * Displays live incoming coffee orders and allows staff to advance statuses.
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

    /** Creates the live staff dashboard and binds its controls. */
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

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

        RecyclerView recyclerView = view.findViewById(R.id.recyclerStaffOrders);
        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));

        adapter = new StaffOrderAdapter(this::updateOrderStatus);
        recyclerView.setAdapter(adapter);

        FirebaseDatabase database = FirebaseAccess.database();
        ordersRef = database.getReference("Orders");
        itemsRef = database.getReference("OrderItems");
        menuRef = database.getReference("MenuItems");

        loadOrders();
        loadOrderItems();
        loadMenuNames();
        RewardsHelper.awardPendingPoints((awarded, message) -> {
            if (!awarded && isAdded()) {
                showError(message);
            }
        });
    }

    /** Rechecks the authenticated role before attaching live order listeners. */
    @Override
    public void onStart() {
        super.onStart();
        staffId = Session.requireSignedInUid(requireActivity());
        if (staffId == null) {
            requireActivity().finish();
            return;
        }
        connectionText.setText("Checking staff access...");
        profileRef = FirebaseAccess.userProfile(FirebaseAccess.database(), staffId);
        profileListener = new ValueEventListener() {
            /** Updates the greeting and authorizes the incoming order queue. */
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (profileListener != this || adapter == null) return;
                if (FirebaseAccess.auth().getCurrentUser() == null ||
                        !staffId.equals(FirebaseAccess.auth().getCurrentUser().getUid())) {
                    denyAccess();
                    return;
                }
                String role = snapshot.child(User.FIELD_ROLE).getValue(String.class);
                UserRole userRole = UserRole.fromDatabaseValue(role);
                if (userRole == null || !userRole.hasStaffAccess()) {
                    denyAccess();
                    return;
                }
                String name = snapshot.child(User.FIELD_FULL_NAME).getValue(String.class);
                greetingStaff.setText("Hi, " + (name == null || name.trim().isEmpty()
                        ? "Staff" : name) + "!");
                if (!authorized) {
                    authorized = true;
                    connectionText.setText("Loading orders...");
                    loadOrders();
                    loadOrderItems();
                    loadMenuNames();
                }
            }

            /** Prevents access when the staff profile cannot be read. */
            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                if (profileListener == this) denyAccess();
            }
        };
        profileRef.addValueEventListener(profileListener);
    }

    /** Clears protected data and closes the dashboard when access is denied. */
    private void denyAccess() {
        stopOrderListeners();
        if (isAdded()) {
            Toast.makeText(requireContext(), "Staff access required", Toast.LENGTH_SHORT).show();
            requireActivity().finish();
        }
    }

    /** Reads the Orders node and refreshes the list when an order changes. */
    private void loadOrders() {
        ordersListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (ordersListener != this || adapter == null) return;
                orders.clear();
                for (DataSnapshot child : snapshot.getChildren()) {
                    Order order = child.getValue(Order.class);
                    if (order != null && child.getKey() != null && OrderStatus.isActive(order.status)) {
                        order.orderID = child.getKey();
                        orders.add(order);
                    }
                }
                ordersLoaded = true;
                refreshScreen();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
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
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (itemsListener != this || adapter == null) return;
                itemsByOrder.clear();
                for (DataSnapshot child : snapshot.getChildren()) {
                    OrderItem item = child.getValue(OrderItem.class);
                    if (item == null || item.orderID == null) continue;

                    String orderId = item.orderID;
                    if (!itemsByOrder.containsKey(orderId)) {
                        itemsByOrder.put(orderId, new ArrayList<>());
                    }
                    itemsByOrder.get(orderId).add(item);
                }
                itemsLoaded = true;
                refreshScreen();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                if (itemsListener != this) return;
                itemsLoaded = false;
                itemsByOrder.clear();
                refreshScreen();
                showError("Unable to read order items: " + error.getMessage());
            }
        };
        itemsRef.addValueEventListener(itemsListener);
    }

    /** Reads menu names so the order cards show Latte instead of item ID m001. */
    private void loadMenuNames() {
        menuListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (menuListener != this || adapter == null) return;
                menuNames.clear();
                for (DataSnapshot child : snapshot.getChildren()) {
                    String name = child.child("name").getValue(String.class);
                    if (name != null && child.getKey() != null) {
                        menuNames.put(child.getKey(), name);
                    }
                }
                menuLoaded = true;
                refreshScreen();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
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

        Collections.sort(orders, new StaffPickupOrder());

        adapter.setData(orders, itemsByOrder, menuNames);
        adapter.setActionState(authorized && ordersLoaded && itemsLoaded && menuLoaded, pendingOrders);
        if (ordersLoaded && itemsLoaded && menuLoaded) {
            connectionText.setText(orders.isEmpty() ? "No active orders."
                    : "Active queue: " + orders.size() + " orders");
        }

        int active = 0;
        int ready = 0;
        for (Order order : orders) {
            if (OrderStatus.isActive(order.status)) active++;
            if (OrderStatus.READY.equals(order.status)) ready++;
        }
        activeCount.setText(String.valueOf(active));
        readyCount.setText(String.valueOf(ready));
    }

    /** Advances an order by exactly one step in the shared Firebase record. */
    private void updateOrderStatus(Order order) {
        if (!authorized || !ordersLoaded || !itemsLoaded || !menuLoaded
                || ordersRef == null || order.orderID == null
                || pendingOrders.contains(order.orderID)) return;
        String next = OrderStatus.next(order.status);
        if (next == null) return;
        pendingOrders.add(order.orderID);
        refreshScreen();
        final String expectedStatus = order.status;

        ordersRef.child(order.orderID).child("status")
                .runTransaction(new Transaction.Handler() {
                    @NonNull
                    @Override
                    public Transaction.Result doTransaction(@NonNull MutableData current) {
                        String latest = current.getValue(String.class);
                        // Only advance if the current value still matches the button.
                        if (!expectedStatus.equals(latest)) return Transaction.abort();
                        current.setValue(next);
                        return Transaction.success(current);
                    }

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

                        pendingOrders.remove(order.orderID);
                        if (!isAdded() || adapter == null || !authorized) return;
                        refreshScreen();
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


    /** Displays a database error on the screen. */
    private void showError(String message) {
        if (connectionText != null) connectionText.setText(message);
    }

    /** Removes order listeners and clears protected data when the screen stops. */
    private void stopOrderListeners() {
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

    /** Detaches live listeners while the dashboard is not visible. */
    @Override
    public void onStop() {
        if (profileRef != null && profileListener != null) profileRef.removeEventListener(profileListener);
        profileListener = null;
        stopOrderListeners();
        super.onStop();
    }

    /** Releases view references after the dashboard view is destroyed. */
    @Override
    public void onDestroyView() {
        adapter = null;
        activeCount = readyCount = connectionText = greetingStaff = null;
        super.onDestroyView();
    }
}