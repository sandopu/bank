package com.bankflow.app.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.bankflow.app.data.BankFlowDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class NotificationActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != NotificationHelper.ACTION_CONFIRM) return
        val txId = intent.getLongExtra(NotificationHelper.EXTRA_TX_ID, -1L)
        if (txId <= 0L) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                BankFlowDatabase.getInstance(appContext).dao().confirmTransaction(txId)
                NotificationHelper.cancelNotification(appContext, txId)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
