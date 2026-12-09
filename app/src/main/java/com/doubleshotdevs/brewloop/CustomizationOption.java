package com.doubleshotdevs.brewloop;

/**
 * Represents a specific customization option (such as size, milk, or extra shots)
 * available for menu products.
 */
public class CustomizationOption {
    /** Unique identifier for the customization option. */
    public String optionID;
    /** Type category of the option (e.g., "size", "milk", "shots"). */
    public String optionType;
    /** Display name of the option. */
    public String optionName;
    /** Additional price change associated with this option. */
    public double priceChange;

    /** Required empty constructor for database mapping. */
    public CustomizationOption() {
    }

    /**
     * Constructs a CustomizationOption with specified properties.
     *
     * @param optionType  type category of the option
     * @param optionName  display name of the option
     * @param priceChange extra price for choosing this option
     */
    public CustomizationOption(String optionType, String optionName, double priceChange) {
        this.optionType = optionType;
        this.optionName = optionName;
        this.priceChange = priceChange;
    }
}
