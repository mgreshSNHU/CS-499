package com.example.impetus;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.telephony.SmsManager;
import android.util.Log;

import androidx.core.content.ContextCompat;

/**
 * Records new goal achievements and attempts eligible SMS notifications.
 */
public class GoalNotificationService {

    private final Context context;
    private final DatabaseHelper databaseHelper;
    private final WeightManagementService weightManagementService;

    public GoalNotificationService(
            Context context,
            DatabaseHelper databaseHelper,
            WeightManagementService weightManagementService
    ) {
        this.context = context.getApplicationContext();
        this.databaseHelper = databaseHelper;
        this.weightManagementService = weightManagementService;
    }

    /**
     * Records an achievement before considering SMS delivery.
     */
    @SuppressWarnings("deprecation")
    public void checkAndNotify(long userId) {
        double goalWeight = databaseHelper.getGoalWeight(userId);

        boolean newlyAchieved =
                weightManagementService.recordGoalAchievement(
                        userId,
                        goalWeight
                );

        if (!newlyAchieved) {
            return;
        }

        boolean smsEnabled =
                context.getSharedPreferences(
                        "ImpetusPrefs",
                        Context.MODE_PRIVATE
                ).getBoolean("sms_enabled", true);

        if (!smsEnabled) {
            return;
        }

        boolean permissionGranted =
                ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.SEND_SMS
                ) == PackageManager.PERMISSION_GRANTED;

        if (!permissionGranted) {
            return;
        }

        String phoneNumber = databaseHelper.getPhoneNumber(userId);

        if (phoneNumber.trim().isEmpty()) {
            return;
        }

        String message = context.getString(
                R.string.goal_reached_sms,
                goalWeight
        );

        try {
            SmsManager smsManager = SmsManager.getDefault();

            smsManager.sendTextMessage(
                    phoneNumber,
                    null,
                    message,
                    null,
                    null
            );
        } catch (RuntimeException exception) {
            Log.w(
                    "GoalNotificationService",
                    "Goal SMS attempt failed.",
                    exception
            );
        }
    }
}