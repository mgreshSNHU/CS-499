package com.example.impetus;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Holds the values needed to render one dashboard snapshot.
 */
public final class DashboardData {

    public final String username;
    public final double goalWeight;

    public final List<WeighInEntry> entries;
    public final List<WeighInEntry> recentEntries;

    // Null when the user has no weigh-ins.
    public final WeighInEntry currentEntry;

    public final double weeklyChange;
    public final int trackingStreak;
    public final double remainingWeight;
    public final int progressPercent;
    public final boolean goalReached;

    public DashboardData(
            String username,
            double goalWeight,
            List<WeighInEntry> entries,
            double weeklyChange,
            int trackingStreak,
            double remainingWeight,
            int progressPercent,
            boolean goalReached
    ) {
        this.username = username;
        this.goalWeight = goalWeight;

        this.entries = Collections.unmodifiableList(
                new ArrayList<>(entries)
        );

        int limit = Math.min(3, this.entries.size());

        recentEntries = Collections.unmodifiableList(
                new ArrayList<>(this.entries.subList(0, limit))
        );

        currentEntry = this.entries.isEmpty()
                ? null
                : this.entries.get(0);

        this.weeklyChange = weeklyChange;
        this.trackingStreak = trackingStreak;
        this.remainingWeight = remainingWeight;
        this.progressPercent = progressPercent;
        this.goalReached = goalReached;
    }
}