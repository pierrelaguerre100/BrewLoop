package com.doubleshotdevs.brewloop;

/**
 * One order saved in Firebase under Orders.
 * The total price already has the tax in it.
 */
public class Order {
    /** The id of the order. */
    public String orderID;
    /** The customer id, the status, and the pickup date and time. */
    public String userID, status, pickupDate, pickupTime;
    /** The total the customer pays, with tax. */
    public double totalPrice;
    /** The points the customer earned for this order. */
    public int pointsEarned;
    /** True if a reward was used, and true if the points were already given. */
    public boolean rewardApplied, pointsAwarded;

    /** Empty constructor that Firebase needs. */
    public Order() {
    }

    /** Makes an order with all of its values. */
    public Order(String userID, String status, String pickupDate, String pickupTime, double totalPrice, int pointsEarned, boolean rewardApplied, boolean pointsAwarded ) {
        this.userID = userID;
        this.status = status;
        this.pickupDate = pickupDate;
        this.pickupTime = pickupTime;
        this.totalPrice = totalPrice;
        this.pointsEarned = pointsEarned;
        this.rewardApplied = rewardApplied;
        this.pointsAwarded = pointsAwarded;
    }
}

