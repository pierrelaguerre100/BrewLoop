package com.doubleshotdevs.brewloop;

import com.google.firebase.database.Exclude;
import com.google.firebase.database.PropertyName;
import java.util.List;
import java.util.Map;

/**
 * Represents a menu item available in the coffee shop, mapped to the "MenuItems" node in Firebase.
 * Stores product details such as name, category, price, availability, and customization options.
 */
public class MenuProduct {
    private String imageUrl;
    private String imageName;
    private String itemId;
    private String name;
    private String category;
    private String description;
    private double basePrice;
    private boolean available = true;
    /** Indicates whether the product has been archived by a manager. */
    private boolean archived = false;

    /** Indicates whether customers can customize the product. */
    private boolean customizable;

    /** Optional item-specific option keys such as size, milk, and shots. */
    private List<String> customizationOptions;
    private Map<String, Double> customizationPrices;

    /** Required empty constructor by Firebase for deserialization. */
    public MenuProduct() { }

    /**
     * Creates a menu product with specified attributes.
     *
     * @param name         display name of the product
     * @param category     category of the product (e.g., "Hot Coffee")
     * @param description short description of the product
     * @param basePrice    base price of the item before customizations
     * @param available    true if the item is available for order, false if sold out
     * @param customizable true if size, milk, and espresso shots can be customized
     */
    public MenuProduct(String name, String category, String description,
                       double basePrice, boolean available, boolean customizable) {
        this.name = name;
        this.category = category;
        this.description = description;
        this.basePrice = basePrice;
        this.available = available;
        this.customizable = customizable;
    }

    /** @return the Firebase unique key/ID of this item (e.g., "m001") */
    @Exclude
    public String getItemId() { return itemId; }

    /** @param itemId the Firebase unique key/ID to set for this item */
    @Exclude
    public void setItemId(String itemId) { this.itemId = itemId; }

    /** @return the display name of the product */
    public String getName() { return name; }
    /** @param name the display name to set */
    public void setName(String name) { this.name = name; }

    /** @return the category of the product */
    public String getCategory() { return category; }
    /** @param category the category to set */
    public void setCategory(String category) { this.category = category; }

    /** @return the description of the product */
    public String getDescription() { return description; }
    /** @param description the description to set */
    public void setDescription(String description) { this.description = description; }

    /** @return the base price of the product */
    public double getBasePrice() { return basePrice; }
    /** @param basePrice the base price to set */
    public void setBasePrice(double basePrice) { this.basePrice = basePrice; }

    /** @return true if the item is available for order, false if sold out */
    @PropertyName("isAvailable")
    public boolean isAvailable() { return available; }

    /** @param available availability status to set */
    @PropertyName("isAvailable")
    public void setAvailable(boolean available) { this.available = available; }
    /**
     * Returns whether this product has been archived.
     *
     * @return true if the product is archived
     */
    @PropertyName("isArchived")
    public boolean isArchived() {
        return archived;
    }

    /**
     * Sets whether this product is archived.
     *
     * @param archived true to hide the product from the customer menu
     */
    @PropertyName("isArchived")
    public void setArchived(boolean archived) {
        this.archived = archived;
    }

    /** @return true if the item supports custom options (size, milk, shots) */
    @PropertyName("isCustomizable")
    public boolean isCustomizable() { return customizable; }

    /** @param customizable customization capability to set */
    @PropertyName("isCustomizable")
    public void setCustomizable(boolean customizable) { this.customizable = customizable; }

    /** @return list of customization option keys */
    public List<String> getCustomizationOptions() { return customizationOptions; }
    /** @param customizationOptions list of customization option keys to set */
    public void setCustomizationOptions(List<String> customizationOptions) {
        this.customizationOptions = customizationOptions;
    }

    /** @return map of customization option keys to their corresponding extra prices */
    public Map<String, Double> getCustomizationPrices() {
        return customizationPrices;
    }

    /** @param customizationPrices map of customization prices to set */
    public void setCustomizationPrices(Map<String, Double> customizationPrices) {
        this.customizationPrices = customizationPrices;
    }

    /** @return the image URL for remote loading */
    public String getImageUrl() {
        return imageUrl;
    }

    /** @param imageUrl the image URL to set */
    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }

    /** @return the local resource/asset image name identifier */
    public String getImageName() {
        return imageName;
    }

    /** @param imageName the local resource/asset image name identifier to set */
    public void setImageName(String imageName) {
        this.imageName = imageName;
    }
}
