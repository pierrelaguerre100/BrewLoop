package com.doubleshotdevs.brewloop;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;

/** Converts stored pickup dates and times into readable text for staff and customers. */
public class PickupDateTimeFormatter {

    /**
     * Returns the pickup date and time in a readable format.
     *
     * @param date pickup date in yyyy-MM-dd format
     * @param time pickup time in HH:mm format
     * @return formatted pickup date and time
     */
    public static String format(String date, String time) {
        // Fallback text for orders that have incomplete pickup information.
        String displayDate = "Date not recorded";
        String displayTime = "Time not set";
        // Parse a valid date and display it as month/day/year.
        if (date != null && !date.isEmpty()) {
            try {
                LocalDate pickupDate = LocalDate.parse(date);

                displayDate = pickupDate.format(
                        DateTimeFormatter.ofPattern(
                                "MM/dd/yyyy", Locale.US));
            // Show a readable warning if the stored date cannot be parsed.
            } catch (DateTimeParseException e) {
                displayDate = "Invalid date";
            }
        }
        // Convert the 24-hour time into a 12-hour time with AM or PM.
        if (time != null && !time.isEmpty()) {
            try {
                LocalTime pickupTime = LocalTime.parse(time);

                displayTime = pickupTime.format(
                        DateTimeFormatter.ofPattern(
                                "hh:mm a", Locale.US));
            // Show a readable warning if the time is invalid.
            } catch (DateTimeParseException e) {
                displayTime = "Invalid time";
            }
        }
        // Combine the independently formatted date and time.
        return displayDate + " " + displayTime;
    }
}
