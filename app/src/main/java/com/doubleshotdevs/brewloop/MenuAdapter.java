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
<<<<<<< HEAD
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
=======
 * Displays menu products in a RecyclerView for customers.
 *
 * <p>Each row displays a product's name, description, price, and image.
 * Customers can save available products to their favorites. Products that
 * are sold out or do not have a valid Firebase item ID are displayed as
 * unavailable and cannot be selected.</p>
 */
public class MenuAdapter extends RecyclerView.Adapter<MenuAdapter.Holder> {

    /**
     * Defines the callback for opening a menu product selected by the customer.
     */
    public interface OnItemClick {

        /**
         * Handles a customer selecting a menu product.
         *
         * @param item the selected menu product
>>>>>>> 1232ebc4fc1ec9a3406e6a747c9b85bf71c9880f
         */
        void onClick(MenuProduct item);
    }

    /** List of products displayed by the adapter. */
    private final List<MenuProduct> items;

    /** Callback for opening a selected menu product. */
    private final OnItemClick listener;

    /** Callback for refreshing the favorites list after a favorite is changed. */
    private final Runnable favoriteChanged;

    /**
<<<<<<< HEAD
     * Constructs a MenuAdapter without a favorite change listener.
     *
     * @param items    list of menu products to display
     * @param listener callback for item click events
=======
     * Creates a menu adapter with the provided products and selection callback.
     *
     * <p>This constructor uses an empty callback for favorite changes.</p>
     *
     * @param items the products to display
     * @param listener callback invoked when an available product is selected
>>>>>>> 1232ebc4fc1ec9a3406e6a747c9b85bf71c9880f
     */
    public MenuAdapter(List<MenuProduct> items, OnItemClick listener) {
        this(items, listener, () -> {});
    }

    /**
<<<<<<< HEAD
     * Constructs a MenuAdapter with a favorite change callback.
     *
     * @param items           list of menu products to display
     * @param listener        callback for item click events
     * @param favoriteChanged callback invoked when favorite status changes
=======
     * Creates a menu adapter with product selection and favorite change callbacks.
     *
     * @param items the products to display
     * @param listener callback invoked when an available product is selected
     * @param favoriteChanged callback invoked after a product is added to
     *                        or removed from favorites
>>>>>>> 1232ebc4fc1ec9a3406e6a747c9b85bf71c9880f
     */
    public MenuAdapter(List<MenuProduct> items, OnItemClick listener, Runnable favoriteChanged) {
        this.items = items;
        this.listener = listener;
        this.favoriteChanged = favoriteChanged;
    }

    /**
     * Creates a ViewHolder for a menu product row.
     *
     * @param parent the RecyclerView that will contain the new view
     * @param viewType the type of view to create
     * @return a new Holder containing the inflated menu row layout
     */
    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_menu, parent, false);
        return new Holder(view);
    }

    /**
     * Binds product information and customer interactions to a menu row.
     *
     * <p>Displays the product name, description, price, and image.
     * Configures the favorite button for signed-in customers with valid
     * Firebase product IDs. Products that are sold out or do not have
     * a valid Firebase item ID are displayed as unavailable and cannot
     * be selected.</p>
     *
     * @param holder the ViewHolder containing the views to update
     * @param position the position of the product in the adapter's data list
     */
    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        MenuProduct item = items.get(position);
        holder.name.setText(item.getName());
        holder.description.setText(item.getDescription());
        holder.price.setText(String.format(Locale.US, "$%.2f", item.getBasePrice()));
        String imageName = item.getImageName();

        int imageResource = R.drawable.cappuccino;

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

        holder.image.setImageResource(imageResource);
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
     * Returns the number of products in the adapter's data list.
     *
     * @return the total number of menu products
     */
    @Override
    public int getItemCount() {
        return items.size();
    }

<<<<<<< HEAD
    /** ViewHolder class holding references to views for each menu row. */
=======
    /**
     * Holds references to the views displayed in an individual menu row.
     *
     * <p>RecyclerView reuses these holders to efficiently display menu products
     * while customers scroll through the list.</p>
     */
>>>>>>> 1232ebc4fc1ec9a3406e6a747c9b85bf71c9880f
    static class Holder extends RecyclerView.ViewHolder {

        /** TextView displaying the product name. */
        final TextView name;

        /** TextView displaying the product description. */
        final TextView description;

        /** TextView displaying the product price. */
        final TextView price;

        /** TextView displaying the sold-out status when a product is unavailable. */
        final TextView soldOut;

        /** ImageView used to add or remove the product from favorites. */
        final android.widget.ImageView favorite;

        /** ImageView displaying the product image. */
        final android.widget.ImageView image;

        /**
<<<<<<< HEAD
         * Constructs a Holder for the given menu row view.
         *
         * @param view root view of the menu item layout
=======
         * Initializes the view references for a menu product row.
         *
         * @param view the inflated menu row layout
>>>>>>> 1232ebc4fc1ec9a3406e6a747c9b85bf71c9880f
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
