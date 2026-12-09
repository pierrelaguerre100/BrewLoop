package com.doubleshotdevs.brewloop;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/**
 * Unit tests for {@link MenuPriceInput}, which checks the price a manager enters for a product.
 */
public class MenuPriceInputTest {

    private static void assertRefused(String text) {
        assertEquals("Expected \"" + text + "\" to be refused",
                MenuPriceInput.INVALID, MenuPriceInput.parseCents(text));
    }

    @Test
    public void zeroAndSubCentPrices_areRefused() {
        assertRefused("0");
        assertRefused("0.00");
        assertRefused("0.001");
        assertRefused("0.009");
        // Below one cent before rounding, even though it would round up to one cent.
        assertRefused("0.005");
    }

    @Test
    public void oneCent_isTheLowestAcceptedPrice() {
        assertEquals(1, MenuPriceInput.parseCents("0.01"));
        assertEquals(1, MenuPriceInput.parseCents(".01"));
    }

    @Test
    public void normalPrices_areStoredInWholeCents() {
        assertEquals(450, MenuPriceInput.parseCents("4.50"));
        assertEquals(450, MenuPriceInput.parseCents("4.5"));
        assertEquals(500, MenuPriceInput.parseCents("5"));
        assertEquals(500, MenuPriceInput.parseCents("5."));
        assertEquals(450, MenuPriceInput.parseCents("  4.50 "));
        // Extra decimal places are rounded to the nearest cent.
        assertEquals(457, MenuPriceInput.parseCents("4.567"));
        assertEquals(1, MenuPriceInput.parseCents("0.014"));
        assertEquals(4.57, OrderValidator.toDollars(MenuPriceInput.parseCents("4.567")), 0);
    }

    @Test
    public void pricesShownByTheEditDialog_canBeSavedAgain() {
        // The edit dialog fills the field with String.valueOf(basePrice).
        assertEquals(450, MenuPriceInput.parseCents(String.valueOf(4.5)));
        assertEquals(1_000_000_000L, MenuPriceInput.parseCents(String.valueOf(10_000_000.0)));
    }

    @Test
    public void negativeAndNonNumericPrices_areRefused() {
        assertRefused(null);
        assertRefused("");
        assertRefused("   ");
        assertRefused("-1");
        assertRefused("-0.01");
        assertRefused("abc");
        assertRefused("$4.50");
        assertRefused("4,50");
        assertRefused("4.5.0");
        assertRefused(".");
    }

    @Test
    public void textThatJavaWouldOtherwiseParse_isRefused() {
        assertRefused("NaN");
        assertRefused("Infinity");
        assertRefused("4.5f");
        assertRefused("4.5d");
        assertRefused("0x1p2");
        assertRefused("1e400");
        assertRefused("1e17");
    }
}
