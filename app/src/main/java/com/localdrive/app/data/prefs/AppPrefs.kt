package com.localdrive.app.data.prefs

import android.content.Context
import android.content.SharedPreferences
import java.security.MessageDigest

class AppPrefs(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("localdrive_prefs", Context.MODE_PRIVATE)

    var onboardingDone: Boolean
        get() = prefs.getBoolean("onboarding_done", false)
        set(value) = prefs.edit().putBoolean("onboarding_done", value).apply()

    var leftPanePath: String?
        get() = prefs.getString("left_pane_path", null)
        set(value) = prefs.edit().putString("left_pane_path", value).apply()

    var rightPanePath: String?
        get() = prefs.getString("right_pane_path", null)
        set(value) = prefs.edit().putString("right_pane_path", value).apply()

    var leftHomePath: String?
        get() = prefs.getString("left_home_path", null)
        set(value) = prefs.edit().putString("left_home_path", value).apply()

    var rightHomePath: String?
        get() = prefs.getString("right_home_path", null)
        set(value) = prefs.edit().putString("right_home_path", value).apply()

    var bookmarks: Set<String>
        get() = prefs.getStringSet("mt_bookmarks", emptySet())?.toSet() ?: emptySet()
        set(value) = prefs.edit().putStringSet("mt_bookmarks", value.toSet()).apply()

    var isGridView: Boolean
        get() = prefs.getBoolean("is_grid_view", false)
        set(value) = prefs.edit().putBoolean("is_grid_view", value).apply()

    var sortFieldName: String
        get() = prefs.getString("sort_field", "NAME_ASC") ?: "NAME_ASC"
        set(value) = prefs.edit().putString("sort_field", value).apply()

    var appLockEnabled: Boolean
        get() = prefs.getBoolean("app_lock_enabled", false)
        set(value) = prefs.edit().putBoolean("app_lock_enabled", value).apply()

    var biometricEnabled: Boolean
        get() = prefs.getBoolean("biometric_enabled", false)
        set(value) = prefs.edit().putBoolean("biometric_enabled", value).apply()

    var pinHash: String?
        get() = prefs.getString("pin_hash", null)
        set(value) = prefs.edit().putString("pin_hash", value).apply()

    // Versioned keys so older v1.x installs default cleanly to MT Classic Dark with dynamic color OFF.
    var dynamicColorEnabled: Boolean
        get() = prefs.getBoolean("dynamic_color_v31", false)
        set(value) = prefs.edit().putBoolean("dynamic_color_v31", value).apply()

    var themeMode: String
        get() = prefs.getString("theme_mode_v31", "DARK") ?: "DARK"
        set(value) = prefs.edit().putString("theme_mode_v31", value).apply()

    var showHiddenFiles: Boolean
        get() = prefs.getBoolean("show_hidden", true)
        set(value) = prefs.edit().putBoolean("show_hidden", value).apply()

    var autoBackupBak: Boolean
        get() = prefs.getBoolean("auto_backup_bak", true)
        set(value) = prefs.edit().putBoolean("auto_backup_bak", value).apply()

    var keepScreenAwake: Boolean
        get() = prefs.getBoolean("keep_screen_awake", true)
        set(value) = prefs.edit().putBoolean("keep_screen_awake", value).apply()

    var editorWordWrap: Boolean
        get() = prefs.getBoolean("editor_word_wrap", false)
        set(value) = prefs.edit().putBoolean("editor_word_wrap", value).apply()

    var editorFontSizeSp: Float
        get() = prefs.getFloat("editor_font_sp", 13.0f)
        set(value) = prefs.edit().putFloat("editor_font_sp", value).apply()

    var editorTabSize: String
        get() = prefs.getString("editor_tab_size", "4") ?: "4"
        set(value) = prefs.edit().putString("editor_tab_size", value).apply()

    var editorEncoding: String
        get() = prefs.getString("editor_encoding", "UTF-8") ?: "UTF-8"
        set(value) = prefs.edit().putString("editor_encoding", value).apply()

    var editorAutoSave: Boolean
        get() = prefs.getBoolean("editor_auto_save", false)
        set(value) = prefs.edit().putBoolean("editor_auto_save", value).apply()

    fun addBookmark(path: String) {
        bookmarks = bookmarks + path
    }

    fun removeBookmark(path: String) {
        bookmarks = bookmarks - path
    }

    fun hasPin(): Boolean = !pinHash.isNullOrBlank()

    fun setPin(pin: String) {
        pinHash = sha256("localdrive_salt_v1:$pin")
    }

    fun verifyPin(pin: String): Boolean {
        val stored = pinHash ?: return false
        return stored == sha256("localdrive_salt_v1:$pin")
    }

    fun clearPin() {
        prefs.edit().remove("pin_hash").putBoolean("app_lock_enabled", false).apply()
    }

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }
}
