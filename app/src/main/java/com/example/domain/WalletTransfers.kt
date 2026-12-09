package com.example.domain

import com.example.data.TransactionEntity
import kotlin.math.abs

enum class WalletTransferSide { TNG_OUT, SHOPEE_PAY_IN }

object WalletTransfers {
    const val TNG_PACKAGE = "my.com.tngdigital.ewallet"
    const val SHOPEE_PACKAGE = "com.shopee.my"
    const val SHOPEEPAY_PACKAGE = "com.shopeepay.my"
    val SHOPEE_PACKAGES = setOf(SHOPEE_PACKAGE, SHOPEEPAY_PACKAGE)
    const val TNG = "Touch 'n Go eWallet"
    const val SHOPEE_PAY = "ShopeePay"
    const val ROUTE = "$TNG → $SHOPEE_PAY"

    private const val MATCH_WINDOW = 5 * 60 * 1_000L
    private val outgoing = Regex("""\b(?:transferred|sent|transfer(?:red)? out|dipindahkan|dihantar)\b|转出|轉出|已转账|已轉帳|转账成功|轉帳成功|汇款成功|成功转账|转账完成""")
    private val toShopeePay = Regex("""\b(?:to|kepada)\s+shopee\s*pay\b|(?:到|至|向)\s*shopee\s*pay""")
    private val inbound = Regex("""\b(?:received|credited|diterima|dikreditkan)\b|入账|入帳|入帐|到账|到帳|已收款|已收到|收到|收款成功""")
    private val topUp = Regex("""\b(?:top[ -]?up|reload(?:ed)?|tambah nilai)\b|充值|儲值""")
    private val fromTng = Regex("""\b(?:from|via|using|dari|melalui)\s+(?:tng(?:\s+ewallet)?|touch\s*['’]?n\s*go)\b|(?:来自|來自|通过|透過)\s*(?:tng|touch\s*['’]?n\s*go)""")
    private val completed = Regex("""\b(?:successful(?:ly)?|success|completed|berjaya)\b|成功|完成""")
    private val unrelated = Regex("""\b(?:order|refund|cashback|unpaid|not transferred)\b|订单|訂單|退款|返现|返現""")

    fun identify(packageName: String, text: String, type: TransactionType): WalletTransferSide? {
        val lower = text.lowercase()
        if (unrelated.containsMatchIn(lower)) return null
        return when {
            packageName == TNG_PACKAGE && type != TransactionType.INCOME &&
                (outgoing.containsMatchIn(lower) ||
                    (toShopeePay.containsMatchIn(lower) && completed.containsMatchIn(lower) &&
                        (topUp.containsMatchIn(lower) || lower.contains("transfer") || lower.contains("转账")))) ->
                WalletTransferSide.TNG_OUT
            packageName in SHOPEE_PACKAGES && (
                inbound.containsMatchIn(lower) ||
                    (topUp.containsMatchIn(lower) && completed.containsMatchIn(lower))
                ) -> WalletTransferSide.SHOPEE_PAY_IN
            else -> null
        }
    }

    fun identifiesBothWallets(side: WalletTransferSide?, text: String): Boolean {
        val lower = text.lowercase()
        return when (side) {
            WalletTransferSide.TNG_OUT -> toShopeePay.containsMatchIn(lower)
            WalletTransferSide.SHOPEE_PAY_IN -> fromTng.containsMatchIn(lower)
            null -> false
        }
    }

    fun candidatesFor(tx: TransactionEntity, existing: List<TransactionEntity>): List<TransactionEntity> {
        val side = tx.walletTransferSide ?: return emptyList()
        if (tx.amountCents <= 0 || tx.isAmountUnclear || tx.isStatusUnclear || tx.walletTransferPeerDelivery != null) {
            return emptyList()
        }
        return existing.filter { peer ->
            peer.id != tx.id && peer.walletTransferSide != null && peer.walletTransferSide != side &&
                peer.walletTransferPeerDelivery == null && peer.notificationKey != null &&
                !peer.isAmountUnclear && !peer.isStatusUnclear &&
                peer.currency == tx.currency && peer.amountCents == tx.amountCents &&
                abs(peer.timestampMillis - tx.timestampMillis) <= MATCH_WINDOW
        }
    }

    fun deliveryKey(key: String?, hash: String?, timestampMillis: Long): String? =
        key?.let { "$it|${hash.orEmpty()}|$timestampMillis" }
}
