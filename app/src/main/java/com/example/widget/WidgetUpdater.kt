package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.Bundle
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.example.R
import com.example.data.AppDatabase
import com.example.data.SettingsRepository
import com.example.domain.CurrencyCatalog
import com.example.domain.MoneyFormatter
import com.example.domain.WidgetDataCalculator
import com.example.domain.WidgetSnapshotData
import com.example.ui.i18n.AppResourceAccessor
import com.example.ui.i18n.DisplayConfigResolver
import com.example.ui.i18n.LocalizedContextHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

object WidgetUpdater {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun refreshAllAsync(context: Context) {
        val appContext = context.applicationContext
        scope.launch {
            refreshAllSync(appContext)
        }
    }

    suspend fun refreshAllSync(context: Context) {
        val appContext = context.applicationContext
        val transactions = AppDatabase.getInstance(appContext).transactionDao().getAllSnapshot()
        val settings = SettingsRepository(appContext).getCurrentSettings()
        val config = DisplayConfigResolver.resolve(appContext, settings)
        val localizedContext = LocalizedContextHelper.createLocalizedContext(appContext, config.resolvedLanguage)
        val appRes = AppResourceAccessor(localizedContext, config)
        val snapshot = WidgetDataCalculator.compute(
            transactions = transactions,
            zoneId = config.zoneId,
            defaultCurrency = config.defaultCurrency,
            todayBarLabel = appRes.str(R.string.widget_today_bar_label),
            weekdayLabelProvider = { day -> appRes.weekdayNarrowLabel(day) }
        )
        val manager = AppWidgetManager.getInstance(appContext)

        updateTodayWidgets(appContext, manager, snapshot, settings.hideWidgetAmount, appRes)
        updateQuickAddWidgets(appContext, manager, appRes)
        updateWeeklyWidgets(appContext, manager, snapshot, appRes)
        updatePendingWidgets(appContext, manager, snapshot, appRes)
    }

    private fun formatCurrencyTotals(
        totalsByCurrency: Map<String, Long>,
        defaultCurrency: String,
        regionLocale: Locale
    ): String {
        if (totalsByCurrency.isEmpty()) {
            return MoneyFormatter.format(0L, defaultCurrency, regionLocale)
        }
        return totalsByCurrency.entries.joinToString(" · ") { (cur, minor) ->
            MoneyFormatter.format(minor, cur, regionLocale)
        }
    }

    internal fun updateTodayWidgets(
        context: Context,
        manager: AppWidgetManager,
        snapshot: WidgetSnapshotData,
        hideAmount: Boolean,
        appRes: AppResourceAccessor,
        targetIds: IntArray? = null
    ) {
        val ids = targetIds ?: manager.getAppWidgetIds(
            ComponentName(context, TodayExpenseWidgetProvider::class.java)
        )
        if (ids.isEmpty()) return

        val regionLocale = appRes.config.regionLocale
        val prefix = CurrencyCatalog.displayPrefix(snapshot.defaultCurrency, regionLocale)

        for (id in ids) {
            val options = manager.getAppWidgetOptions(id)
            val minWidthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 140)
            val views = RemoteViews(context.packageName, R.layout.widget_today_expense)

            views.setTextViewText(R.id.widget_today_title, appRes.str(R.string.widget_today_title))

            val amountText = if (hideAmount) {
                "$prefix ••••"
            } else {
                formatCurrencyTotals(snapshot.todayExpenseByCurrency, snapshot.defaultCurrency, regionLocale)
            }
            views.setTextViewText(R.id.widget_today_amount, amountText)
            views.setTextViewText(
                R.id.widget_today_count,
                appRes.plurals(R.plurals.widget_today_count, snapshot.todayExpenseCount, snapshot.todayExpenseCount)
            )

            val amountSp = when {
                snapshot.todayExpenseByCurrency.size > 1 -> 15f
                minWidthDp < 130 -> 18f
                else -> 22f
            }
            views.setTextViewTextSize(R.id.widget_today_amount, TypedValue.COMPLEX_UNIT_SP, amountSp)

            views.setOnClickPendingIntent(
                R.id.widget_today_root,
                WidgetIntents.createMainActivityPendingIntent(
                    context = context,
                    requestCode = 101,
                    action = WidgetIntents.ACTION_OPEN_TODAY_BILLS
                )
            )

            val toggleIntent = Intent(context, TodayExpenseWidgetProvider::class.java).apply {
                action = WidgetIntents.BROADCAST_TOGGLE_HIDE_AMOUNT
            }
            val togglePi = PendingIntent.getBroadcast(
                context,
                102,
                toggleIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_today_eye_btn, togglePi)

            manager.updateAppWidget(id, views)
        }
    }

    internal fun updateQuickAddWidgets(
        context: Context,
        manager: AppWidgetManager,
        appRes: AppResourceAccessor,
        targetIds: IntArray? = null
    ) {
        val ids = targetIds ?: manager.getAppWidgetIds(
            ComponentName(context, QuickAddWidgetProvider::class.java)
        )
        if (ids.isEmpty()) return

        for (id in ids) {
            val options = manager.getAppWidgetOptions(id)
            val minWidthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250)
            val labelSp = if (minWidthDp < 240) 11f else 12f

            val views = RemoteViews(context.packageName, R.layout.widget_quick_add)
            views.setTextViewText(R.id.widget_text_scan, appRes.str(R.string.widget_scan_label))
            views.setTextViewText(R.id.widget_text_manual, appRes.str(R.string.widget_manual_label))
            views.setTextViewText(R.id.widget_text_sentence, appRes.str(R.string.widget_sentence_label))
            views.setTextViewTextSize(R.id.widget_text_scan, TypedValue.COMPLEX_UNIT_SP, labelSp)
            views.setTextViewTextSize(R.id.widget_text_manual, TypedValue.COMPLEX_UNIT_SP, labelSp)
            views.setTextViewTextSize(R.id.widget_text_sentence, TypedValue.COMPLEX_UNIT_SP, labelSp)

            views.setOnClickPendingIntent(
                R.id.widget_btn_scan,
                WidgetIntents.createMainActivityPendingIntent(context, 201, WidgetIntents.ACTION_OPEN_SCAN_RECEIPT)
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_manual,
                WidgetIntents.createMainActivityPendingIntent(context, 202, WidgetIntents.ACTION_OPEN_MANUAL_ENTRY)
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_sentence,
                WidgetIntents.createMainActivityPendingIntent(context, 203, WidgetIntents.ACTION_OPEN_SENTENCE_ENTRY)
            )

            manager.updateAppWidget(id, views)
        }
    }

    internal fun updateWeeklyWidgets(
        context: Context,
        manager: AppWidgetManager,
        snapshot: WidgetSnapshotData,
        appRes: AppResourceAccessor,
        targetIds: IntArray? = null
    ) {
        val ids = targetIds ?: manager.getAppWidgetIds(
            ComponentName(context, WeeklyExpenseWidgetProvider::class.java)
        )
        if (ids.isEmpty()) return

        val isNight = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

        val maxDayCents = max(1L, snapshot.last7Days.maxOfOrNull { it.expenseCents } ?: 1L)

        val colIds = intArrayOf(
            R.id.day_col_0, R.id.day_col_1, R.id.day_col_2, R.id.day_col_3,
            R.id.day_col_4, R.id.day_col_5, R.id.day_col_6
        )
        val barIds = intArrayOf(
            R.id.day_bar_0, R.id.day_bar_1, R.id.day_bar_2, R.id.day_bar_3,
            R.id.day_bar_4, R.id.day_bar_5, R.id.day_bar_6
        )
        val labelIds = intArrayOf(
            R.id.day_label_0, R.id.day_label_1, R.id.day_label_2, R.id.day_label_3,
            R.id.day_label_4, R.id.day_label_5, R.id.day_label_6
        )

        val totalLabel = formatCurrencyTotals(
            snapshot.sevenDayTotalByCurrency,
            snapshot.defaultCurrency,
            appRes.config.regionLocale
        )

        for (id in ids) {
            val options: Bundle = manager.getAppWidgetOptions(id)
            val minHeightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 120)
            val barCanvasHeightPx = if (minHeightDp < 105) 90 else 130

            val views = RemoteViews(context.packageName, R.layout.widget_weekly_expense)
            views.setTextViewText(R.id.widget_weekly_title, appRes.str(R.string.widget_weekly_title))
            views.setTextViewText(R.id.widget_weekly_total, totalLabel)

            snapshot.last7Days.forEachIndexed { index, stat ->
                val ratio = if (stat.expenseCents <= 0L) 0.08f else (stat.expenseCents.toFloat() / maxDayCents.toFloat()).coerceIn(0.14f, 1f)
                val barBitmap = createBarBitmap(
                    widthPx = 36,
                    maxHeightPx = barCanvasHeightPx,
                    fillRatio = ratio,
                    isToday = stat.isToday,
                    isZero = stat.expenseCents == 0L,
                    isNight = isNight
                )
                views.setImageViewBitmap(barIds[index], barBitmap)
                views.setTextViewText(labelIds[index], stat.shortLabel)
                views.setOnClickPendingIntent(
                    colIds[index],
                    WidgetIntents.createMainActivityPendingIntent(
                        context = context,
                        requestCode = 300 + index,
                        action = WidgetIntents.ACTION_OPEN_DATE_BILLS,
                        date = stat.date
                    )
                )
            }

            manager.updateAppWidget(id, views)
        }
    }

    internal fun updatePendingWidgets(
        context: Context,
        manager: AppWidgetManager,
        snapshot: WidgetSnapshotData,
        appRes: AppResourceAccessor,
        targetIds: IntArray? = null
    ) {
        val ids = targetIds ?: manager.getAppWidgetIds(
            ComponentName(context, PendingBillsWidgetProvider::class.java)
        )
        if (ids.isEmpty()) return

        for (id in ids) {
            val options = manager.getAppWidgetOptions(id)
            val minWidthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250)
            val views = RemoteViews(context.packageName, R.layout.widget_pending_bills)

            views.setTextViewText(R.id.widget_pending_title, appRes.str(R.string.widget_pending_title))

            if (snapshot.pendingCount == 0) {
                views.setTextViewText(
                    R.id.widget_pending_badge,
                    appRes.plurals(R.plurals.widget_pending_badge, 0, 0)
                )
                views.setTextViewText(R.id.widget_pending_merchant, appRes.str(R.string.widget_pending_all_done))
                views.setTextViewText(R.id.widget_pending_amount, "")
                views.setViewVisibility(R.id.widget_pending_amount, View.GONE)
                views.setTextViewText(R.id.widget_pending_hint, appRes.str(R.string.widget_pending_all_done_hint))
            } else {
                views.setTextViewText(
                    R.id.widget_pending_badge,
                    appRes.plurals(R.plurals.widget_pending_badge, snapshot.pendingCount, snapshot.pendingCount)
                )
                views.setTextViewText(
                    R.id.widget_pending_merchant,
                    snapshot.latestPendingMerchant ?: appRes.str(R.string.widget_pending_merchant_fallback)
                )
                val amtLabel = if (snapshot.latestPendingUnclear || snapshot.latestPendingAmountCents == null) {
                    appRes.str(R.string.amount_unclear)
                } else {
                    MoneyFormatter.format(
                        snapshot.latestPendingAmountCents,
                        snapshot.latestPendingCurrency,
                        appRes.config.regionLocale
                    )
                }
                views.setViewVisibility(R.id.widget_pending_amount, View.VISIBLE)
                views.setTextViewText(R.id.widget_pending_amount, amtLabel)
                views.setTextViewText(
                    R.id.widget_pending_hint,
                    if (minWidthDp < 230) appRes.str(R.string.widget_pending_hint_compact)
                    else appRes.str(R.string.widget_pending_hint_full)
                )
            }

            views.setOnClickPendingIntent(
                R.id.widget_pending_root,
                WidgetIntents.createMainActivityPendingIntent(
                    context = context,
                    requestCode = 401,
                    action = WidgetIntents.ACTION_OPEN_PENDING_REVIEW
                )
            )
            manager.updateAppWidget(id, views)
        }
    }

    private fun createBarBitmap(
        widthPx: Int,
        maxHeightPx: Int,
        fillRatio: Float,
        isToday: Boolean,
        isZero: Boolean,
        isNight: Boolean
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(widthPx, maxHeightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val barHeight = (maxHeightPx * fillRatio).roundToInt().coerceAtLeast(8)
        val top = (maxHeightPx - barHeight).toFloat()

        val color = when {
            isToday && isNight -> 0xFF7AD9BD.toInt()
            isToday -> 0xFF0F5C4D.toInt()
            isZero && isNight -> 0x337AD9BD
            isZero -> 0x260F5C4D
            isNight -> 0x8849A88E.toInt()
            else -> 0x660F5C4D
        }

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.FILL
        }
        val radius = widthPx * 0.35f
        canvas.drawRoundRect(
            RectF(2f, top, widthPx - 2f, maxHeightPx.toFloat()),
            radius,
            radius,
            paint
        )
        return bitmap
    }
}
