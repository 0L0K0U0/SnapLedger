package com.example.ui.i18n

import androidx.compose.runtime.staticCompositionLocalOf
import com.example.domain.AiProvider
import com.example.domain.AppLanguage
import com.example.domain.AutoRecordMode
import com.example.domain.RecordSource
import com.example.domain.TransactionStatus
import com.example.domain.TransactionType
import java.time.DayOfWeek

data class ModelSetupStrings(
    val aiModelSuggestedLabel: String,
    val fetchModels: String,
    val modelListFailure: String,
    val modelListEmpty: String,
    val testReceipt: String,
    val receiptTestSuccess: String,
    val probeMismatch: String,
)

data class PendingNotificationStrings(
    val channelName: String,
    val channelDesc: String,
    val reviewTitle: (String) -> String,
    val confirmAction: String,
    val viewDetailsAction: String,
    val reviewAction: String,
    val readyToConfirmHint: String,
    val postNotifTitle: String,
    val postNotifGrantedDesc: String,
    val postNotifMissingDesc: String,
    val postNotifGrantBtn: String,
    val postNotifManageBtn: String,
    val alreadyPostedToast: String,
    val notFoundToast: String,
    val showAllPendingBtn: (Int) -> String
)

data class AppStrings(
    val language: AppLanguage,
    val appBrandTitle: String,
    val appSubtitle: String,
    // Navigation tabs
    val tabHome: String,
    val tabBills: String,
    val tabStats: String,
    val tabSettings: String,
    val collapsedNavDescPrefix: String,
    // Common
    val cancel: String,
    val delete: String,
    val confirm: String,
    val save: String,
    val reset: String,
    val back: String,
    val otherFallback: String,
    // Home Screen
    val notifDisabledPill: String,
    val autoRecordPausedPill: String,
    val autoRecordActivePrefix: String,
    val prevMonthDesc: String,
    val nextMonthDesc: String,
    val currencyTimezoneBadge: String,
    val monthlyBalance: String,
    val monthlyExpense: String,
    val monthlyIncome: String,
    val monthlyTransferPrefix: String,
    val monthlyTransferSuffix: String,
    val scanReceiptBtn: String,
    val importScreenshotBtn: String,
    val importScreenshotDesc: String,
    val manualEntryBtn: String,
    val sentenceEntryBtn: String,
    val notifBannerTitle: String,
    val notifBannerDesc: String,
    val goToSettings: String,
    val pendingBannerTitle: (Int) -> String,
    val pendingBannerDesc: String,
    val reviewNow: String,
    val recentAutoTitle: String,
    val recentAutoSourceHint: String,
    val recentPostedTitle: String,
    val allBillsBtn: String,
    val emptyIllustrationDesc: String,
    val emptyTitle: String,
    val emptySubtitle: String,
    // Transaction Row & Dialogs
    val pendingBadge: String,
    val amountUnclear: String,
    val excludedFromExpense: String,
    val receiptAttached: String,
    val receiptPreviewDesc: String,
    val duplicateTitle: String,
    val duplicateBody: (String) -> String,
    val duplicateExistingPrefix: String,
    val duplicateTxRefPrefix: String,
    val duplicateAttachBtn: String,
    val duplicateSeparateBtn: String,
    // Bills Screen
    val billsTitle: String,
    val billsSummary: (Int, String) -> String,
    val exportCsv: String,
    val dateFilterPrefix: String,
    val clearDateFilterDesc: String,
    val billsSearchPlaceholder: String,
    val searchDesc: String,
    val clearSearchDesc: String,
    val filterAll: String,
    val filterExpense: String,
    val filterIncome: String,
    val filterTransfer: String,
    val filterPending: String,
    val filterNotification: String,
    val filterReceipt: String,
    val filterManual: String,
    val billsEmptyTitle: String,
    val billsEmptySubtitle: String,
    // Stats Screen
    val statsTitle: String,
    val statsSubtitle: (String) -> String,
    val nlQueryHeader: String,
    val nlQueryPlaceholder: String,
    val nlQuerySendDesc: String,
    val nlSamplePrompts: List<String>,
    val nlQueryLoading: String,
    val nlQueryResultTitle: (String) -> String,
    val nlQueryMatchedCount: (Int, Boolean) -> String,
    val nlQueryDetailsHeader: (Int) -> String,
    val categoryBreakdownTitle: String,
    val categoryBreakdownEmpty: String,
    val countSuffix: (Int) -> String,
    val paymentBreakdownTitle: String,
    // Settings Main & Subpages
    val settingsTitle: String,
    val settingsSubtitle: String,
    val languageSettingTitle: String,
    val languageSettingDesc: String,
    val languageSubpageTitle: String,
    val languageSubpageSubtitle: String,
    val appearanceTitle: String,
    val glassPreviewTitle: String,
    val glassPreviewSubtitle: String,
    val glassTransparencyLabel: String,
    val glassOpaqueLabel: String,
    val glassDefaultLabel: String,
    val glassTranslucentLabel: String,
    val hideWidgetAmountTitle: String,
    val hideWidgetAmountDesc: String,
    val notifGrantedTitle: String,
    val notifMissingTitle: String,
    val notifGrantedDesc: String,
    val notifMissingDesc: String,
    val manageNotifAccess: String,
    val grantNotifAccess: String,
    val enableAutoRecordTitle: String,
    val enableAutoRecordDesc: String,
    val autoModeTitle: String,
    val monitoredAppsCardTitle: String,
    val monitoredAppsSummary: (Int) -> String,
    val monitoredAppsCardSubtitle: String,
    val monitoredAppsSubpageTitle: String,
    val monitoredAppsSubpageDesc: String,
    val monitoredAppsSearchPlaceholder: String,
    val resetDefaultsBtn: String,
    val installedOnDeviceBadge: String,
    val customPackagesHeader: String,
    val customPackagePlaceholder: String,
    val addPackageDesc: String,
    val privacyTitle: String,
    val privacyBullets: String,
    val widgetGuideTitle: String,
    val widgetGuideBullets: String,
    // Entry Sheets
    val scanChooserDesc: String,
    val scanChooserCamera: String,
    val scanChooserGallery: String,
    val manualSheetSubtitle: String,
    val amountRmLabel: String,
    val amountExamplePlaceholder: String,
    val amountErrorInvalid: String,
    val categoryLabel: String,
    val merchantOptionalLabel: String,
    val merchantOptionalPlaceholder: String,
    val paymentMethodLabel: String,
    val dateLabel: String,
    val noteOptionalLabel: String,
    val saveBillBtn: String,
    val sentenceSheetSubtitle: String,
    val sentenceInputLabel: String,
    val sentencePlaceholder: String,
    val sentenceExampleText: String,
    val sentenceFillExamplePrefix: String,
    val sentenceParsingBtn: String,
    val sentenceParseBtn: String,
    val sentenceDraftTitle: (Int) -> String,
    val sentenceItemIndex: (Int) -> String,
    val sentenceRemoveItemDesc: String,
    val sentenceDatePrefix: String,
    val sentenceConfirmAllBtn: (Int) -> String,
    val receiptSheetTitle: String,
    val receiptRecognizing: String,
    val receiptUnclearBanner: (String) -> String,
    val receiptPaidAmountLabel: (String) -> String,
    val receiptAmountPlaceholder: String,
    val receiptAmountUnclearHint: String,
    val receiptMerchantLabel: String,
    val receiptMerchantPlaceholder: String,
    val receiptDateTimeLabel: String,
    val receiptRefLabel: String,
    val receiptAmountRequiredError: String,
    val receiptSaveBtn: String,
    val pendingSheetTitle: (Int) -> String,
    val pendingSheetSubtitle: String,
    val pendingSheetEmpty: String,
    val pendingReasonPrefix: String,
    val pendingNotePrefix: String,
    val pendingMerchantLabel: String,
    val pendingIgnoreDeleteBtn: String,
    val pendingConfirmBtn: String,
    val editSheetTitle: String,
    val editMerchantLabel: String,
    val editNoteLabel: String,
    val editRefPrefix: String,
    val editSaveBtn: String,
    val deleteDialogTitle: String,
    val deleteDialogBody: (String) -> String,
    // Widgets
    val widgetTodayTitle: String,
    val widgetTodayCount: (Int) -> String,
    val widgetScanLabel: String,
    val widgetManualLabel: String,
    val widgetSentenceLabel: String,
    val widgetWeeklyTitle: String,
    val widgetTodayBarLabel: String,
    val widgetPendingTitle: String,
    val widgetPendingBadge: (Int) -> String,
    val widgetPendingAllDone: String,
    val widgetPendingAllDoneHint: String,
    val widgetPendingMerchantFallback: String,
    val widgetPendingHintCompact: String,
    val widgetPendingHintFull: String,
    // BYOK Multi-Provider AI & API Key Settings & Tutorial
    val apiKeySettingTitle: String,
    val apiKeySettingDesc: String,
    val apiKeyConfiguredBadge: String,
    val apiKeyUnconfiguredBadge: String,
    val apiKeyLocalReadyBadge: String,
    val apiKeySubpageTitle: String,
    val apiKeySubpageSubtitle: String,
    val aiProviderSectionLabel: String,
    val aiModelInputLabel: String,
    val modelSetup: ModelSetupStrings,
    val aiBaseUrlInputLabel: String,
    val aiAdvancedEndpointToggle: String,
    val aiOllamaPresetsLabel: String,
    val apiKeyInputLabelFor: (AiProvider) -> String,
    val apiKeyPlaceholderFor: (AiProvider) -> String,
    val aiOllamaKeyOptionalHint: String,
    val aiVisionNotSupportedNotice: (AiProvider, String) -> String,
    val apiKeyShowDesc: String,
    val apiKeyHideDesc: String,
    val apiKeyPasteBtn: String,
    val apiKeyClearBtn: String,
    val apiKeySaveBtn: String,
    val apiKeyTestBtn: String,
    val apiKeyTestingBtn: String,
    val apiKeyFormatWarningFor: (AiProvider) -> String,
    val apiKeyTestSuccess: (String, Long) -> String,
    val apiKeyTestInvalid: String,
    val apiKeyTestQuota: String,
    val apiKeyTestInvalidEndpoint: String,
    val apiKeyTestModelNotFound: String,
    val apiKeyTestNetworkFor: (AiProvider) -> String,
    val apiKeyTestServer: (Int?) -> String,
    val apiKeySavedToastFor: (AiProvider) -> String,
    val apiKeyClearedToast: String,
    val apiKeyClipboardEmptyToast: String,
    val apiKeyTutorialHeaderFor: (AiProvider) -> String,
    val apiKeyTutorialSubheader: String,
    val apiKeyTutorialExpandDesc: String,
    val apiKeyTutorialCollapseDesc: String,
    val apiKeyOpenConsoleBtnFor: (AiProvider) -> String,
    val apiKeyCopyStudioUrlBtn: String,
    val apiKeyUrlCopiedToast: String,
    val apiKeyNoBrowserToast: String,
    val apiKeyTutorialStepsFor: (AiProvider) -> List<Pair<String, String>>,
    val missingApiKeyReceiptNotice: String,
    val missingApiKeySentenceNotice: String,
    val missingApiKeyQueryNotice: String,
    val configureApiKeyNowBtn: String,
    val aiErrorInvalidKeyHintFor: (AiProvider) -> String,
    val aiErrorQuotaHintFor: (AiProvider) -> String,
    val aiErrorEndpointHint: String,
    val aiErrorModelNotFoundHint: String
) {
    val pendingNotification: PendingNotificationStrings
        get() = pendingNotificationStringsFor(language)

    fun typeLabel(type: TransactionType): String = when (language) {
        AppLanguage.ZH -> type.labelZh
        AppLanguage.EN -> when (type) {
            TransactionType.EXPENSE -> "Expense"
            TransactionType.INCOME -> "Income"
            TransactionType.TRANSFER -> "Transfer"
        }
        AppLanguage.MS -> when (type) {
            TransactionType.EXPENSE -> "Perbelanjaan"
            TransactionType.INCOME -> "Pendapatan"
            TransactionType.TRANSFER -> "Pindahan"
        }
    }

    fun statusLabel(status: TransactionStatus): String = when (language) {
        AppLanguage.ZH -> status.labelZh
        AppLanguage.EN -> when (status) {
            TransactionStatus.POSTED -> "Posted"
            TransactionStatus.PENDING -> "Pending"
        }
        AppLanguage.MS -> when (status) {
            TransactionStatus.POSTED -> "Disahkan"
            TransactionStatus.PENDING -> "Menunggu"
        }
    }

    fun sourceLabel(source: RecordSource): String = when (language) {
        AppLanguage.ZH -> source.labelZh
        AppLanguage.EN -> when (source) {
            RecordSource.NOTIFICATION -> "Notification"
            RecordSource.RECEIPT -> "Receipt/Photo"
            RecordSource.MANUAL -> "Manual"
            RecordSource.NATURAL_LANGUAGE -> "Quick Note"
        }
        AppLanguage.MS -> when (source) {
            RecordSource.NOTIFICATION -> "Notifikasi"
            RecordSource.RECEIPT -> "Resit/Foto"
            RecordSource.MANUAL -> "Manual"
            RecordSource.NATURAL_LANGUAGE -> "Ayat Pantas"
        }
    }

    fun autoModeLabel(mode: AutoRecordMode): String = when (language) {
        AppLanguage.ZH -> mode.labelZh
        AppLanguage.EN -> when (mode) {
            AutoRecordMode.DIRECT -> "Auto Post"
            AutoRecordMode.CONFIRM_FIRST -> "Review First"
        }
        AppLanguage.MS -> when (mode) {
            AutoRecordMode.DIRECT -> "Rekod Terus"
            AutoRecordMode.CONFIRM_FIRST -> "Semak Dahulu"
        }
    }

    fun autoModeDesc(mode: AutoRecordMode): String = when (language) {
        AppLanguage.ZH -> mode.descriptionZh
        AppLanguage.EN -> when (mode) {
            AutoRecordMode.DIRECT -> "Clear successful payments save automatically; unclear amounts/statuses go to Pending."
            AutoRecordMode.CONFIRM_FIRST -> "All detected payment notifications go to Pending for your review before posting."
        }
        AppLanguage.MS -> when (mode) {
            AutoRecordMode.DIRECT -> "Pembayaran berjaya yang jelas terus direkod; jumlah atau status kurang jelas masuk ke Menunggu."
            AutoRecordMode.CONFIRM_FIRST -> "Semua notifikasi bayaran yang dikesan masuk ke senarai Menunggu untuk semakan anda."
        }
    }

    fun categoryLabel(canonical: String): String = when (language) {
        AppLanguage.ZH -> canonical
        AppLanguage.EN -> when (canonical) {
            "餐饮" -> "Food & Dining"
            "交通" -> "Transport"
            "购物" -> "Shopping"
            "日用" -> "Groceries"
            "居住" -> "Housing"
            "娱乐" -> "Entertainment"
            "医疗" -> "Medical"
            "其他" -> "Other"
            "工资" -> "Salary"
            "退款" -> "Refund"
            "收款" -> "Received"
            "奖金" -> "Bonus"
            "其他收入" -> "Other Income"
            "充值转账" -> "Top-up / Transfer"
            else -> canonical
        }
        AppLanguage.MS -> when (canonical) {
            "餐饮" -> "Makanan"
            "交通" -> "Pengangkutan"
            "购物" -> "Membeli-belah"
            "日用" -> "Keperluan"
            "居住" -> "Kediaman"
            "娱乐" -> "Hiburan"
            "医疗" -> "Perubatan"
            "其他" -> "Lain-lain"
            "工资" -> "Gaji"
            "退款" -> "Pulangan"
            "收款" -> "Terima"
            "奖金" -> "Bonus"
            "其他收入" -> "Pendapatan Lain"
            "充值转账" -> "Tambah Nilai / Pindah"
            else -> canonical
        }
    }

    fun paymentMethodLabel(canonical: String): String = when (language) {
        AppLanguage.ZH -> canonical
        AppLanguage.EN -> when (canonical) {
            "现金" -> "Cash"
            "银行卡" -> "Bank Card"
            "其他" -> "Other"
            else -> canonical
        }
        AppLanguage.MS -> when (canonical) {
            "现金" -> "Tunai"
            "银行卡" -> "Kad Bank"
            "其他" -> "Lain-lain"
            else -> canonical
        }
    }

    fun weekdayNarrowLabel(dayOfWeek: DayOfWeek): String = when (language) {
        AppLanguage.ZH -> when (dayOfWeek) {
            DayOfWeek.MONDAY -> "一"
            DayOfWeek.TUESDAY -> "二"
            DayOfWeek.WEDNESDAY -> "三"
            DayOfWeek.THURSDAY -> "四"
            DayOfWeek.FRIDAY -> "五"
            DayOfWeek.SATURDAY -> "六"
            DayOfWeek.SUNDAY -> "日"
        }
        AppLanguage.EN -> when (dayOfWeek) {
            DayOfWeek.MONDAY -> "M"
            DayOfWeek.TUESDAY -> "T"
            DayOfWeek.WEDNESDAY -> "W"
            DayOfWeek.THURSDAY -> "T"
            DayOfWeek.FRIDAY -> "F"
            DayOfWeek.SATURDAY -> "S"
            DayOfWeek.SUNDAY -> "S"
        }
        AppLanguage.MS -> when (dayOfWeek) {
            DayOfWeek.MONDAY -> "I"
            DayOfWeek.TUESDAY -> "S"
            DayOfWeek.WEDNESDAY -> "R"
            DayOfWeek.THURSDAY -> "K"
            DayOfWeek.FRIDAY -> "J"
            DayOfWeek.SATURDAY -> "S"
            DayOfWeek.SUNDAY -> "A"
        }
    }

    val settingsSectionPreferences: String
        get() = when (language) {
            AppLanguage.ZH -> "AI 与偏好"
            AppLanguage.EN -> "AI & Preferences"
            AppLanguage.MS -> "AI & Keutamaan"
        }

    val settingsSectionAppearance: String
        get() = when (language) {
            AppLanguage.ZH -> "外观与小组件"
            AppLanguage.EN -> "Appearance & Widgets"
            AppLanguage.MS -> "Penampilan & Widget"
        }

    val settingsSectionAutoLog: String
        get() = when (language) {
            AppLanguage.ZH -> "自动记账引擎"
            AppLanguage.EN -> "Auto-Log Engine"
            AppLanguage.MS -> "Enjin Auto-Rekod"
        }

    val settingsSectionPrivacy: String
        get() = when (language) {
            AppLanguage.ZH -> "隐私与指南"
            AppLanguage.EN -> "Privacy & Guide"
            AppLanguage.MS -> "Privasi & Panduan"
        }

    val settingsHeroAiLabel: String
        get() = when (language) {
            AppLanguage.ZH -> "AI 引擎"
            AppLanguage.EN -> "AI Engine"
            AppLanguage.MS -> "Enjin AI"
        }

    val settingsHeroAutoLogLabel: String
        get() = when (language) {
            AppLanguage.ZH -> "自动记账"
            AppLanguage.EN -> "Auto-Log"
            AppLanguage.MS -> "Auto-Rekod"
        }
}

private val zhStrings = AppStrings(
    language = AppLanguage.ZH,
    appBrandTitle = "随手记",
    appSubtitle = "马来西亚令吉 RM · 本地隐私记账",
    tabHome = "首页",
    tabBills = "账单",
    tabStats = "统计",
    tabSettings = "设置",
    collapsedNavDescPrefix = "导航菜单：当前",
    cancel = "取消",
    delete = "删除",
    confirm = "确认",
    save = "保存",
    reset = "恢复默认",
    back = "返回",
    otherFallback = "其他",
    notifDisabledPill = "未开启通知权",
    autoRecordPausedPill = "自动记账已暂停",
    autoRecordActivePrefix = "自动记账",
    prevMonthDesc = "上个月",
    nextMonthDesc = "下个月",
    currencyTimezoneBadge = "MYR · 吉隆坡时间",
    monthlyBalance = "本月结余",
    monthlyExpense = "本月支出",
    monthlyIncome = "本月收入",
    monthlyTransferPrefix = "本月钱包充值/账户转账 ",
    monthlyTransferSuffix = "（已自动排除出支出统计）",
    scanReceiptBtn = "拍照记账",
    importScreenshotBtn = "截图/相册",
    importScreenshotDesc = "导入收据或付款截图",
    manualEntryBtn = "手动记账",
    sentenceEntryBtn = "一句话记账",
    notifBannerTitle = "开启付款通知自动记账",
    notifBannerDesc = "授权读取 Touch 'n Go、MAE 等选定 App 通知，本地离线解析不上传原文。",
    goToSettings = "去设置",
    pendingBannerTitle = { count -> "有 $count 笔待确认交易" },
    pendingBannerDesc = "金额/状态不明确或处于「先确认」模式，暂未计入本月统计",
    reviewNow = "去核对",
    recentAutoTitle = "最近自动记入",
    recentAutoSourceHint = "来自付款通知",
    recentPostedTitle = "近期已入账记录",
    allBillsBtn = "全部账单",
    emptyIllustrationDesc = "暂无记账记录插画",
    emptyTitle = "还没有已入账消费",
    emptySubtitle = "付款后自动捕获通知，或点击上方「拍照记账」「手动记账」「一句话记账」立即记一笔。",
    pendingBadge = "待确认",
    amountUnclear = "金额待填",
    excludedFromExpense = "不计入支出",
    receiptAttached = "已附收据",
    receiptPreviewDesc = "收据或付款截图",
    duplicateTitle = "可能是同一笔消费",
    duplicateBody = { reason -> "系统检测到已有高度相似的账单（$reason），选择附到已有账单可避免重复计入本月支出：" },
    duplicateExistingPrefix = "已有账单",
    duplicateTxRefPrefix = "交易号：",
    duplicateAttachBtn = "把收据附到已有账单",
    duplicateSeparateBtn = "另存一笔",
    billsTitle = "全部账单",
    billsSummary = { count, sum -> "共 $count 笔 · 已入账支出 $sum" },
    exportCsv = "导出 CSV",
    dateFilterPrefix = "日期筛选：",
    clearDateFilterDesc = "清除日期筛选",
    billsSearchPlaceholder = "搜索商家、分类、付款方式或交易号",
    searchDesc = "搜索",
    clearSearchDesc = "清除搜索",
    filterAll = "全部",
    filterExpense = "支出",
    filterIncome = "收入",
    filterTransfer = "转账",
    filterPending = "待确认",
    filterNotification = "通知记入",
    filterReceipt = "拍照/截图",
    filterManual = "手动/语句",
    billsEmptyTitle = "没有符合条件的账单",
    billsEmptySubtitle = "试试调整筛选标签或清除搜索关键词。",
    statsTitle = "统计与自然语言查账",
    statsSubtitle = { month -> "$month · 所有统计仅计算已入账记录" },
    nlQueryHeader = "自然语言查账（本地数据库精确计算）",
    nlQueryPlaceholder = "例如：这个月搭 Grab 花了多少？",
    nlQuerySendDesc = "查询",
    nlSamplePrompts = listOf(
        "这个月搭 Grab 花了多少？",
        "本月餐饮花了多少？",
        "最近7天电子钱包消费",
        "这个月停车费是多少？"
    ),
    nlQueryLoading = "正在理解问题并汇总已入账交易…",
    nlQueryResultTitle = { range -> "查询结果 · $range" },
    nlQueryMatchedCount = { count, offline ->
        "共匹配 $count 笔已入账交易" + if (offline) "（离线规则解析）" else ""
    },
    nlQueryDetailsHeader = { count -> "查账明细（$count 笔）" },
    categoryBreakdownTitle = "本月支出分类占比",
    categoryBreakdownEmpty = "本月暂无已入账支出记录。",
    countSuffix = { count -> "${count}笔" },
    paymentBreakdownTitle = "付款方式分布",
    settingsTitle = "设置",
    settingsSubtitle = "随手记 (SnapLedger) · RM · Asia/Kuala_Lumpur",
    languageSettingTitle = "语言 / Language / Bahasa",
    languageSettingDesc = "切换简体中文、English 或 Bahasa Melayu",
    languageSubpageTitle = "语言设置",
    languageSubpageSubtitle = "选择应用显示语言（立即生效并同步桌面小组件）",
    appearanceTitle = "外观 · 液态玻璃",
    glassPreviewTitle = "翡翠液态玻璃实时预览",
    glassPreviewSubtitle = "仅调整玻璃底色透明度，文字图标保持清晰",
    glassTransparencyLabel = "玻璃透明度",
    glassOpaqueLabel = "0% 不透明",
    glassDefaultLabel = "默认 35%",
    glassTranslucentLabel = "80% 更通透",
    hideWidgetAmountTitle = "桌面小组件隐藏今日金额",
    hideWidgetAmountDesc = "开启后「今日支出」桌面小组件将显示 RM ••••",
    notifGrantedTitle = "通知使用权已开启",
    notifMissingTitle = "尚未开启「通知使用权」",
    notifGrantedDesc = "系统已允许随手记接收选定银行与钱包 App 的付款通知",
    notifMissingDesc = "需在系统设置中手动授权随手记，才能实现付款后自动记账",
    manageNotifAccess = "管理通知使用权",
    grantNotifAccess = "前往开启通知使用权",
    enableAutoRecordTitle = "启用付款通知自动记账",
    enableAutoRecordDesc = "可随时暂停或关闭，暂停期间不会写入新通知",
    autoModeTitle = "自动记账入账模式",
    monitoredAppsCardTitle = "监听电子钱包与银行 App",
    monitoredAppsSummary = { count -> "已选 $count 个应用" },
    monitoredAppsCardSubtitle = "点击进入二级页面选择 Touch 'n Go、MAE 等监听应用或自定义包名",
    monitoredAppsSubpageTitle = "选择监听 App",
    monitoredAppsSubpageDesc = "仅解析以下已勾选 App 发出的新通知，未选中的应用将被直接忽略。",
    monitoredAppsSearchPlaceholder = "搜索银行或电子钱包名称、包名",
    resetDefaultsBtn = "恢复默认",
    installedOnDeviceBadge = "本机已安装",
    customPackagesHeader = "已添加的其他包名",
    customPackagePlaceholder = "添加自定义应用包名（如 com.example.bank）",
    addPackageDesc = "添加包名",
    privacyTitle = "隐私与本地存储承诺",
    privacyBullets = "• 所有通知文本仅在手机本地通过规则解析，绝不上传任何通知原文。\n" +
        "• 账单与收据图片保存在手机本地存储，关闭或重启 App 后仍然存在。\n" +
        "• 验证码（OTP/TAC）、广告推送和失败付款通知会被自动忽略；钱包充值自动归类为账户转账。",
    widgetGuideTitle = "桌面小组件与真机测试提示",
    widgetGuideBullets = "• 长按手机桌面空白处 → 小组件 → 搜索「随手记」，即可添加「今日支出 2×2」「快速记账 4×1」「近七天支出 4×2」「待确认账单 4×2」。\n" +
        "• 开启通知使用权后，实机消费通知会自动记账并同步刷新桌面小组件。",
    scanChooserDesc = "选择直接拍摄纸质收据，或从手机相册导入收据/付款截图。",
    scanChooserCamera = "直接拍照",
    scanChooserGallery = "相册 / 截图",
    manualSheetSubtitle = "现金消费只需填写金额和选择分类即可保存，日期默认今天。",
    amountRmLabel = "金额 (RM)",
    amountExamplePlaceholder = "例如 3.00",
    amountErrorInvalid = "请输入大于 0 的有效金额",
    categoryLabel = "分类",
    merchantOptionalLabel = "商家 / 用途（选填）",
    merchantOptionalPlaceholder = "例如 停车费、茶室",
    paymentMethodLabel = "付款方式",
    dateLabel = "日期 (YYYY-MM-DD)",
    noteOptionalLabel = "备注（选填）",
    saveBillBtn = "保存账单",
    sentenceSheetSubtitle = "支持一次输入多笔消费，系统将拆分成独立账单供您确认。",
    sentenceInputLabel = "输入消费描述",
    sentencePlaceholder = "例如：今天午餐 12 块，搭 Grab 花了 8 块",
    sentenceExampleText = "今天午餐 12 块，搭 Grab 花了 8 块",
    sentenceFillExamplePrefix = "填入示例：",
    sentenceParsingBtn = "正在智能拆分…",
    sentenceParseBtn = "智能拆分为账单",
    sentenceDraftTitle = { count -> "请核对拆分结果（$count 笔）：" },
    sentenceItemIndex = { idx -> "第 $idx 笔" },
    sentenceRemoveItemDesc = "移除此笔",
    sentenceDatePrefix = "日期：",
    sentenceConfirmAllBtn = { count -> "确认全部入账 ($count 笔)" },
    receiptSheetTitle = "收据与截图识别核对",
    receiptRecognizing = "正在识别中/英/马来文收据及实付金额…",
    receiptUnclearBanner = { fields -> "以下字段未能看清，已留空请您补填：$fields" },
    receiptPaidAmountLabel = { cur -> "实付金额 ($cur)" },
    receiptAmountPlaceholder = "请核对或补填实付金额，例如 18.90",
    receiptAmountUnclearHint = "看不清实付金额，请手动补填",
    receiptMerchantLabel = "商家名称",
    receiptMerchantPlaceholder = "若未看清请补填商家",
    receiptDateTimeLabel = "交易时间 (Asia/Kuala_Lumpur)",
    receiptRefLabel = "交易编号 / 参考号（用于去重核对，选填）",
    receiptAmountRequiredError = "请填写有效实付金额",
    receiptSaveBtn = "核对完成，保存账单",
    pendingSheetTitle = { count -> "待确认交易（$count 笔）" },
    pendingSheetSubtitle = "这些记录暂未计入本月收支统计，核对或补全金额后即可入账。",
    pendingSheetEmpty = "当前没有待确认交易。",
    pendingReasonPrefix = "待确认原因：",
    pendingNotePrefix = "摘要：",
    pendingMerchantLabel = "商家 / 摘要",
    pendingIgnoreDeleteBtn = "忽略删除",
    pendingConfirmBtn = "确认入账",
    editSheetTitle = "账单详情与编辑",
    editMerchantLabel = "商家",
    editNoteLabel = "备注",
    editRefPrefix = "交易编号：",
    editSaveBtn = "保存修改",
    deleteDialogTitle = "确认删除账单？",
    deleteDialogBody = { m -> "删除后将从本地记录与统计中移除「$m」。" },
    widgetTodayTitle = "今日支出",
    widgetTodayCount = { count -> "今日 $count 笔消费" },
    widgetScanLabel = "拍收据",
    widgetManualLabel = "手动记",
    widgetSentenceLabel = "一句话记账",
    widgetWeeklyTitle = "近七天支出",
    widgetTodayBarLabel = "今",
    widgetPendingTitle = "待确认账单",
    widgetPendingBadge = { count -> "$count 笔待核对" },
    widgetPendingAllDone = "全部核对完毕",
    widgetPendingAllDoneHint = "所有自动记录均已核对，待确认金额不计入支出统计",
    widgetPendingMerchantFallback = "待补充商家",
    widgetPendingHintCompact = "点击进入核对",
    widgetPendingHintFull = "点击进入确认页 · 待确认金额暂不计入支出",
    apiKeySettingTitle = "AI 模型与 API Key（自带配额）",
    apiKeySettingDesc = "支持 Gemini、GPT、Claude、DeepSeek 与本地 Ollama，密钥仅加密存本机",
    apiKeyConfiguredBadge = "已配置",
    apiKeyUnconfiguredBadge = "未配置 · 仅本地",
    apiKeyLocalReadyBadge = "本地接口",
    apiKeySubpageTitle = "AI 模型与 API Key",
    apiKeySubpageSubtitle = "自由切换云端或本地模型 · 密钥仅加密保存于本机",
    aiProviderSectionLabel = "选择 AI 服务商",
    aiModelInputLabel = "模型名称 (Model ID)",
    modelSetup = ModelSetupStrings(
        aiModelSuggestedLabel = "常用模型快速填入",
        fetchModels = "读取服务端模型",
        modelListFailure = "无法读取模型列表，请检查地址和密钥，或手动输入模型 ID。",
        modelListEmpty = "服务端没有返回可选模型。",
        testReceipt = "测试收据识别（示例图片）",
        receiptTestSuccess = "模型已从示例收据中正确读出 RM12.50。",
        probeMismatch = "模型有响应，但测试结果不符合预期。",
    ),
    aiBaseUrlInputLabel = "接口地址 (Base URL)",
    aiAdvancedEndpointToggle = "自定义接口地址 / 代理（选填）",
    aiOllamaPresetsLabel = "Ollama 常用地址预设",
    apiKeyInputLabelFor = { p ->
        when (p) {
            AiProvider.OLLAMA -> "访问令牌 / Bearer Token（本地 Ollama 可留空）"
            else -> "你的 ${p.shortName} API Key"
        }
    },
    apiKeyPlaceholderFor = { p ->
        when (p) {
            AiProvider.GEMINI -> "粘贴 Google AI Studio 的 API 密钥"
            AiProvider.OPENAI -> "粘贴以 sk- 开头的 OpenAI API Key"
            AiProvider.CLAUDE -> "粘贴以 sk-ant- 开头的 Anthropic Key"
            AiProvider.DEEPSEEK -> "粘贴以 sk- 开头的 DeepSeek API Key"
            AiProvider.OLLAMA -> "本地使用留空即可（若有反向代理可填 Bearer Token）"
        }
    },
    aiOllamaKeyOptionalHint = "提示：局域网或本机运行 Ollama 通常无需填写 API Key，直接填好 Base URL（如电脑局域网 IP）并测试连接即可。",
    aiVisionNotSupportedNotice = { p, model ->
        "${p.shortName} 的当前模型（$model）为纯文本模型，暂不支持收据图片识别。请看图手动补填金额，或在「设置 → AI 模型与 API Key」切换 Gemini / GPT / Claude / deepseek-flash / Ollama (qwen2.5vl)。"
    },
    apiKeyShowDesc = "显示密钥",
    apiKeyHideDesc = "隐藏密钥",
    apiKeyPasteBtn = "粘贴",
    apiKeyClearBtn = "清除",
    apiKeySaveBtn = "保存并设为当前",
    apiKeyTestBtn = "测试连接",
    apiKeyTestingBtn = "测试中…",
    apiKeyFormatWarningFor = { p ->
        when (p) {
            AiProvider.GEMINI -> "提示：请从 Google AI Studio 复制完整密钥。"
            AiProvider.OPENAI -> "提示：OpenAI API Key 通常以 sk- 开头，请核对是否复制完整。"
            AiProvider.CLAUDE -> "提示：Anthropic Claude Key 通常以 sk-ant- 开头，请核对是否复制完整。"
            AiProvider.DEEPSEEK -> "提示：DeepSeek API Key 通常以 sk- 开头，请核对是否复制完整。"
            AiProvider.OLLAMA -> ""
        }
    },
    apiKeyTestSuccess = { model, ms -> "连接成功！已连通 $model（耗时 ${ms}ms），可以保存并使用。" },
    apiKeyTestInvalid = "密钥无效、未填写或已失效（401/403），请检查是否复制完整或在对应平台重新生成。",
    apiKeyTestQuota = "当前 Key 配额或速率已达上限（429），或账户余额不足，请检查你的平台配额。",
    apiKeyTestInvalidEndpoint = "接口地址格式无效，请输入以 http:// 或 https:// 开头的完整 URL。",
    apiKeyTestModelNotFound = "找不到指定模型（404），请检查模型名称是否正确（Ollama 需先执行 ollama pull）。",
    apiKeyTestNetworkFor = { p ->
        if (p == AiProvider.OLLAMA) {
            "无法连接到 Ollama（请检查局域网 IP、端口 11434 是否放行，以及电脑端是否设置 OLLAMA_HOST=0.0.0.0）。"
        } else {
            "无法连接到 ${p.shortName} 服务器，请检查当前网络连接或自定义接口地址设置。"
        }
    },
    apiKeyTestServer = { code -> "服务响应异常${if (code != null) " ($code)" else ""}，请稍后重试。" },
    apiKeySavedToastFor = { p -> "已保存并切换当前 AI 服务商为 ${p.shortName}" },
    apiKeyClearedToast = "已清除当前服务商保存在本机的 API Key",
    apiKeyClipboardEmptyToast = "剪贴板为空，请先复制内容",
    apiKeyTutorialHeaderFor = { p ->
        when (p) {
            AiProvider.OLLAMA -> "如何在电脑/本地部署并连接 Ollama"
            else -> "如何获取并配置 ${p.shortName} API Key"
        }
    },
    apiKeyTutorialSubheader = "4 步完成配置 · 支持点击展开或收起",
    apiKeyTutorialExpandDesc = "展开教程",
    apiKeyTutorialCollapseDesc = "收起教程",
    apiKeyOpenConsoleBtnFor = { p ->
        when (p) {
            AiProvider.GEMINI -> "前往 Google AI Studio"
            AiProvider.OPENAI -> "前往 OpenAI Platform"
            AiProvider.CLAUDE -> "前往 Anthropic Console"
            AiProvider.DEEPSEEK -> "前往 DeepSeek 开放平台"
            AiProvider.OLLAMA -> "前往 Ollama 官网下载"
        }
    },
    apiKeyCopyStudioUrlBtn = "复制网址",
    apiKeyUrlCopiedToast = "已复制网址",
    apiKeyNoBrowserToast = "未找到可用浏览器，已为你复制网址，请手动打开",
    apiKeyTutorialStepsFor = { p ->
        when (p) {
            AiProvider.GEMINI -> listOf(
                "打开 Google AI Studio 并登录" to "点击下方「前往 Google AI Studio」按钮，用 Google 账号登录并查看项目可用额度。",
                "创建专属 API Key" to "点击「Create API key」，选择或新建 Google Cloud 项目后复制完整密钥。",
                "粘贴并测试连接" to "回到本页点「粘贴」→「测试连接」，绿色成功后点击「保存并设为当前」。",
                "配额与隐私说明" to "密钥在本机加密保存，请求会携带密钥发往你设置的接口地址。"
            )
            AiProvider.OPENAI -> listOf(
                "登录 OpenAI 控制台" to "点击下方前往 OpenAI Platform 并登录账号，确认账户内有可用 API 额度。",
                "创建 Secret Key" to "在 API Keys 页面点击「Create new secret key」，复制 sk-... 密钥（默认模型推荐 ${AiProvider.OPENAI.defaultModel}，支持收据识图）。",
                "填写密钥与可选中转地址" to "粘贴密钥后点击「测试连接」；若使用兼容代理，可展开「自定义接口地址」填入代理 Base URL。",
                "安全保存" to "点击「保存并设为当前」，密钥会加密保存在本机并自动设为当前全局 AI 引擎。"
            )
            AiProvider.CLAUDE -> listOf(
                "登录 Anthropic Console" to "点击下方前往 Anthropic Console，登录后进入 Settings → API Keys。",
                "生成并复制密钥" to "点击「Create Key」复制 sk-ant-... 密钥，默认模型推荐 ${AiProvider.CLAUDE.defaultModel}（支持高精度收据识图）。",
                "测试并启用" to "粘贴密钥后点「测试连接」验证 x-api-key 鉴权，确认绿色成功提示后保存。",
                "隐私保护" to "所有密钥独立加密保存，不会与其他服务商混淆，可随时清除。"
            )
            AiProvider.DEEPSEEK -> listOf(
                "登录 DeepSeek 开放平台" to "点击下方前往 DeepSeek 开放平台，登录后在「API keys」页面创建密钥。",
                "了解模型能力区别" to "deepseek-flash 支持收据识图和文字记账。deepseek-v4-pro 仅支持文字。",
                "粘贴密钥并测试" to "复制 sk-... 密钥，回到本页粘贴并点击「测试连接」确认成功。",
                "保存并切换" to "点击「保存并设为当前」即可把 DeepSeek 设为当前记账与查账助手。"
            )
            AiProvider.OLLAMA -> listOf(
                "在电脑安装 Ollama 并拉取模型" to "在电脑安装 Ollama 后运行「ollama pull qwen2.5vl」（识图推荐）或「ollama pull qwen2.5:7b」。",
                "开放局域网访问" to "若用真机连电脑，请先在电脑设置环境变量 OLLAMA_HOST=0.0.0.0:11434 后重启 Ollama（模拟器直接用 10.0.2.2:11434）。",
                "填入地址与模型名" to "在上方 Base URL 填入 http://电脑局域网IP:11434，无需填写 API Key。",
                "测试并离线记账" to "点击「测试连接」成功后保存，即可完全在本地局域网运行 AI 识图与拆账，零云端费用。"
            )
        }
    },
    missingApiKeyReceiptNotice = "当前服务商尚未配置 API Key，暂无法自动识图；你可以直接看图手动补填下方金额与商家，或前往设置填写 Key / 切换本地 Ollama。",
    missingApiKeySentenceNotice = "当前服务商未配置 API Key，已使用本地规则拆分（配置 Key 或启用 Ollama 可识别更复杂语句）",
    missingApiKeyQueryNotice = "未配置 API Key · 可在设置配置云端 Key 或连接本地 Ollama",
    configureApiKeyNowBtn = "去配置 AI / Key",
    aiErrorInvalidKeyHintFor = { p -> "${p.shortName} API Key 无效或已失效，请前往「设置 → AI 模型与 API Key」重新核对或测试连接。" },
    aiErrorQuotaHintFor = { p -> "当前 ${p.shortName} 配额或速率已达上限（429），请稍后再试或切换其他服务商。" },
    aiErrorEndpointHint = "AI 接口地址格式无效，请在「设置 → AI 模型与 API Key」检查 Base URL。",
    aiErrorModelNotFoundHint = "未找到指定的 AI 模型（404），请核对模型名称是否拼写正确。"
)

private val zhPendingNotificationStrings = PendingNotificationStrings(
    channelName = "待确认账单提醒",
    channelDesc = "“先确认”模式或金额待核对时，发送可一键入账或查看详情的通知提醒",
    reviewTitle = { method -> "$method · 待核对账单" },
    confirmAction = "确认入账",
    viewDetailsAction = "查看详情",
    reviewAction = "去核对",
    readyToConfirmHint = "待确认入账",
    postNotifTitle = "提醒发送权限（用于待确认通知）",
    postNotifGrantedDesc = "已开启：待确认账单会在通知栏/系统胶囊提醒展示，可直接确认入账或查看详情。",
    postNotifMissingDesc = "未开启：仍会自动生成待确认账单，可在应用内「待确认」列表核对并入账。",
    postNotifGrantBtn = "开启提醒发送权限",
    postNotifManageBtn = "管理提醒发送权限",
    alreadyPostedToast = "该账单已确认入账",
    notFoundToast = "未找到对应的待确认账单",
    showAllPendingBtn = { count -> "查看全部待确认 ($count)" }
)

private val enStrings = AppStrings(
    language = AppLanguage.EN,
    appBrandTitle = "SnapLedger",
    appSubtitle = "Malaysian Ringgit (RM) · Private On-Device Ledger",
    tabHome = "Home",
    tabBills = "Bills",
    tabStats = "Stats",
    tabSettings = "Settings",
    collapsedNavDescPrefix = "Navigation menu: ",
    cancel = "Cancel",
    delete = "Delete",
    confirm = "Confirm",
    save = "Save",
    reset = "Reset",
    back = "Back",
    otherFallback = "Other",
    notifDisabledPill = "Notif Access Off",
    autoRecordPausedPill = "Auto-Log Paused",
    autoRecordActivePrefix = "Auto-Log",
    prevMonthDesc = "Previous month",
    nextMonthDesc = "Next month",
    currencyTimezoneBadge = "MYR · Kuala Lumpur",
    monthlyBalance = "Monthly Balance",
    monthlyExpense = "Expenses",
    monthlyIncome = "Income",
    monthlyTransferPrefix = "Top-ups / Transfers this month: ",
    monthlyTransferSuffix = " (excluded from expenses)",
    scanReceiptBtn = "Snap Receipt",
    importScreenshotBtn = "Gallery",
    importScreenshotDesc = "Import receipt photo or payment screenshot",
    manualEntryBtn = "Manual Entry",
    sentenceEntryBtn = "Quick Note",
    notifBannerTitle = "Enable Auto-Log from Notifications",
    notifBannerDesc = "Allow reading Touch 'n Go, MAE & selected apps locally. Raw notifications never leave your phone.",
    goToSettings = "Settings",
    pendingBannerTitle = { count -> "$count Pending Review" },
    pendingBannerDesc = "Unclear amounts or Review-First items are excluded from monthly totals",
    reviewNow = "Review",
    recentAutoTitle = "Recent Auto-Logged",
    recentAutoSourceHint = "From notification",
    recentPostedTitle = "Recent Posted",
    allBillsBtn = "All Bills",
    emptyIllustrationDesc = "Empty ledger illustration",
    emptyTitle = "No posted transactions yet",
    emptySubtitle = "Capture payments automatically via notifications, or tap Snap Receipt, Manual Entry, or Quick Note above.",
    pendingBadge = "Pending",
    amountUnclear = "Amount needed",
    excludedFromExpense = "Not an expense",
    receiptAttached = "Receipt attached",
    receiptPreviewDesc = "Receipt or payment screenshot",
    duplicateTitle = "Possible Duplicate",
    duplicateBody = { reason -> "Found a similar bill ($reason). Attach this receipt to it so your monthly spend isn't counted twice:" },
    duplicateExistingPrefix = "Existing",
    duplicateTxRefPrefix = "Ref: ",
    duplicateAttachBtn = "Attach to Existing Bill",
    duplicateSeparateBtn = "Save as Separate Bill",
    billsTitle = "All Bills",
    billsSummary = { count, sum -> "$count items · Posted spend $sum" },
    exportCsv = "Export CSV",
    dateFilterPrefix = "Date: ",
    clearDateFilterDesc = "Clear date filter",
    billsSearchPlaceholder = "Search merchant, category, method or ref",
    searchDesc = "Search",
    clearSearchDesc = "Clear search",
    filterAll = "All",
    filterExpense = "Expense",
    filterIncome = "Income",
    filterTransfer = "Transfer",
    filterPending = "Pending",
    filterNotification = "Notification",
    filterReceipt = "Receipt",
    filterManual = "Manual/Note",
    billsEmptyTitle = "No matching bills",
    billsEmptySubtitle = "Try adjusting filters or clearing your search query.",
    statsTitle = "Stats & Smart Query",
    statsSubtitle = { month -> "$month · Totals include posted records only" },
    nlQueryHeader = "Natural Language Query (Exact Local Math)",
    nlQueryPlaceholder = "e.g. How much did I spend on Grab this month?",
    nlQuerySendDesc = "Run query",
    nlSamplePrompts = listOf(
        "这个月搭 Grab 花了多少？",
        "How much for Food this month?",
        "E-wallet spend last 7 days",
        "Parking fees this month"
    ),
    nlQueryLoading = "Analyzing query & summing posted transactions…",
    nlQueryResultTitle = { range -> "Result · $range" },
    nlQueryMatchedCount = { count, offline ->
        "$count posted transactions matched" + if (offline) " (offline rules)" else ""
    },
    nlQueryDetailsHeader = { count -> "Matched Bills ($count)" },
    categoryBreakdownTitle = "Spending by Category",
    categoryBreakdownEmpty = "No posted expenses this month.",
    countSuffix = { count -> "$count txns" },
    paymentBreakdownTitle = "By Payment Method",
    settingsTitle = "Settings",
    settingsSubtitle = "SnapLedger (随手记) · RM · Asia/Kuala_Lumpur",
    languageSettingTitle = "Language / 语言 / Bahasa",
    languageSettingDesc = "Switch between 简体中文, English, or Bahasa Melayu",
    languageSubpageTitle = "Language",
    languageSubpageSubtitle = "Choose display language (applies immediately & updates widgets)",
    appearanceTitle = "Appearance · Liquid Glass",
    glassPreviewTitle = "Emerald Liquid Glass Preview",
    glassPreviewSubtitle = "Adjusts glass backdrop only; text and icons stay crisp",
    glassTransparencyLabel = "Glass Transparency",
    glassOpaqueLabel = "0% Opaque",
    glassDefaultLabel = "Default 35%",
    glassTranslucentLabel = "80% Clear",
    hideWidgetAmountTitle = "Hide Today's Amount on Widget",
    hideWidgetAmountDesc = "Shows RM •••• on the Today Expense home widget",
    notifGrantedTitle = "Notification Access Enabled",
    notifMissingTitle = "Notification Access Needed",
    notifGrantedDesc = "SnapLedger can read notifications from selected bank & e-wallet apps locally",
    notifMissingDesc = "Grant Notification Access in Android Settings to enable auto-logging",
    manageNotifAccess = "Manage Notification Access",
    grantNotifAccess = "Enable Notification Access",
    enableAutoRecordTitle = "Enable Payment Auto-Log",
    enableAutoRecordDesc = "Pause anytime; paused notifications are not recorded",
    autoModeTitle = "Auto-Log Posting Mode",
    monitoredAppsCardTitle = "Monitored E-Wallet & Bank Apps",
    monitoredAppsSummary = { count -> "$count selected" },
    monitoredAppsCardSubtitle = "Open sub-page to pick Touch 'n Go, MAE, GrabPay, or add custom package names",
    monitoredAppsSubpageTitle = "Select Monitored Apps",
    monitoredAppsSubpageDesc = "Only notifications from checked apps below will be parsed locally; others are ignored.",
    monitoredAppsSearchPlaceholder = "Search e-wallet, bank name, or package ID",
    resetDefaultsBtn = "Defaults",
    installedOnDeviceBadge = "Installed",
    customPackagesHeader = "Custom Package IDs",
    customPackagePlaceholder = "Add custom package (e.g. com.example.bank)",
    addPackageDesc = "Add package",
    privacyTitle = "Privacy & Local Storage",
    privacyBullets = "• All notification text is parsed locally via rules and never uploaded.\n" +
        "• Bills and receipt images stay on your device across restarts.\n" +
        "• OTP/TAC codes, promos, and failed payments are ignored; wallet reloads count as transfers.",
    widgetGuideTitle = "Home Widgets & Device Testing",
    widgetGuideBullets = "• Long-press home screen → Widgets → SnapLedger / 随手记 for Today (2×2), Quick Add (4×1), 7-Day Chart (4×2), and Pending (4×2).\n" +
        "• Once Notification Access is granted, real payment alerts auto-log and refresh widgets.",
    scanChooserDesc = "Take a photo of a paper receipt or pick an image/screenshot from your gallery.",
    scanChooserCamera = "Take Photo",
    scanChooserGallery = "Gallery / Screenshot",
    manualSheetSubtitle = "For cash expenses, just enter amount and pick a category; defaults to today.",
    amountRmLabel = "Amount (RM)",
    amountExamplePlaceholder = "e.g. 3.00",
    amountErrorInvalid = "Enter a valid amount greater than 0",
    categoryLabel = "Category",
    merchantOptionalLabel = "Merchant / Purpose (Optional)",
    merchantOptionalPlaceholder = "e.g. Parking, Kopitiam",
    paymentMethodLabel = "Payment Method",
    dateLabel = "Date (YYYY-MM-DD)",
    noteOptionalLabel = "Note (Optional)",
    saveBillBtn = "Save Bill",
    sentenceSheetSubtitle = "Enter multiple items in one sentence and split them for quick confirmation.",
    sentenceInputLabel = "Describe expenses",
    sentencePlaceholder = "e.g. Lunch 12, Grab ride 8 today",
    sentenceExampleText = "Lunch 12, Grab ride 8 today",
    sentenceFillExamplePrefix = "Try: ",
    sentenceParsingBtn = "Splitting items…",
    sentenceParseBtn = "Split into Bills",
    sentenceDraftTitle = { count -> "Review Split Items ($count):" },
    sentenceItemIndex = { idx -> "Item $idx" },
    sentenceRemoveItemDesc = "Remove item",
    sentenceDatePrefix = "Date: ",
    sentenceConfirmAllBtn = { count -> "Confirm All ($count)" },
    receiptSheetTitle = "Receipt & Screenshot Review",
    receiptRecognizing = "Scanning receipt & extracting total paid…",
    receiptUnclearBanner = { fields -> "Unclear fields left blank for review: $fields" },
    receiptPaidAmountLabel = { cur -> "Total Paid ($cur)" },
    receiptAmountPlaceholder = "Check or enter total paid, e.g. 18.90",
    receiptAmountUnclearHint = "Amount unclear, please enter manually",
    receiptMerchantLabel = "Merchant Name",
    receiptMerchantPlaceholder = "Enter merchant if unclear",
    receiptDateTimeLabel = "Date & Time (Asia/Kuala_Lumpur)",
    receiptRefLabel = "Transaction / Ref No. (for dedup, optional)",
    receiptAmountRequiredError = "Please enter a valid paid amount",
    receiptSaveBtn = "Confirm & Save Bill",
    pendingSheetTitle = { count -> "Pending Review ($count)" },
    pendingSheetSubtitle = "Pending items are excluded from monthly totals until confirmed.",
    pendingSheetEmpty = "No pending transactions.",
    pendingReasonPrefix = "Reason: ",
    pendingNotePrefix = "Details: ",
    pendingMerchantLabel = "Merchant / Summary",
    pendingIgnoreDeleteBtn = "Discard",
    pendingConfirmBtn = "Approve & Post",
    editSheetTitle = "Bill Details & Edit",
    editMerchantLabel = "Merchant",
    editNoteLabel = "Note",
    editRefPrefix = "Ref No.: ",
    editSaveBtn = "Save Changes",
    deleteDialogTitle = "Delete this bill?",
    deleteDialogBody = { m -> "Remove \"$m\" permanently from local storage and stats?" },
    widgetTodayTitle = "Today Spend",
    widgetTodayCount = { count -> "$count txns today" },
    widgetScanLabel = "Receipt",
    widgetManualLabel = "Manual",
    widgetSentenceLabel = "Quick Note",
    widgetWeeklyTitle = "Last 7 Days",
    widgetTodayBarLabel = "Today",
    widgetPendingTitle = "Pending Bills",
    widgetPendingBadge = { count -> "$count pending" },
    widgetPendingAllDone = "All caught up",
    widgetPendingAllDoneHint = "All auto-logged bills reviewed; pending items excluded from totals",
    widgetPendingMerchantFallback = "Merchant needed",
    widgetPendingHintCompact = "Tap to review",
    widgetPendingHintFull = "Tap to review · Pending excluded from spend",
    apiKeySettingTitle = "AI Models & API Keys (BYOK)",
    apiKeySettingDesc = "Configure Gemini, GPT, Claude, DeepSeek, or local Ollama · Stored encrypted on device",
    apiKeyConfiguredBadge = "Configured",
    apiKeyUnconfiguredBadge = "Not set · Local only",
    apiKeyLocalReadyBadge = "Local Endpoint",
    apiKeySubpageTitle = "AI Models & API Keys",
    apiKeySubpageSubtitle = "Switch cloud or local Ollama models · Keys stay encrypted on device",
    aiProviderSectionLabel = "AI Provider",
    aiModelInputLabel = "Model Name",
    modelSetup = ModelSetupStrings(
        aiModelSuggestedLabel = "Quick Model Presets",
        fetchModels = "Load available models",
        modelListFailure = "Could not load models. Check the URL and key, or enter a model ID.",
        modelListEmpty = "The server returned no available models.",
        testReceipt = "Test receipt recognition (sample image)",
        receiptTestSuccess = "The model correctly read RM12.50 from the sample receipt.",
        probeMismatch = "The model responded, but the test result was incorrect.",
    ),
    aiBaseUrlInputLabel = "Endpoint Base URL",
    aiAdvancedEndpointToggle = "Custom Base URL / Proxy (Optional)",
    aiOllamaPresetsLabel = "Ollama Quick URL Presets",
    apiKeyInputLabelFor = { p ->
        when (p) {
            AiProvider.OLLAMA -> "Bearer Token (Optional for local Ollama)"
            else -> "Your ${p.shortName} API Key"
        }
    },
    apiKeyPlaceholderFor = { p ->
        when (p) {
            AiProvider.GEMINI -> "Paste your Google AI Studio key"
            AiProvider.OPENAI -> "Paste OpenAI key starting with sk-..."
            AiProvider.CLAUDE -> "Paste Anthropic key starting with sk-ant-..."
            AiProvider.DEEPSEEK -> "Paste DeepSeek key starting with sk-..."
            AiProvider.OLLAMA -> "Leave blank for local Ollama (optional token for proxy)"
        }
    },
    aiOllamaKeyOptionalHint = "Tip: Local or LAN Ollama usually needs no API key — just enter the Base URL (e.g. your PC's LAN IP) and test connection.",
    aiVisionNotSupportedNotice = { p, model ->
        "${p.shortName} ($model) is a text-only model and cannot read receipt images. Enter the amount manually below, or switch to Gemini, GPT, Claude, deepseek-flash, or Ollama (qwen2.5vl) in Settings."
    },
    apiKeyShowDesc = "Show key",
    apiKeyHideDesc = "Hide key",
    apiKeyPasteBtn = "Paste",
    apiKeyClearBtn = "Clear",
    apiKeySaveBtn = "Save & Activate",
    apiKeyTestBtn = "Test Connection",
    apiKeyTestingBtn = "Testing…",
    apiKeyFormatWarningFor = { p ->
        when (p) {
            AiProvider.GEMINI -> "Tip: Copy the complete key from Google AI Studio."
            AiProvider.OPENAI -> "Tip: OpenAI API keys usually start with sk-."
            AiProvider.CLAUDE -> "Tip: Anthropic Claude keys usually start with sk-ant-."
            AiProvider.DEEPSEEK -> "Tip: DeepSeek API keys usually start with sk-."
            AiProvider.OLLAMA -> ""
        }
    },
    apiKeyTestSuccess = { model, ms -> "Connected to $model (${ms}ms). Save & Activate to start using this provider." },
    apiKeyTestInvalid = "Invalid, missing, or revoked API key (401/403). Check the full key or generate a new one.",
    apiKeyTestQuota = "Quota, balance, or rate limit exceeded (429). Check your provider account.",
    apiKeyTestInvalidEndpoint = "Invalid endpoint URL. Please enter a complete http:// or https:// Base URL.",
    apiKeyTestModelNotFound = "Model not found (404). Verify the model name (or run `ollama pull` locally).",
    apiKeyTestNetworkFor = { p ->
        if (p == AiProvider.OLLAMA) {
            "Cannot reach Ollama. Check LAN IP, port 11434, and ensure OLLAMA_HOST=0.0.0.0 is set on your PC."
        } else {
            "Unable to reach ${p.shortName} API. Check your internet connection or custom Base URL."
        }
    },
    apiKeyTestServer = { code -> "Provider server error${if (code != null) " ($code)" else ""}. Please try again." },
    apiKeySavedToastFor = { p -> "Saved settings and switched active AI to ${p.shortName}" },
    apiKeyClearedToast = "Saved API Key cleared for this provider",
    apiKeyClipboardEmptyToast = "Clipboard is empty",
    apiKeyTutorialHeaderFor = { p ->
        when (p) {
            AiProvider.OLLAMA -> "How to Run & Connect Local Ollama"
            else -> "How to Configure Your ${p.shortName} API Key"
        }
    },
    apiKeyTutorialSubheader = "4 quick steps · Tap to expand or collapse",
    apiKeyTutorialExpandDesc = "Expand tutorial",
    apiKeyTutorialCollapseDesc = "Collapse tutorial",
    apiKeyOpenConsoleBtnFor = { p ->
        when (p) {
            AiProvider.GEMINI -> "Open Google AI Studio"
            AiProvider.OPENAI -> "Open OpenAI Platform"
            AiProvider.CLAUDE -> "Open Anthropic Console"
            AiProvider.DEEPSEEK -> "Open DeepSeek Platform"
            AiProvider.OLLAMA -> "Open Ollama Download"
        }
    },
    apiKeyCopyStudioUrlBtn = "Copy URL",
    apiKeyUrlCopiedToast = "URL copied",
    apiKeyNoBrowserToast = "No browser app found; URL copied so you can open it manually",
    apiKeyTutorialStepsFor = { p ->
        when (p) {
            AiProvider.GEMINI -> listOf(
                "Open Google AI Studio & Sign In" to "Tap the button below and sign in with your Google account to check the project's available quota.",
                "Create an API Key" to "Click \"Create API key\" and copy the complete key.",
                "Paste & Test Connection" to "Paste the key above, tap Test Connection, then Save & Activate.",
                "Privacy & Encryption" to "The key is encrypted on your device and sent to the endpoint you configure."
            )
            AiProvider.OPENAI -> listOf(
                "Sign In to OpenAI Platform" to "Open OpenAI Platform below and make sure your account has active API credits.",
                "Create a Secret Key" to "Create a new sk-... key. Recommended model: ${AiProvider.OPENAI.defaultModel} (supports receipt vision).",
                "Test & Optional Proxy" to "Paste the key and tap Test Connection. Expand Custom Base URL if you use an OpenAI-compatible proxy.",
                "Save & Activate" to "Tap Save & Activate to encrypt the key on-device and set GPT as your active AI."
            )
            AiProvider.CLAUDE -> listOf(
                "Open Anthropic Console" to "Sign in to Anthropic Console and open Settings → API Keys.",
                "Generate sk-ant- Key" to "Create a key and select ${AiProvider.CLAUDE.defaultModel} (supports vision OCR) or Haiku.",
                "Verify Connection" to "Paste above and tap Test Connection to verify x-api-key authentication.",
                "Encrypted Per-Provider Storage" to "Your Claude key is stored separately and encrypted via AndroidKeyStore."
            )
            AiProvider.DEEPSEEK -> listOf(
                "Open DeepSeek Platform" to "Sign in to platform.deepseek.com and create an API key under API keys.",
                "Model Capabilities" to "Use deepseek-flash for receipt photos and text. deepseek-v4-pro accepts text only.",
                "Paste & Test" to "Paste your sk-... key and run Test Connection.",
                "Save & Activate" to "Tap Save & Activate to use DeepSeek for smart parsing."
            )
            AiProvider.OLLAMA -> listOf(
                "Install Ollama & Pull a Model" to "Install Ollama on your PC/Mac and run `ollama pull qwen2.5vl` (vision) or `ollama pull qwen2.5:7b`.",
                "Allow LAN Connections" to "On your computer, set `OLLAMA_HOST=0.0.0.0:11434` and restart Ollama (Android Emulator can use 10.0.2.2:11434).",
                "Enter Base URL & Model" to "Set Base URL to http://<YOUR-PC-IP>:11434 and leave API Key blank.",
                "Test & Go Offline" to "Tap Test Connection then Save & Activate for 100% private LAN AI."
            )
        }
    },
    missingApiKeyReceiptNotice = "No API Key set for the active provider. Fill in the fields manually below, or configure a key / switch to local Ollama in Settings.",
    missingApiKeySentenceNotice = "No API Key set — split via local offline rules (add a key or Ollama for richer AI parsing)",
    missingApiKeyQueryNotice = "No API Key set · Configure a cloud key or local Ollama in Settings",
    configureApiKeyNowBtn = "Configure AI",
    aiErrorInvalidKeyHintFor = { p -> "Your ${p.shortName} API Key is invalid or revoked. Open Settings → AI Models & API Keys to check it." },
    aiErrorQuotaHintFor = { p -> "Your ${p.shortName} quota or rate limit was reached (429). Try again shortly or switch providers." },
    aiErrorEndpointHint = "Invalid AI Base URL configured. Check your endpoint in Settings → AI Models & API Keys.",
    aiErrorModelNotFoundHint = "Selected AI model was not found (404). Check the model ID in Settings."
)

private val enPendingNotificationStrings = PendingNotificationStrings(
    channelName = "Pending Bill Reminders",
    channelDesc = "Quick confirm or review reminders for pending payment notifications",
    reviewTitle = { method -> "$method · Needs Review" },
    confirmAction = "Confirm & Post",
    viewDetailsAction = "View Details",
    reviewAction = "Review",
    readyToConfirmHint = "Waiting for confirmation",
    postNotifTitle = "Reminder Notification Permission",
    postNotifGrantedDesc = "Enabled: pending bills appear in the notification shade (and supported system capsules) for quick confirmation.",
    postNotifMissingDesc = "Disabled: pending bills are still saved in-app so you can review and post them anytime.",
    postNotifGrantBtn = "Allow Reminder Notifications",
    postNotifManageBtn = "Manage Reminder Notifications",
    alreadyPostedToast = "This transaction is already posted",
    notFoundToast = "Pending transaction not found",
    showAllPendingBtn = { count -> "View all pending ($count)" }
)

private val msStrings = AppStrings(
    language = AppLanguage.MS,
    appBrandTitle = "SnapLedger",
    appSubtitle = "Ringgit Malaysia (RM) · Rekod Peribadi Tempatan",
    tabHome = "Utama",
    tabBills = "Bil",
    tabStats = "Statistik",
    tabSettings = "Tetapan",
    collapsedNavDescPrefix = "Menu navigasi: ",
    cancel = "Batal",
    delete = "Padam",
    confirm = "Sahkan",
    save = "Simpan",
    reset = "Asal",
    back = "Kembali",
    otherFallback = "Lain-lain",
    notifDisabledPill = "Akses Notifikasi Mati",
    autoRecordPausedPill = "Auto-Rekod Dijeda",
    autoRecordActivePrefix = "Auto-Rekod",
    prevMonthDesc = "Bulan lalu",
    nextMonthDesc = "Bulan depan",
    currencyTimezoneBadge = "MYR · Kuala Lumpur",
    monthlyBalance = "Baki Bulan Ini",
    monthlyExpense = "Perbelanjaan",
    monthlyIncome = "Pendapatan",
    monthlyTransferPrefix = "Tambah nilai / pindahan bulan ini: ",
    monthlyTransferSuffix = " (dikecualikan daripada perbelanjaan)",
    scanReceiptBtn = "Imbas Resit",
    importScreenshotBtn = "Galeri",
    importScreenshotDesc = "Pilih gambar resit atau tangkap layar bayaran",
    manualEntryBtn = "Rekod Manual",
    sentenceEntryBtn = "Ayat Pantas",
    notifBannerTitle = "Aktifkan Auto-Rekod Notifikasi",
    notifBannerDesc = "Benarkan akses notifikasi Touch 'n Go, MAE & aplikasi terpilih secara tempatan tanpa muat naik.",
    goToSettings = "Tetapan",
    pendingBannerTitle = { count -> "$count Bil Menunggu Semakan" },
    pendingBannerDesc = "Jumlah kurang jelas atau mod Semak Dahulu tidak dikira dalam statistik bulan ini",
    reviewNow = "Semak",
    recentAutoTitle = "Auto-Rekod Terkini",
    recentAutoSourceHint = "Daripada notifikasi",
    recentPostedTitle = "Rekod Disahkan Terkini",
    allBillsBtn = "Semua Bil",
    emptyIllustrationDesc = "Ilustrasi buku rekod kosong",
    emptyTitle = "Belum ada rekod perbelanjaan",
    emptySubtitle = "Rekod secara automatik melalui notifikasi bayaran, atau guna Imbas Resit, Rekod Manual, atau Ayat Pantas.",
    pendingBadge = "Menunggu",
    amountUnclear = "Isi jumlah",
    excludedFromExpense = "Bukan perbelanjaan",
    receiptAttached = "Resit dilampir",
    receiptPreviewDesc = "Gambar resit atau tangkap layar",
    duplicateTitle = "Mungkin Transaksi Sama",
    duplicateBody = { reason -> "Rekod serupa dikesan ($reason). Lampirkan resit pada bil sedia ada untuk elak kiraan berganda:" },
    duplicateExistingPrefix = "Sedia ada",
    duplicateTxRefPrefix = "No. Rujukan: ",
    duplicateAttachBtn = "Lampir pada Bil Sedia Ada",
    duplicateSeparateBtn = "Simpan Sebagai Bil Baharu",
    billsTitle = "Semua Bil",
    billsSummary = { count, sum -> "$count rekod · Perbelanjaan disahkan $sum" },
    exportCsv = "Eksport CSV",
    dateFilterPrefix = "Tarikh: ",
    clearDateFilterDesc = "Padam tapisan tarikh",
    billsSearchPlaceholder = "Cari kedai, kategori, kaedah atau rujukan",
    searchDesc = "Cari",
    clearSearchDesc = "Padam carian",
    filterAll = "Semua",
    filterExpense = "Belanja",
    filterIncome = "Masuk",
    filterTransfer = "Pindahan",
    filterPending = "Menunggu",
    filterNotification = "Notifikasi",
    filterReceipt = "Resit",
    filterManual = "Manual/Ayat",
    billsEmptyTitle = "Tiada bil yang sepadan",
    billsEmptySubtitle = "Cuba ubah penapis atau kosongkan kata carian.",
    statsTitle = "Statistik & Pertanyaan Pintar",
    statsSubtitle = { month -> "$month · Hanya rekod disahkan dikira" },
    nlQueryHeader = "Tanya Buku Bil (Kiraan Tepat Tempatan)",
    nlQueryPlaceholder = "cth: Berapa belanja Grab bulan ini?",
    nlQuerySendDesc = "Cari",
    nlSamplePrompts = listOf(
        "这个月搭 Grab 花了多少？",
        "Berapa belanja makanan bulan ini?",
        "Belanja e-dompet 7 hari lepas",
        "Bayaran parkir bulan ini"
    ),
    nlQueryLoading = "Menganalisis soalan & mengira transaksi disahkan…",
    nlQueryResultTitle = { range -> "Keputusan · $range" },
    nlQueryMatchedCount = { count, offline ->
        "$count transaksi disahkan sepadan" + if (offline) " (peraturan luar talian)" else ""
    },
    nlQueryDetailsHeader = { count -> "Butiran Bil ($count)" },
    categoryBreakdownTitle = "Pecahan Mengikut Kategori",
    categoryBreakdownEmpty = "Tiada perbelanjaan disahkan bulan ini.",
    countSuffix = { count -> "$count bil" },
    paymentBreakdownTitle = "Mengikut Kaedah Bayaran",
    settingsTitle = "Tetapan",
    settingsSubtitle = "SnapLedger (随手记) · RM · Asia/Kuala_Lumpur",
    languageSettingTitle = "Bahasa / Language / 语言",
    languageSettingDesc = "Tukar antara Bahasa Melayu, English, atau 简体中文",
    languageSubpageTitle = "Tetapan Bahasa",
    languageSubpageSubtitle = "Pilih bahasa paparan aplikasi (berkuat kuasa serta-merta & kemas kini widget)",
    appearanceTitle = "Penampilan · Kaca Cecair",
    glassPreviewTitle = "Pratonton Kaca Cecair Zamrud",
    glassPreviewSubtitle = "Hanya ubah ketelusan latar kaca; teks & ikon kekal jelas",
    glassTransparencyLabel = "Ketelusan Kaca",
    glassOpaqueLabel = "0% Legap",
    glassDefaultLabel = "Asal 35%",
    glassTranslucentLabel = "80% Telus",
    hideWidgetAmountTitle = "Sembunyi Jumlah Hari Ini pada Widget",
    hideWidgetAmountDesc = "Papar RM •••• pada widget desktop Belanja Hari Ini",
    notifGrantedTitle = "Akses Notifikasi Aktif",
    notifMissingTitle = "Akses Notifikasi Diperlukan",
    notifGrantedDesc = "SnapLedger dibenarkan membaca notifikasi aplikasi bank & e-dompet pilihan anda",
    notifMissingDesc = "Aktifkan Akses Notifikasi dalam Tetapan Android untuk auto-rekod bayaran",
    manageNotifAccess = "Urus Akses Notifikasi",
    grantNotifAccess = "Aktifkan Akses Notifikasi",
    enableAutoRecordTitle = "Aktifkan Auto-Rekod Bayaran",
    enableAutoRecordDesc = "Boleh dijeda bila-bila masa; notifikasi semasa jeda tidak direkod",
    autoModeTitle = "Mod Kemasukan Auto-Rekod",
    monitoredAppsCardTitle = "Pilih Aplikasi E-Dompet & Bank",
    monitoredAppsSummary = { count -> "$count dipilih" },
    monitoredAppsCardSubtitle = "Buka halaman kedua untuk pilih Touch 'n Go, MAE, GrabPay atau tambah nama pakej",
    monitoredAppsSubpageTitle = "Pilih Aplikasi Dipantau",
    monitoredAppsSubpageDesc = "Hanya notifikasi daripada aplikasi bertanda di bawah akan diproses secara tempatan.",
    monitoredAppsSearchPlaceholder = "Cari nama bank, e-dompet atau pakej",
    resetDefaultsBtn = "Tetapan Asal",
    installedOnDeviceBadge = "Dipasang",
    customPackagesHeader = "Nama Pakej Tambahan",
    customPackagePlaceholder = "Tambah pakej tersuai (cth: com.example.bank)",
    addPackageDesc = "Tambah pakej",
    privacyTitle = "Privasi & Storan Tempatan",
    privacyBullets = "• Semua teks notifikasi diproses pada peranti secara tempatan dan tidak dimuat naik.\n" +
        "• Rekod bil dan imej resit kekal tersimpan di telefon selepas aplikasi ditutup.\n" +
        "• Kod OTP/TAC, iklan dan bayaran gagal diabaikan; tambah nilai e-dompet dikira sebagai pindahan.",
    widgetGuideTitle = "Widget Desktop & Ujian Peranti",
    widgetGuideBullets = "• Tekan lama skrin utama → Widget → SnapLedger / 随手记 untuk tambah widget 2×2, 4×1 dan 4×2.\n" +
        "• Selepas akses notifikasi diaktifkan, bayaran sebenar akan direkod dan mengemas kini widget.",
    scanChooserDesc = "Ambil gambar resit kertas atau pilih foto/tangkap layar daripada galeri anda.",
    scanChooserCamera = "Ambil Gambar",
    scanChooserGallery = "Galeri / Tangkap Layar",
    manualSheetSubtitle = "Untuk bayaran tunai, isi jumlah dan pilih kategori sahaja; tarikh lalai ialah hari ini.",
    amountRmLabel = "Jumlah (RM)",
    amountExamplePlaceholder = "cth: 3.00",
    amountErrorInvalid = "Masukkan jumlah sah lebih daripada 0",
    categoryLabel = "Kategori",
    merchantOptionalLabel = "Peniaga / Tujuan (Pilihan)",
    merchantOptionalPlaceholder = "cth: Parkir, Kopitiam",
    paymentMethodLabel = "Kaedah Bayaran",
    dateLabel = "Tarikh (YYYY-MM-DD)",
    noteOptionalLabel = "Nota (Pilihan)",
    saveBillBtn = "Simpan Bil",
    sentenceSheetSubtitle = "Masukkan beberapa perbelanjaan dalam satu ayat untuk diasingkan.",
    sentenceInputLabel = "Huraikan perbelanjaan",
    sentencePlaceholder = "cth: Makan tengah hari 12, naik Grab 8 hari ini",
    sentenceExampleText = "Makan tengah hari 12, naik Grab 8 hari ini",
    sentenceFillExamplePrefix = "Contoh: ",
    sentenceParsingBtn = "Sedang mengasingkan…",
    sentenceParseBtn = "Asingkan ke Bil",
    sentenceDraftTitle = { count -> "Semak Hasil ($count bil):" },
    sentenceItemIndex = { idx -> "Bil #$idx" },
    sentenceRemoveItemDesc = "Buang item",
    sentenceDatePrefix = "Tarikh: ",
    sentenceConfirmAllBtn = { count -> "Sahkan Semua ($count)" },
    receiptSheetTitle = "Semak Imbasan Resit",
    receiptRecognizing = "Sedang membaca resit & jumlah bayaran…",
    receiptUnclearBanner = { fields -> "Ruangan kurang jelas dikosongkan untuk semakan: $fields" },
    receiptPaidAmountLabel = { cur -> "Jumlah Dibayar ($cur)" },
    receiptAmountPlaceholder = "Semak atau isi jumlah sebenar, cth: 18.90",
    receiptAmountUnclearHint = "Jumlah kurang jelas, sila isi secara manual",
    receiptMerchantLabel = "Nama Peniaga",
    receiptMerchantPlaceholder = "Isi nama peniaga jika kurang jelas",
    receiptDateTimeLabel = "Masa Transaksi (Asia/Kuala_Lumpur)",
    receiptRefLabel = "No. Rujukan / Transaksi (pilihan)",
    receiptAmountRequiredError = "Sila masukkan jumlah sah",
    receiptSaveBtn = "Sahkan & Simpan Bil",
    pendingSheetTitle = { count -> "Menunggu Semakan ($count)" },
    pendingSheetSubtitle = "Rekod ini tidak dikira dalam jumlah bulanan sehingga disahkan.",
    pendingSheetEmpty = "Tiada transaksi menunggu semakan.",
    pendingReasonPrefix = "Sebab: ",
    pendingNotePrefix = "Ringkasan: ",
    pendingMerchantLabel = "Peniaga / Ringkasan",
    pendingIgnoreDeleteBtn = "Abaikan & Padam",
    pendingConfirmBtn = "Sahkan & Rekod",
    editSheetTitle = "Butiran & Sunting Bil",
    editMerchantLabel = "Peniaga",
    editNoteLabel = "Nota",
    editRefPrefix = "No. Rujukan: ",
    editSaveBtn = "Simpan Perubahan",
    deleteDialogTitle = "Padam bil ini?",
    deleteDialogBody = { m -> "Padam \"$m\" daripada storan tempatan dan statistik?" },
    widgetTodayTitle = "Belanja Hari Ini",
    widgetTodayCount = { count -> "$count bil hari ini" },
    widgetScanLabel = "Resit",
    widgetManualLabel = "Manual",
    widgetSentenceLabel = "Ayat",
    widgetWeeklyTitle = "Belanja 7 Hari",
    widgetTodayBarLabel = "Kini",
    widgetPendingTitle = "Bil Menunggu",
    widgetPendingBadge = { count -> "$count menunggu" },
    widgetPendingAllDone = "Semua disemak",
    widgetPendingAllDoneHint = "Semua rekod auto telah disemak; bil menunggu tidak dikira",
    widgetPendingMerchantFallback = "Isi peniaga",
    widgetPendingHintCompact = "Ketik untuk semak",
    widgetPendingHintFull = "Ketik untuk semak · Tidak dikira dalam belanja",
    apiKeySettingTitle = "Model AI & Kunci API (Kuota Sendiri)",
    apiKeySettingDesc = "Sokong Gemini, GPT, Claude, DeepSeek & Ollama tempatan · Disulitkan pada peranti",
    apiKeyConfiguredBadge = "Dikonfigurasi",
    apiKeyUnconfiguredBadge = "Tiada · Tempatan sahaja",
    apiKeyLocalReadyBadge = "Titik Tamat Tempatan",
    apiKeySubpageTitle = "Model AI & Kunci API",
    apiKeySubpageSubtitle = "Tukar model awan atau Ollama tempatan · Kunci kekal disulitkan pada peranti",
    aiProviderSectionLabel = "Pilih Penyedia AI",
    aiModelInputLabel = "Nama Model",
    modelSetup = ModelSetupStrings(
        aiModelSuggestedLabel = "Pilihan Model Pantas",
        fetchModels = "Muatkan senarai model",
        modelListFailure = "Senarai model gagal dimuatkan. Semak URL dan kunci atau masukkan ID model.",
        modelListEmpty = "Pelayan tidak mengembalikan sebarang model.",
        testReceipt = "Uji imbasan resit (imej contoh)",
        receiptTestSuccess = "Model berjaya membaca RM12.50 daripada resit contoh.",
        probeMismatch = "Model memberi respons tetapi hasil ujian tidak tepat.",
    ),
    aiBaseUrlInputLabel = "Alamat Pelayan (Base URL)",
    aiAdvancedEndpointToggle = "Alamat Pelayan Tersuai / Proksi (Pilihan)",
    aiOllamaPresetsLabel = "Praset URL Pantas Ollama",
    apiKeyInputLabelFor = { p ->
        when (p) {
            AiProvider.OLLAMA -> "Token Bearer (Pilihan untuk Ollama tempatan)"
            else -> "Kunci API ${p.shortName} Anda"
        }
    },
    apiKeyPlaceholderFor = { p ->
        when (p) {
            AiProvider.GEMINI -> "Tampal kunci Google AI Studio anda"
            AiProvider.OPENAI -> "Tampal kunci OpenAI bermula dengan sk-..."
            AiProvider.CLAUDE -> "Tampal kunci Anthropic bermula dengan sk-ant-..."
            AiProvider.DEEPSEEK -> "Tampal kunci DeepSeek bermula dengan sk-..."
            AiProvider.OLLAMA -> "Biarkan kosong untuk Ollama tempatan"
        }
    },
    aiOllamaKeyOptionalHint = "Petua: Ollama tempatan/LAN lazimnya tidak memerlukan kunci API — isi Base URL (cth: IP PC anda) dan uji sambungan.",
    aiVisionNotSupportedNotice = { p, model ->
        "Model ${p.shortName} ($model) ialah model teks sahaja dan tidak menyokong imbasan gambar resit. Isi jumlah secara manual di bawah atau tukar kepada Gemini, GPT, Claude, deepseek-flash atau Ollama (qwen2.5vl) dalam Tetapan."
    },
    apiKeyShowDesc = "Papar kunci",
    apiKeyHideDesc = "Sembunyi kunci",
    apiKeyPasteBtn = "Tampal",
    apiKeyClearBtn = "Padam",
    apiKeySaveBtn = "Simpan & Aktifkan",
    apiKeyTestBtn = "Uji Sambungan",
    apiKeyTestingBtn = "Menguji…",
    apiKeyFormatWarningFor = { p ->
        when (p) {
            AiProvider.GEMINI -> "Petua: Salin kunci penuh daripada Google AI Studio."
            AiProvider.OPENAI -> "Petua: Kunci API OpenAI lazimnya bermula dengan sk-."
            AiProvider.CLAUDE -> "Petua: Kunci API Claude lazimnya bermula dengan sk-ant-."
            AiProvider.DEEPSEEK -> "Petua: Kunci API DeepSeek lazimnya bermula dengan sk-."
            AiProvider.OLLAMA -> ""
        }
    },
    apiKeyTestSuccess = { model, ms -> "Berjaya disambungkan ke $model (${ms}ms). Simpan untuk mengaktifkan penyedia ini." },
    apiKeyTestInvalid = "Kunci API tidak sah, kosong atau dibatalkan (401/403). Semak atau jana kunci baharu.",
    apiKeyTestQuota = "Had kuota, baki atau kadar dicapai (429). Semak akaun penyedia anda.",
    apiKeyTestInvalidEndpoint = "Format URL tidak sah. Masukkan Base URL bermula dengan http:// atau https://.",
    apiKeyTestModelNotFound = "Model tidak ditemui (404). Semak nama model (atau jalankan `ollama pull` dahulu).",
    apiKeyTestNetworkFor = { p ->
        if (p == AiProvider.OLLAMA) {
            "Gagal menghubungi Ollama. Pastikan IP LAN, port 11434 dan OLLAMA_HOST=0.0.0.0 telah ditetapkan pada PC."
        } else {
            "Tidak dapat menghubungi pelayan ${p.shortName}. Sila semak sambungan internet atau Base URL anda."
        }
    },
    apiKeyTestServer = { code -> "Ralat pelayan${if (code != null) " ($code)" else ""}. Sila cuba lagi." },
    apiKeySavedToastFor = { p -> "Tetapan disimpan & bertukar ke penyedia AI ${p.shortName}" },
    apiKeyClearedToast = "Kunci API yang disimpan telah dipadamkan",
    apiKeyClipboardEmptyToast = "Papan keratan kosong",
    apiKeyTutorialHeaderFor = { p ->
        when (p) {
            AiProvider.OLLAMA -> "Cara Pasang & Sambung Ollama Tempatan"
            else -> "Cara Mendapatkan Kunci API ${p.shortName}"
        }
    },
    apiKeyTutorialSubheader = "4 langkah pantas · Ketik untuk buka/tutup",
    apiKeyTutorialExpandDesc = "Buka panduan",
    apiKeyTutorialCollapseDesc = "Tutup panduan",
    apiKeyOpenConsoleBtnFor = { p ->
        when (p) {
            AiProvider.GEMINI -> "Buka Google AI Studio"
            AiProvider.OPENAI -> "Buka OpenAI Platform"
            AiProvider.CLAUDE -> "Buka Anthropic Console"
            AiProvider.DEEPSEEK -> "Buka DeepSeek Platform"
            AiProvider.OLLAMA -> "Muat Turun Ollama"
        }
    },
    apiKeyCopyStudioUrlBtn = "Salin Pautan",
    apiKeyUrlCopiedToast = "Pautan disalin",
    apiKeyNoBrowserToast = "Tiada pelayar ditemui; pautan telah disalin untuk dibuka secara manual",
    apiKeyTutorialStepsFor = { p ->
        when (p) {
            AiProvider.GEMINI -> listOf(
                "Buka Google AI Studio & Log Masuk" to "Ketik butang di bawah dan log masuk dengan akaun Google untuk menyemak kuota projek anda.",
                "Jana Kunci API" to "Klik \"Create API key\" dan salin kunci penuh",
                "Tampal & Uji Sambungan" to "Tampal kunci, ketik Uji Sambungan, kemudian Simpan & Aktifkan.",
                "Keselamatan Peranti" to "Kunci disulitkan pada telefon dan dihantar ke alamat API yang anda tetapkan."
            )
            AiProvider.OPENAI -> listOf(
                "Log Masuk OpenAI Platform" to "Buka pautan di bawah dan pastikan baki kredit API mencukupi.",
                "Cipta Secret Key" to "Hasilkan kunci sk-... dan guna model ${AiProvider.OPENAI.defaultModel} untuk sokongan imbasan resit.",
                "Uji & Proksi Pilihan" to "Tampal kunci dan uji sambungan. Buka Base URL tersuai jika anda guna proksi.",
                "Simpan & Aktifkan" to "Ketik Simpan & Aktifkan untuk guna GPT sebagai pembantu AI utama."
            )
            AiProvider.CLAUDE -> listOf(
                "Buka Anthropic Console" to "Log masuk dan pergi ke Settings → API Keys.",
                "Jana Kunci sk-ant-" to "Salin kunci dan pilih ${AiProvider.CLAUDE.defaultModel} (sokong gambar resit) atau Haiku.",
                "Sahkan Sambungan" to "Tampal kunci di atas dan ketik Uji Sambungan.",
                "Simpanan Disulitkan" to "Kunci Claude disimpan secara berasingan dan disulitkan pada peranti."
            )
            AiProvider.DEEPSEEK -> listOf(
                "Buka DeepSeek Platform" to "Log masuk ke platform.deepseek.com dan bina kunci API baharu.",
                "Perbezaan Model" to "Gunakan deepseek-flash untuk gambar resit dan teks. deepseek-v4-pro menerima teks sahaja.",
                "Tampal & Uji" to "Tampal kunci sk-... dan jalankan Uji Sambungan.",
                "Simpan & Aktifkan" to "Ketik Simpan & Aktifkan untuk menggunakan DeepSeek."
            )
            AiProvider.OLLAMA -> listOf(
                "Pasang Ollama & Muat Turun Model" to "Pada PC/Mac, jalankan `ollama pull qwen2.5vl` (gambar) atau `ollama pull qwen2.5:7b`.",
                "Benarkan Akses LAN" to "Tetapkan `OLLAMA_HOST=0.0.0.0:11434` pada PC anda (Emulator Android guna 10.0.2.2:11434).",
                "Isi Base URL & Model" to "Masukkan http://<IP-PC>:11434 dan biarkan Kunci API kosong.",
                "Uji & Guna Tempatan" to "Ketik Uji Sambungan kemudian Simpan & Aktifkan untuk AI tempatan tanpa kos awan."
            )
        }
    },
    missingApiKeyReceiptNotice = "Tiada Kunci API ditetapkan untuk penyedia semasa. Isi butiran resit secara manual di bawah atau konfigurasikan dalam Tetapan.",
    missingApiKeySentenceNotice = "Tiada Kunci API — diasingkan guna peraturan tempatan (tambah kunci atau Ollama untuk AI penuh)",
    missingApiKeyQueryNotice = "Tiada Kunci API · Konfigurasikan kunci awan atau Ollama tempatan dalam Tetapan",
    configureApiKeyNowBtn = "Konfigurasi AI",
    aiErrorInvalidKeyHintFor = { p -> "Kunci API ${p.shortName} anda tidak sah. Buka Tetapan → Model AI & Kunci API untuk menguji atau mengemas kini." },
    aiErrorQuotaHintFor = { p -> "Kuota atau had kadar ${p.shortName} telah dicapai (429). Cuba sebentar lagi atau tukar penyedia." },
    aiErrorEndpointHint = "Format Base URL tidak sah. Semak alamat dalam Tetapan → Model AI & Kunci API.",
    aiErrorModelNotFoundHint = "Model AI tidak ditemui (404). Semak nama model dalam Tetapan."
)

private val msPendingNotificationStrings = PendingNotificationStrings(
    channelName = "Peringatan Bil Menunggu",
    channelDesc = "Peringatan untuk sahkan pantas atau semak bil yang menunggu pengesahan",
    reviewTitle = { method -> "$method · Perlu Disemak" },
    confirmAction = "Sahkan & Rekod",
    viewDetailsAction = "Lihat Butiran",
    reviewAction = "Semak",
    readyToConfirmHint = "Menunggu pengesahan",
    postNotifTitle = "Kebenaran Hantar Peringatan",
    postNotifGrantedDesc = "Dibenarkan: bil menunggu akan dipaparkan di bar notifikasi untuk tindakan pantas.",
    postNotifMissingDesc = "Tidak dibenarkan: bil menunggu masih disimpan dalam aplikasi untuk disemak bila-bila masa.",
    postNotifGrantBtn = "Benarkan Notifikasi Peringatan",
    postNotifManageBtn = "Urus Notifikasi Peringatan",
    alreadyPostedToast = "Transaksi ini sudah disahkan",
    notFoundToast = "Bil menunggu tidak ditemui",
    showAllPendingBtn = { count -> "Lihat semua menunggu ($count)" }
)

private fun pendingNotificationStringsFor(language: AppLanguage): PendingNotificationStrings = when (language) {
    AppLanguage.ZH -> zhPendingNotificationStrings
    AppLanguage.EN -> enPendingNotificationStrings
    AppLanguage.MS -> msPendingNotificationStrings
}

fun stringsForLanguage(language: AppLanguage): AppStrings = when (language) {
    AppLanguage.ZH -> zhStrings
    AppLanguage.EN -> enStrings
    AppLanguage.MS -> msStrings
}

val LocalAppStrings = staticCompositionLocalOf { zhStrings }
