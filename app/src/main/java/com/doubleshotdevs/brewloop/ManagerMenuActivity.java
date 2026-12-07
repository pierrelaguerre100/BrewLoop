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
 * Lets a manager add, edit, delete, and mark menu items as sold out. Changes
 * are written to the "MenuItems" node in Firebase and appear live on the
 * customer menu.
 */
public class ManagerMenuActivity extends AppCompatActivity {

    private RecyclerView managerMenuList;
    private ManagerMenuAdapter adapter;

    private final List<MenuProduct> products = new ArrayList<>();

    private DatabaseReference menuRef;
    private ValueEventListener menuListener;

    private Button btnAddProduct;
    private Button btnManagerSignOut;

    /** The manager access check in progress, cancelled if the screen closes first. */
    private UserRepository.PendingLoad accessCheck;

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
     * Shows the add/edit dialog.
     *
     * @param existingItem the item to edit, or null to add a new item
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

                        double price;

                        try {
                            price = Double.parseDouble(priceText);

                            if (!Double.isFinite(price) || price < 0) {
                                throw new NumberFormatException();
                            }

                        } catch (NumberFormatException e) {

                            Toast.makeText(
                                    this,
                                    "Please enter a valid price",
                                    Toast.LENGTH_SHORT
                            ).show();

                            return;
                        }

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
