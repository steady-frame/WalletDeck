package com.walletdeck.app.data

import android.content.Context

class PreferencesManager(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    var biometricLockEnabled: Boolean
        get() = prefs.getBoolean(KEY_BIOMETRIC_LOCK, true)
        set(value) = prefs.edit().putBoolean(KEY_BIOMETRIC_LOCK, value).apply()

    var screenshotProtectionEnabled: Boolean
        get() = prefs.getBoolean(KEY_SCREENSHOT_PROTECTION, true)
        set(value) = prefs.edit().putBoolean(KEY_SCREENSHOT_PROTECTION, value).apply()

    var hasSeededDemoCards: Boolean
        get() = prefs.getBoolean(KEY_SEEDED_DEMO, false)
        set(value) = prefs.edit().putBoolean(KEY_SEEDED_DEMO, value).apply()

    companion object {
        private const val PREFS_NAME = "wallet_deck_prefs"
        private const val KEY_BIOMETRIC_LOCK = "biometric_lock_enabled"
        private const val KEY_SCREENSHOT_PROTECTION = "screenshot_protection_enabled"
        private const val KEY_SEEDED_DEMO = "has_seeded_demo_cards"
    }
}
