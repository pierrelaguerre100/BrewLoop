package com.doubleshotdevs.brewloop;

/**
 * Defines the shared status values and one-step workflow used by staff and customer screens.
 */
public final class OrderStatus {
    public static final String RECEIVED = "Received";
    public static final String PREPARING = "Preparing";
    public static final String READY = "Ready";
    public static final String COMPLETED = "Completed";

    private OrderStatus() { }

    /**
     * Finds the next allowed step in the order workflow.
     *
     * @param current the current order status
     * @return the next status, or null when the order is finished or invalid
     */
    public static String next(String current) {
        if (RECEIVED.equals(current)) return PREPARING;
        if (PREPARING.equals(current)) return READY;
        if (READY.equals(current)) return COMPLETED;
        return null;
    }

    /**
     * Checks whether a status belongs to an unfinished order.
     *
     * @param status stored order status
     * @return true only for Received, Preparing, or Ready
     */
    public static boolean isActive(String status) {
        // Only these three states belong in the active order queue.
        return RECEIVED.equals(status) || PREPARING.equals(status) || READY.equals(status);
    }

    /**
     * Builds the text for the next staff action.
     *
     * @param status current order status
     * @return Mark followed by the next status, or Order Completed if no next step exists
     */
    public static String nextAction(String status) {
        // Reuse the workflow logic instead of duplicating the status sequence.
        String next = next(status);
        return next == null ? "Order Completed" : "Mark " + next;
    }

    /**
     * Returns a friendly status label for customers.
     *
     * @param status status stored in Firebase
     * @return the label to display in the tracking screen
     */
    public static String displayName(String status) {
        if (READY.equals(status)) return "Ready for Pickup";
        return status == null ? "Unknown" : status;
    }

}
