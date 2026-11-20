package bi.mwalimu.app.data

import android.content.Context
import bi.mwalimu.app.data.model.StudentProfile
import java.security.MessageDigest

class SettingsRepository(context: Context) {

    private val prefs = context.getSharedPreferences("mwalimu_settings", Context.MODE_PRIVATE)

    fun profile(): StudentProfile = StudentProfile(
        name = prefs.getString(KEY_NAME, "") ?: "",
        level = prefs.getString(KEY_LEVEL, "7e année fondamentale")
            ?: "7e année fondamentale",
        dailyGoalMinutes = prefs.getInt(KEY_DAILY_GOAL, 15),
        pinHash = prefs.getString(KEY_PIN_HASH, "") ?: "",
        licenseActivated = prefs.getBoolean(KEY_LICENSE, true),
    )

    fun saveStudent(name: String, level: String) {
        prefs.edit()
            .putString(KEY_NAME, name.trim())
            .putString(KEY_LEVEL, level)
            .apply()
    }

    fun setDailyGoal(minutes: Int) {
        prefs.edit().putInt(KEY_DAILY_GOAL, minutes.coerceIn(5, 120)).apply()
    }

    fun hasCustomPin(): Boolean = !(prefs.getString(KEY_PIN_HASH, "") ?: "").isNullOrBlank()

    fun setPin(pin: String) {
        prefs.edit().putString(KEY_PIN_HASH, hash(pin)).apply()
    }

    /** PIN de démonstration tant qu'aucun PIN n'a été défini. */
    fun verifyPin(pin: String): Boolean {
        val stored = prefs.getString(KEY_PIN_HASH, "") ?: ""
        return if (stored.isBlank()) pin == DEMO_PIN else stored == hash(pin)
    }

    fun setLicenseActivated(activated: Boolean) {
        prefs.edit().putBoolean(KEY_LICENSE, activated).apply()
    }

    fun resetProfile() {
        prefs.edit().clear().apply()
    }

    private fun hash(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    companion object {
        const val DEMO_PIN = "1234"
        private const val KEY_NAME = "student_name"
        private const val KEY_LEVEL = "student_level"
        private const val KEY_DAILY_GOAL = "daily_goal_minutes"
        private const val KEY_PIN_HASH = "parent_pin_hash"
        private const val KEY_LICENSE = "license_activated"
    }
}
