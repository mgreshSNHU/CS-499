package com.example.impetus;

import java.util.List;

/**
 * Defines storage operations for user-owned weigh-ins.
 */
public interface WeightRepository {

    /**
     * @return the inserted row ID, or -1 if insertion fails
     */
    long addWeighIn(
            long userId,
            double weight,
            String date,
            String time,
            int mood,
            String notes
    );

    List<WeighInEntry> getWeighInsForUser(long userId);

    boolean updateWeighIn(
            long weighInId,
            long userId,
            double weight,
            String date,
            String time,
            int mood,
            String notes
    );

    boolean deleteWeighIn(long weighInId, long userId);
}