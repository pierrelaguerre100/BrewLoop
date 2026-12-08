package com.doubleshotdevs.brewloop;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.ValueEventListener;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Displays saved favorite menu items for the signed-in customer using real-time Firebase menu data.
 */
public class FavoriteActivity extends AppCompatActivity {
    private final List<MenuProduct> items = new ArrayList<>();
    private MenuAdapter adapter;
    private TextView empty;
    private FavoriteStore favorites;
    private DatabaseReference menuRef;
    private ValueEventListener menuListener;
    private String customerId;
    private DataSnapshot latestMenu;

    /**
     * Initializes the Favorites screen, session, RecyclerView, and adapter.
     *
     * @param savedInstanceState saved instance state bundle
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        customerId = Session.requireSignedInUid(this);
        if (customerId == null) return;
        favorites = new FavoriteStore(this, customerId);
        setContentView(R.layout.activity_favorite);
        CustomerNavigation.bind(this, R.id.customerNavFavorites);
        RecyclerView list = findViewById(R.id.favoriteList);
        list.setLayoutManager(new LinearLayoutManager(this));
        empty = findViewById(R.id.favoriteEmpty);
        adapter = new MenuAdapter(items,
                item -> CustomerNavigation.openProduct(this, item),
                this::renderFavorites);
        list.setAdapter(adapter);
        menuRef = FirebaseAccess.node(FirebaseNodes.MENU_ITEMS);
    }

    /**
     * Starts listening for current Firebase menu data to render favorites.
     */
    @Override
    protected void onStart() {
        super.onStart();
        if (menuRef == null || !customerId.equals(Session.requireSignedInUid(this))) return;
        empty.setText("Loading favorites...");
        empty.setVisibility(View.VISIBLE);
        menuListener = new ValueEventListener() {
            @Override public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (menuListener != this) return;
                latestMenu = snapshot;
                renderFavorites();
            }
            @Override public void onCancelled(@NonNull DatabaseError error) {
                if (menuListener != this) return;
                latestMenu = null;
                items.clear();
                adapter.notifyDataSetChanged();
                empty.setText("Unable to load favorites. Please try again.");
                empty.setVisibility(View.VISIBLE);
            }
        };
        menuRef.addValueEventListener(menuListener);
    }

    /**
     * Displays only menu items whose Firebase IDs are saved in the customer's favorites.
     */
    private void renderFavorites() {
        items.clear();
        Set<String> ids = favorites.getIds();
        if (latestMenu != null) {
            for (DataSnapshot child : latestMenu.getChildren()) {
                if (!ids.contains(child.getKey())) continue;
                MenuProduct item = child.getValue(MenuProduct.class);
                if (item != null) {
                    item.setItemId(child.getKey());
                    items.add(item);
                }
            }
        }
        adapter.notifyDataSetChanged();
        empty.setText("Tap a heart from the menu to save an item.");
        empty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
    }

    /** Removes Firebase menu listeners when the activity stops. */
    @Override
    protected void onStop() {
        if (menuRef != null && menuListener != null) menuRef.removeEventListener(menuListener);
        menuListener = null;
        latestMenu = null;
        items.clear();
        if (adapter != null) adapter.notifyDataSetChanged();
        super.onStop();
    }
}
