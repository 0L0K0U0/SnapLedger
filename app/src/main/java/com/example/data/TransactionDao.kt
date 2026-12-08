package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Transaction
import com.example.domain.CanonicalReasons
import com.example.domain.TransactionStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions ORDER BY timestampMillis DESC, id DESC")
    fun observeAll(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY timestampMillis DESC, id DESC")
    suspend fun getAllSnapshot(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE status = :status ORDER BY timestampMillis DESC, id DESC")
    fun observeByStatus(status: TransactionStatus): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): TransactionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<TransactionEntity>): List<Long>

    @Update
    suspend fun update(entity: TransactionEntity)

    @Query(
        """
        UPDATE transactions
        SET status = :postedStatus,
            isAmountUnclear = 0,
            isStatusUnclear = 0,
            needsReviewReason = NULL,
            updatedAtMillis = :updatedAtMillis
        WHERE id = :id
          AND status = :pendingStatus
          AND isAmountUnclear = 0
          AND isStatusUnclear = 0
          AND COALESCE(needsReviewReason, '') != '${CanonicalReasons.WALLET_TRANSFER_REVIEW}'
          AND amountCents > 0
        """
    )
    suspend fun confirmIfEligible(
        id: Long,
        postedStatus: TransactionStatus = TransactionStatus.POSTED,
        pendingStatus: TransactionStatus = TransactionStatus.PENDING,
        updatedAtMillis: Long
    ): Int

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Transaction
    suspend fun finishWalletTransfer(transfer: TransactionEntity, peerId: Long) {
        update(transfer)
        deleteById(peerId)
    }
}
