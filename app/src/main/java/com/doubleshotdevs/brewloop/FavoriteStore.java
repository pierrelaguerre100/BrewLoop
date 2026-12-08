package com.doubleshotdevs.brewloop;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.HashSet;
import java.util.Set;

/**
 * Manages stored favorite menu item IDs per customer using SharedPreferences.
 */
public final class FavoriteStore {

    private final SharedPreferences preferences;
    private final String key;

    /**
     * Constructs a FavoriteStore for a specific customer.
     *
     * @param context context reference
     * @param uid     customer user ID
     */
    public FavoriteStore(Context context, String uid) {

        preferences = context.getSharedPreferences(
                "brewloop_favorites",
                Context.MODE_PRIVATE);

        key = "items_" + uid;
    }

    /**
     * Retrieves the set of saved favorite menu item IDs.
     *
     * @return set of item IDs
     */
    public Set<String> getIds() {

        return new HashSet<>(
                preferences.getStringSet(
                        key, new HashSet<>()));
    }

    /**
     * Checks whether a menu item is saved in favorites.
     *
     * @param itemId menu item ID
     * @return true if saved as favorite
     */
    public boolean contains(String itemId) {

        return itemId != null
                && getIds().contains(itemId);
    }

    /**
     * Toggles the favorite status of a menu item.
     *
     * @param itemId menu item ID
     * @return true if added to favorites, false if removed
     */
    public boolean toggle(String itemId) {

        if (itemId == null || itemId.isEmpty()) {
            return false;
        }

        Set<String> ids = getIds();

        boolean saved = !ids.remove(itemId);

        if (saved) {
            ids.add(itemId);
        }

        preferences.edit()
                .putStringSet(key, ids)
                .apply();

        return saved;
    }
}
