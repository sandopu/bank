package com.bankflow.app

import android.app.Application
import com.bankflow.app.data.BankFlowDatabase
import com.bankflow.app.notification.NotificationHelper

class BankFlowApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        BankFlowDatabase.getInstance(this)
        NotificationHelper.ensureChannel(this)
    }
}
