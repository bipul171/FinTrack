# FinTrack Production R8 / ProGuard Keep Rules

# Room Database & DAOs
-keep class * extends androidx.room.RoomDatabase
-keep interface * extends androidx.room.Dao
-dontwarn androidx.room.paging.**

# Hilt / Dagger
-keep class * implements dagger.internal.Factory
-keepclassmembers class * {
    @javax.inject.Inject <init>(...);
}

# WorkManager
-keep class * extends androidx.work.ListenableWorker { *; }
-keep class androidx.hilt.work.** { *; }

# Firebase Authentication & Cloud Firestore
-keep class com.google.firebase.** { *; }
-dontwarn com.google.firebase.**

# FinTrack Entities, DTOs, Models & Backups
-keep class com.bipul.fintrack.data.local.entity.** { *; }
-keep class com.bipul.fintrack.data.remote.firestore.model.** { *; }
-keep class com.bipul.fintrack.data.model.** { *; }
-keep class com.bipul.fintrack.util.backup.** { *; }
