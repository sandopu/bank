package com.bankflow.app.sms

import android.content.Context
import com.bankflow.app.data.BankAccountEntity
import com.bankflow.app.data.BankFlowDatabase
import com.bankflow.app.data.TransactionEntity
import java.security.MessageDigest
import java.util.Locale
import kotlin.math.roundToLong

object SmsIngestionManager {

    suspend fun ingestSms(
        context: Context,
        sender: String,
        rawBody: String,
        timestampMillis: Long,
        autoConfirm: Boolean = false
    ): TransactionEntity? {
        val db = BankFlowDatabase.getInstance(context)
        val dao = db.dao()
        val rules = dao.getAllRulesOnce()

        val parsed = BankSmsParser.parse(rawBody, sender, rules) ?: return null

        val hashInput = "${sender.trim().lowercase(Locale.ROOT)}|${rawBody.trim()}|${timestampMillis / 60000L}"
        val rawHash = sha256(hashInput)
        if (dao.countByHash(rawHash) > 0) {
            return null
        }

        val accountKey = "${parsed.bankName.lowercase(Locale.ROOT)}_${parsed.accountLast4}"
        val existingAcc = dao.getAccountByKey(accountKey)

        val updatedBalance = when {
            parsed.availableBalance != null && !parsed.isCreditCard -> parsed.availableBalance
            existingAcc != null -> {
                val delta = if (parsed.type == "CREDIT") parsed.amount else -parsed.amount
                ((existingAcc.balance + delta) * 100.0).roundToLong() / 100.0
            }
            else -> if (parsed.type == "CREDIT") parsed.amount else -parsed.amount
        }

        dao.upsertAccount(
            BankAccountEntity(
                accountKey = accountKey,
                bankName = parsed.bankName,
                accountLast4 = parsed.accountLast4,
                isCreditCard = parsed.isCreditCard || (existingAcc?.isCreditCard == true),
                balance = updatedBalance,
                currency = parsed.currency,
                lastUpdatedMillis = maxOf(timestampMillis, existingAcc?.lastUpdatedMillis ?: 0L)
            )
        )

        val entity = TransactionEntity(
            accountKey = accountKey,
            bankName = parsed.bankName,
            accountLast4 = parsed.accountLast4,
            type = parsed.type,
            amount = parsed.amount,
            currency = parsed.currency,
            merchant = parsed.merchant,
            category = parsed.category,
            rail = parsed.rail,
            status = if (autoConfirm) "CONFIRMED" else "PENDING",
            referenceId = parsed.referenceId,
            balanceAfter = if (!parsed.isCreditCard) updatedBalance else null,
            smsSender = sender.ifBlank { "BANK-SMS" },
            rawSms = rawBody.trim(),
            rawHash = rawHash,
            timestampMillis = timestampMillis
        )

        val insertedId = dao.insertTransaction(entity)
        return if (insertedId > 0L) entity.copy(id = insertedId) else null
    }

    private fun sha256(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
