package com.doubleshotdevs.brewloop;

import java.util.ArrayList;
import java.util.List;

/**
 * Singleton class holding the items chosen by the customer, shared across menu and checkout screens.
 */
public class Cart {

    /** Value stored when an item has no size or milk choice. */
    public static final String NOT_APPLICABLE = "n/a";

    private static final Cart INSTANCE = new Cart();
    private final List<CartItem> items = new ArrayList<>();

    private Cart() { }

    /** @return the single shared Cart instance */
    public static Cart getInstance() {
        return INSTANCE;
    }

    /**
     * Adds a standard item with no customization options, such as a pastry.
     *
     * @param itemId Firebase key of the menu item
     * @param name   display name
     * @param price  price of one unit
     */
    public void add(String itemId, String name, double price) {
        add(itemId, name, price, NOT_APPLICABLE, NOT_APPLICABLE, 0);
    }

    /**
     * Adds a customized item, or increases its quantity if an identical item with
     * the same options is already in the cart.
     *
     * @param itemId     Firebase key of the menu item
     * @param name       display name
     * @param unitPrice  price of one unit including selected options
     * @param size       chosen size
     * @param milkType   chosen milk type
     * @param extraShots number of extra espresso shots
     */
    public void add(String itemId, String name, double unitPrice, String size,
                    String milkType, int extraShots) {
        // Reject items without a valid Firebase ID.
        if (itemId == null || itemId.trim().isEmpty()) {
            return;
        }

        size = CartItem.normalizeOption(size);
        milkType = CartItem.normalizeOption(milkType);

        for (CartItem item : items) {
            if (item.matches(itemId, size, milkType, extraShots)) {
                item.setQuantity(item.getQuantity() + 1);
                return;
            }
        }
        items.add(new CartItem(itemId, name, unitPrice, size, milkType, extraShots, 1));

    }

    /** @return list of cart items */
    public List<CartItem> getItems() {
        return items;
    }

    /** @return total price of all cart items before any reward discounts */
    public double getTotal() {
        double total = 0;

        for (CartItem item : items) {
            total += item.getLineTotal();
        }

        return total;
    }

    /** Clears all items from the cart. */
    public void clear() {
        items.clear();
    }

    /**
     * Removes the cart line at the specified position, if valid.
     *
     * @param position index of the item line to remove
     */
    public void remove(int position) {
        if (position >= 0 && position < items.size()) {
            items.remove(position);
        }
    }
}
