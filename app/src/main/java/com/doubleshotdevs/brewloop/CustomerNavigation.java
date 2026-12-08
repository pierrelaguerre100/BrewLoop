package com.doubleshotdevs.brewloop;

import android.app.Activity;
import android.content.Intent;
import android.view.View;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.function.BooleanSupplier;

/** Shares navigation across Home, Menu, Favorites, and Cart and opens product customization. */
public final class CustomerNavigation {
    private CustomerNavigation() { }

    /**
     * Binds navigation without an extra navigation restriction.
     *
     * @param activity current customer Activity containing the shared navigation layout
     * @param selectedId ID of the selected tab, or zero for no selected tab
     */
    public static void bind(Activity activity, int selectedId) {
        bind(activity, selectedId, () -> true);
    }

    /**
     * Binds the four navigation tabs and checks whether navigation is allowed before opening a destination.
     *
     * @param activity current customer Activity containing the shared navigation layout
     * @param selectedId ID of the selected tab, or zero for no selected tab
     * @param canNavigate condition evaluated when a tab is pressed
     */
    public static void bind(Activity activity, int selectedId, BooleanSupplier canNavigate) {
        // Match each navigation view ID to its destination Activity by array index.
        int[] ids = {R.id.customerNavHome, R.id.customerNavMenu,
                R.id.customerNavFavorites, R.id.customerNavCart};
        Class<?>[] screens = {HomeActivity.class, MenuActivity.class,
                FavoriteActivity.class, CheckoutActivity.class};
        // Find each tab and highlight the currently selected screen.
        for (int i = 0; i < ids.length; i++) {
            View tab = activity.findViewById(ids[i]);
            if (tab == null) continue;
            boolean selected = ids[i] == selectedId;
            if (selected) tab.setBackgroundResource(R.drawable.bg_menu_tab);
            final Class<?> target = screens[i];
            // Ignore blocked navigation, repeated taps on the current screen, and signed-out users.
            tab.setOnClickListener(v -> {
                if (!canNavigate.getAsBoolean() || target.equals(activity.getClass())) return;
                if (Session.requireSignedInUid(activity) == null) return;
                Intent intent = new Intent(activity, target);
                intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                activity.startActivity(intent);
            });
        }
    }

    /**
     * Opens customization for an available Firebase
     * menu product from Menu or Favorites.
     *
     * @param activity current activity
     * @param item selected menu product
     */
    public static void openProduct(Activity activity, MenuProduct item) {
        // Reject products without a real ID or products currently marked unavailable.
        if (item.getItemId() == null || item.getItemId().isEmpty() || !item.isAvailable()) {
            Toast.makeText(activity, "This item is unavailable", Toast.LENGTH_SHORT).show();
            return;
        }
        // Pass the same product information to customization from either customer screen.
        Intent intent = new Intent(activity, CustomizationActivity.class);
        intent.putExtra(CustomizationActivity.EXTRA_ITEM_ID, item.getItemId());
        intent.putExtra(CustomizationActivity.EXTRA_ITEM_NAME, item.getName());
        intent.putExtra(CustomizationActivity.EXTRA_ITEM_CATEGORY, item.getCategory());
        intent.putExtra(CustomizationActivity.EXTRA_ITEM_PRICE, item.getBasePrice());
        intent.putExtra(CustomizationActivity.EXTRA_IS_CUSTOMIZABLE, item.isCustomizable());
        // Include supported customization options when the product provides them.
        if (item.getCustomizationOptions() != null) {
            intent.putStringArrayListExtra(CustomizationActivity.EXTRA_OPTIONS,
                    new ArrayList<>(item.getCustomizationOptions()));
        }
        // Open the customization screen after all extras have been added.
        activity.startActivity(intent);
    }
}
