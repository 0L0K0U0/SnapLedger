package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.domain.RecordSource
import com.example.domain.TransactionStatus
import com.example.domain.TransactionType

class RoomEnumConverters {
    @TypeConverter
    fun fromType(value: TransactionType): String = value.name

    @TypeConverter
    fun toType(raw: String): TransactionType = TransactionType.valueOf(raw)

    @TypeConverter
    fun fromStatus(value: TransactionStatus): String = value.name

    @TypeConverter
    fun toStatus(raw: String): TransactionStatus = TransactionStatus.valueOf(raw)

    @TypeConverter
    fun fromSource(value: RecordSource): String = value.name

    @TypeConverter
    fun toSource(raw: String): RecordSource = RecordSource.valueOf(raw)
}

@Database(entities = [TransactionEntity::class], version = 4, exportSchema = false)
@TypeConverters(RoomEnumConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE transactions ADD COLUMN isStatusUnclear INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Recover the status that older versions stored only in the review message.
                db.execSQL(
                    """
                    UPDATE transactions
                    SET isStatusUnclear = 1
                    WHERE status = 'PENDING' AND source = 'NOTIFICATION'
                      AND needsReviewReason IN ('交易状态为处理中，请核实是否成功', '金额和交易状态均不明确')
                    """.trimIndent()
                )
            }
        }

        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN walletTransferSide TEXT")
                db.execSQL("ALTER TABLE transactions ADD COLUMN isWalletTransfer INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE transactions ADD COLUMN walletTransferPeerDelivery TEXT")
                db.execSQL("ALTER TABLE transactions ADD COLUMN walletTransferPeerReference TEXT")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "suishouji_ledger.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
