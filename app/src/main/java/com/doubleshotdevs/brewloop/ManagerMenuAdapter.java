package com.doubleshotdevs.brewloop;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import android.widget.ImageView;
import com.bumptech.glide.Glide;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;
import java.util.Locale;

/**
 * Shows one row per {@link MenuProduct} for the manager, with its availability
 * and Edit and Delete buttons.
 */
public class ManagerMenuAdapter extends RecyclerView.Adapter<ManagerMenuAdapter.Holder> {

    /**
     * Called when the manager taps Edit or Delete on a row.
     */
    public interface ManagerItemClick {
        /**
         * @param item the product to edit
         */
        void onEdit(MenuProduct item);

        /**
         * @param item the product to delete
         */
        void onDelete(MenuProduct item);
    }

    private final List<MenuProduct> items;
    private final ManagerItemClick listener;

    /**
     * Creates the adapter.
     *
     * @param items    the products to show
     * @param listener called when the manager taps Edit or Delete
     */
    public ManagerMenuAdapter(List<MenuProduct> items, ManagerItemClick listener) {
        this.items = items;
        this.listener = listener;
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_manager_menu, parent, false);

        return new Holder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        MenuProduct item = items.get(position);
        String imageUrl = item.getImageUrl();
        String imageName = item.getImageName();

        int imageResource = 0;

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

        if (imageResource != 0) {
            Glide.with(holder.image).clear(holder.image);
            holder.image.setImageResource(imageResource);

        } else if (imageUrl != null && !imageUrl.trim().isEmpty()) {
            Glide.with(holder.image)
                    .load(imageUrl)
                    .centerCrop()
                    .into(holder.image);

        } else {
            Glide.with(holder.image).clear(holder.image);
            holder.image.setImageResource(R.drawable.cappuccino);
        }

        holder.name.setText(item.getName());
        holder.price.setText(
                String.format(Locale.US, "$%.2f", item.getBasePrice())
        );

        if (item.isAvailable()) {
            holder.availability.setText("Available");
            holder.availability.setTextColor(Color.rgb(46, 125, 50));
        } else {
            holder.availability.setText("Sold Out");
            holder.availability.setTextColor(Color.RED);
        }

        holder.editButton.setOnClickListener(v ->
                listener.onEdit(item));

        holder.deleteButton.setText(
                item.isAvailable() ? "Mark Sold Out" : "Mark Available"
        );

        holder.deleteButton.setOnClickListener(v ->
                listener.onDelete(item));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    /**
     * Holds the views of one manager menu row.
     */
    static class Holder extends RecyclerView.ViewHolder {

        TextView name;
        TextView description;
        TextView price;
        TextView availability;
        Button editButton;
        Button deleteButton;
        ImageView image;

        Holder(View view) {
            super(view);

            image = view.findViewById(R.id.managerItemImage);
            name = view.findViewById(R.id.managerItemName);
            description = view.findViewById(R.id.managerItemDescription);
            price = view.findViewById(R.id.managerItemPrice);
            availability = view.findViewById(R.id.managerItemAvailability);

            editButton = view.findViewById(R.id.btnEditProduct);
            deleteButton = view.findViewById(R.id.btnDeleteProduct);
        }
    }
}
