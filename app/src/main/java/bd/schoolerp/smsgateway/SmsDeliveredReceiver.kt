package bd.schoolerp.smsgateway

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.telephony.SmsMessage
import kotlin.concurrent.thread

class SmsDeliveredReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val sendId = intent.getStringExtra("send_id") ?: return
        val pdu = intent.getByteArrayExtra("pdu") ?: return
        val report = SmsMessage.createFromPdu(pdu, intent.getStringExtra("format")) ?: return
        if (report.status != 0) return // 0 = received by the handset
        val prefs = context.getSharedPreferences("delivery_parts", 0)
        val got = HashSet(prefs.getStringSet(sendId, emptySet()) ?: emptySet())
        got.add(intent.getIntExtra("part_index", 0).toString())
        if (got.size < intent.getIntExtra("part_total", 1)) {
            prefs.edit().putStringSet(sendId, got).commit()
            return
        }
        prefs.edit().remove(sendId).apply()
        SmsSender.updateRow(context, intent.getStringExtra("row"), status = Telephony.Sms.STATUS_COMPLETE)
        val jobId = intent.getLongExtra("job_id", 0)
        if (jobId <= 0) return
        ReportQueue.add(context, jobId, "delivered", "Handset delivery report received")
        val result = goAsync()
        thread { try { ReportQueue.flush(context.applicationContext) } finally { result.finish() } }
    }
}
