package com.example.impetus;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;

import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.Locale;

/**
 * Constructs shared application dependencies using application context.
 */
public final class ImpetusDependencies {

    private static ImpetusDependencies instance;

    private final UserRepository userRepository;

    private final AuthenticationService authenticationService;

    private final SettingsService settingsService;

    private final WeightManagementService weightManagementService;
    private final GoalNotificationService goalNotificationService;

    private final ExecutorService databaseExecutor =
            Executors.newSingleThreadExecutor();

    private ImpetusDependencies(Context context) {
        Context applicationContext = context.getApplicationContext();

        DatabaseHelper databaseHelper =
                new DatabaseHelper(applicationContext);

        SQLiteUserRepository sqliteUserRepository =
                new SQLiteUserRepository(databaseHelper);

        userRepository = sqliteUserRepository;

        authenticationService =
                new AuthenticationService(userRepository);

        WeightRepository weightRepository =
                new SQLiteWeightRepository(databaseHelper);

        weightManagementService =
                new WeightManagementService(weightRepository);

        settingsService = new SettingsService(
                sqliteUserRepository,
                weightManagementService
        );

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

    public ViewModelProvider.Factory loginViewModelFactory() {
        return new ViewModelProvider.Factory() {
            @NonNull
            @Override
            public <T extends ViewModel> T create(
                    @NonNull Class<T> modelClass
            ) {
                if (!modelClass.equals(LoginViewModel.class)) {
                    throw new IllegalArgumentException(
                            "Unsupported ViewModel: " + modelClass.getName()
                    );
                }

                return Objects.requireNonNull(modelClass.cast(
                        new LoginViewModel(
                                authenticationService,
                                databaseExecutor
                        )
                ));
            }
        };
    }

    public ViewModelProvider.Factory settingsViewModelFactory(
            long userId
    ) {
        return new ViewModelProvider.Factory() {
            @NonNull
            @Override
            public <T extends ViewModel> T create(
                    @NonNull Class<T> modelClass
            ) {
                if (!modelClass.equals(SettingsViewModel.class)) {
                    throw new IllegalArgumentException(
                            "Unsupported ViewModel: " + modelClass.getName()
                    );
                }

                return Objects.requireNonNull(modelClass.cast(
                        new SettingsViewModel(
                                settingsService,
                                goalNotificationService::checkAndNotify,
                                databaseExecutor,
                                userId
                        )
                ));
            }
        };
    }

    public ViewModelProvider.Factory weightHistoryViewModelFactory(
            long userId
    ) {
        return new ViewModelProvider.Factory() {
            @NonNull
            @Override
            public <T extends ViewModel> T create(
                    @NonNull Class<T> modelClass
            ) {
                if (!modelClass.equals(WeightHistoryViewModel.class)) {
                    throw new IllegalArgumentException(
                            "Unsupported ViewModel: " + modelClass.getName()
                    );
                }

                return Objects.requireNonNull(modelClass.cast(
                        new WeightHistoryViewModel(
                                weightManagementService,
                                userRepository,
                                databaseExecutor,
                                userId
                        )
                ));
            }
        };
    }

    public ViewModelProvider.Factory dashboardViewModelFactory(
            long userId
    ) {
        return new ViewModelProvider.Factory() {
            @NonNull
            @Override
            public <T extends ViewModel> T create(
                    @NonNull Class<T> modelClass
            ) {
                if (!modelClass.equals(DashboardViewModel.class)) {
                    throw new IllegalArgumentException(
                            "Unsupported ViewModel: " + modelClass.getName()
                    );
                }

                return Objects.requireNonNull(modelClass.cast(
                        new DashboardViewModel(
                                weightManagementService,
                                userRepository,
                                databaseExecutor,
                                Locale.getDefault(),
                                userId
                        )
                ));
            }
        };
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

                return Objects.requireNonNull(modelClass.cast(
                        new AddWeightViewModel(
                                weightManagementService,
                                goalNotificationService::checkAndNotify,
                                databaseExecutor
                        )
                ));
            }
        };
    }
}