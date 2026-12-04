package com.ayoubadoini.documind.data;

import android.Manifest;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.ayoubadoini.documind.R;
import com.ayoubadoini.documind.model.Reminder;
import com.ayoubadoini.documind.ui.DocDetailActivity;
import com.ayoubadoini.documind.util.Constants;
import com.ayoubadoini.documind.util.LocaleHelper;
import com.ayoubadoini.documind.util.PrefsManager;

public class ReminderWorker extends Worker {
    /** Construit le worker a partir de l'identifiant WorkManager persistant. */
    public ReminderWorker(@NonNull Context context, @NonNull WorkerParameters parameters) {
        super(context, parameters);
    }

    /** Affiche la notification si le rappel et le consentement existent encore. */
    @NonNull
    @Override
    public Result doWork() {
        Context context = getApplicationContext();
        PrefsManager prefs = new PrefsManager(context);
        String profileId = getInputData().getString("profile_id");
        if (profileId == null || profileId.trim().isEmpty()) return Result.failure();
        DocuMindDb database = new DocuMindDb(context, profileId);
        Reminder reminder;
        try {
            reminder = database.getReminderByWorkId(getId().toString());
            if (reminder == null || !prefs.isRemindersEnabled()) return Result.success();
        } catch (RuntimeException exception) {
            return Result.retry();
        } finally {
            database.close();
        }
        if (!profileId.equals(DocuMindDb.currentProfileId(context))) return Result.retry();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
                || !NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            deleteReminder(context, profileId, reminder.getId());
            return Result.success();
        }
        Context localized = LocaleHelper.wrap(context, prefs.getLanguage());
        Intent intent = new Intent(context, DocDetailActivity.class);
        intent.putExtra(Constants.EXTRA_DOCUMENT_ID, reminder.getDocumentId());
        intent.putExtra(Constants.EXTRA_PROFILE_ID, profileId);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int notificationId = (profileId + ":" + reminder.getId()).hashCode();
        PendingIntent pending = PendingIntent.getActivity(context, notificationId, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        NotificationCompat.Builder notification = new NotificationCompat.Builder(
                context, ReminderNotifications.CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_scan)
                .setContentTitle(localized.getString(R.string.reminder_notification_title))
                .setContentText(localized.getString(R.string.reminder_notification_text))
                .setContentIntent(pending)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT);
        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification.build());
        } catch (SecurityException exception) {
            deleteReminder(context, profileId, reminder.getId());
            return Result.success();
        }
        deleteReminder(context, profileId, reminder.getId());
        return Result.success();
    }

    /** Retire la ligne SQLite apres declenchement ou absence de permission. */
    private void deleteReminder(Context context, String profileId, int reminderId) {
        DocuMindDb cleanup = new DocuMindDb(context, profileId);
        try {
            cleanup.deleteReminder(reminderId);
        } finally {
            cleanup.close();
        }
    }
}
