package com.doubleshotdevs.brewloop;

import com.google.firebase.database.Exclude;
import com.google.firebase.database.PropertyName;
import java.util.List;
import java.util.Map;

/**
<<<<<<< HEAD
 * Represents a menu item available in the coffee shop, mapped to the "MenuItems" node in Firebase.
 * Stores product details such as name, category, price, availability, and customization options.
=======
 * Represents a menu product stored under the "MenuItems" node in Firebase.
 *
 * <p>Contains product details such as its name, category, description,
 * base price, availability, customization options, and image information.</p>
>>>>>>> 1232ebc4fc1ec9a3406e6a747c9b85bf71c9880f
 */
public class MenuProduct {
    /** URL of the product image, if an online image is used. */
    private String imageUrl;
    /** Name of the local drawable resource used for the product image. */
    private String imageName;
    /** Firebase key identifying this menu item. */
    private String itemId;
    /** Display name of the menu product. */
    private String name;
    /** Menu category to which the product belongs. */
    private String category;
    /** Short description displayed to customers. */
    private String description;
    /** Base price before customization charges. */
    private double basePrice;
    /** Indicates whether the product is currently available for purchase. */
    private boolean available = true;
    /** Indicates whether customers can customize the product. */
    private boolean customizable;
    /** Optional customization choices, such as size, milk, and extra shots. */
    private List<String> customizationOptions;
    /** Additional prices associated with customization choices. */
    private Map<String, Double> customizationPrices;

    /** Required empty constructor by Firebase for deserialization. */
    public MenuProduct() { }

    /**
<<<<<<< HEAD
     * Creates a menu product with specified attributes.
     *
     * @param name         display name of the product
     * @param category     category of the product (e.g., "Hot Coffee")
     * @param description short description of the product
     * @param basePrice    base price of the item before customizations
     * @param available    true if the item is available for order, false if sold out
     * @param customizable true if size, milk, and espresso shots can be customized
=======
     * Creates a menu product with its basic information.
     *
     * @param name the product's display name
     * @param category the menu category
     * @param description the product description
     * @param basePrice the price before customization charges
     * @param available whether the product is available for purchase
     * @param customizable whether customers can customize the product
>>>>>>> 1232ebc4fc1ec9a3406e6a747c9b85bf71c9880f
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
<<<<<<< HEAD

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
=======
    /**
     * Returns the product's display name.
     *
     * @return the product name
     */
    public String getName() { return name; }
    /**
     * Sets the product's display name.
     *
     * @param name the product name
     */
    public void setName(String name) { this.name = name; }
    /**
     * Returns the product category.
     *
     * @return the product category
     */
    public String getCategory() { return category; }
    /**
     * Sets the product category.
     *
     * @param category the product category
     */
    public void setCategory(String category) { this.category = category; }
    /**
     * Returns the product description.
     *
     * @return the product description
     */
    public String getDescription() { return description; }
    /**
     * Sets the product description.
     *
     * @param description the product description
     */
    public void setDescription(String description) { this.description = description; }
    /**
     * Returns the product's base price.
     *
     * @return the base price before customization charges
     */
    public double getBasePrice() { return basePrice; }
    /**
     * Sets the product's base price.
     *
     * @param basePrice the price before customization charges
     */
>>>>>>> 1232ebc4fc1ec9a3406e6a747c9b85bf71c9880f
    public void setBasePrice(double basePrice) { this.basePrice = basePrice; }

    /** @return true if the item is available for order, false if sold out */
    @PropertyName("isAvailable")
    public boolean isAvailable() { return available; }
<<<<<<< HEAD

    /** @param available availability status to set */
=======
    /**
     * Sets whether the product is available for purchase.
     *
     * @param available true if the product is available; false if sold out
     */
>>>>>>> 1232ebc4fc1ec9a3406e6a747c9b85bf71c9880f
    @PropertyName("isAvailable")
    public void setAvailable(boolean available) { this.available = available; }

    /** @return true if the item supports custom options (size, milk, shots) */
    @PropertyName("isCustomizable")
    public boolean isCustomizable() { return customizable; }
<<<<<<< HEAD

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
=======
    /**
     * Sets whether customers can customize the product.
     *
     * @param customizable true if customization is enabled
     */
    @PropertyName("isCustomizable")
    public void setCustomizable(boolean customizable) { this.customizable = customizable; }
    /**
     * Returns the available customization options.
     *
     * @return the list of customization option keys, or null if none are set
     */
    public List<String> getCustomizationOptions() { return customizationOptions; }
    /**
     * Sets the available customization options.
     *
     * @param customizationOptions the list of customization option keys
     */
    public void setCustomizationOptions(List<String> customizationOptions) {
        this.customizationOptions = customizationOptions;
    }
    /**
     * Returns the additional prices for customization options.
     *
     * @return a map of customization option keys and their prices, or null if none are set
     */
    public Map<String, Double> getCustomizationPrices() {
        return customizationPrices;
    }
    /**
     * Sets the additional prices for customization options.
     *
     * @param customizationPrices a map of customization option keys and their prices
     */
    public void setCustomizationPrices(Map<String, Double> customizationPrices) {
        this.customizationPrices = customizationPrices;
    }
    /**
     * Returns the URL of the product image.
     *
     * @return the image URL, or null if no URL is set
     */
    public String getImageUrl() {
        return imageUrl;
    }
    /**
     * Sets the URL of the product image.
     *
     * @param imageUrl the image URL
     */
    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }
    /**
     * Returns the local drawable resource name for the product image.
     *
     * @return the image resource name, or null if none is set
     */
    public String getImageName() {
        return imageName;
    }
    /**
     * Sets the local drawable resource name for the product image.
     *
     * @param imageName the image resource name
     */
>>>>>>> 1232ebc4fc1ec9a3406e6a747c9b85bf71c9880f
    public void setImageName(String imageName) {
        this.imageName = imageName;
    }
}
