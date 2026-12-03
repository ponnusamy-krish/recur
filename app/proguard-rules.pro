# kotlinx.serialization and Navigation ship their own consumer rules.
# Keep our @Serializable models' generated serializers (belt and braces for R8 full mode).
-keepclassmembers @kotlinx.serialization.Serializable class com.example.recur.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.example.recur.**$$serializer { *; }

# WorkManager's internal Room database is created by reflection (WorkDatabase_Impl()).
# Without this, R8 full mode strips the constructor and release builds crash on launch.
-keep class * extends androidx.room.RoomDatabase { <init>(); }
