package com.doubleshotdevs.brewloop;

import android.os.Bundle;
import android.graphics.Color;
import android.text.InputType;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;
import android.widget.ArrayAdapter;
import android.widget.Spinner;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.List;
/**
 * Provides managers with tools to maintain the BrewLoop menu.
 *
 * <p>Managers can add new products, edit existing product information,
 * and change product availability. Menu information is stored in the
 * Firebase Realtime Database under the {@code MenuItems} node, allowing
 * changes to appear on the customer menu.</p>
 *
 * <p>Access is restricted to authenticated users with the manager role.
 * Firebase database rules provide additional protection for database writes.
 */
public class ManagerMenuActivity extends AppCompatActivity {
    /** RecyclerView displaying the menu products available for management. */
    private RecyclerView managerMenuList;
    /** Adapter responsible for displaying and handling manager menu actions. */
    private ManagerMenuAdapter adapter;
    /** List containing the menu products retrieved from Firebase. */
    private final List<MenuProduct> products = new ArrayList<>();
    /** Firebase reference to the menu products database node. */
    private DatabaseReference menuRef;
    /** Listener that receives real-time updates to the menu products. */
    private ValueEventListener menuListener;
    /** Button used to open the dialog for adding a new product. */
    private Button btnAddProduct;
    /** Button used by the manager to sign out of the application. */
    private Button btnManagerSignOut;

    /**
     * Tracks the manager access verification request.
     * The request is cancelled if the activity closes before verification finishes.
     */
    private UserRepository.PendingLoad accessCheck;
    /**
     * Initializes the manager menu screen and configures its controls.
     *
     * <p>Sets up the product list, sign-out button, and product management
     * callbacks. Verifies that the current user has manager access before
     * enabling menu management and loading products from Firebase.</p>
     *
     * @param savedInstanceState previously saved activity state, or
     *                           {@code null} when created for the first time
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_manager_menu);

        managerMenuList = findViewById(R.id.managerMenuList);
        btnAddProduct = findViewById(R.id.btnAddProduct);
        btnManagerSignOut = findViewById(R.id.btnManagerSignOut);

        btnManagerSignOut.setOnClickListener(v ->
                Session.signOut(this));

        managerMenuList.setLayoutManager(
                new LinearLayoutManager(this));

        adapter = new ManagerMenuAdapter(products,
                new ManagerMenuAdapter.ManagerItemClick() {

                    @Override
                    public void onEdit(MenuProduct item) {
                        showProductDialog(item);
                    }

                    @Override
                    public void onDelete(MenuProduct item) {
                        toggleProductAvailability(item);
                    }
                });

        managerMenuList.setAdapter(adapter);

        // Use the configured database so the emulator build never reaches the shared project.
        menuRef = FirebaseAccess.node(FirebaseNodes.MENU_ITEMS);

        btnAddProduct.setOnClickListener(v ->
                showProductDialog(null));

        // Only a signed-in manager, checked against the stored profile, may manage the menu.
        // The database rules enforce the same restriction on every write.
        btnAddProduct.setEnabled(false);
        accessCheck = Session.requireAccess(this, Session.Access.MANAGER, profile -> {
            accessCheck = null;
            btnAddProduct.setEnabled(true);
            loadProducts();
        });
    }
    /**
     * Loads menu products from Firebase and listens for database updates.
     *
     * <p>Each product is converted into a {@link MenuProduct} object and
     * assigned its Firebase database key as its item ID. The adapter is
     * refreshed whenever the menu data changes.</p>
     */
    private void loadProducts() {

        menuListener = new ValueEventListener() {

            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {

                products.clear();

                for (DataSnapshot child : snapshot.getChildren()) {

                    MenuProduct item =
                            child.getValue(MenuProduct.class);

                    if (item != null) {
                        item.setItemId(child.getKey());
                        products.add(item);
                    }
                }

                adapter.notifyDataSetChanged();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {

                Toast.makeText(
                        ManagerMenuActivity.this,
                        "Could not load menu: " + error.getMessage(),
                        Toast.LENGTH_LONG
                ).show();
            }
        };

        menuRef.addValueEventListener(menuListener);
    }
    /**
     * Displays a dialog for creating a new product or editing an existing one.
     *
     * <p>The dialog collects the product name, category, description, price,
     * image, availability, and customization status. When editing an existing
     * product, its customization options, customization prices, and remote
     * image URL are preserved.</p>
     *
     * <p>Validates the required fields and price before saving the product
     * to Firebase. The price must be at least $0.01 and is saved in whole
     * cents; see {@link MenuPriceInput}.</p>
     *
     * @param existingItem the product being edited, or {@code null} when
     *                     creating a new product
     */
    private void showProductDialog(MenuProduct existingItem) {

        boolean isEditing = existingItem != null;

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(40, 20, 40, 10);

        EditText nameInput = createInput("Product Name");

        EditText categoryInput = createInput("Category");

        EditText descriptionInput =
                createInput("Description");

        descriptionInput.setMinLines(2);
        descriptionInput.setGravity(
                android.view.Gravity.TOP);

        EditText priceInput = createInput("Price");
        Spinner imageSpinner = new Spinner(this);

        String[] imageNames = {
                "Cappuccino",
                "Green Tea",
                "Iced Coffee",
                "Hot Tea",
                "Croissant",
                "Blueberry Muffin",
                "Mocha",
                "White Mocha",
                "Breve",
                "Caramel Macchiato",
                "Matcha",
                "Coffee Cake",
                "Danish",
                "Blueberry Scone",
                "Blueberry Cake Pop",
                "Hawaiian Bagel"
        };

        String[] imageValues = {
                "cappuccino",
                "green_tea",
                "iced_coffee",
                "hot_tea",
                "croissant",
                "blueberry_muffin",
                "mocha",
                "white_mocha",
                "breve",
                "caramel_macchiato",
                "matcha",
                "coffee_cake",
                "danish",
                "blueberry_scone",
                "blueberry_cake_pop",
                "hawaiian_bagel"
        };

        ArrayAdapter<String> imageAdapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                imageNames
        );

        imageAdapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );

        imageSpinner.setAdapter(imageAdapter);

        priceInput.setInputType(
                InputType.TYPE_CLASS_NUMBER |
                        InputType.TYPE_NUMBER_FLAG_DECIMAL
        );

        CheckBox availableCheck =
                new CheckBox(this);

        availableCheck.setText("Available");

        CheckBox customizableCheck =
                new CheckBox(this);

        customizableCheck.setText("Customizable");

        layout.addView(nameInput);
        layout.addView(categoryInput);
        layout.addView(descriptionInput);
        layout.addView(priceInput);
        layout.addView(imageSpinner);
        layout.addView(availableCheck);
        layout.addView(customizableCheck);

        if (isEditing) {

            nameInput.setText(existingItem.getName());
            categoryInput.setText(existingItem.getCategory());
            descriptionInput.setText(
                    existingItem.getDescription());

            priceInput.setText(
                    String.valueOf(existingItem.getBasePrice()));

            availableCheck.setChecked(
                    existingItem.isAvailable());

            customizableCheck.setChecked(
                    existingItem.isCustomizable());
            String currentImage = existingItem.getImageName();

            if (currentImage != null) {
                for (int i = 0; i < imageValues.length; i++) {
                    if (imageValues[i].equals(currentImage)) {
                        imageSpinner.setSelection(i);
                        break;
                    }
                }
            }

        } else {

            availableCheck.setChecked(true);
        }

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(isEditing ?
                        "Edit Product" : "Add New Product")
                .setView(layout)
                .setNegativeButton("Cancel", null)
                .setPositiveButton(
                        isEditing ? "Save Changes" : "Add",
                        null)
                .create();

        dialog.setOnShowListener(d -> {

            dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                    .setOnClickListener(v -> {

                        String name = nameInput.getText()
                                .toString().trim();

                        String category = categoryInput.getText()
                                .toString().trim();

                        String description = descriptionInput.getText()
                                .toString().trim();

                        String priceText = priceInput.getText()
                                .toString().trim();

                        if (name.isEmpty() ||
                                category.isEmpty() ||
                                description.isEmpty() ||
                                priceText.isEmpty()) {

                            Toast.makeText(
                                    this,
                                    "Please fill in all fields",
                                    Toast.LENGTH_SHORT
                            ).show();

                            return;
                        }

                        // Refuse text that is not a number, and prices below one cent,
                        // which checkout and the order rules would reject. An accepted
                        // price is saved rounded to whole cents.
                        long priceCents = MenuPriceInput.parseCents(priceText);

                        if (priceCents == MenuPriceInput.INVALID) {

                            Toast.makeText(
                                    this,
                                    MenuPriceInput.ERROR_MESSAGE,
                                    Toast.LENGTH_SHORT
                            ).show();

                            return;
                        }

                        double price = OrderValidator.toDollars(priceCents);

                        MenuProduct item = new MenuProduct(
                                name,
                                category,
                                description,
                                price,
                                availableCheck.isChecked(),
                                customizableCheck.isChecked()
                        );
                        String selectedImage = imageValues[
                                imageSpinner.getSelectedItemPosition()
                                ];

                        item.setImageName(selectedImage);

                        if (isEditing) {

                            item.setItemId(existingItem.getItemId());

                            // Preserve existing customization options.
                            item.setCustomizationOptions(
                                    existingItem.getCustomizationOptions()
                            );
                            // Preserve existing customization prices.
                            item.setCustomizationPrices(
                                    existingItem.getCustomizationPrices()
                            );

                            // Preserve any existing remote image URL.
                            item.setImageUrl(existingItem.getImageUrl());

                            updateProduct(item);

                        } else {

                            addProduct(item);
                        }

                        dialog.dismiss();
                    });
        });

        dialog.show();
    }
    /**
     * Creates an EditText field with the specified hint and default styling.
     *
     * @param hint the placeholder text displayed in the input field
     * @return a configured EditText ready to be added to the dialog layout
     */
    private EditText createInput(String hint) {

        EditText input = new EditText(this);

        input.setHint(hint);
        input.setTextColor(Color.BLACK);
        input.setLayoutParams(
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                )
        );

        return input;
    }
    /**
     * Adds a new product to the Firebase menu database.
     *
     * <p>A new Firebase database key is generated for the product.
     * Displays a confirmation message when the operation succeeds
     * or an error message when it fails.</p>
     *
     * @param item the new menu product to save
     */
    private void addProduct(MenuProduct item) {

        DatabaseReference newItemRef = menuRef.push();

        newItemRef.setValue(item)
                .addOnSuccessListener(unused ->

                        Toast.makeText(
                                this,
                                "Product added successfully",
                                Toast.LENGTH_SHORT
                        ).show()
                )
                .addOnFailureListener(e ->

                        Toast.makeText(
                                this,
                                "Could not add product: " +
                                        e.getMessage(),
                                Toast.LENGTH_LONG
                        ).show()
                );
    }
    /**
     * Updates an existing product in the Firebase menu database.
     *
     * <p>The product is identified by its Firebase item ID. If the ID
     * is missing, the update is skipped.</p>
     *
     * @param item the updated menu product containing its existing item ID
     */
    private void updateProduct(MenuProduct item) {

        if (item.getItemId() == null) {
            return;
        }

        menuRef.child(item.getItemId())
                .setValue(item)
                .addOnSuccessListener(unused ->

                        Toast.makeText(
                                this,
                                "Product updated successfully",
                                Toast.LENGTH_SHORT
                        ).show()
                )
                .addOnFailureListener(e ->

                        Toast.makeText(
                                this,
                                "Could not update product: " +
                                        e.getMessage(),
                                Toast.LENGTH_LONG
                        ).show()
                );
    }
    /**
     * Changes a product's availability between available and sold out.
     *
     * <p>Displays a confirmation dialog before updating the product's
     * {@code isAvailable} field in Firebase. The product remains in the
     * database and can be made available again later.</p>
     *
     * @param item the menu product whose availability will be changed
     */
    private void toggleProductAvailability(MenuProduct item) {

        boolean makeAvailable = !item.isAvailable();

        String action = makeAvailable
                ? "mark " + item.getName() + " as available?"
                : "mark " + item.getName() + " as sold out?";

        new AlertDialog.Builder(this)
                .setTitle(makeAvailable
                        ? "Mark Product Available"
                        : "Mark Product Sold Out")
                .setMessage("Are you sure you want to " + action)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Confirm", (dialog, which) -> {

                    if (item.getItemId() == null) {
                        return;
                    }

                    menuRef.child(item.getItemId())
                            .child("isAvailable")
                            .setValue(makeAvailable)
                            .addOnSuccessListener(unused ->
                                    Toast.makeText(
                                            this,
                                            makeAvailable
                                                    ? "Product marked as available"
                                                    : "Product marked as sold out",
                                            Toast.LENGTH_SHORT
                                    ).show()
                            )
                            .addOnFailureListener(e ->
                                    Toast.makeText(
                                            this,
                                            "Could not update product: "
                                                    + e.getMessage(),
                                            Toast.LENGTH_LONG
                                    ).show()
                            );
                })
                .show();
    }

    /**
     * Cleans up pending access checks and Firebase listeners when the
     * activity is destroyed.
     *
     * <p>Cancels any unfinished manager access verification and removes
     * the menu database listener to prevent unnecessary callbacks.</p>
     */
    @Override
    protected void onDestroy() {
        super.onDestroy();

        if (accessCheck != null) {
            accessCheck.cancel();
            accessCheck = null;
        }
        if (menuRef != null && menuListener != null) {
            menuRef.removeEventListener(menuListener);
        }
    }
}
