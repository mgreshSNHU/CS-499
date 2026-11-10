package com.example.impetus;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import static org.junit.Assert.assertEquals;

public class WeighInChronologyTest {

    @Test
    public void backdatedInsertDoesNotBecomeNewestEntry() {
        WeighInEntry backdated =
                entry(3L, "Nov 1, 2026", "4:00 PM");

        WeighInEntry latest =
                entry(2L, "Nov 10, 2026", "4:00 PM");

        List<WeighInEntry> original =
                Arrays.asList(backdated, latest);

        List<WeighInEntry> sorted =
                WeighInChronology.newestFirst(original, Locale.US);

        assertEquals(2L, sorted.get(0).getId());
        assertEquals(3L, sorted.get(1).getId());

        // Sorting must not rearrange the caller's list.
        assertEquals(3L, original.get(0).getId());
    }

    @Test
    public void sameDayUsesTimeThenRecordId() {
        List<WeighInEntry> sorted =
                WeighInChronology.newestFirst(
                        Arrays.asList(
                                entry(9L, "Nov 10, 2026", "9:00 AM"),
                                entry(2L, "Nov 10, 2026", "4:00 PM"),
                                entry(3L, "Nov 10, 2026", "4:00 PM")
                        ),
                        Locale.US
                );

        assertEquals(3L, sorted.get(0).getId());
        assertEquals(2L, sorted.get(1).getId());
        assertEquals(9L, sorted.get(2).getId());
    }

    @Test
    public void unreadableDatesFollowReadableEntries() {
        List<WeighInEntry> sorted =
                WeighInChronology.newestFirst(
                        Arrays.asList(
                                entry(10L, "invalid", "4:00 PM"),
                                entry(11L, "Feb 30, 2026", "4:00 PM"),
                                entry(1L, "Nov 10, 2026", "4:00 PM")
                        ),
                        Locale.US
                );

        assertEquals(1L, sorted.get(0).getId());
        assertEquals(11L, sorted.get(1).getId());
        assertEquals(10L, sorted.get(2).getId());
    }

    @Test
    public void acceptsDifferentSpacesBeforeAmPm() {
        List<WeighInEntry> sorted =
                WeighInChronology.newestFirst(
                        Arrays.asList(
                                entry(9L, "Nov 10, 2026", "9:00 AM"),
                                entry(2L, "Nov 10, 2026", "4:00\u202FPM"),
                                entry(3L, "Nov 10, 2026", "5:00\u00A0PM")
                        ),
                        Locale.US
                );

        assertEquals(3L, sorted.get(0).getId());
        assertEquals(2L, sorted.get(1).getId());
        assertEquals(9L, sorted.get(2).getId());
    }

    private WeighInEntry entry(long id, String date, String time) {
        return new WeighInEntry(
                id, date, time, 250.0, 5, ""
        );
    }
}