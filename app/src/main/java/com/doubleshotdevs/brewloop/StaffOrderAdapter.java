package com.doubleshotdevs.brewloop;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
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

/**
 * Connects the orders in memory to RecyclerView cards on the staff dashboard.
 */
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

    /** Creates an adapter with a callback for status changes. */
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
        orders.clear();
        orders.addAll(newOrders);
        itemsByOrder.clear();
        itemsByOrder.putAll(newItems);
        itemNames.clear();
        itemNames.putAll(newItemNames);
        notifyDataSetChanged();
    }

    /** Updates button availability while data loads or a write is pending. */
    public void setActionState(boolean enabled, Set<String> pending) {
        actionsEnabled = enabled;
        pendingOrders.clear();
        pendingOrders.addAll(pending);
        notifyDataSetChanged();
    }

    /** Inflates one order card from its XML layout. */
    @NonNull
    @Override
    public OrderViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_staff_order, parent, false);
        return new OrderViewHolder(view);
    }

    /** Populates a card with the order details and its next possible action. */
    @Override
    public void onBindViewHolder(@NonNull OrderViewHolder holder, int position) {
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

        String next = OrderStatus.next(order.status);
        boolean pending = pendingOrders.contains(order.orderID);
        boolean enabled = actionsEnabled && !pending && next != null
                && !itemsByOrder.getOrDefault(order.orderID, Collections.emptyList()).isEmpty();
        holder.advance.setText(pending ? "Updating..." : OrderStatus.nextAction(order.status));
        holder.advance.setEnabled(enabled);
        holder.advance.setOnClickListener(v -> {
            if (listener != null && enabled) {
                listener.onAdvanceStatus(order);
            }
        });
    }

    /** Returns the number of orders currently displayed. */
    @Override
    public int getItemCount() {

        return orders.size();
    }

    /** Builds readable text for each item in a customer's order. */
    private String createItemSummary(List<OrderItem> items) {
        if (items == null || items.isEmpty()) return "No order items found";
        StringBuilder result = new StringBuilder();
        for (OrderItem item : items) {
            if (result.length() > 0) result.append("\n");
            String itemName = itemNames.get(item.itemID);
            if (itemName == null) {
                itemName = "Menu item " + item.itemID;
            }
            result.append(item.quantity).append("x ").append(itemName);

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
            if (options.length() > 0) result.append(" ( ").append(options).append(" )");
        }
        return result.toString();
    }

    /** Stores references to the TextViews and button inside one order card. */
    static class OrderViewHolder extends RecyclerView.ViewHolder {
        final TextView orderId, customerId, pickup, total, status, items;
        final Button advance;

        /** Finds the views belonging to this order card. */
        OrderViewHolder(@NonNull View itemView) {
            super(itemView);
            orderId = itemView.findViewById(R.id.textStaffOrderId);
            customerId = itemView.findViewById(R.id.textStaffCustomerId);
            pickup = itemView.findViewById(R.id.textStaffPickup);
            total = itemView.findViewById(R.id.textStaffTotal);
            status = itemView.findViewById(R.id.textStaffStatus);
            items = itemView.findViewById(R.id.textStaffItems);
            advance = itemView.findViewById(R.id.buttonStaffNextStatus);
        }
    }
}
