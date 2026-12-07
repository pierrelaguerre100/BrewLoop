package com.doubleshotdevs.brewloop;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import java.util.List;
import java.util.Locale;

/**
 * Fills the menu list with one row per {@link MenuProduct}. Sold-out items
 * are grayed out and cannot be selected.
 */
public class MenuAdapter extends RecyclerView.Adapter<MenuAdapter.Holder> {

    /** Called when the customer taps an available item. */
    public interface OnItemClick {
        void onClick(MenuProduct item);
    }

    private final List<MenuProduct> items;
    private final OnItemClick listener;

    /**
     * @param items    the items to show
     * @param listener called when an available item is tapped
     */
    public MenuAdapter(List<MenuProduct> items, OnItemClick listener) {
        this.items = items;
        this.listener = listener;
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
        holder.favorite.setAlpha(FavoriteActivity.isFavorite(item.getName()) ? 1f : 0.45f);
        holder.favorite.setOnClickListener(v -> {
            if (FavoriteActivity.isFavorite(item.getName())) {
                FavoriteActivity.removeFavorite(item.getName());
                holder.favorite.setAlpha(0.45f);
            } else {
                FavoriteActivity.addFavorite(item.getName());
                holder.favorite.setAlpha(1f);
            }
        });
        if (item.isAvailable()) {
            holder.itemView.setAlpha(1f);
            holder.soldOut.setVisibility(View.GONE);
            holder.itemView.setOnClickListener(v -> listener.onClick(item));
        } else {
            holder.itemView.setAlpha(0.4f);
            holder.soldOut.setVisibility(View.VISIBLE);
            holder.itemView.setOnClickListener(null);
        }
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    /** Holds the views of one menu row. */
    static class Holder extends RecyclerView.ViewHolder {
        final TextView name;
        final TextView description;
        final TextView price;
        final TextView soldOut;
        final android.widget.ImageView favorite;
        final android.widget.ImageView image;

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
