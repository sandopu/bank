package com.bankflow.app.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.bankflow.app.notification.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SmsBroadcastReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isNullOrEmpty()) return

        // Concatenate multipart SMS PDUs per sender so long bank alerts never get split
        val groupedBySender = LinkedHashMap<String, Pair<StringBuilder, Long>>()
        for (sms in messages) {
            val sender = sms.displayOriginatingAddress ?: sms.originatingAddress ?: "BANK-SMS"
            val bodyPart = sms.displayMessageBody ?: sms.messageBody ?: ""
            val ts = if (sms.timestampMillis > 0L) sms.timestampMillis else System.currentTimeMillis()
            val entry = groupedBySender.getOrPut(sender) { StringBuilder() to ts }
            entry.first.append(bodyPart)
        }

        val pendingResult = goAsync()
        val appContext = context.applicationContext

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                for ((sender, pair) in groupedBySender) {
                    val fullBody = pair.first.toString()
                    val timestamp = pair.second
                    val savedTx = SmsIngestionManager.ingestSms(
                        context = appContext,
                        sender = sender,
                        rawBody = fullBody,
                        timestampMillis = timestamp,
                        autoConfirm = false
                    )
                    if (savedTx != null) {
                        NotificationHelper.showTransactionAlert(appContext, savedTx)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
