package com.bankflow.app.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.bankflow.app.R
import com.bankflow.app.data.TransactionEntity
import com.bankflow.app.ui.MainActivity
import com.bankflow.app.ui.QuickCategoryPickerActivity
import java.text.NumberFormat
import java.util.Locale

object NotificationHelper {

    const val CHANNEL_ID = "bankflow_sms_alerts"
    const val EXTRA_TX_ID = "extra_tx_id"
    const val ACTION_CONFIRM = "com.bankflow.app.ACTION_CONFIRM"

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Bank SMS Alerts",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Instant alerts when a bank transaction SMS is detected offline"
        }
        manager.createNotificationChannel(channel)
    }

    fun showTransactionAlert(context: Context, tx: TransactionEntity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        ensureChannel(context)
        val notifId = (tx.id % Int.MAX_VALUE).toInt()
        val formattedAmount = formatAmount(tx.amount, tx.currency, tx.type == "CREDIT")

        val openAppIntent = PendingIntent.getActivity(
            context,
            notifId,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val confirmIntent = PendingIntent.getBroadcast(
            context,
            notifId + 100000,
            Intent(context, NotificationActionReceiver::class.java).apply {
                action = ACTION_CONFIRM
                putExtra(EXTRA_TX_ID, tx.id)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val otherIntent = PendingIntent.getActivity(
            context,
            notifId + 200000,
            Intent(context, QuickCategoryPickerActivity::class.java).apply {
                putExtra(EXTRA_TX_ID, tx.id)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = "$formattedAmount · ${tx.merchant}"
        val subtitle = "${tx.bankName} ••${tx.accountLast4} · Suggested: ${tx.category}"

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_bankflow_notif)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent)
            .addAction(0, "Confirm (${tx.category})", confirmIntent)
            .addAction(0, "Other", otherIntent)
            .build()

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(notifId, notification)
    }

    fun cancelNotification(context: Context, txId: Long) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancel((txId % Int.MAX_VALUE).toInt())
    }

    fun formatAmount(amount: Double, currency: String, isCredit: Boolean): String {
        val locale = if (currency == "USD") Locale.US else Locale("en", "IN")
        val symbol = if (currency == "USD") "$" else "₹"
        val formatter = NumberFormat.getNumberInstance(locale).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }
        val sign = if (isCredit) "+" else "-"
        return "$sign$symbol${formatter.format(amount)}"
    }
}
