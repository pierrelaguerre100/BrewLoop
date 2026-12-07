package com.doubleshotdevs.brewloop;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.HashSet;
import java.util.Set;

public final class FavoriteStore {

    private final SharedPreferences preferences;
    private final String key;

    public FavoriteStore(Context context, String uid) {

        preferences = context.getSharedPreferences(
                "brewloop_favorites",
                Context.MODE_PRIVATE);

        key = "items_" + uid;
    }

    public Set<String> getIds() {

        return new HashSet<>(
                preferences.getStringSet(
                        key, new HashSet<>()));
    }

    public boolean contains(String itemId) {

        return itemId != null
                && getIds().contains(itemId);
    }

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