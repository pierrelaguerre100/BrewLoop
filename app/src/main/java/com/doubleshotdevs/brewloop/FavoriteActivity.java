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
 * Displays the signed-in customer's favorite menu products.
 * Favorite IDs are stored locally, while product details are
 * retrieved from Firebase to keep prices, images, and
 * availability up to date.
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
     * Initializes the Favorites screen, sets up the RecyclerView,
     * and prepares the Firebase database reference.
     *
     * @param savedInstanceState previously saved activity state, if available
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Verify that a customer is signed in.
        customerId = Session.requireSignedInUid(this);
        if (customerId == null) return;
        // Load favorites belonging to the current customer.
        favorites = new FavoriteStore(this, customerId);
        // Load the Favorites layout.
        setContentView(R.layout.activity_favorite);
        // Connect the shared bottom navigation.
        CustomerNavigation.bind(this, R.id.customerNavFavorites);
        // Set up a vertical RecyclerView.
        RecyclerView list = findViewById(R.id.favoriteList);
        list.setLayoutManager(new LinearLayoutManager(this));
        // Connect the TextView used to display messages.
        empty = findViewById(R.id.favoriteEmpty);
        // Reuse MenuAdapter to display actual menu products.
        // Open customization when a product is selected.
        // Refresh favorites when a heart button is tapped.
        adapter = new MenuAdapter(items,
                item -> CustomerNavigation.openProduct(this, item),
                this::renderFavorites);
        list.setAdapter(adapter);
        // Reference the MenuItems node in Firebase.
        menuRef = FirebaseAccess.node(FirebaseNodes.MENU_ITEMS);
    }

    /**
     * Starts listening for Firebase menu updates when the
     * Favorites screen becomes visible.
     *
     * Verifies that the same customer is still signed in
     * before retrieving product information.
     */
    @Override
    protected void onStart() {
        super.onStart();
        // Stop if initialization failed or the account changed.
        if (menuRef == null || !customerId.equals(Session.requireSignedInUid(this))) return;
        // Display a loading message while retrieving menu data.
        empty.setText("Loading favorites...");
        empty.setVisibility(View.VISIBLE);
        // Listen for changes to menu products in Firebase.
        menuListener = new ValueEventListener() {
            /**
             * Receives updated menu data from Firebase
             * and refreshes the Favorites list.
             *
             * @param snapshot current Firebase menu data
             */
            @Override public void onDataChange(@NonNull DataSnapshot snapshot) {
                // Ignore callbacks from an inactive listener.
                if (menuListener != this) return;
                // Save the latest menu information.
                latestMenu = snapshot;
                // Refresh the displayed favorite products.
                renderFavorites();
            }
            /**
             * Handles Firebase read errors by clearing the
             * displayed products and showing an error message.
             *
             * @param error reason Firebase cancelled the read
             */
            @Override public void onCancelled(@NonNull DatabaseError error) {
                // Ignore callbacks from an inactive listener.
                if (menuListener != this) return;
                // Clear outdated menu data.
                latestMenu = null;
                items.clear();
                // Refresh the RecyclerView.
                adapter.notifyDataSetChanged();
                // Inform the customer that loading failed.
                empty.setText("Unable to load favorites. Please try again.");
                empty.setVisibility(View.VISIBLE);
            }
        };
        // Register the listener to receive live menu updates.
        menuRef.addValueEventListener(menuListener);
    }

    /**
     * Displays only menu products whose Firebase item IDs
     * are saved in the current customer's Favorites.
     *
     * Uses actual Firebase product information instead of
     * creating products with hardcoded values.
     */
    private void renderFavorites() {
        // Clear the previous list before rebuilding it.
        items.clear();
        // Retrieve the customer's saved favorite item IDs.
        Set<String> ids = favorites.getIds();
        // Make sure Firebase menu data is available.
        if (latestMenu != null) {
            // Loop through all menu products in Firebase.
            for (DataSnapshot child : latestMenu.getChildren()) {
                // Skip products that are not saved as favorites.
                if (!ids.contains(child.getKey())) continue;
                // Convert Firebase data into a MenuProduct object.
                MenuProduct item = child.getValue(MenuProduct.class);
                if (item != null) {
                    // Preserve the original Firebase item ID.
                    item.setItemId(child.getKey());
                    // Keep sold-out favorites visible.
                    // MenuAdapter prevents customers from ordering them.
                    items.add(item);
                }
            }
        }
        // Refresh the RecyclerView with the updated list.
        adapter.notifyDataSetChanged();
        // Prepare a message for an empty Favorites list.
        empty.setText("Tap a heart from the menu to save an item.");
        // Display the message only when there are no favorites.
        empty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
    }

    /**
     * Removes the Firebase listener when the Favorites screen is no longer visible.
     *
     * Clears temporary display data to prevent unnecessary
     * updates while preserving the customer's saved favorites.
     */
    @Override
    protected void onStop() {
        // Remove the Firebase listener.
        if (menuRef != null && menuListener != null) menuRef.removeEventListener(menuListener);
        // Clear temporary Firebase references.
        menuListener = null;
        latestMenu = null;
        // Clear displayed products, not saved favorite IDs.
        items.clear();
        // Refresh the adapter if it was initialized.
        if (adapter != null) adapter.notifyDataSetChanged();
        super.onStop();
    }
}
