package com.doubleshotdevs.brewloop;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;

/**
 * Formats pickup dates and times stored in Firebase
 */
public class PickupDateTimeFormatter {

    /**
     * Returns the pickup date and time in a readable format.
     *
     * @param date pickup date in yyyy-MM-dd format
     * @param time pickup time in HH:mm format
     * @return formatted pickup date and time
     */
    public static String format(String date, String time) {
        String displayDate = "Date not recorded";
        String displayTime = "Time not set";

        if (date != null && !date.isEmpty()) {
            try {
                LocalDate pickupDate = LocalDate.parse(date);

                displayDate = pickupDate.format(
                        DateTimeFormatter.ofPattern(
                                "MM/dd/yyyy", Locale.US));
            } catch (DateTimeParseException e) {
                displayDate = "Invalid date";
            }
        }

        if (time != null && !time.isEmpty()) {
            try {
                LocalTime pickupTime = LocalTime.parse(time);

                displayTime = pickupTime.format(
                        DateTimeFormatter.ofPattern(
                                "hh:mm a", Locale.US));
            } catch (DateTimeParseException e) {
                displayTime = "Invalid time";
            }
        }

        return displayDate + " " + displayTime;
    }
}
