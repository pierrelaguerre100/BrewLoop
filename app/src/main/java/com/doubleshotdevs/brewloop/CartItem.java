package com.doubleshotdevs.brewloop;

/**
 * Represents one line item in the customer's cart: a menu item with its chosen options, quantity, and pricing.
 */
public class CartItem {
    private final String itemId;
    private final String name;
    private final double price;
    private final String size;
    private final String milkType;
    private final int extraShots;
    private int quantity;

    /**
     * Creates a cart line item.
     *
     * @param itemId     Firebase key of the menu item
     * @param name       display name
     * @param price      price of one unit including the chosen options
     * @param size       chosen size, or "n/a"
     * @param milkType   chosen milk, or "n/a"
     * @param extraShots number of extra espresso shots
     * @param quantity   number of units
     */
    public CartItem(String itemId, String name, double price, String size,
                    String milkType, int extraShots, int quantity) {
        this.itemId = itemId;
        this.name = name;
        this.price = price;
        this.size = normalizeOption(size);
        this.milkType = normalizeOption(milkType);
        this.extraShots = extraShots;
        this.quantity = quantity;
    }

    /** @return the Firebase menu item ID */
    public String getItemId() { return itemId; }

    /** @return the display name of the item */
    public String getName() { return name; }

    /** @return the unit price of the item */
    public double getPrice() { return price; }

    /** @return the chosen size */
    public String getSize() { return size; }

    /** @return the chosen milk type */
    public String getMilkType() { return milkType; }

    /** @return number of extra espresso shots */
    public int getExtraShots() { return extraShots; }

    /** @return quantity of this item in the cart */
    public int getQuantity() { return quantity; }

    /** @param quantity quantity to set */
    public void setQuantity(int quantity) { this.quantity = quantity; }

    /** @return total price for this line (price multiplied by quantity) */
    public double getLineTotal() { return price * quantity; }

    /**
     * Checks whether this line is the same item with the same customization options.
     *
     * @param otherItemId     the item key
     * @param otherSize       the size
     * @param otherMilkType   the milk
     * @param otherExtraShots the number of extra shots
     * @return true if all options and item ID match
     */
    public boolean matches(String otherItemId,
                           String otherSize,
                           String otherMilkType,
                           int otherExtraShots) {

        return itemId != null
                && itemId.equals(otherItemId)
                && size.equalsIgnoreCase(
                normalizeOption(otherSize))
                && milkType.equalsIgnoreCase(
                normalizeOption(otherMilkType))
                && extraShots == otherExtraShots;
    }

    /**
     * Normalizes customization values for comparison.
     *
     * @param value raw option string
     * @return normalized option string
     */
    static String normalizeOption(String value) {

        if (value == null || value.trim().isEmpty()) {
            return Cart.NOT_APPLICABLE;
        }

        String clean = value.trim();

        int separator = clean.indexOf(" ·");

        if (separator >= 0) {
            clean = clean.substring(0, separator).trim();
        }

        if (clean.equalsIgnoreCase("Standard")
                || clean.equalsIgnoreCase("n/a")) {

            return Cart.NOT_APPLICABLE;
        }

        return clean;
    }
}
