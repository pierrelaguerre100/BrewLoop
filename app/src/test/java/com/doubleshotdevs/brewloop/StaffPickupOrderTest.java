package com.doubleshotdevs.brewloop;

import org.junit.Test;
import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Tests chronological order sorting and handling of missing or invalid pickup data. */
public class StaffPickupOrderTest {
    /**
     * Creates a minimal Order object for comparison tests.
     *
     * @param id example order ID
     * @param date stored pickup date
     * @param time stored pickup time
     * @return order containing the supplied test values
     */
    private Order order(String id, String date, String time) {
        // Populate only the fields used by StaffPickupOrder.
        Order order = new Order();
        order.orderID = id;
        order.pickupDate = date;
        order.pickupTime = time;
        return order;
    }

    /** Verifies that the pickup date takes priority over the time of day. */
    @Test public void earlierDateComesFirstEvenWhenItsTimeIsLater() {
        // Arrange two orders with different dates in reverse chronological order.
        Order later = order("B", "2030-01-16", "07:00");
        Order earlier = order("A", "2030-01-15", "17:00");
        List<Order> orders = new ArrayList<>(Arrays.asList(later, earlier));
        // Sort using the same comparator as the staff queue.
        Collections.sort(orders, new StaffPickupOrder());
        // Confirm that the earlier date is first despite its later time.
        assertEquals("A", orders.get(0).orderID);
    }
    /** Verifies that earlier pickup times sort first on the same date. */
    @Test public void earlierTimeComesFirstOnSameDate() {
        // Create two orders on the same date with different times.
        Order first = order("A", "2030-01-15", "09:00");
        Order second = order("B", "2030-01-15", "10:30");
        // A negative comparison means the first order sorts earlier.
        assertTrue(new StaffPickupOrder().compare(first, second) < 0);
    }
    /** Verifies that a missing date sorts after a known date. */
    @Test public void missingDateSortsAfterKnownDate() {
        // A positive comparison means the missing-date order sorts later.
        assertTrue(new StaffPickupOrder().compare(order("A", null, "07:00"),
                order("B", "2030-01-15", "17:00")) > 0);
    }
    /** Verifies that an invalid date sorts after a known date. */
    @Test public void invalidDateSortsAfterKnownDate() {
        // February 30 is invalid and should be treated as unknown.
        assertTrue(new StaffPickupOrder().compare(order("A", "2030-02-30", "07:00"),
                order("B", "2030-01-15", "17:00")) > 0);
    }
    /** Verifies that missing or invalid times sort after valid times on the same date. */
    @Test public void missingOrInvalidTimeSortsLastOnSameDate() {
        // Compare a valid time against both missing and invalid times.
        Order valid = order("A", "2030-01-15", "09:00");
        assertTrue(new StaffPickupOrder().compare(valid,
                order("B", "2030-01-15", null)) < 0);
        assertTrue(new StaffPickupOrder().compare(valid,
                order("C", "2030-01-15", "25:00")) < 0);
    }
    /** Verifies that equal pickup dates and times are ordered by ID. */
    @Test public void equalPickupTimesUseOrderIdAsTieBreaker() {
        // Compare equal pickup schedules with different order IDs.
        assertTrue(new StaffPickupOrder().compare(order("A", "2030-01-15", "09:00"),
                order("B", "2030-01-15", "09:00")) < 0);
    }
    /** Verifies that equal comparison fields return zero. */
    @Test public void identicalOrdersCompareEqual() {
        // Compare two orders that have identical sorting fields.
        Order first = order("A", "2030-01-15", "09:00");
        assertEquals(0, new StaffPickupOrder().compare(first,
                order("A", "2030-01-15", "09:00")));
    }
}
