# Keep Room database, entities, DAOs, and WorkManager worker classes
-keep class com.gojo.assistant.data.db.** { *; }
-keep class com.gojo.assistant.service.** { *; }
-keep class * extends androidx.work.CoroutineWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
