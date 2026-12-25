package bd.schoolerp.smsgateway

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.widget.Toast
import kotlin.concurrent.thread

class SmsSentReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val sendId = intent.getStringExtra("send_id") ?: return
        val index = intent.getIntExtra("part_index", 0)
        val total = intent.getIntExtra("part_total", 1)
        val jobId = intent.getLongExtra("job_id", 0)
        val prefs = context.getSharedPreferences("gateway_parts", 0)
        val old = prefs.getString(sendId, null) ?: "?".repeat(total)
        val chars = old.toCharArray()
        if (index in chars.indices) chars[index] = if (resultCode == Activity.RESULT_OK) '1' else '0'
        val state = String(chars)
        if (state.contains('?')) {
            prefs.edit().putString(sendId, state).commit()
            return
        }
        prefs.edit().remove(sendId).apply()
        val ok = state.all { it == '1' }
        DailyStats.add(context, ok)
        SmsSender.updateRow(context, intent.getStringExtra("row"),
            if (ok) Telephony.Sms.MESSAGE_TYPE_SENT else Telephony.Sms.MESSAGE_TYPE_FAILED)
        if (!ok) Toast.makeText(context, "SMS পাঠানো যায়নি। ব্যালেন্স ও নেটওয়ার্ক দেখুন।", Toast.LENGTH_LONG).show()
        if (jobId <= 0) return
        if (ok) context.getSharedPreferences("gateway_done", 0).edit().putBoolean(jobId.toString(), true).commit()
        ReportQueue.add(context, jobId, if (ok) "sent" else "failed",
            if (ok) "Accepted by Android modem" else "SMS send failed (Android result=$resultCode)")
        val result = goAsync()
        thread { try { ReportQueue.flush(context.applicationContext) } finally { result.finish() } }
    }
}
