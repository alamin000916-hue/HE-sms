package bd.schoolerp.smsgateway

import android.content.Context
import org.json.JSONObject

/** Reports are kept on disk until the server accepts them, so a network drop loses nothing. */
object ReportQueue {
    private fun prefs(c: Context) = c.getSharedPreferences("report_queue", 0)

    fun add(c: Context, jobId: Long, status: String, detail: String) {
        prefs(c).edit().putString("${jobId}_$status",
            JSONObject().put("job_id", jobId).put("status", status).put("detail", detail).toString()).commit()
    }

    /** Blocking network call: never run on the main thread. */
    @Synchronized
    fun flush(c: Context) {
        if (!GatewayPrefs.ready(c)) return
        // "sent" sorts after "delivered" alphabetically, so send it first explicitly.
        val pending = prefs(c).all.keys.sortedBy { if (it.endsWith("_delivered")) 1 else 0 }
        for (key in pending) {
            val body = prefs(c).getString(key, null) ?: continue
            try {
                ApiClient.request(GatewayPrefs.baseUrl(c), GatewayPrefs.token(c), "/api/sms-gateway/report", JSONObject(body))
                prefs(c).edit().remove(key).apply()
            } catch (e: Exception) {
                val msg = e.message.orEmpty()
                if (msg.startsWith("HTTP 404") || msg.startsWith("HTTP 422")) prefs(c).edit().remove(key).apply()
                else return
            }
        }
    }
}
