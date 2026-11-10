package com.example.impetus;

import java.text.DateFormat;
import java.text.ParsePosition;
import java.time.LocalDateTime;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Orders weigh-ins by their recorded local date and time.
 */
public final class WeighInChronology {

    private WeighInChronology() {
        // Utility class.
    }

    /**
     * Returns a sorted copy without modifying the supplied list.
     * Unreadable timestamps appear after readable timestamps.
     */
    public static List<WeighInEntry> newestFirst(
            List<WeighInEntry> entries,
            Locale locale
    ) {
        List<WeighInEntry> sorted = new ArrayList<>(entries);

        sorted.sort((first, second) -> {
            LocalDateTime firstTime = parseTimestamp(first, locale);
            LocalDateTime secondTime = parseTimestamp(second, locale);

            if (firstTime != null && secondTime != null) {
                int comparison = secondTime.compareTo(firstTime);

                if (comparison != 0) {
                    return comparison;
                }
            } else if (firstTime != null) {
                return -1;
            } else if (secondTime != null) {
                return 1;
            }

            return Long.compare(second.getId(), first.getId());
        });

        return sorted;
    }

    private static LocalDateTime parseTimestamp(
            WeighInEntry entry,
            Locale locale
    ) {
        DateFormat dateFormat =
                DateFormat.getDateInstance(DateFormat.MEDIUM, locale);

        DateFormat timeFormat =
                DateFormat.getTimeInstance(DateFormat.SHORT, locale);

        Date date = parseFully(dateFormat, entry.getDate());
        Date time = parseFully(timeFormat, entry.getTime());

        if (date == null || time == null) {
            return null;
        }

        Calendar dateCalendar = Calendar.getInstance();
        dateCalendar.setTime(date);

        Calendar timeCalendar = Calendar.getInstance();
        timeCalendar.setTime(time);

        return LocalDateTime.of(
                dateCalendar.get(Calendar.YEAR),
                dateCalendar.get(Calendar.MONTH) + 1,
                dateCalendar.get(Calendar.DAY_OF_MONTH),
                timeCalendar.get(Calendar.HOUR_OF_DAY),
                timeCalendar.get(Calendar.MINUTE)
        );
    }

    private static Date parseFully(DateFormat format, String value) {
        if (value == null) {
            return null;
        }

        String text = normalizeSpaces(value).trim();

        if (text.isEmpty()) {
            return null;
        }

        if (format instanceof SimpleDateFormat) {
            SimpleDateFormat simpleFormat = (SimpleDateFormat) format;

            simpleFormat.applyPattern(
                    normalizeSpaces(simpleFormat.toPattern())
            );
        }

        format.setLenient(false);

        ParsePosition position = new ParsePosition(0);
        Date parsed = format.parse(text, position);

        if (parsed == null || position.getIndex() != text.length()) {
            return null;
        }

        return parsed;
    }

    private static String normalizeSpaces(String value) {
        return value
                .replace('\u202F', ' ')
                .replace('\u00A0', ' ');
    }
}