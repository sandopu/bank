package com.bankflow.app.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "transactions",
    indices = [Index(value = ["rawHash"], unique = true)]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val accountKey: String,
    val bankName: String,
    val accountLast4: String,
    val type: String, // "DEBIT" or "CREDIT"
    val amount: Double,
    val currency: String, // "INR" or "USD"
    val merchant: String,
    val category: String,
    val rail: String,
    val status: String, // "PENDING" or "CONFIRMED"
    val referenceId: String? = null,
    val balanceAfter: Double? = null,
    val smsSender: String,
    val rawSms: String,
    val rawHash: String,
    val timestampMillis: Long
)

@Entity(tableName = "bank_accounts")
data class BankAccountEntity(
    @PrimaryKey val accountKey: String,
    val bankName: String,
    val accountLast4: String,
    val isCreditCard: Boolean,
    val balance: Double,
    val currency: String,
    val lastUpdatedMillis: Long
)

@Entity(tableName = "merchant_rules")
data class MerchantRuleEntity(
    @PrimaryKey val patternLower: String,
    val displayPattern: String,
    val category: String
)
