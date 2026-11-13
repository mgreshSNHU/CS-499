package com.example.impetus;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Provides history and progress values for presentation.
 */
public final class WeightHistoryData {

    // Newest first, matching the repository contract.
    public final List<WeighInEntry> entries;

    // Oldest first, for the progress chart.
    public final List<Double> chartWeights;

    // Null when history is empty.
    public final WeighInEntry currentEntry;
    public final WeighInEntry startingEntry;

    public final double goalWeight;
    public final double totalChange;
    public final boolean goalReached;

    public WeightHistoryData(
            List<WeighInEntry> entries,
            double goalWeight,
            double totalChange,
            boolean goalReached
    ) {
        this.entries = Collections.unmodifiableList(
                new ArrayList<>(entries)
        );

        currentEntry = this.entries.isEmpty()
                ? null
                : this.entries.get(0);

        startingEntry = this.entries.isEmpty()
                ? null
                : this.entries.get(this.entries.size() - 1);

        List<Double> weights = new ArrayList<>();

        for (int index = this.entries.size() - 1; index >= 0; index--) {
            weights.add(this.entries.get(index).getWeight());
        }

        chartWeights = Collections.unmodifiableList(weights);

        this.goalWeight = goalWeight;
        this.totalChange = totalChange;
        this.goalReached = goalReached;
    }
}