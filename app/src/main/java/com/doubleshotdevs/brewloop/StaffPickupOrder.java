package com.doubleshotdevs.brewloop;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.Comparator;

/** Orders active tickets by pickup date, then time, then Firebase key. */
public final class StaffPickupOrder implements Comparator<Order> {
    /** Compares two orders; missing or invalid dates and times sort last. */
    @Override
    public int compare(Order first, Order second) {
        int date = compareNullable(dateOf(first.pickupDate), dateOf(second.pickupDate));
        if (date != 0) return date;
        int time = compareNullable(timeOf(first.pickupTime), timeOf(second.pickupTime));
        if (time != 0) return time;
        return compareNullable(first.orderID, second.orderID);
    }

    /** Parses an ISO pickup date, or returns null for a legacy or invalid value. */
    private static LocalDate dateOf(String value) {
        try { return value == null ? null : LocalDate.parse(value); }
        catch (DateTimeParseException e) { return null; }
    }

    /** Parses a stored pickup time, or returns null when unavailable. */
    private static LocalTime timeOf(String value) {
        try { return value == null ? null : LocalTime.parse(value); }
        catch (DateTimeParseException e) { return null; }
    }

    /** Compares values while placing missing values after known values. */
    private static <T extends Comparable<? super T>> int compareNullable(T a, T b) {
        if (a == null) return b == null ? 0 : 1;
        if (b == null) return -1;
        return a.compareTo(b);
    }
}
