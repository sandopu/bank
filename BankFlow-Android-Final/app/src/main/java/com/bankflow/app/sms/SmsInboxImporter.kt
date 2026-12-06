package com.bankflow.app.sms

import android.content.Context
import android.provider.Telephony

object SmsInboxImporter {

    suspend fun importRecentInbox(context: Context, daysBack: Int = 90): Int {
        val cutoffMillis = System.currentTimeMillis() - daysBack.toLong() * 24L * 60L * 60L * 1000L
        val projection = arrayOf(
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE
        )
        val selection = "${Telephony.Sms.DATE} >= ?"
        val selectionArgs = arrayOf(cutoffMillis.toString())

        var importedCount = 0
        context.contentResolver.query(
            Telephony.Sms.Inbox.CONTENT_URI,
            projection,
            selection,
            selectionArgs,
            "${Telephony.Sms.DATE} ASC"
        )?.use { cursor ->
            val addrIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
            val bodyIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.BODY)
            val dateIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.DATE)

            while (cursor.moveToNext()) {
                val sender = cursor.getString(addrIdx) ?: "BANK-SMS"
                val body = cursor.getString(bodyIdx) ?: continue
                val dateMillis = cursor.getLong(dateIdx)
                val saved = SmsIngestionManager.ingestSms(
                    context = context,
                    sender = sender,
                    rawBody = body,
                    timestampMillis = dateMillis,
                    autoConfirm = true
                )
                if (saved != null) {
                    importedCount++
                }
            }
        }
        return importedCount
    }
}
