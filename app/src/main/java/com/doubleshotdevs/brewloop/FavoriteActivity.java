package com.doubleshotdevs.brewloop;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class FavoriteActivity extends AppCompatActivity {
    private static final Set<String> FAVORITES = new LinkedHashSet<>();

    static {
        FAVORITES.add("Cappuccino");
        FAVORITES.add("Green Tea");
        FAVORITES.add("Hot Chocolate");
    }

    public static void addFavorite(String name) {
        FAVORITES.add(name);
    }

    public static void removeFavorite(String name) {
        FAVORITES.remove(name);
    }

    public static boolean isFavorite(String name) {
        return FAVORITES.contains(name);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_favorite);

        RecyclerView list = findViewById(R.id.favoriteList);
        list.setLayoutManager(new LinearLayoutManager(this));

        View empty = findViewById(R.id.favoriteEmpty);
        List<MenuProduct> items = new ArrayList<>();
        for (String name : FAVORITES) {
            double price = name.contains("Tea") ? 3.50 :
                    name.contains("Chocolate") ? 4.80 : 4.60;
            items.add(new MenuProduct(name, "Favorites", "Saved BrewLoop favorite", price, true, true));
        }
        empty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);

        MenuAdapter adapter = new MenuAdapter(items, item -> {
            Intent intent = new Intent(this, CustomizationActivity.class);
            intent.putExtra(CustomizationActivity.EXTRA_ITEM_NAME, item.getName());
            intent.putExtra(CustomizationActivity.EXTRA_ITEM_CATEGORY, item.getCategory());
            intent.putExtra(CustomizationActivity.EXTRA_ITEM_PRICE, item.getBasePrice());
            intent.putExtra(CustomizationActivity.EXTRA_IS_CUSTOMIZABLE, item.isCustomizable());
            startActivity(intent);
        });
        list.setAdapter(adapter);

        findViewById(R.id.favoriteNavHome).setOnClickListener(v -> startActivity(new Intent(this, HomeActivity.class)));
        findViewById(R.id.favoriteNavMenu).setOnClickListener(v -> startActivity(new Intent(this, MenuActivity.class)));
        findViewById(R.id.favoriteNavCart).setOnClickListener(v -> startActivity(new Intent(this, CheckoutActivity.class)));
    }
}
