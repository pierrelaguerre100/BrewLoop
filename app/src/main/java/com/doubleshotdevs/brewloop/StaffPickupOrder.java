package com.doubleshotdevs.brewloop;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.Comparator;

/**
 * Sorts orders by pickup date, pickup time, and finally order ID.
 * Missing or invalid dates and times are placed after valid values at each comparison level.
 */
public final class StaffPickupOrder implements Comparator<Order> {
    /**
     * Compares two orders using the scheduled pickup information.
     *
     * @param first first order to compare
     * @param second second order to compare
     * @return negative if first sorts earlier, positive if later, or zero if equal
     */
    @Override
    public int compare(Order first, Order second) {
        // Compare the dates first so an earlier day always comes first.
        int date = compareNullable(dateOf(first.pickupDate), dateOf(second.pickupDate));
        if (date != 0) return date;
        // For equal dates, compare the pickup times.
        int time = compareNullable(timeOf(first.pickupTime), timeOf(second.pickupTime));
        if (time != 0) return time;
        // Use the Firebase order ID to break ties consistently.
        return compareNullable(first.orderID, second.orderID);
    }

    /**
     * Parses a stored pickup date.
     *
     * @param value date string from Firebase
     * @return parsed date or null for missing or invalid input
     */
    private static LocalDate dateOf(String value) {
        // Treat an invalid or missing date as unknown instead of throwing an error.
        try { return value == null ? null : LocalDate.parse(value); }
        catch (DateTimeParseException e) { return null; }
    }

    /**
     * Parses a stored pickup time.
     *
     * @param value time string from Firebase
     * @return parsed time or null for missing or invalid input
     */
    private static LocalTime timeOf(String value) {
        // Treat an invalid or missing time as unknown instead of throwing an error.
        try { return value == null ? null : LocalTime.parse(value); }
        catch (DateTimeParseException e) { return null; }
    }

    /**
     * Compares two nullable values while sorting missing values last.
     *
     * @param <T> comparable value type
     * @param a first value
     * @param b second value
     * @return negative, positive, or zero according to the ordering
     */
    private static <T extends Comparable<? super T>> int compareNullable(T a, T b) {
        // Handle null values before comparing valid dates, times, or IDs.
        if (a == null) return b == null ? 0 : 1;
        if (b == null) return -1;
        return a.compareTo(b);
    }
}
