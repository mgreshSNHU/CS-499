package com.example.impetus;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Constructs shared application dependencies using application context.
 */
public final class ImpetusDependencies {

    private static ImpetusDependencies instance;

    private final WeightManagementService weightManagementService;
    private final GoalNotificationService goalNotificationService;

    private final ExecutorService databaseExecutor =
            Executors.newSingleThreadExecutor();

    private ImpetusDependencies(Context context) {
        Context applicationContext = context.getApplicationContext();

        DatabaseHelper databaseHelper =
                new DatabaseHelper(applicationContext);

        WeightRepository weightRepository =
                new SQLiteWeightRepository(databaseHelper);

        weightManagementService =
                new WeightManagementService(weightRepository);

        goalNotificationService = new GoalNotificationService(
                applicationContext,
                databaseHelper,
                weightManagementService
        );
    }

    public static synchronized ImpetusDependencies get(Context context) {
        if (instance == null) {
            instance = new ImpetusDependencies(context);
        }

        return instance;
    }

    public ViewModelProvider.Factory addWeightViewModelFactory() {
        return new ViewModelProvider.Factory() {
            @NonNull
            @Override
            public <T extends ViewModel> T create(
                    @NonNull Class<T> modelClass
            ) {
                if (!modelClass.equals(AddWeightViewModel.class)) {
                    throw new IllegalArgumentException(
                            "Unsupported ViewModel: " + modelClass.getName()
                    );
                }

                return modelClass.cast(
                        new AddWeightViewModel(
                                weightManagementService,
                                goalNotificationService::checkAndNotify,
                                databaseExecutor
                        )
                );
            }
        };
    }
}