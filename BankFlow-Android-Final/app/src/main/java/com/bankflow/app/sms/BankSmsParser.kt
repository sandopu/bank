package com.bankflow.app.sms

import com.bankflow.app.data.MerchantRuleEntity
import java.util.Locale
import kotlin.math.roundToLong

data class ParsedSms(
    val bankName: String,
    val accountLast4: String,
    val isCreditCard: Boolean,
    val type: String, // "DEBIT" or "CREDIT"
    val amount: Double,
    val currency: String, // "INR" or "USD"
    val merchant: String,
    val category: String,
    val rail: String,
    val referenceId: String?,
    val availableBalance: Double?
)

object BankSmsParser {

    val ALL_CATEGORIES = listOf(
        "Dining",
        "Groceries",
        "Transport",
        "Bills & Utilities",
        "Shopping",
        "Subscriptions",
        "Health",
        "Rent & Housing",
        "Transfers",
        "Income",
        "Uncategorized"
    )

    private val BANK_PATTERNS = listOf(
        Regex("""\bhdfc\b|hdfcbk""", RegexOption.IGNORE_CASE) to "HDFC Bank",
        Regex("""\bicici\b|icicib""", RegexOption.IGNORE_CASE) to "ICICI Bank",
        Regex("""\bsbi\b|sbiinb|sbipsg|sbicrd|sbiupi|state\s*bank""", RegexOption.IGNORE_CASE) to "State Bank of India",
        Regex("""\baxis\b|axisbk""", RegexOption.IGNORE_CASE) to "Axis Bank",
        Regex("""\bkotak\b|kotakb""", RegexOption.IGNORE_CASE) to "Kotak Mahindra",
        Regex("""\bcanara\b|canbnk""", RegexOption.IGNORE_CASE) to "Canara Bank",
        Regex("""bank\s*of\s*baroda|\bbob\b|baroda""", RegexOption.IGNORE_CASE) to "Bank of Baroda",
        Regex("""\bpnb\b|punjab\s*national""", RegexOption.IGNORE_CASE) to "Punjab National Bank",
        Regex("""union\s*bank|\buboi\b|unionb""", RegexOption.IGNORE_CASE) to "Union Bank of India",
        Regex("""indian\s*bank|\bindbnk\b""", RegexOption.IGNORE_CASE) to "Indian Bank",
        Regex("""\bindusind\b|indusb""", RegexOption.IGNORE_CASE) to "IndusInd Bank",
        Regex("""\byes\s*bank\b|yesbnk""", RegexOption.IGNORE_CASE) to "Yes Bank",
        Regex("""\bidfc\b|idfcfb""", RegexOption.IGNORE_CASE) to "IDFC FIRST Bank",
        Regex("""\bfederal\b|fedbnk""", RegexOption.IGNORE_CASE) to "Federal Bank",
        Regex("""\brbl\b|rblbnk""", RegexOption.IGNORE_CASE) to "RBL Bank",
        Regex("""\bhsbc\b""", RegexOption.IGNORE_CASE) to "HSBC",
        Regex("""\bchase\b""", RegexOption.IGNORE_CASE) to "Chase",
        Regex("""bank\s*of\s*america|\bbofa\b""", RegexOption.IGNORE_CASE) to "Bank of America",
        Regex("""\bciti\b|citibk""", RegexOption.IGNORE_CASE) to "Citi",
        Regex("""\bamex\b|american\s*express""", RegexOption.IGNORE_CASE) to "American Express"
    )

    private val TRANSACTION_SIGNAL_RX = Regex(
        """\b(?:debited|credited|spent|paid|sent|received|withdrawn|charged|deposited|transferred|deducted|dr\.?|cr\.?|trf|txn|upi|neft|imps|rtgs|ach|purchase|payment|refund|cashback|avl\.?\s*bal|avail(?:able)?\s*bal)\b""",
        RegexOption.IGNORE_CASE
    )

    private val OTP_RX = Regex(
        """\botp\b|one\s*time\s*password|verification\s*code""",
        RegexOption.IGNORE_CASE
    )

    private val BALANCE_STRIP_RX = Regex(
        """(?:avl\.?\s*bal(?:ance)?|avail(?:able)?\s*bal(?:ance)?|clear\s*bal(?:ance)?|total\s*bal(?:ance)?|closing\s*bal(?:ance)?|curr(?:ent)?\s*bal(?:ance)?|bal(?:ance)?\s*(?:is|:|-)|avl\.?\s*lmt|avail(?:able)?\s*limit|limit\s*avail(?:able)?)\s*[:=-]?\s*(?:rs\.?|inr\.?|₹|\$|usd)?\s*[:=-]?\s*[\d,]+(?:\.\d{1,2})?(?:\s*/-)?""",
        RegexOption.IGNORE_CASE
    )

    private val DATE_STRIP_RX = Regex(
        """\b\d{1,2}[-/]\d{1,2}[-/]\d{2,4}\b|\b\d{1,2}[A-Za-z]{3}\d{2,4}\b"""
    )

    private val REF_STRIP_RX = Regex(
        """(?:ref(?:\s*no\.?)?|refno|utr|txn(?:\s*id)?|upi\s*ref|rrn)[:#\s-]*[A-Z0-9]{6,22}""",
        RegexOption.IGNORE_CASE
    )

    private val ACCOUNT_STRIP_RX = Regex(
        """(?:a/c|acct|account|card)\s*(?:no\.?|number|ending|ending\s+in)?\s*(?:x+|\*+|\.{2,}|#)?\s*\d{3,6}\b|\b(?:x{2,}|\*{2,})\d{3,6}\b""",
        RegexOption.IGNORE_CASE
    )

    private val AMOUNT_PATTERNS = listOf(
        Regex("""(?:rs\.?|inr\.?|₹|\$|usd)\s*[:=-]?\s*([\d,]+(?:\.\d{1,2})?)""", RegexOption.IGNORE_CASE),
        Regex("""\b([\d,]+(?:\.\d{1,2})?)\s*(?:/-|rs\.?|inr|₹|usd)\b""", RegexOption.IGNORE_CASE),
        Regex("""\b(?:debited|credited|spent|paid|sent|received|withdrawn|charged|deposited|transferred|deducted|dr\.?|cr\.?|txn|transaction|payment|transfer|amt|amount)\s+(?:of|by|for|with|is|:|-)?\s*(?:rs\.?|inr\.?|₹|\$|usd)?\s*[:=-]?\s*([\d,]+(?:\.\d{1,2})?)\b""", RegexOption.IGNORE_CASE),
        Regex("""\b([\d,]+(?:\.\d{1,2})?)\s*(?:/-)?\s*(?:has\s+been\s+|is\s+|was\s+)?(?:debited|credited|spent|paid|sent|received|withdrawn|charged|deposited|deducted|dr\.?|cr\.?)\b""", RegexOption.IGNORE_CASE)
    )

    private val BALANCE_EXTRACT_RX = Regex(
        """(?:avl\.?\s*bal(?:ance)?|avail(?:able)?\s*bal(?:ance)?|clear\s*bal(?:ance)?|total\s*bal(?:ance)?|closing\s*bal(?:ance)?|bal(?:ance)?)\s*(?:is|:|-)?\s*(?:rs\.?|inr\.?|₹|\$|usd)?\s*[:=-]?\s*([\d,]+(?:\.\d{1,2})?)""",
        RegexOption.IGNORE_CASE
    )

    private val ACCOUNT_EXTRACT_PATTERNS = listOf(
        Regex("""(?:a/c|acct|account|card)\s*(?:no\.?|number|ending|ending\s+in)?\s*(?:x+|\*+|\.{2,}|#)?\s*(\d{4})\b""", RegexOption.IGNORE_CASE),
        Regex("""(?:xx|\*\*|x{2,})(\d{4})\b""", RegexOption.IGNORE_CASE),
        Regex("""ending\s+(?:in\s+)?(\d{4})\b""", RegexOption.IGNORE_CASE),
        Regex("""(?:a/c|acct)\s*[x*]+(\d{3,4})\b""", RegexOption.IGNORE_CASE)
    )

    private val REF_EXTRACT_RX = Regex(
        """(?:ref(?:\s*no\.?)?|refno|utr|txn(?:\s*id)?|upi\s*ref|rrn)[:#\s-]*([A-Z0-9]{6,20})""",
        RegexOption.IGNORE_CASE
    )

    private val BUILTIN_CATEGORIES = listOf(
        Regex("""swiggy|zomato|starbucks|cafe|coffee|restaurant|blue tokai|third wave|dominos|kfc|mcdonald|bakery|chai""", RegexOption.IGNORE_CASE) to "Dining",
        Regex("""blinkit|zepto|bigbasket|instamart|dmart|whole foods|supermarket|mart|grocer|kirana""", RegexOption.IGNORE_CASE) to "Groceries",
        Regex("""uber|ola|rapido|lyft|shell|hpcl|bpcl|indian oil|metro|irctc|indigo|fuel|petrol|diesel|fastag|toll""", RegexOption.IGNORE_CASE) to "Transport",
        Regex("""bescom|airtel|jio|vodafone|bsnl|electricity|water bill|gas bill|broadband|act fibernet|tatapower|utility|recharge""", RegexOption.IGNORE_CASE) to "Bills & Utilities",
        Regex("""amazon|flipkart|myntra|nykaa|apple|target|walmart|ikea|decathlon|croma|meesho|ajio""", RegexOption.IGNORE_CASE) to "Shopping",
        Regex("""netflix|spotify|youtube|icloud|google one|adobe|prime video|hotstar|audible""", RegexOption.IGNORE_CASE) to "Subscriptions",
        Regex("""apollo|1mg|pharmeasy|practo|pharmacy|hospital|clinic|dental|medplus|lab""", RegexOption.IGNORE_CASE) to "Health",
        Regex("""rent|nobroker|maintenance|society|apartment|mortgage""", RegexOption.IGNORE_CASE) to "Rent & Housing",
        Regex("""salary|payroll|dividend|interest credited|refund|cashback|reimbursement""", RegexOption.IGNORE_CASE) to "Income"
    )

    fun parse(rawText: String, sender: String, rules: List<MerchantRuleEntity> = emptyList()): ParsedSms? {
        val body = rawText.trim()
        if (body.length < 10) return null

        if (OTP_RX.containsMatchIn(body) && !TRANSACTION_SIGNAL_RX.containsMatchIn(body)) {
            return null
        }

        if (!TRANSACTION_SIGNAL_RX.containsMatchIn(body)) {
            return null
        }

        val amount = extractAmount(body) ?: return null
        val type = detectType(body)
        val bankName = detectBank(sender, body)
        val last4 = extractLast4(body)
        val isCreditCard = Regex("""credit\s*card""", RegexOption.IGNORE_CASE).containsMatchIn(body)
        val currency = detectCurrency(body)
        val rail = detectRail(body)
        val merchant = extractMerchant(body, type)
        val category = categorize(merchant, body, type, rules)
        val referenceId = REF_EXTRACT_RX.find(body)?.groupValues?.getOrNull(1)
        val availableBalance = BALANCE_EXTRACT_RX.find(body)?.groupValues?.getOrNull(1)?.let(::parseNumber)

        return ParsedSms(
            bankName = bankName,
            accountLast4 = last4,
            isCreditCard = isCreditCard,
            type = type,
            amount = amount,
            currency = currency,
            merchant = merchant,
            category = category,
            rail = rail,
            referenceId = referenceId,
            availableBalance = availableBalance
        )
    }

    private fun parseNumber(raw: String): Double? {
        val cleaned = raw.replace(",", "").trim()
        val value = cleaned.toDoubleOrNull() ?: return null
        if (!value.isFinite() || value <= 0.0) return null
        return (value * 100.0).roundToLong() / 100.0
    }

    private fun extractAmount(body: String): Double? {
        var cleaned = BALANCE_STRIP_RX.replace(body, " ")
        cleaned = DATE_STRIP_RX.replace(cleaned, " ")
        cleaned = REF_STRIP_RX.replace(cleaned, " ")
        cleaned = ACCOUNT_STRIP_RX.replace(cleaned, " ")

        for (pattern in AMOUNT_PATTERNS) {
            val match = pattern.find(cleaned)
            val rawNum = match?.groupValues?.getOrNull(1)
            if (!rawNum.isNullOrBlank()) {
                val parsed = parseNumber(rawNum)
                if (parsed != null) return parsed
            }
        }
        return null
    }

    private fun detectType(body: String): String {
        val lower = body.lowercase(Locale.ROOT)
        val creditSignals = listOf(
            Regex("""\bcredited\b"""),
            Regex("""\bcr\.?\s+(?:to|in|by|amt)"""),
            Regex("""\bdeposited\b"""),
            Regex("""\breceived\b"""),
            Regex("""\brefund(?:ed)?\b"""),
            Regex("""\bcashback\b"""),
            Regex("""\bsalary\b"""),
            Regex("""\bdirect deposit\b""")
        )
        val debitSignals = listOf(
            Regex("""\bdebited\b"""),
            Regex("""\bdr\.?\s+(?:from|by|amt|for)"""),
            Regex("""\bspent\b"""),
            Regex("""\bpaid\b"""),
            Regex("""\bwithdrawn\b"""),
            Regex("""\bpurchase\b"""),
            Regex("""\bcharged\b"""),
            Regex("""\bsent\b"""),
            Regex("""\bdeducted\b"""),
            Regex("""\btrf\s+to\b""")
        )

        val firstCredit = creditSignals.mapNotNull { it.find(lower)?.range?.first }.minOrNull() ?: Int.MAX_VALUE
        val firstDebit = debitSignals.mapNotNull { it.find(lower)?.range?.first }.minOrNull() ?: Int.MAX_VALUE
        return if (firstCredit < firstDebit) "CREDIT" else "DEBIT"
    }

    private fun detectBank(sender: String, body: String): String {
        val combined = "$sender $body"
        for ((pattern, name) in BANK_PATTERNS) {
            if (pattern.containsMatchIn(combined)) return name
        }
        val cleanSender = sender.replace(Regex("""^[A-Za-z]{2}-"""), "").trim()
        return if (cleanSender.isNotBlank()) cleanSender else "Bank Account"
    }

    private fun extractLast4(body: String): String {
        for (pattern in ACCOUNT_EXTRACT_PATTERNS) {
            val match = pattern.find(body)?.groupValues?.getOrNull(1)
            if (!match.isNullOrBlank()) return match.padStart(4, '0')
        }
        return "0000"
    }

    private fun detectCurrency(body: String): String {
        return if (Regex("""(?:\$|\busd\b)""", RegexOption.IGNORE_CASE).containsMatchIn(body) &&
            !Regex("""(?:₹|\brs\.?|\binr\b)""", RegexOption.IGNORE_CASE).containsMatchIn(body)
        ) {
            "USD"
        } else {
            "INR"
        }
    }

    private fun detectRail(body: String): String {
        val lower = body.lowercase(Locale.ROOT)
        return when {
            Regex("""\bupi\b|vpa|@ok|@ybl|@ibl|@axl""").containsMatchIn(lower) -> "UPI"
            Regex("""credit card|debit card|\bcard\b|\bpos\b""").containsMatchIn(lower) -> "Card"
            Regex("""\bneft\b""").containsMatchIn(lower) -> "NEFT"
            Regex("""\bimps\b""").containsMatchIn(lower) -> "IMPS"
            Regex("""\batm\b|cash withdrawal""").containsMatchIn(lower) -> "ATM"
            Regex("""\bach\b|direct deposit""").containsMatchIn(lower) -> "ACH"
            Regex("""auto-?debit|mandate|autopay""").containsMatchIn(lower) -> "Auto-Debit"
            else -> "Transfer"
        }
    }

    private fun extractMerchant(body: String, type: String): String {
        val flat = body.replace(Regex("""\r?\n+"""), " ")
        val patterns = listOf(
            Regex("""\b(?:trf\s+to|transfer\s+to|at|to|vpa|info:|merchant:?|towards)\s+([A-Za-z0-9&'.\-\s/@]{2,42}?)(?=\s+(?:on\b|via\b|using\b|from\b|ref\b|refno\b|utr\b|avl\b|bal\b|not\s+you|if\s+not|call\b)|[.,;]|$)""", RegexOption.IGNORE_CASE),
            Regex("""\b(?:from|by)\s+([A-Za-z0-9&'.\-\s/@]{2,42}?)(?=\s+(?:on\b|via\b|ref\b|refno\b|utr\b|avl\b|bal\b|to\s+a/c)|[.,;]|$)""", RegexOption.IGNORE_CASE)
        )

        for (pattern in patterns) {
            val raw = pattern.find(flat)?.groupValues?.getOrNull(1) ?: continue
            val cleaned = raw
                .replace(Regex("""\b(?:on\s+\d.*|avl\.?\s*bal.*|ref\s*no.*|utr.*|not\s+you.*|never\s+share.*)\b""", RegexOption.IGNORE_CASE), "")
                .trim(' ', '.', ';', ',', ':', '-')
                .replace(Regex("""\s{2,}"""), " ")
            if (cleaned.length >= 2 && !Regex("""^(your|a/c|account|card|upi|inr|rs|usd|date)$""", RegexOption.IGNORE_CASE).matches(cleaned)) {
                return cleaned
            }
        }

        return when {
            type == "CREDIT" && Regex("""salary|payroll""", RegexOption.IGNORE_CASE).containsMatchIn(flat) -> "Monthly Salary"
            type == "CREDIT" && Regex("""refund""", RegexOption.IGNORE_CASE).containsMatchIn(flat) -> "Merchant Refund"
            type == "CREDIT" -> "Incoming Transfer"
            Regex("""\batm\b""", RegexOption.IGNORE_CASE).containsMatchIn(flat) -> "ATM Cash Withdrawal"
            else -> "Bank Transaction"
        }
    }

    private fun categorize(
        merchant: String,
        body: String,
        type: String,
        rules: List<MerchantRuleEntity>
    ): String {
        val target = "$merchant $body".lowercase(Locale.ROOT)
        for (rule in rules) {
            if (rule.patternLower.isNotBlank() && target.contains(rule.patternLower)) {
                return rule.category
            }
        }
        if (type == "CREDIT") {
            return if (target.contains("refund")) "Shopping" else "Income"
        }
        for ((rx, category) in BUILTIN_CATEGORIES) {
            if (rx.containsMatchIn(target)) return category
        }
        return "Uncategorized"
    }
}
