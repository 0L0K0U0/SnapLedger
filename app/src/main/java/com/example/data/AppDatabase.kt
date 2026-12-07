package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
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

@Database(entities = [TransactionEntity::class], version = 1, exportSchema = false)
@TypeConverters(RoomEnumConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "suishouji_ledger.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
