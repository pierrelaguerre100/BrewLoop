package com.doubleshotdevs.brewloop;

/**
 * One row of the points history saved in Firebase under PointsTransaction.
 * The type is "earn" when points are added and "redeem" when points are used.
 */
public class PointsTransaction {
        /** The id of this row, like orderId_earn. */
        public String transactionID;
        /** The customer, the order and the type, earn or redeem. */
        public String userID, orderID, type;
        /** The points added, or a negative number when points are used. */
        public int points;

        /** Empty constructor that Firebase needs. */
        public PointsTransaction() {
        }

        /** Makes a points row with all of its values. */
        public PointsTransaction(String userID, String orderID, String type, int points) {
            this.userID = userID;
            this.orderID = orderID;
            this.type = type;
            this.points = points;
        }
    }
