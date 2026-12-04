package com.ayoubadoini.documind.data;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.ayoubadoini.documind.model.Document;
import com.ayoubadoini.documind.util.PrefsManager;
import com.google.firebase.auth.FirebaseAuth;
import com.google.android.gms.tasks.Tasks;

import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.TimeUnit;

public class BackupWorker extends Worker {
    /** Construit un worker sans donnees documentaires dans son entree persistante. */
    public BackupWorker(@NonNull Context context, @NonNull WorkerParameters parameters) {
        super(context, parameters);
    }

    /** Synchronise le texte uniquement lorsque le compte et l'option sont toujours actifs. */
    @NonNull
    @Override
    public Result doWork() {
        PrefsManager prefs = new PrefsManager(getApplicationContext());
        if (prefs.isLocalMode() || !prefs.isBackupEnabled()) return Result.success();
        if (!NetworkMonitor.isConnected()) return Result.retry();
        com.google.firebase.auth.FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return Result.failure();
        String uid = user.getUid();
        DocuMindDb database = new DocuMindDb(getApplicationContext());
        try {
            List<Document> documents = database.getDocuments("", 0, false, "date");
            Tasks.await(new BackupRepository().uploadTask(uid, documents), 45, TimeUnit.SECONDS);
            return Result.success();
        } catch (ExecutionException | TimeoutException exception) {
            return Result.retry();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            return Result.retry();
        } finally {
            database.close();
        }
    }
}
