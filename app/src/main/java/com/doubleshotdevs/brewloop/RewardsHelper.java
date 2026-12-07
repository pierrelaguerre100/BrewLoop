package com.doubleshotdevs.brewloop;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.ServerValue;
import com.google.firebase.database.ValueEventListener;

import java.util.HashMap;
import java.util.Map;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;


public class RewardsHelper {

    public static final int POINTS_PER_DOLLAR = 1;

    public static final int POINTS_FOR_FREE_DRINK = 50;

    public static final double MAX_REWARD_VALUE = 5.00;

    private static final List<String> NON_DRINK_CATEGORIES = Arrays.asList(
            "pastry", "pastries", "food", "snack", "snacks", "bakery", "dessert", "desserts");

    public interface AwardCallback {
        void onAwardFinished(boolean awarded, @NonNull String message);

    }

    /**
     * Whole pre tex dollars become points
     * @param totalPrice
     * @return
     */
    public static int calculatePoints(double totalPrice) {
        return (int) (totalPrice * POINTS_PER_DOLLAR);
    }

    /**
     * A free drink is worth the drink price
     *
     * @param drinkPrice
     * @return
     */
    public static double rewardDiscount(double drinkPrice) {
        return Math.min(drinkPrice, MAX_REWARD_VALUE);
    }

    public static boolean isEligibleDrink(@Nullable String category) {
        if(category == null) {
            return true;
        }
        return !NON_DRINK_CATEGORIES.contains(category.trim().toLowerCase(Locale.US));
    }

    public static void awardPoints(String orderID, @NonNull AwardCallback callback) {
        DatabaseReference root = FirebaseAccess.database().getReference();
        root.child(FirebaseNodes.ORDERS).child(orderID)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        Order order = snapshot.getValue(Order.class);
                        if (order == null) {
                            callback.onAwardFinished(false, "Order not found.");
                            return;
                        }
                        if (!OrderStatus.COMPLETED.equals(order.status)) {
                            callback.onAwardFinished(false, "Order is not completed yet.");
                            return;
                        }
                        if (order.pointsAwarded) {
                            callback.onAwardFinished(false, "Points were already given for this order.");
                            return;
                        }
                        int points = calculatePoints(order.totalPrice);
                        PointsTransaction transaction =
                                new PointsTransaction(order.userID, orderID, "earn", points);
                        transaction.transactionID = orderID + "_earn";

                        Map<String, Object> updates = new HashMap<>();
                        updates.put("PointsTransaction/" + orderID + "_earn", transaction);
                        if (points > 0) {
                            updates.put("Users/" + order.userID + "/pointsBalance",
                                    ServerValue.increment(points));
                        }
                        updates.put("Orders/" + orderID + "/pointsEarned", points);
                        updates.put("Orders/" + orderID + "/pointsAwarded", true);
                        root.updateChildren(updates).addOnCompleteListener(task -> {
                            if (task.isSuccessful()) {
                                callback.onAwardFinished(true, points + " points awarded.");
                            } else {
                                callback.onAwardFinished(false, "Could not award points.");
                            }
                        });
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        callback.onAwardFinished(false, "Could not read order: " + error.getMessage());
                    }
                });
    }

    public static void awardPendingPoints(@NonNull AwardCallback callback) {
        FirebaseAccess.database().getReference(FirebaseNodes.ORDERS)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        for (DataSnapshot child : snapshot.getChildren()) {
                            Order order = child.getValue(Order.class);
                            if (order != null && OrderStatus.COMPLETED.equals(order.status)
                                    && !order.pointsAwarded) {
                                awardPoints(child.getKey(), callback);
                            }
                        }
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        callback.onAwardFinished(false, "Could not check unpaid orders: " + error.getMessage());
                    }
                });
    }
}