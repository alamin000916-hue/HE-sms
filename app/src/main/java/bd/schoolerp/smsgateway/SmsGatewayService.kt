package bd.schoolerp.smsgateway

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject

class SmsGatewayService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pollingJob: kotlinx.coroutines.Job? = null

    override fun onCreate() {
        super.onCreate()
        GatewayPrefs.setRunning(this, true)
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(7, notification(), android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(7, notification())
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!GatewayPrefs.ready(this)) {
            GatewayPrefs.setLastError(this, "সঠিক HTTPS URL এবং ৩২+ অক্ষরের Device Token পাওয়া যায়নি।")
            GatewayPrefs.setRunning(this, false)
            stopSelf()
            return START_NOT_STICKY
        }
        GatewayPrefs.setRunning(this, true)
        if (pollingJob?.isActive != true) pollingJob = scope.launch {
            while (isActive) {
                try {
                    val context = this@SmsGatewayService
                    ReportQueue.flush(context)
                    if (recentParts() >= 25) {
                        GatewayPrefs.setLastError(context, "৩০ মিনিটে ২৫+ SMS পার্ট হয়ে গেছে, বিরতিতে আছে।")
                        delay(60000)
                        continue
                    }
                    val result = ApiClient.request(GatewayPrefs.baseUrl(context), GatewayPrefs.token(context), "/api/sms-gateway/pull")
                    GatewayPrefs.setLastPollAt(context, System.currentTimeMillis())
                    GatewayPrefs.setLastError(context, "")
                    val job = result.optJSONObject("job")
                    if (job != null) {
                        sendJob(job)
                        delay(30000)
                    } else {
                        delay((result.optInt("poll_after_seconds", 15).coerceIn(5, 60) * 1000L))
                    }
                } catch (e: Exception) {
                    val msg = e.message?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName
                    GatewayPrefs.setLastError(this@SmsGatewayService, msg)
                    delay(15000)
                }
            }
        }
        return START_STICKY
    }

    /** SMS parts sent by the gateway in the last 30 minutes (Android limits bursts). */
    private fun recentTimes(): List<Long> {
        val since = System.currentTimeMillis() - 30 * 60 * 1000L
        return getSharedPreferences("gateway_rate", 0).getString("times", "")!!
            .split(",").mapNotNull { it.toLongOrNull() }.filter { it > since }
    }

    private fun recentParts() = recentTimes().size

    private fun sendJob(job: JSONObject) {
        val id = job.getLong("id")
        // Already sent once but the server did not hear: report again, do not send twice.
        if (getSharedPreferences("gateway_done", 0).getBoolean(id.toString(), false)) {
            ReportQueue.add(this, id, "sent", "Already sent by this phone")
            return
        }
        try {
            val message = job.getString("message")
            val count = SmsHelper.smsManager(this).divideMessage(message).size
            SmsSender.send(this, job.getString("to"), message, id)
            val now = System.currentTimeMillis()
            val times = recentTimes() + List(count) { now }
            getSharedPreferences("gateway_rate", 0).edit().putString("times", times.joinToString(",")).apply()
        } catch (e: Exception) {
            ReportQueue.add(this, id, "failed", e.message ?: "Android SMS send failed")
        }
    }

    private fun notification(): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel("sms_gateway", "হাজীগঞ্জ এক্সপ্রেস গেটওয়ে", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return Notification.Builder(this, "sms_gateway")
            .setContentTitle("হাজীগঞ্জ এক্সপ্রেস SMS গেটওয়ে")
            .setContentText("ব্যাকগ্রাউন্ডে SMS Queue চালু আছে")
            .setSmallIcon(android.R.drawable.sym_action_email)
            .setContentIntent(open)
            .build()
    }

    override fun onDestroy() {
        GatewayPrefs.setRunning(this, false)
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
