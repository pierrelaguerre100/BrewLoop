package com.doubleshotdevs.brewloop;

/**
 * One line of an order saved in Firebase under OrderItems.
 * It says which drink, the options chosen and how many.
 */
public class OrderItem {
    /** The id of this line. */
    public String orderItemID;
    /** The order it belongs to, the menu item, the size and the milk. */
    public String orderID, itemID, size, milkType;
    /** The extra shots and how many of this item. */
    public int extraShots, quantity;
    /** The price for this line. */
    public double itemTotal;

    /** Empty constructor that Firebase needs. */
    public OrderItem() {
    }

    /** Makes an order line with all of its values. */
    public OrderItem(String orderID, String itemID, String size, String milkType, int extraShots, int quantity, double itemTotal) {
        this.orderID = orderID;
        this.itemID = itemID;
        this.size = size;
        this.milkType = milkType;
        this.extraShots = extraShots;
        this.quantity = quantity;
        this.itemTotal = itemTotal;
    }
}

