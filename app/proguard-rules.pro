-keepattributes *Annotation*
-keepclassmembers class * extends androidx.room.RoomDatabase {
    <init>(...);
}
-keep class com.sentinel.intruderguard.platform.admin.IntruderDeviceAdminReceiver { *; }
