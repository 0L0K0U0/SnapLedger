package com.example.data

import androidx.room.Entity
import androidx.room.ColumnInfo
import androidx.room.PrimaryKey
import com.example.domain.MalaysiaTime
import com.example.domain.RecordSource
import com.example.domain.TransactionStatus
import com.example.domain.TransactionType
import com.example.domain.CanonicalReasons
import com.example.domain.WalletTransferSide

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val type: TransactionType,
    val status: TransactionStatus,
    val amountCents: Long,
    val currency: String = "MYR",
    val merchant: String,
    val category: String,
    val paymentMethod: String,
    val timestampMillis: Long,
    val source: RecordSource,
    val transactionRef: String? = null,
    val notificationKey: String? = null,
    val notificationTextHash: String? = null,
    val receiptImageUri: String? = null,
    val note: String = "",
    val needsReviewReason: String? = null,
    val isAmountUnclear: Boolean = false,
    val isStatusUnclear: Boolean = false,
    val createdAtMillis: Long = MalaysiaTime.nowMillis(),
    val updatedAtMillis: Long = MalaysiaTime.nowMillis(),
    val walletTransferSide: WalletTransferSide? = null,
    @ColumnInfo(defaultValue = "0") val isWalletTransfer: Boolean = false,
    val walletTransferPeerDelivery: String? = null,
    val walletTransferPeerReference: String? = null
) {
    val isConfirmedWalletTransfer: Boolean
        get() = type == TransactionType.TRANSFER && isWalletTransfer

    fun canQuickConfirm(): Boolean =
        status == TransactionStatus.PENDING &&
            !isAmountUnclear &&
            !isStatusUnclear &&
            needsReviewReason != CanonicalReasons.WALLET_TRANSFER_REVIEW &&
            amountCents > 0L
}
