package com.bankflow.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BankFlowDao {

    @Query("SELECT * FROM transactions ORDER BY timestampMillis DESC")
    fun observeTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM bank_accounts ORDER BY lastUpdatedMillis DESC")
    fun observeAccounts(): Flow<List<BankAccountEntity>>

    @Query("SELECT * FROM merchant_rules ORDER BY displayPattern ASC")
    fun observeRules(): Flow<List<MerchantRuleEntity>>

    @Query("SELECT * FROM merchant_rules")
    suspend fun getAllRulesOnce(): List<MerchantRuleEntity>

    @Query("SELECT * FROM bank_accounts WHERE accountKey = :accountKey LIMIT 1")
    suspend fun getAccountByKey(accountKey: String): BankAccountEntity?

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getTransactionById(id: Long): TransactionEntity?

    @Query("SELECT COUNT(*) FROM transactions WHERE rawHash = :rawHash")
    suspend fun countByHash(rawHash: String): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTransaction(tx: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAccount(account: BankAccountEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRule(rule: MerchantRuleEntity)

    @Query("UPDATE transactions SET status = 'CONFIRMED' WHERE id = :txId")
    suspend fun confirmTransaction(txId: Long)

    @Query("UPDATE transactions SET status = 'CONFIRMED' WHERE status = 'PENDING'")
    suspend fun confirmAllPending()

    @Query("UPDATE transactions SET category = :category, status = 'CONFIRMED' WHERE id = :txId")
    suspend fun updateCategoryAndConfirm(txId: Long, category: String)

    @Query("DELETE FROM transactions WHERE id = :txId")
    suspend fun deleteTransaction(txId: Long)
}
