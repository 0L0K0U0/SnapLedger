package com.example.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.MainActivity
import java.time.LocalDate

object WidgetIntents {
    const val EXTRA_WIDGET_ACTION = "com.example.EXTRA_WIDGET_ACTION"
    const val EXTRA_WIDGET_DATE = "com.example.EXTRA_WIDGET_DATE"
    const val EXTRA_PENDING_TX_ID = "com.example.EXTRA_PENDING_TX_ID"

    const val ACTION_OPEN_TODAY_BILLS = "open_today_bills"
    const val ACTION_OPEN_DATE_BILLS = "open_date_bills"
    const val ACTION_OPEN_SCAN_RECEIPT = "open_scan_receipt"
    const val ACTION_OPEN_MANUAL_ENTRY = "open_manual_entry"
    const val ACTION_OPEN_SENTENCE_ENTRY = "open_sentence_entry"
    const val ACTION_OPEN_PENDING_REVIEW = "open_pending_review"
    const val ACTION_OPEN_PENDING_TX = "open_pending_tx"

    const val BROADCAST_TOGGLE_HIDE_AMOUNT = "com.example.widget.TOGGLE_HIDE_AMOUNT"

    fun createMainActivityPendingIntent(
        context: Context,
        requestCode: Int,
        action: String,
        date: LocalDate? = null
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_WIDGET_ACTION, action)
            if (date != null) {
                putExtra(EXTRA_WIDGET_DATE, date.toString())
            }
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
