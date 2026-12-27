-keepattributes Signature,*Annotation*

# WorkManager instantiates these workers reflectively.
-keep class com.ayoubadoini.documind.data.BackupWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class com.ayoubadoini.documind.data.ReminderWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Serializable models are passed between activities as Bundle extras.
-keep class com.ayoubadoini.documind.model.Document { *; }
-keep class com.ayoubadoini.documind.model.Page { *; }
-keep class com.ayoubadoini.documind.model.Categorie { *; }
-keep class com.ayoubadoini.documind.model.InfoExtraite { *; }
