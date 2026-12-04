package com.ayoubadoini.documind.data;

import android.content.Context;

import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import java.util.concurrent.TimeUnit;

public final class BackupWorkScheduler {
    private static final String PERIODIC_NAME = "documind_periodic_backup";
    private static final String MANUAL_NAME = "documind_manual_backup";

    private BackupWorkScheduler() { }

    /** Planifie une sauvegarde texte unique sur un reseau connecte. */
    public static java.util.UUID enqueueNow(Context context) {
        OneTimeWorkRequest request = new OneTimeWorkRequest.Builder(BackupWorker.class)
                .setConstraints(networkConstraint())
                .build();
        WorkManager.getInstance(context).enqueueUniqueWork(
                MANUAL_NAME, ExistingWorkPolicy.REPLACE, request);
        return request.getId();
    }

    /** Active ou annule la sauvegarde periodique selon le consentement utilisateur. */
    public static void setPeriodicEnabled(Context context, boolean enabled) {
        WorkManager manager = WorkManager.getInstance(context);
        if (!enabled) {
            manager.cancelUniqueWork(PERIODIC_NAME);
            return;
        }
        PeriodicWorkRequest request = new PeriodicWorkRequest.Builder(
                BackupWorker.class, 1, TimeUnit.DAYS)
                .setConstraints(networkConstraint())
                .build();
        manager.enqueueUniquePeriodicWork(PERIODIC_NAME,
                ExistingPeriodicWorkPolicy.UPDATE, request);
    }

    /** Exige une connexion valide avant de lancer un transfert distant. */
    private static Constraints networkConstraint() {
        return new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build();
    }
}
