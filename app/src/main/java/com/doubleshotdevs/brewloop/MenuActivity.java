package com.doubleshotdevs.brewloop;

import android.os.Bundle;
import android.content.Intent;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.tabs.TabLayout;
import com.google.firebase.FirebaseApp;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.ValueEventListener;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Displays the customer menu and allows customers to browse products by category.
 *
 * <p>Menu products are loaded in real time from the Firebase Realtime Database
 * {@code MenuItems} node. Customers can select category tabs to filter products
 * and open individual products to view or customize them.</p>
 *
 * <p>If Firebase is not configured, the activity displays a sample menu instead.</p>
 */
public class MenuActivity extends AppCompatActivity {

    /** Intent extra used to open the menu with the Featured category selected. */
    public static final String EXTRA_OPEN_FEATURED = "open_featured";

    /** Category name representing all featured menu items. */
    private static final String FEATURED_CATEGORY = "Featured";

    /** Category name used for products specifically listed as featured drinks. */
    private static final String FEATURED_DRINKS_CATEGORY = "Featured Drinks";

    /** Complete list of products loaded from Firebase or the preview menu. */
    private final List<MenuProduct> allItems = new ArrayList<>();

    /** Products currently displayed after applying the selected category filter. */
    private final List<MenuProduct> shownItems = new ArrayList<>();

    /** Adapter responsible for displaying menu products in the RecyclerView. */
    private MenuAdapter adapter;

    /** Tab layout containing the available menu categories. */
    private TabLayout tabs;

    /** Image displayed in the selected category header. */
    private ImageView categoryImage;

    /** Title displayed in the selected category header. */
    private TextView categoryTitle;

    /** Subtitle displayed below the selected category title. */
    private TextView categorySubtitle;

    /** Firebase reference to the menu products node. */
    private DatabaseReference menuRef;

    /** Listener used to receive real-time menu updates from Firebase. */
    private ValueEventListener menuListener;

    /** Name of the category currently selected by the customer. */
    private String selectedCategory;

    /** Prevents category selection callbacks while tabs are being rebuilt. */
    private boolean rebuildingTabs = false;

    /**
     * Initializes the customer menu screen, its category navigation, and product list.
     *
     * <p>Checks that a customer is signed in, configures the RecyclerView and
     * category tabs, and listens for menu changes from Firebase. If Firebase
     * is unavailable, a sample menu is displayed.</p>
     *
     * @param savedInstanceState previously saved activity state, or {@code null}
     *                           when the activity is created for the first time
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (Session.requireSignedInUid(this) == null) {
            return;
        }
        setContentView(R.layout.activity_menu);
        if (getIntent().getBooleanExtra(EXTRA_OPEN_FEATURED, false)) {
            selectedCategory = FEATURED_CATEGORY;
        }

        RecyclerView list = findViewById(R.id.menuList);
        list.setLayoutManager(new LinearLayoutManager(this));
        adapter = new MenuAdapter(
                shownItems,
                item -> CustomerNavigation.openProduct(
                        this, item));
        list.setAdapter(adapter);

        tabs = findViewById(R.id.categoryTabs);
        categoryImage = findViewById(R.id.categoryImage);
        categoryTitle = findViewById(R.id.categoryTitle);
        categorySubtitle = findViewById(R.id.categorySubtitle);
        CustomerNavigation.bind(
                this, R.id.customerNavMenu);
        tabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                if (rebuildingTabs) {
                    return;
                }
                selectedCategory = String.valueOf(tab.getText());
                applyFilter();
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) { }

            @Override
            public void onTabReselected(TabLayout.Tab tab) { }
        });

        if (FirebaseApp.getApps(this).isEmpty()) {
            showPreviewMenu();
            return;
        }

        menuRef = FirebaseAccess.node(FirebaseNodes.MENU_ITEMS);
        menuListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                allItems.clear();
                for (DataSnapshot child : snapshot.getChildren()) {
                    MenuProduct item = child.getValue(MenuProduct.class);
                    if (item != null) {
                        item.setItemId(child.getKey());
                        allItems.add(item);
                    }
                }
                rebuildTabs();
                applyFilter();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Toast.makeText(MenuActivity.this, "Could not load menu", Toast.LENGTH_SHORT).show();
            }
        };
        menuRef.addValueEventListener(menuListener);
    }

    /**
     * Refreshes the menu adapter when the activity returns to the foreground.
     *
     * <p>This helps update information such as favorite icons after the customer
     * returns from another screen.</p>
     */
    @Override
    protected void onResume() {
        super.onResume();

        if (adapter != null) {
            adapter.notifyDataSetChanged();
        }
    }

    /**
     * Populates the menu with sample products when Firebase is unavailable.
     *
     * <p>This allows the menu interface to remain usable during preview or
     * development without a Firebase configuration.</p>
     */
    private void showPreviewMenu() {
        allItems.clear();
        allItems.add(new MenuProduct("Espresso", "Coffee", "Bold, rich, and freshly pulled", 3.00, true, true));
        allItems.add(new MenuProduct("Cappuccino", "Coffee", "Espresso with silky steamed milk", 4.00, true, true));
        allItems.add(new MenuProduct("Latte", "Coffee", "Smooth espresso and steamed milk", 4.50, true, true));
        allItems.add(new MenuProduct("Hot Milk", "Milk", "Creamy steamed milk", 2.50, true, true));
        allItems.add(new MenuProduct("Chocolate Milk", "Milk", "Warm chocolate topped with foam", 3.50, true, true));
        allItems.add(new MenuProduct("Matcha Milk", "Milk", "Earthy matcha with steamed milk", 3.50, true, true));
        allItems.add(new MenuProduct("Black Tea", "Tea", "A fragrant classic cup of tea", 3.00, true, false));
        allItems.add(new MenuProduct("Green Tea", "Tea", "Delicate green tea leaves", 3.00, true, false));
        allItems.add(new MenuProduct("Earl Grey Tea", "Tea", "Citrus-forward black tea", 3.50, true, false));
        rebuildTabs();
        applyFilter();
        Toast.makeText(this, "Showing sample menu. Add Firebase configuration to load the live menu.",
                Toast.LENGTH_LONG).show();
    }

    /**
     * Rebuilds the category tabs using the categories found in the current menu.
     *
     * <p>The Featured and Featured Drinks tabs are added separately to avoid
     * duplicate tabs when those categories are also present in Firebase.</p>
     */
    private void rebuildTabs() {
        Set<String> categories = new LinkedHashSet<>();

        for (MenuProduct item : allItems) {
            if (item.getCategory() != null) {
                categories.add(item.getCategory());
            }
        }

        if (!FEATURED_CATEGORY.equals(selectedCategory)
                && !categories.contains(selectedCategory)) {
            selectedCategory = categories.isEmpty()
                    ? FEATURED_CATEGORY
                    : categories.iterator().next();
        }

        rebuildingTabs = true;
        tabs.removeAllTabs();

        tabs.addTab(
                tabs.newTab().setText(FEATURED_CATEGORY),
                FEATURED_CATEGORY.equals(selectedCategory)
        );
        tabs.addTab(
                tabs.newTab().setText(FEATURED_DRINKS_CATEGORY),
                FEATURED_DRINKS_CATEGORY.equals(selectedCategory)
        );

        for (String category : categories) {
            if (FEATURED_CATEGORY.equalsIgnoreCase(category)
                    || FEATURED_DRINKS_CATEGORY.equalsIgnoreCase(category)) {
                continue;
            }

            TabLayout.Tab tab = tabs.newTab().setText(category);
            tabs.addTab(tab, category.equals(selectedCategory));
        }

        rebuildingTabs = false;
    }

    /**
     * Filters the menu products according to the currently selected category.
     *
     * <p>The Featured category displays all products, while Featured Drinks
     * displays only products assigned to that category. Other tabs display
     * products matching their category name.</p>
     */
    private void applyFilter() {
        shownItems.clear();

        if (FEATURED_CATEGORY.equals(selectedCategory)) {
            shownItems.addAll(allItems);

        } else if (FEATURED_DRINKS_CATEGORY.equals(selectedCategory)) {
            for (MenuProduct item : allItems) {
                if (FEATURED_DRINKS_CATEGORY.equals(item.getCategory())) {
                    shownItems.add(item);
                }
            }

        } else {
            for (MenuProduct item : allItems) {
                if (selectedCategory != null
                        && selectedCategory.equals(item.getCategory())) {
                    shownItems.add(item);
                }
            }
        }

        updateCategoryHeader();
        adapter.notifyDataSetChanged();
    }

    /**
     * Updates the category header title, subtitle, and image.
     *
     * <p>The displayed image is selected according to the category name.
     * Milk categories use the milk image, tea categories use the tea image,
     * and all other categories use the coffee image.</p>
     */
    private void updateCategoryHeader() {
        String category = selectedCategory == null ? "Hot Drinks" : selectedCategory;
        String normalized = category.toLowerCase(Locale.US);
        categoryTitle.setText(category.toUpperCase(Locale.US));
        categorySubtitle.setText("Freshly prepared just for you");
        if (normalized.contains("milk")) {
            categoryImage.setImageResource(R.drawable.menu_category_milk);
        } else if (normalized.contains("tea")) {
            categoryImage.setImageResource(R.drawable.menu_category_tea);
        } else {
            categoryImage.setImageResource(R.drawable.menu_category_coffee);
        }
    }

    /**
     * Removes the Firebase menu listener when the activity is destroyed.
     *
     * <p>Removing the listener prevents unnecessary database callbacks after
     * the customer leaves the menu screen.</p>
     */
    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (menuRef != null && menuListener != null) {
            menuRef.removeEventListener(menuListener);
        }
    }
}