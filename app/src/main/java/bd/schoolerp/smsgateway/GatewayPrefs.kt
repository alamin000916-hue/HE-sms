package bd.schoolerp.smsgateway

import android.content.Context

object GatewayPrefs {
    private const val FILE = "gateway_config"
    fun baseUrl(c: Context) = c.getSharedPreferences(FILE, 0).getString("base_url", "")!!.trim().trimEnd('/')
    fun token(c: Context) = c.getSharedPreferences(FILE, 0).getString("token", "")!!.trim()
    fun isRunning(c: Context) = c.getSharedPreferences(FILE, 0).getBoolean("is_running", false)
    fun isEnabled(c: Context) = c.getSharedPreferences(FILE, 0).getBoolean("enabled", false)
    fun lastError(c: Context) = c.getSharedPreferences(FILE, 0).getString("last_error", "")!!.trim()
    fun lastPollAt(c: Context) = c.getSharedPreferences(FILE, 0).getLong("last_poll_at", 0L)

    fun setEnabled(c: Context, enabled: Boolean) {
        c.getSharedPreferences(FILE, 0).edit().putBoolean("enabled", enabled).apply()
    }
    fun setRunning(c: Context, running: Boolean) {
        c.getSharedPreferences(FILE, 0).edit().putBoolean("is_running", running).apply()
    }
    fun setLastError(c: Context, message: String) {
        c.getSharedPreferences(FILE, 0).edit().putString("last_error", message.trim().take(300)).apply()
    }
    fun setLastPollAt(c: Context, timestamp: Long) {
        c.getSharedPreferences(FILE, 0).edit().putLong("last_poll_at", timestamp).apply()
    }
    fun save(c: Context, base: String, token: String) {
        c.getSharedPreferences(FILE, 0).edit()
            .putString("base_url", base.trim().trimEnd('/'))
            .putString("token", token.trim())
            .apply()
    }
    fun ready(c: Context) = baseUrl(c).startsWith("https://") && token(c).length >= 32
}
