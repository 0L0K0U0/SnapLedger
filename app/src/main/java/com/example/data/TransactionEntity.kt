package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.MalaysiaTime
import com.example.domain.RecordSource
import com.example.domain.TransactionStatus
import com.example.domain.TransactionType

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
    val updatedAtMillis: Long = MalaysiaTime.nowMillis()
) {
    fun canQuickConfirm(): Boolean =
        status == TransactionStatus.PENDING &&
            !isAmountUnclear &&
            !isStatusUnclear &&
            amountCents > 0L
}
