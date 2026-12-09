package com.doubleshotdevs.brewloop;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;

import java.util.List;
import java.util.Locale;

/**
 * Displays menu products in the manager's menu list.
 *
 * <p>Each row displays a product's image, name, price, and current
 * status. Managers can edit product information, change product
 * availability, and archive or restore products.</p>
 *
 * <p>Product images are loaded from local drawable resources when
 * available. Otherwise, Glide loads the image from its remote URL.</p>
 */
public class ManagerMenuAdapter
        extends RecyclerView.Adapter<ManagerMenuAdapter.Holder> {

    /**
     * Defines callbacks for actions performed on manager menu products.
     */
    public interface ManagerItemClick {

        /**
         * Called when the manager selects a product for editing.
         *
         * @param item the product selected for editing
         */
        void onEdit(MenuProduct item);

        /**
         * Called when the manager changes a product's availability.
         *
         * @param item the product whose availability will be changed
         */
        void onToggleAvailability(MenuProduct item);

        /**
         * Called when the manager archives or restores a product.
         *
         * @param item the product selected for archiving or restoration
         */
        void onArchive(MenuProduct item);
    }

    /** Menu products displayed by this adapter. */
    private final List<MenuProduct> items;

    /** Listener that handles actions performed on individual products. */
    private final ManagerItemClick listener;

    /**
     * Creates the manager menu adapter.
     *
     * @param items the list of menu products to display
     * @param listener callback handler for manager product actions
     */
    public ManagerMenuAdapter(
            List<MenuProduct> items,
            ManagerItemClick listener) {
        this.items = items;
        this.listener = listener;
    }

    /**
     * Creates a ViewHolder for a manager menu row.
     *
     * @param parent the parent ViewGroup containing the row
     * @param viewType the type of view to create
     * @return a new Holder containing the manager menu row views
     */
    @NonNull
    @Override
    public Holder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType) {

        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_manager_menu, parent, false);

        return new Holder(view);
    }

    /**
     * Binds a menu product's information and actions to a row.
     *
     * <p>Displays the product image, name, price, and status.
     * Configures separate buttons for editing, changing availability,
     * and archiving or restoring the product.</p>
     *
     * @param holder the ViewHolder whose views will be updated
     * @param position the position of the product in the adapter list
     */
    @Override
    public void onBindViewHolder(
            @NonNull Holder holder,
            int position) {

        MenuProduct item = items.get(position);

        String imageUrl = item.getImageUrl();
        String imageName = item.getImageName();

        int imageResource = 0;

        // Match the product image name to an available local drawable.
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

        // Prefer a local drawable when a matching resource exists.
        if (imageResource != 0) {
            Glide.with(holder.image).clear(holder.image);
            holder.image.setImageResource(imageResource);

            // Otherwise, load the product image from its remote URL.
        } else if (imageUrl != null && !imageUrl.trim().isEmpty()) {
            Glide.with(holder.image)
                    .load(imageUrl)
                    .centerCrop()
                    .into(holder.image);

            // Use a default image when no image is available.
        } else {
            Glide.with(holder.image).clear(holder.image);
            holder.image.setImageResource(R.drawable.cappuccino);
        }

        // Display the product name and formatted price.
        holder.name.setText(item.getName());
        holder.description.setText(item.getDescription());

        holder.price.setText(
                String.format(
                        Locale.US,
                        "$%.2f",
                        item.getBasePrice()
                )
        );

        // Display archive status separately from availability.
        if (item.isArchived()) {
            holder.availability.setText("Archived");
            holder.availability.setTextColor(Color.GRAY);

        } else if (item.isAvailable()) {
            holder.availability.setText("Available");
            holder.availability.setTextColor(Color.rgb(46, 125, 50));

        } else {
            holder.availability.setText("Sold Out");
            holder.availability.setTextColor(Color.RED);
        }

        // Open the product editing dialog.
        holder.editButton.setOnClickListener(v ->
                listener.onEdit(item));

        // Keep product availability independent of archive status.
        holder.availabilityButton.setText(
                item.isAvailable() ? "Mark Sold Out" : "Mark Available"
        );

        holder.availabilityButton.setOnClickListener(v ->
                listener.onToggleAvailability(item));

        // Allow archived products to be restored.
        holder.archiveButton.setText(
                item.isArchived() ? "Restore" : "Delete"
        );

        holder.archiveButton.setOnClickListener(v ->
                listener.onArchive(item));
    }

    /**
     * Returns the number of menu products displayed by this adapter.
     *
     * @return the total number of products in the adapter list
     */
    @Override
    public int getItemCount() {
        return items.size();
    }

    /**
     * Holds references to the views used to display one manager menu row.
     *
     * <p>Includes the product image, name, description, price,
     * availability status, and manager action buttons.</p>
     */
    static class Holder extends RecyclerView.ViewHolder {

        /** Product name. */
        TextView name;

        /** Product description. */
        TextView description;

        /** Product price. */
        TextView price;

        /** Current product availability or archive status. */
        TextView availability;

        /** Button used to edit the product. */
        Button editButton;

        /** Button used to change product availability. */
        Button availabilityButton;

        /** Button used to archive or restore the product. */
        Button archiveButton;

        /** Product image displayed in the manager menu row. */
        ImageView image;

        /**
         * Initializes the views belonging to a manager menu row.
         *
         * @param view the inflated layout for the menu row
         */
        Holder(View view) {
            super(view);

            image = view.findViewById(R.id.managerItemImage);
            name = view.findViewById(R.id.managerItemName);
            description = view.findViewById(R.id.managerItemDescription);
            price = view.findViewById(R.id.managerItemPrice);
            availability = view.findViewById(R.id.managerItemAvailability);

            editButton = view.findViewById(R.id.btnEditProduct);
            availabilityButton = view.findViewById(R.id.btnAvailability);
            archiveButton = view.findViewById(R.id.btnDeleteProduct);
        }
    }
}
