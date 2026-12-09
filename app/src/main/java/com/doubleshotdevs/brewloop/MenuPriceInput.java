package com.doubleshotdevs.brewloop;

import androidx.annotation.Nullable;

import java.util.regex.Pattern;

/**
 * Checks the price a manager types for a menu product.
 *
 * <p>A product price must be a plain decimal number of at least one cent. Accepted prices are
 * rounded to whole cents with {@link OrderValidator#toCents(double)}, so a saved price always
 * matches what checkout charges and what the order rules accept. This applies only to a
 * product's base price: an order can still reach a $0 total when a reward covers it.</p>
 */
final class MenuPriceInput {

    /** The lowest price a product can have, in cents. */
    static final long MIN_PRICE_CENTS = 1;

    /** Returned by {@link #parseCents(String)} when the text is not an acceptable price. */
    static final long INVALID = -1;

    /** The message shown when a price is refused. */
    static final String ERROR_MESSAGE = "Please enter a valid price of at least $0.01";

    /**
     * Digits with an optional decimal point and an optional exponent. The exponent is allowed
     * because the edit dialog fills in existing prices with {@link String#valueOf(double)},
     * which writes large values such as 10000000.0 as "1.0E7". Text that
     * {@link Double#parseDouble(String)} would otherwise accept, such as "4.5f", "0x1p2",
     * "NaN" or "Infinity", is refused.
     */
    private static final Pattern PLAIN_NUMBER =
            Pattern.compile("(\\d+\\.?\\d*|\\.\\d+)([eE][+-]?\\d+)?");

    /** The highest price accepted, so the conversion to cents cannot overflow. */
    private static final double MAX_DOLLARS = Long.MAX_VALUE / 100.0;

    private MenuPriceInput() { }

    /**
     * Parses a price typed by a manager.
     *
     * @param text the text from the price field, which may be {@code null}
     * @return the price in whole cents, or {@link #INVALID} if the text is not a number,
     * is not finite, or is below $0.01
     */
    static long parseCents(@Nullable String text) {
        if (text == null) {
            return INVALID;
        }
        String trimmed = text.trim();
        if (!PLAIN_NUMBER.matcher(trimmed).matches()) {
            return INVALID;
        }
        double dollars;
        try {
            dollars = Double.parseDouble(trimmed);
        } catch (NumberFormatException e) {
            return INVALID;
        }
        // Check the typed amount before rounding, so $0.005 is refused rather than rounded
        // up to one cent.
        if (!Double.isFinite(dollars) || dollars < 0.01 || dollars >= MAX_DOLLARS) {
            return INVALID;
        }
        long cents = OrderValidator.toCents(dollars);
        return cents >= MIN_PRICE_CENTS ? cents : INVALID;
    }
}
