package com.doubleshotdevs.brewloop;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/**
 * Unit tests for {@link PickupHours}.
 */
public class PickupHoursTest {

    @Test
    public void openingTime_isValid() {
        assertEquals(PickupHours.Result.VALID, PickupHours.check(7, 0, 6, 0));
    }

    @Test
    public void oneMinuteBeforeOpening_isOutsideHours() {
        assertEquals(PickupHours.Result.OUTSIDE_HOURS, PickupHours.check(6, 59, 6, 0));
    }

    @Test
    public void lastMinuteBeforeClosing_isValid() {
        assertEquals(PickupHours.Result.VALID, PickupHours.check(17, 59, 9, 0));
    }

    @Test
    public void closingTime_isOutsideHours() {
        assertEquals(PickupHours.Result.OUTSIDE_HOURS, PickupHours.check(18, 0, 9, 0));
    }

    @Test
    public void lateEvening_isOutsideHours() {
        assertEquals(PickupHours.Result.OUTSIDE_HOURS, PickupHours.check(23, 30, 9, 0));
    }

    @Test
    public void earlierThanNow_isInThePast() {
        assertEquals(PickupHours.Result.IN_THE_PAST, PickupHours.check(9, 0, 10, 30));
    }

    @Test
    public void currentMinute_isValid() {
        assertEquals(PickupHours.Result.VALID, PickupHours.check(10, 30, 10, 30));
    }

    @Test
    public void laterToday_isValid() {
        assertEquals(PickupHours.Result.VALID, PickupHours.check(15, 15, 10, 30));
    }

    @Test
    public void outsideHoursIsReportedBeforeInThePast() {
        // 5:00 is both closed and earlier than 8:00; the closed message is more useful.
        assertEquals(PickupHours.Result.OUTSIDE_HOURS, PickupHours.check(5, 0, 8, 0));
    }

    @Test
    public void format_padsHourAndMinute() {
        assertEquals("07:05", PickupHours.format(7, 5));
        assertEquals("15:30", PickupHours.format(15, 30));
    }
}
