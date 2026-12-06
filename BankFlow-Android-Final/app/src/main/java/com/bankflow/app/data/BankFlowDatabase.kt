package com.bankflow.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        TransactionEntity::class,
        BankAccountEntity::class,
        MerchantRuleEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class BankFlowDatabase : RoomDatabase() {
    abstract fun dao(): BankFlowDao

    companion object {
        @Volatile
        private var INSTANCE: BankFlowDatabase? = null

        fun getInstance(context: Context): BankFlowDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BankFlowDatabase::class.java,
                    "bankflow_offline.db"
                ).fallbackToDestructiveMigration().build().also { INSTANCE = it }
            }
        }
    }
}
