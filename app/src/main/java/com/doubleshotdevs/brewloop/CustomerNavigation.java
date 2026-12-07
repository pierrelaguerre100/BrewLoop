package com.doubleshotdevs.brewloop;

import android.app.Activity;
import android.content.Intent;
import android.view.View;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.function.BooleanSupplier;

/** Shared navigation for customer screens only. */
public final class CustomerNavigation {
    private CustomerNavigation() { }

    public static void bind(Activity activity, int selectedId) {
        bind(activity, selectedId, () -> true);
    }

    public static void bind(Activity activity, int selectedId, BooleanSupplier canNavigate) {
        int[] ids = {R.id.customerNavHome, R.id.customerNavMenu,
                R.id.customerNavFavorites, R.id.customerNavCart};
        Class<?>[] screens = {HomeActivity.class, MenuActivity.class,
                FavoriteActivity.class, CheckoutActivity.class};
        for (int i = 0; i < ids.length; i++) {
            View tab = activity.findViewById(ids[i]);
            boolean selected = ids[i] == selectedId;
            if (selected) tab.setBackgroundResource(R.drawable.bg_menu_tab);
            final Class<?> target = screens[i];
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
        if (item.getItemId() == null || item.getItemId().isEmpty() || !item.isAvailable()) {
            Toast.makeText(activity, "This item is unavailable", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(activity, CustomizationActivity.class);
        intent.putExtra(CustomizationActivity.EXTRA_ITEM_ID, item.getItemId());
        intent.putExtra(CustomizationActivity.EXTRA_ITEM_NAME, item.getName());
        intent.putExtra(CustomizationActivity.EXTRA_ITEM_CATEGORY, item.getCategory());
        intent.putExtra(CustomizationActivity.EXTRA_ITEM_PRICE, item.getBasePrice());
        intent.putExtra(CustomizationActivity.EXTRA_IS_CUSTOMIZABLE, item.isCustomizable());
        if (item.getCustomizationOptions() != null) {
            intent.putStringArrayListExtra(CustomizationActivity.EXTRA_OPTIONS,
                    new ArrayList<>(item.getCustomizationOptions()));
        }
        activity.startActivity(intent);
    }
}
