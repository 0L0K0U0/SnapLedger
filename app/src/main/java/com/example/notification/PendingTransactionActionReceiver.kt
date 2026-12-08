package com.example.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.MainActivity
import com.example.data.AppDatabase
import com.example.data.ConfirmByIdOutcome
import com.example.data.TransactionRepository
import com.example.widget.WidgetIntents
import com.example.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class PendingTransactionActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ACTION_CONFIRM_PENDING) return
        val txId = intent.getLongExtra(EXTRA_TRANSACTION_ID, -1L)
        if (txId <= 0L) return

        val appContext = context.applicationContext
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val repo = TransactionRepository(AppDatabase.getInstance(appContext).transactionDao())
                when (repo.confirmPendingByIdIfEligible(txId)) {
                    is ConfirmByIdOutcome.Confirmed -> {
                        PendingTransactionNotifier.cancelForTransaction(appContext, txId)
                        WidgetUpdater.refreshAllSync(appContext)
                    }
                    is ConfirmByIdOutcome.AlreadyPosted,
                    ConfirmByIdOutcome.NotFound -> {
                        PendingTransactionNotifier.cancelForTransaction(appContext, txId)
                    }
                    is ConfirmByIdOutcome.RequiresReview -> {
                        val reviewIntent = Intent(appContext, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP
                            putExtra(WidgetIntents.EXTRA_WIDGET_ACTION, WidgetIntents.ACTION_OPEN_PENDING_TX)
                            putExtra(WidgetIntents.EXTRA_PENDING_TX_ID, txId)
                        }
                        appContext.startActivity(reviewIntent)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_CONFIRM_PENDING = "com.example.notification.ACTION_CONFIRM_PENDING"
        const val EXTRA_TRANSACTION_ID = "com.example.notification.EXTRA_TRANSACTION_ID"
    }
}
