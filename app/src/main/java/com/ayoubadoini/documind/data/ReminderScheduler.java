package com.ayoubadoini.documind.data;

import android.content.Context;

import androidx.work.ExistingWorkPolicy;
import androidx.work.Data;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;

import com.ayoubadoini.documind.model.Document;
import com.ayoubadoini.documind.model.Reminder;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

public final class ReminderScheduler {
    private ReminderScheduler() { }

    /** Persiste puis programme un rappel local durable pour une date future. */
    public static long schedule(Context context, Document document, long triggerAt) {
        if (triggerAt <= System.currentTimeMillis()) {
            throw new IllegalArgumentException("Reminder time must be in the future.");
        }
        DocuMindDb database = new DocuMindDb(context.getApplicationContext());
        long reminderId;
        String profileId = database.getProfileId();
        OneTimeWorkRequest request;
        try {
            request = new OneTimeWorkRequest.Builder(ReminderWorker.class)
                    .setInputData(new Data.Builder().putString("profile_id", profileId).build())
                    .setInitialDelay(triggerAt - System.currentTimeMillis(), TimeUnit.MILLISECONDS)
                    .build();
            reminderId = database.addReminder(document.getId(), document.getTitre(),
                    triggerAt, request.getId().toString());
        } finally {
            database.close();
        }
        try {
            WorkManager.getInstance(context).enqueueUniqueWork(
                    workName(profileId, reminderId), ExistingWorkPolicy.REPLACE, request);
        } catch (RuntimeException exception) {
            DocuMindDb cleanup = new DocuMindDb(context.getApplicationContext(), profileId);
            try {
                cleanup.deleteReminder((int) reminderId);
            } finally {
                cleanup.close();
            }
            throw exception;
        }
        return reminderId;
    }

    /** Annule le travail et retire son entree SQLite. */
    public static void cancel(Context context, Reminder reminder) {
        UUID id = UUID.fromString(reminder.getWorkId());
        WorkManager.getInstance(context).cancelWorkById(id);
        DocuMindDb database = new DocuMindDb(context.getApplicationContext());
        try {
            database.deleteReminder(reminder.getId());
        } finally {
            database.close();
        }
    }

    /** Construit un nom unique stable pour WorkManager. */
    private static String workName(String profileId, long reminderId) {
        return "documind_reminder_" + profileId + "_" + reminderId;
    }
}
