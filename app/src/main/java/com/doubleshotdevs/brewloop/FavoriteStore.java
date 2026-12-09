package com.doubleshotdevs.brewloop;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.HashSet;
import java.util.Set;

/**
 * Stores favorite Firebase product IDs in local SharedPreferences for one customer.
 * Selections remain on this device and do not synchronize across devices.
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
        // Open private app storage shared by customer screens.
        preferences = context.getSharedPreferences(
                "brewloop_favorites",
                Context.MODE_PRIVATE);
        // Include the UID so different accounts do not share favorite selections.
        key = "items_" + uid;
    }

    /**
     * Retrieves the set of saved favorite menu item IDs.
     *
     * @return set of item IDs
     */
    public Set<String> getIds() {
        // Copy the stored set before returning it; callers can safely edit the copy.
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
        // Reject a null ID and check the saved set.
        return itemId != null
                && getIds().contains(itemId);
    }

    /**
     * Adds an unsaved product or removes an existing favorite.
     *
     * @param itemId Firebase product key
     * @return true if the item is now saved, false if removed or the ID is invalid
     */
    public boolean toggle(String itemId) {
        // Reject missing IDs before editing the collection.
        if (itemId == null || itemId.isEmpty()) {
            return false;
        }
        // Load the current IDs before adding or removing one.
        Set<String> ids = getIds();
        // remove returns true if the ID was present; invert it to detect a new favorite.
        boolean saved = !ids.remove(itemId);
        // Add the ID only when it was not already saved.
        if (saved) {
            ids.add(itemId);
        }
        // Save the updated set locally using the asynchronous apply method.
        preferences.edit()
                .putStringSet(key, ids)
                .apply();

        return saved;
    }
}