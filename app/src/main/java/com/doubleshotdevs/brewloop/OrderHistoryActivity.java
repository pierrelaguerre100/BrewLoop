package com.doubleshotdevs.brewloop;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;

/**
 * Shows the finished orders of one customer.
 * Tapping an order shows the items in it.
 */
public class OrderHistoryActivity extends AppCompatActivity {

    /** The key used to send the user id to this screen. */
    public static final String EXTRA_USER_ID = "userID";

    private TextView textViewEmptyOrders;
    private OrderAdapter orderAdapter;
    private FirebaseDatabase database;
    private String userID;

    private ArrayList<Order> orders = new ArrayList<>();
    private HashMap<String, List<OrderItem>> itemsByOrder = new HashMap<>();
    private HashMap<String, String> itemNames = new HashMap<>();

    /** Sets up the list and the back button, then loads the menu names. */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_order_history);

        findViewById(R.id.buttonBackOrders).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        textViewEmptyOrders = findViewById(R.id.textViewEmptyOrders);
        RecyclerView recyclerOrders = findViewById(R.id.recyclerOrders);
        recyclerOrders.setLayoutManager(new LinearLayoutManager(this));
        orderAdapter = new OrderAdapter(orders, itemsByOrder, itemNames);
        recyclerOrders.setAdapter(orderAdapter);

        userID = Session.requireSignedInUid(this);
        if (userID == null) {
            return;
        }

        database = FirebaseAccess.database();
        loadMenuNames();
    }

    /** Reads the menu item names, then loads the order. */
    private void loadMenuNames() {
        database.getReference("MenuItems").addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                itemNames.clear();
                for (DataSnapshot child : snapshot.getChildren()) {
                    String name = child.child("name").getValue(String.class);
                    if (name != null) {
                        itemNames.put(child.getKey(), name);
                    }
                }
                loadOrders();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Toast.makeText(OrderHistoryActivity.this, "Could not load menu", Toast.LENGTH_SHORT).show();
            }
        });
    }

    /** Reads the completed orders of this user, newest placed order first, and shows them. */
    private void loadOrders() {
        database.getReference("Orders").orderByChild("userID").equalTo(userID)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        orders.clear();
                        for (DataSnapshot child : snapshot.getChildren()) {
                            Order order = child.getValue(Order.class);
                            if (order != null && "Completed".equals(order.status)) {
                                order.orderID = child.getKey();
                                orders.add(order);
                            }
                        }
                        Collections.sort(orders, new Comparator<Order>() {
                            @Override
                            public int compare(Order first, Order second) {
                                // Order ids made by the app are created in time order,
                                // so a bigger id is a newer order. Newest goes first.
                                boolean firstIsNew = first.orderID != null && first.orderID.startsWith("-");
                                boolean secondIsNew = second.orderID != null && second.orderID.startsWith("-");
                                if (firstIsNew != secondIsNew) {
                                    return firstIsNew ? -1 : 1;
                                }
                                if (firstIsNew) {
                                    return second.orderID.compareTo(first.orderID);
                                }
                                // Old sample orders have no time in the id, so use the pickup time.
                                String firstDate = first.pickupDate == null
                                        ? "0000-00-00" : first.pickupDate;

                                String secondDate = second.pickupDate == null
                                        ? "0000-00-00" : second.pickupDate;

                                int dateComparison = secondDate.compareTo(firstDate);

                                if (dateComparison != 0) {
                                    return dateComparison;
                                }

                                String firstTime = first.pickupTime == null
                                        ? "00:00" : first.pickupTime;

                                String secondTime = second.pickupTime == null
                                        ? "00:00" : second.pickupTime;

                                return secondTime.compareTo(firstTime);
                            }
                        });

                        orderAdapter.notifyDataSetChanged();
                        if (orders.isEmpty()) {
                            textViewEmptyOrders.setVisibility(View.VISIBLE);
                        } else {
                            textViewEmptyOrders.setVisibility(View.GONE);
                        }
                        for( Order order : orders) {
                            loadItemsOfOrder(order.orderID);
                        }
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        Toast.makeText(OrderHistoryActivity.this, "Could not load orders", Toast.LENGTH_SHORT).show();
                    }
                });
    }
    /** Reads the items of one order and saves them in the list for that order. */
    private void loadItemsOfOrder(final String orderID) {
        database.getReference("OrderItems").orderByChild("orderID").equalTo(orderID)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        List<OrderItem> list = new ArrayList<>();
                        for (DataSnapshot child : snapshot.getChildren()) {
                            OrderItem item = child.getValue(OrderItem.class);
                            if (item != null) {
                                item.orderItemID = child.getKey();
                                list.add(item);
                            }
                        }
                        itemsByOrder.put(orderID, list);
                        orderAdapter.notifyDataSetChanged();
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        Toast.makeText(OrderHistoryActivity.this, "Could not load items", Toast.LENGTH_SHORT).show();
                    }
                });
    }
}
