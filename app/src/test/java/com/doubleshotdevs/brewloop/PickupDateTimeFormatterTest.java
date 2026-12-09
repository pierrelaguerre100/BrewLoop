package com.doubleshotdevs.brewloop;

import org.junit.Test;
import static org.junit.Assert.*;

/** Tests the pickup date and time display used on staff and customer screens. */
public class PickupDateTimeFormatterTest {
    /** Verifies the formatting of a morning pickup. */
    @Test public void formatsMorningPickup() {
        // Compare the complete formatted text with the expected AM result.
        assertEquals("01/15/2030 09:05 AM",
                PickupDateTimeFormatter.format("2030-01-15", "09:05"));
    }
    /** Verifies that a 24-hour afternoon time becomes a PM time. */
    @Test public void formatsAfternoonPickup() {
        // 17:30 should appear as 05:30 PM.
        assertEquals("01/15/2030 05:30 PM",
                PickupDateTimeFormatter.format("2030-01-15", "17:30"));
    }
    /** Verifies that a missing date does not hide a valid pickup time. */
    @Test public void missingDateStillDisplaysTime() {
        // Pass a null date to simulate an older order.
        assertEquals("Date not recorded 09:05 AM",
                PickupDateTimeFormatter.format(null, "09:05"));
    }
    /** Verifies that an empty time does not hide a valid pickup date. */
    @Test public void missingTimeStillDisplaysDate() {
        // Pass an empty time and keep the valid date.
        assertEquals("01/15/2030 Time not set",
                PickupDateTimeFormatter.format("2030-01-15", ""));
    }
    /** Verifies fallback text for an invalid date and invalid time. */
    @Test public void invalidDateAndTimeHaveReadableFallbacks() {
        // Use an impossible date and time to check both fallbacks.
        assertEquals("Invalid date Invalid time",
                PickupDateTimeFormatter.format("2030-02-30", "25:00"));
    }
    /** Verifies fallback text when both fields are missing. */
    @Test public void missingDateAndTimeHaveReadableFallbacks() {
        // Null inputs should produce readable placeholders instead of a crash.
        assertEquals("Date not recorded Time not set",
                PickupDateTimeFormatter.format(null, null));
    }
}