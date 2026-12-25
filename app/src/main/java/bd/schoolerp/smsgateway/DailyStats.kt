package bd.schoolerp.smsgateway

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object DailyStats {
    private fun prefs(c: Context) = c.getSharedPreferences("daily_stats", 0)
    private fun today() = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())

    @Synchronized
    fun add(c: Context, ok: Boolean) {
        val key = today() + if (ok) "_sent" else "_failed"
        prefs(c).edit().putInt(key, prefs(c).getInt(key, 0) + 1).apply()
    }

    fun sent(c: Context) = prefs(c).getInt(today() + "_sent", 0)
    fun failed(c: Context) = prefs(c).getInt(today() + "_failed", 0)
}
