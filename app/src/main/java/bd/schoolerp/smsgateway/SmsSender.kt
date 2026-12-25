package bd.schoolerp.smsgateway

import android.app.PendingIntent
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Telephony

/** Single send path for chat and gateway. The message row is updated when Android reports a result. */
object SmsSender {
    fun send(context: Context, to: String, body: String, jobId: Long = 0L) {
        val number = if (to.startsWith("880") && to.length == 13) "+$to" else to
        val sms = SmsHelper.smsManager(context)
        val parts = sms.divideMessage(body)
        // Only the default SMS app may write rows. Otherwise Android stores the message itself.
        val row: Uri? = if (SmsHelper.isDefaultSmsApp(context)) runCatching {
            context.contentResolver.insert(Telephony.Sms.CONTENT_URI, ContentValues().apply {
                put(Telephony.Sms.ADDRESS, number)
                put(Telephony.Sms.BODY, body)
                put(Telephony.Sms.DATE, System.currentTimeMillis())
                put(Telephony.Sms.READ, 1)
                put(Telephony.Sms.SEEN, 1)
                put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_OUTBOX)
            })
        }.getOrNull() else null

        val sendId = System.nanoTime().toString()
        val sent = ArrayList<PendingIntent>()
        val delivered = ArrayList<PendingIntent>()
        for (i in 0 until parts.size) {
            fun pending(cls: Class<*>, kind: String, flags: Int): PendingIntent {
                val intent = Intent(context, cls).apply {
                    data = Uri.parse("hgsms://$kind/$sendId/$i")
                    putExtra("send_id", sendId); putExtra("row", row?.toString())
                    putExtra("job_id", jobId); putExtra("part_index", i); putExtra("part_total", parts.size)
                }
                return PendingIntent.getBroadcast(context, 0, intent, flags)
            }
            sent.add(pending(SmsSentReceiver::class.java, "sent", PendingIntent.FLAG_IMMUTABLE))
            // Delivery intent must be mutable: Android adds the status report PDU to it.
            val mutable = if (android.os.Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
            delivered.add(pending(SmsDeliveredReceiver::class.java, "delivered", mutable))
        }
        try {
            if (parts.size == 1) sms.sendTextMessage(number, null, body, sent[0], delivered[0])
            else sms.sendMultipartTextMessage(number, null, parts, sent, delivered)
        } catch (e: Exception) {
            updateRow(context, row?.toString(), Telephony.Sms.MESSAGE_TYPE_FAILED)
            throw e
        }
    }

    fun updateRow(context: Context, row: String?, type: Int? = null, status: Int? = null) {
        if (row == null) return
        runCatching {
            val values = ContentValues()
            if (type != null) values.put(Telephony.Sms.TYPE, type)
            if (status != null) values.put(Telephony.Sms.STATUS, status)
            context.contentResolver.update(Uri.parse(row), values, null, null)
        }
    }
}
