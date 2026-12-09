package com.doubleshotdevs.brewloop;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import java.util.List;
import java.util.Locale;
import com.google.firebase.auth.FirebaseUser;

/**
 * Adapter that populates the menu RecyclerView with {@link MenuProduct} items.
 * Handles product display, sold-out dimming/disabling, image resolution, and favorite toggling.
 */
public class MenuAdapter extends RecyclerView.Adapter<MenuAdapter.Holder> {

    /** Callback interface invoked when an available menu item is clicked. */
    public interface OnItemClick {
        /**
         * Called when a menu item is clicked.
         *
         * @param item the selected {@link MenuProduct}
         */
        void onClick(MenuProduct item);
    }

    private final List<MenuProduct> items;
    private final OnItemClick listener;
    private final Runnable favoriteChanged;

    /**
     * Constructs a MenuAdapter without a favorite change listener.
     *
     * @param items    list of menu products to display
     * @param listener callback for item click events
     */
    public MenuAdapter(List<MenuProduct> items, OnItemClick listener) {
        this(items, listener, () -> {});
    }

    /**
     * Constructs a MenuAdapter with a favorite change callback.
     *
     * @param items           list of menu products to display
     * @param listener        callback for item click events
     * @param favoriteChanged callback invoked when favorite status changes
     */
    public MenuAdapter(List<MenuProduct> items, OnItemClick listener, Runnable favoriteChanged) {
        this.items = items;
        this.listener = listener;
        this.favoriteChanged = favoriteChanged;
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_menu, parent, false);
        return new Holder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        MenuProduct item = items.get(position);
        holder.name.setText(item.getName());
        holder.description.setText(item.getDescription());
        holder.price.setText(String.format(Locale.US, "$%.2f", item.getBasePrice()));
        // Display the image assigned to the product in Firebase.
        holder.image.setImageResource(
                imageResourceFor(item.getImageName()));
        FirebaseUser user = FirebaseAccess.auth().getCurrentUser();

        String itemId = item.getItemId();

        boolean realItem = itemId != null && !itemId.isEmpty();

        FavoriteStore store = user == null ? null : new FavoriteStore(holder.itemView.getContext(), user.getUid());

        boolean canSave = realItem && store != null;

        holder.favorite.setEnabled(canSave);

        holder.favorite.setAlpha(canSave && store.contains(itemId) ? 1f : 0.45f);

        holder.favorite.setOnClickListener(canSave ? v -> {

            FirebaseUser current = FirebaseAccess.auth().getCurrentUser();

            if (current == null || !user.getUid().equals(current.getUid())) {
                return;
            }

            boolean saved = store.toggle(itemId);

            holder.favorite.setAlpha(saved ? 1f : 0.45f);

            favoriteChanged.run();

        } : null);

        // Allow ordering only for available products.
        if (realItem && item.isAvailable()) {
            holder.itemView.setAlpha(1f);
            holder.soldOut.setVisibility(View.GONE);
            holder.itemView.setOnClickListener(v -> listener.onClick(item));
            holder.itemView.setClickable(true);
        } else {
            holder.itemView.setAlpha(0.4f);
            holder.soldOut.setVisibility(View.VISIBLE);
            holder.itemView.setOnClickListener(null);
            holder.itemView.setClickable(false);
        }
    }

    /**
     * Retrieves the drawable resource matching the image name
     * assigned to a menu product in Firebase.
     *
     * @param imageName product image name stored in Firebase
     * @return matching drawable resource ID, or the default image
     */
    public static int imageResourceFor(String imageName) {

        // Use Cappuccino as the default image.
        int imageResource = R.drawable.cappuccino;

        // Match the Firebase image name with a local drawable.
        if ("cappuccino".equals(imageName)) {
            imageResource = R.drawable.cappuccino;
        } else if ("green_tea".equals(imageName)) {
            imageResource = R.drawable.green_tea;
        } else if ("iced_coffee".equals(imageName)) {
            imageResource = R.drawable.iced_coffee;
        } else if ("hot_tea".equals(imageName)) {
            imageResource = R.drawable.hot_tea;
        } else if ("croissant".equals(imageName)) {
            imageResource = R.drawable.croissant;
        } else if ("blueberry_muffin".equals(imageName)) {
            imageResource = R.drawable.blueberry_muffin;
        } else if ("mocha".equals(imageName)) {
            imageResource = R.drawable.mocha;
        } else if ("white_mocha".equals(imageName)) {
            imageResource = R.drawable.white_mocha;
        } else if ("breve".equals(imageName)) {
            imageResource = R.drawable.breve;
        } else if ("caramel_macchiato".equals(imageName)) {
            imageResource = R.drawable.caramel_macchiato;
        } else if ("matcha".equals(imageName)) {
            imageResource = R.drawable.matcha;
        } else if ("coffee_cake".equals(imageName)) {
            imageResource = R.drawable.coffee_cake;
        } else if ("danish".equals(imageName)) {
            imageResource = R.drawable.danish;
        } else if ("blueberry_scone".equals(imageName)) {
            imageResource = R.drawable.blueberry_scone;
        } else if ("blueberry_cake_pop".equals(imageName)) {
            imageResource = R.drawable.blueberry_cake_pop;
        } else if ("hawaiian_bagel".equals(imageName)) {
            imageResource = R.drawable.hawaiian_bagel;
        }

        return imageResource;
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    /** ViewHolder class holding references to views for each menu row. */
    static class Holder extends RecyclerView.ViewHolder {
        final TextView name;
        final TextView description;
        final TextView price;
        final TextView soldOut;
        final android.widget.ImageView favorite;
        final android.widget.ImageView image;

        /**
         * Constructs a Holder for the given menu row view.
         *
         * @param view root view of the menu item layout
         */
        Holder(View view) {
            super(view);
            name = view.findViewById(R.id.itemName);
            description = view.findViewById(R.id.itemDescription);
            price = view.findViewById(R.id.itemPrice);
            soldOut = view.findViewById(R.id.itemSoldOut);
            favorite = view.findViewById(R.id.itemFavorite);
            image = view.findViewById(R.id.itemImage);
        }
    }
}
