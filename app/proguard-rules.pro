# WalletDeck ProGuard Rules
-keepattributes *Annotation*, InnerClasses
-keep class com.walletdeck.app.data.BackupPayload { *; }
-keep class com.walletdeck.app.data.BackupCardRecord { *; }
-keep class com.walletdeck.app.data.EncryptedBackupEnvelope { *; }
-keepclassmembers class * extends androidx.room.RoomDatabase {
    <init>(...);
}
