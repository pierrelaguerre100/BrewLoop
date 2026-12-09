package com.doubleshotdevs.brewloop;

import androidx.annotation.NonNull;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.ServerValue;
import com.google.firebase.database.ValueEventListener;

import java.util.HashMap;
import java.util.Map;


/**
 * Helper methods for the loyalty rewards.
 * It works out the points for an order, the reward discount,
 * and gives the points to the customer when an order is completed.
 */
public class RewardsHelper {

    /** The customer gets 1 point for every whole dollar of the total. */
    public static final int POINTS_PER_DOLLAR = 1;

    /** The points needed to use one reward. */
    public static final int POINTS_FOR_FREE_DRINK = 50;

    /** The most a reward can take off an order, in dollars. */
    public static final double MAX_REWARD_VALUE = 5.00;

    /**
     * Field under {@code Users/<uid>} naming the points transaction behind the latest balance
     * change, such as {@code <orderId>_earn} or {@code <orderId>_redeem}. It is written in the
     * same atomic update as the balance and that new transaction record, which is how the
     * security rules tie every balance change to its record.
     */
    public static final String POINTS_LAST_TRANSACTION = "pointsLastTransaction";


    /** Tells the screen if the points were given and shows a message. */
    public interface AwardCallback {
        void onAwardFinished(boolean awarded, @NonNull String message);

    }

    /**
     * Works out the points for an order.
     * One point for each whole dollar of the final total with tax, rounded down.
     *
     * @param totalPrice the saved total of the order, with tax
     * @return the points the customer earns
     */
    public static int calculatePoints(double totalPrice) {
        return (int) Math.floor(totalPrice * POINTS_PER_DOLLAR);
    }


    /**
     * Works out how much a reward takes off.
     * It is the price of the item, but never more than $5.
     *
     * @param itemPrice the price of the item
     * @return the discount in dollars
     */
    public static double rewardDiscount(double itemPrice) {
        return Math.min(itemPrice, MAX_REWARD_VALUE);
    }

    /**
     * Builds the single atomic update that awards an order's points: the earn record, the
     * order's points and award flag and, for a positive award, the balance increase and the
     * customer's {@link #POINTS_LAST_TRANSACTION} link to the earn record. The security rules
     * accept a balance change only together with a new record named by that link, so the
     * points cannot be added without the record, or twice.
     *
     * <p>A zero-point award writes only the earn record and the order fields: the balance and
     * the link stay unchanged.</p>
     *
     * @param orderID the completed order
     * @param userID  the customer who placed it
     * @param points  the points to award, zero or more
     * @return paths relative to the database root, mapped to the values to write
     */
    @NonNull
    static Map<String, Object> buildAwardUpdate(@NonNull String orderID, @NonNull String userID,
                                                int points) {
        String transactionId = orderID + "_earn";
        PointsTransaction transaction = new PointsTransaction(userID, orderID, "earn", points);
        transaction.transactionID = transactionId;

        Map<String, Object> updates = new HashMap<>();
        updates.put("PointsTransaction/" + transactionId, transaction);
        if (points > 0) {
            updates.put("Users/" + userID + "/pointsBalance", ServerValue.increment(points));
            updates.put("Users/" + userID + "/" + POINTS_LAST_TRANSACTION, transactionId);
        }
        updates.put("Orders/" + orderID + "/pointsEarned", points);
        updates.put("Orders/" + orderID + "/pointsAwarded", true);
        return updates;
    }

    /**
     * Gives the points of one completed order to the customer.
     * The points are given only one time for each order.
     *
     * @param orderID the id of the order
     * @param callback called when it is finished
     */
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
                            callback.onAwardFinished(true, "Points already awarded.");
                            return;
                        }
                        int points = calculatePoints(order.totalPrice);
                        Map<String, Object> updates =
                                buildAwardUpdate(orderID, order.userID, points);
                        root.updateChildren(updates).addOnCompleteListener(task -> {
                            if (task.isSuccessful()) {
                                callback.onAwardFinished(true, points + " points awarded.");
                            } else {
                                root.child(FirebaseNodes.ORDERS).child(orderID).get()
                                        .addOnCompleteListener(check -> {
                                            if (check.isSuccessful() && Boolean.TRUE.equals(
                                                    check.getResult().child("pointsAwarded")
                                                            .getValue(Boolean.class))) {
                                                callback.onAwardFinished(true, "Points already awarded.");
                                            } else {
                                                callback.onAwardFinished(false, "Could not award points.");
                                            }
                                        });


                            }
                        });
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        callback.onAwardFinished(false, "Could not read order: " + error.getMessage());
                    }
                });
    }

    /**
     * Gives the points for every completed order that did not get its points yet.
     *
     * @param callback called when it is finished
     */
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