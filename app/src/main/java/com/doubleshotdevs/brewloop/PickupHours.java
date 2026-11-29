package com.doubleshotdevs.brewloop;

import java.util.Locale;

/**
 * Rules for choosing an order pickup time. The shop hours are defined here so
 * that every screen uses the same ones.
 */
public final class PickupHours {

    /** Hour the shop opens, in 24-hour time. */
    public static final int OPEN_HOUR = 7;

    /** Hour the shop closes. A pickup at exactly this hour is not allowed. */
    public static final int CLOSE_HOUR = 18;

    /** The outcome of checking a pickup time. */
    public enum Result {
        /** The time can be used. */
        VALID,
        /** The time is before opening, or at or after closing. */
        OUTSIDE_HOURS,
        /** The time has already passed today. */
        IN_THE_PAST
    }

    private PickupHours() { }

    /**
     * Checks a pickup time against the shop hours and the current time.
     *
     * @param hour      chosen hour, 0 to 23
     * @param minute    chosen minute, 0 to 59
     * @param nowHour   current hour, 0 to 23
     * @param nowMinute current minute, 0 to 59
     * @return {@link Result#OUTSIDE_HOURS} if the shop is closed at that time,
     *         {@link Result#IN_THE_PAST} if it is earlier than now, otherwise
     *         {@link Result#VALID}
     */
    public static Result check(int hour, int minute, int nowHour, int nowMinute) {
        int chosen = hour * 60 + minute;
        if (chosen < OPEN_HOUR * 60 || chosen >= CLOSE_HOUR * 60) {
            return Result.OUTSIDE_HOURS;
        }
        if (chosen < nowHour * 60 + nowMinute) {
            return Result.IN_THE_PAST;
        }
        return Result.VALID;
    }

    /**
     * Formats a time as it is stored with an order, such as "07:05".
     *
     * @param hour   hour, 0 to 23
     * @param minute minute, 0 to 59
     * @return the time as HH:mm
     */
    public static String format(int hour, int minute) {
        return String.format(Locale.US, "%02d:%02d", hour, minute);
    }
}
