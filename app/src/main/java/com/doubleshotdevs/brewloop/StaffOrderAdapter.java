package com.doubleshotdevs.brewloop;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Button;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;

import com.doubleshotdevs.brewloop.databinding.ItemStaffOrderBinding;

/** Connects active orders and their details to reusable staff order cards. */
public class StaffOrderAdapter extends RecyclerView.Adapter<StaffOrderAdapter.OrderViewHolder> {

    /** Lets the Fragment decide what should happen when staff tap the action button. */
    public interface OnStatusActionListener {
        /** Requests a one-step status change for the selected order. */
        void onAdvanceStatus(Order order);
    }

    private final List<Order> orders = new ArrayList<>();
    private final Map<String, List<OrderItem>> itemsByOrder = new HashMap<>();

    private final Map<String, String> itemNames = new HashMap<>();

    private final OnStatusActionListener listener;

    private final Set<String> pendingOrders = new HashSet<>();
    private boolean actionsEnabled;

    /**
     * Creates the adapter with a status-action callback.
     *
     * @param listener callback that handles staff status requests
     */
    public StaffOrderAdapter(OnStatusActionListener listener) {

        this.listener = listener;
    }

    /**
     * Displays new data received from Firebase.
     *
     * @param newOrders newest list of orders.
     * @param newItems OrderItems grouped by their orderID
     * @param newItemNames menu item names grouped by itemID
     */
    public void setData(List<Order> newOrders, Map<String, List<OrderItem>> newItems, Map<String, String> newItemNames) {
        // Replace the old data and tell RecyclerView to redraw.
        orders.clear();
        orders.addAll(newOrders);
        itemsByOrder.clear();
        itemsByOrder.putAll(newItems);
        itemNames.clear();
        itemNames.putAll(newItemNames);
        notifyDataSetChanged();
    }

    /**
     * Updates which status buttons can be used.
     *
     * @param enabled whether status actions are globally allowed
     * @param pending IDs of orders with an unfinished write
     */
    public void setActionState(boolean enabled, Set<String> pending) {
        // Copy the latest pending IDs so recycled cards show the correct button state.
        actionsEnabled = enabled;
        pendingOrders.clear();
        pendingOrders.addAll(pending);
        notifyDataSetChanged();
    }

    /**
     * Creates a reusable order card using View Binding.
     *
     * @param parent RecyclerView containing the order card
     * @param viewType requested view type
     * @return holder containing the order card views
     */
    @NonNull
    @Override
    public OrderViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent, int viewType) {

        // Inflate the order card using its generated binding class.
        ItemStaffOrderBinding binding =
                ItemStaffOrderBinding.inflate(
                        LayoutInflater.from(parent.getContext()),
                        parent,
                        false);

        return new OrderViewHolder(binding);
    }

    /**
     * Displays one order and configures its status action.
     *
     * @param holder reusable card to update
     * @param position index of the order in the adapter
     */
    @Override
    public void onBindViewHolder(@NonNull OrderViewHolder holder, int position) {
        // Fill in the order ID, customer, pickup, total, status, and purchased items.
        Order order = orders.get(position);
        holder.orderId.setText("Order " + order.orderID);
        holder.customerId.setText("Customer: " + order.userID);
        holder.pickup.setText("Pickup " + PickupDateTimeFormatter.format(order.pickupDate, order.pickupTime));
        holder.total.setText(String.format(Locale.US, "$%.2f", order.totalPrice));
        holder.status.setText(OrderStatus.displayName(order.status));
        holder.items.setText(createItemSummary(itemsByOrder.getOrDefault(
                order.orderID, Collections.emptyList())));

        // Change the status pill color so the order's progress is easy to see.
        int color;
        if (OrderStatus.RECEIVED.equals(order.status)) color = Color.rgb(105, 90, 77);
        else if (OrderStatus.PREPARING.equals(order.status)) color = Color.rgb(163, 99, 31);
        else if (OrderStatus.READY.equals(order.status)) color = Color.rgb(35, 111, 99);
        else color = Color.rgb(81, 102, 85);
        holder.status.setBackgroundTintList(ColorStateList.valueOf(color));

        // Enable the next action only for a loaded, non-pending order with items.
        String next = OrderStatus.next(order.status);
        boolean pending = pendingOrders.contains(order.orderID);
        boolean enabled = actionsEnabled && !pending && next != null
                && !itemsByOrder.getOrDefault(order.orderID, Collections.emptyList()).isEmpty();
        holder.advance.setText(pending ? "Updating..." : OrderStatus.nextAction(order.status));
        holder.advance.setEnabled(enabled);
        // Forward the tap to the fragment when the action is allowed.
        holder.advance.setOnClickListener(v -> {
            if (listener != null && enabled) {
                listener.onAdvanceStatus(order);
            }
        });
    }

    /**
     * Returns the number of order cards to display.
     *
     * @return number of active orders in the adapter
     */
    @Override
    public int getItemCount() {

        return orders.size();
    }

    /**
     * Builds a readable list of quantities, names, and applicable customization options.
     *
     * @param items purchased items for one order
     * @return multiline item summary or a fallback message
     */
    private String createItemSummary(List<OrderItem> items) {
        // Use a fallback if the order has no item details.
        if (items == null || items.isEmpty()) return "No order items found";
        StringBuilder result = new StringBuilder();
        // Build one line of text per purchased item.
        for (OrderItem item : items) {
            if (result.length() > 0) result.append("\n");
            // Look up the product name, falling back to its ID if needed.
            String itemName = itemNames.get(item.itemID);
            if (itemName == null) {
                itemName = "Menu item " + item.itemID;
            }
            result.append(item.quantity).append("x ").append(itemName);
            // Collect only the customization choices that apply to this item.
            StringBuilder options = new StringBuilder();
            if (item.size != null && !"n/a".equalsIgnoreCase(item.size)) {
                options.append(item.size);
            }
            if (item.milkType != null && !"n/a".equalsIgnoreCase(item.milkType)) {
                if (options.length() > 0) options.append(", ");
                options.append(item.milkType).append(" milk");
            }
            if (item.extraShots > 0) {
                if (options.length() > 0) options.append(", ");
                options.append(item.extraShots).append(" extra shot(s)");
            }
            // Append the customization summary only when it is not empty.
            if (options.length() > 0) result.append(" ( ").append(options).append(" )");
        }
        return result.toString();
    }

    /** Stores references to the TextViews and button inside one order card. */
    static class OrderViewHolder extends RecyclerView.ViewHolder {
        final TextView orderId, customerId, pickup, total, status, items;
        final Button advance;

        /**
         * Retrieves the order card views from the binding.
         *
         * @param binding generated binding for item_staff_order.xml
         */
        OrderViewHolder(@NonNull ItemStaffOrderBinding binding) {

            // Pass the root layout to RecyclerView.
            super(binding.getRoot());

            // Connect the order card views using View Binding.
            orderId = binding.textStaffOrderId;
            customerId = binding.textStaffCustomerId;
            pickup = binding.textStaffPickup;
            total = binding.textStaffTotal;
            status = binding.textStaffStatus;
            items = binding.textStaffItems;
            advance = binding.buttonStaffNextStatus;
        }
    }
}
