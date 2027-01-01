# WalletDeck ProGuard Rules
-keepattributes *Annotation*, InnerClasses
-keep class com.walletdeck.app.data.BackupPayload { *; }
-keep class com.walletdeck.app.data.BackupCardRecord { *; }
-keep class com.walletdeck.app.data.EncryptedBackupEnvelope { *; }
-keep class com.walletdeck.app.data.BuiltInTemplateCatalog { *; }
-keep class com.walletdeck.app.data.BuiltInCardTemplate { *; }
-keepclassmembers class * extends androidx.room.RoomDatabase {
    <init>(...);
}
