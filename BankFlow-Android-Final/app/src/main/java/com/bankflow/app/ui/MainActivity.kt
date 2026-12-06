package com.bankflow.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.bankflow.app.data.BankAccountEntity
import com.bankflow.app.data.BankFlowDatabase
import com.bankflow.app.data.TransactionEntity
import com.bankflow.app.notification.NotificationHelper
import com.bankflow.app.sms.BankSmsParser
import com.bankflow.app.sms.SmsInboxImporter
import com.bankflow.app.sms.SmsIngestionManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val TealPrimary = Color(0xFF0F766E)
private val SlateBg = Color(0xFFF8FAFC)
private val SlateInk = Color(0xFF0F172A)
private val SlateMuted = Color(0xFF64748B)
private val BorderLight = Color(0xFFE2E8F0)
private val EmeraldCredit = Color(0xFF15803D)
private val AmberPending = Color(0xFFB45309)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                BankFlowApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BankFlowApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = remember { BankFlowDatabase.getInstance(context).dao() }

    val accounts by dao.observeAccounts().collectAsState(initial = emptyList())
    val transactions by dao.observeTransactions().collectAsState(initial = emptyList())

    var selectedTab by remember { mutableIntStateOf(0) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var isScanning by remember { mutableStateOf(false) }

    fun hasSmsPermissions(): Boolean {
        val readOk = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED
        val recvOk = ContextCompat.checkSelfPermission(context, Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED
        return readOk && recvOk
    }

    var smsGranted by remember { mutableStateOf(hasSmsPermissions()) }

    val requiredPermissions = remember {
        buildList {
            add(Manifest.permission.RECEIVE_SMS)
            add(Manifest.permission.READ_SMS)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
    }

    fun scanInboxNow() {
        if (!hasSmsPermissions() || isScanning) return
        isScanning = true
        statusBanner = "Scanning recent SMS inbox offline..."
        scope.launch(Dispatchers.IO) {
            val count = try {
                SmsInboxImporter.importRecentInbox(context, daysBack = 90)
            } catch (e: Exception) {
                -1
            }
            withContext(Dispatchers.Main) {
                isScanning = false
                statusBanner = when {
                    count < 0 -> "Could not read SMS inbox. Enable SMS permission in App Settings."
                    count == 0 -> "Inbox scan complete. All bank transactions are up to date."
                    else -> "Imported $count bank transaction${if (count == 1) "" else "s"} from SMS inbox."
                }
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        smsGranted = hasSmsPermissions()
        if (smsGranted) {
            scanInboxNow()
        } else {
            statusBanner = "SMS permission blocked. On Android 13+, open App Settings -> ⋮ -> Allow restricted settings."
        }
    }

    Scaffold(
        containerColor = SlateBg,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "BankFlow",
                        fontWeight = FontWeight.Bold,
                        color = SlateInk
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White),
                actions = {
                    TextButton(
                        onClick = {
                            if (hasSmsPermissions()) {
                                scanInboxNow()
                            } else {
                                permissionLauncher.launch(requiredPermissions)
                            }
                        }
                    ) {
                        Text(
                            text = if (isScanning) "Scanning..." else "Scan Inbox",
                            color = TealPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar(containerColor = Color.White) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Filled.AccountBalance, contentDescription = "Overview") },
                    label = { Text("Overview") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Filled.ReceiptLong, contentDescription = "Ledger") },
                    label = { Text("Ledger") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Filled.Sms, contentDescription = "Parser") },
                    label = { Text("Parser") }
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (!smsGranted) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, BorderLight),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Enable Automatic SMS Reading",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = SlateInk
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Grant SMS & Notification permissions so BankFlow detects bank debits, credits, and balances automatically on your device.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateMuted
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { permissionLauncher.launch(requiredPermissions) },
                                colors = ButtonDefaults.buttonColors(containerColor = TealPrimary)
                            ) {
                                Text("Grant SMS Permission")
                            }
                            OutlinedButton(
                                onClick = {
                                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                        data = Uri.fromParts("package", context.packageName, null)
                                    }
                                    context.startActivity(intent)
                                }
                            ) {
                                Text("App Settings")
                            }
                        }
                    }
                }
            }

            statusBanner?.let { msg ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFCCFBF1))
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF134E4A)
                    )
                }
            }

            when (selectedTab) {
                0 -> OverviewTab(
                    accounts = accounts,
                    transactions = transactions,
                    onConfirm = { txId ->
                        scope.launch(Dispatchers.IO) { dao.confirmTransaction(txId) }
                    },
                    onOpenPicker = { txId ->
                        context.startActivity(
                            Intent(context, QuickCategoryPickerActivity::class.java).apply {
                                putExtra(NotificationHelper.EXTRA_TX_ID, txId)
                            }
                        )
                    }
                )
                1 -> LedgerTab(
                    transactions = transactions,
                    onOpenPicker = { txId ->
                        context.startActivity(
                            Intent(context, QuickCategoryPickerActivity::class.java).apply {
                                putExtra(NotificationHelper.EXTRA_TX_ID, txId)
                            }
                        )
                    }
                )
                2 -> TestParserTab(
                    onIngest = { sender, body ->
                        scope.launch(Dispatchers.IO) {
                            val saved = SmsIngestionManager.ingestSms(
                                context = context,
                                sender = sender,
                                rawBody = body,
                                timestampMillis = System.currentTimeMillis(),
                                autoConfirm = false
                            )
                            if (saved != null) {
                                NotificationHelper.showTransactionAlert(context, saved)
                            }
                            withContext(Dispatchers.Main) {
                                statusBanner = if (saved != null) {
                                    "Detected ${NotificationHelper.formatAmount(saved.amount, saved.currency, saved.type == "CREDIT")} at ${saved.merchant}"
                                } else {
                                    "Could not detect a new bank transaction in this SMS."
                                }
                            }
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun OverviewTab(
    accounts: List<BankAccountEntity>,
    transactions: List<TransactionEntity>,
    onConfirm: (Long) -> Unit,
    onOpenPicker: (Long) -> Unit
) {
    val liquidTotal = accounts.filter { !it.isCreditCard }.sumOf { it.balance }
    val pending = transactions.filter { it.status == "PENDING" }
    val primaryCurrency = accounts.firstOrNull()?.currency ?: "INR"

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, BorderLight),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "Available Bank Balance",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateMuted
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = formatCurrencyPlain(liquidTotal, primaryCurrency),
                        style = MaterialTheme.typography.headlineMedium,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = SlateInk
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${accounts.size} linked bank account${if (accounts.size == 1) "" else "s"} · ${transactions.size} parsed alerts",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateMuted
                    )
                }
            }
        }

        if (pending.isNotEmpty()) {
            item {
                Text(
                    text = "Pending Confirmations (${pending.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = SlateInk
                )
            }
            items(pending, key = { it.id }) { tx ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, BorderLight),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(tx.merchant, fontWeight = FontWeight.SemiBold, color = SlateInk)
                            Text(
                                text = NotificationHelper.formatAmount(tx.amount, tx.currency, tx.type == "CREDIT"),
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold,
                                color = if (tx.type == "CREDIT") EmeraldCredit else SlateInk
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${tx.bankName} ••${tx.accountLast4} · Suggested: ${tx.category}",
                            style = MaterialTheme.typography.bodySmall,
                            color = AmberPending
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onConfirm(tx.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = TealPrimary)
                            ) {
                                Text("Confirm")
                            }
                            OutlinedButton(onClick = { onOpenPicker(tx.id) }) {
                                Text("Other Category")
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Bank Accounts",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = SlateInk
            )
        }

        if (accounts.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, BorderLight),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = "No bank SMS detected yet. Tap \"Scan Inbox\" above to import existing bank SMS messages or send a test SMS in the Parser tab.",
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateMuted
                    )
                }
            }
        } else {
            items(accounts, key = { it.accountKey }) { acc ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, BorderLight),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(acc.bankName, fontWeight = FontWeight.SemiBold, color = SlateInk)
                            Text(
                                text = "${if (acc.isCreditCard) "Credit Card" else "Bank Account"} · ••${acc.accountLast4}",
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateMuted
                            )
                        }
                        Text(
                            text = formatCurrencyPlain(acc.balance, acc.currency),
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = SlateInk
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LedgerTab(
    transactions: List<TransactionEntity>,
    onOpenPicker: (Long) -> Unit
) {
    val dateFormat = remember { SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()) }

    if (transactions.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "No parsed bank transactions yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = SlateMuted
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(transactions, key = { it.id }) { tx ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenPicker(tx.id) },
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, BorderLight),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(tx.merchant, fontWeight = FontWeight.SemiBold, color = SlateInk)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${tx.category} · ${tx.bankName} ••${tx.accountLast4} · ${tx.rail}",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateMuted
                        )
                        Text(
                            text = dateFormat.format(Date(tx.timestampMillis)),
                            style = MaterialTheme.typography.labelSmall,
                            color = SlateMuted
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = NotificationHelper.formatAmount(tx.amount, tx.currency, tx.type == "CREDIT"),
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                            color = if (tx.type == "CREDIT") EmeraldCredit else SlateInk
                        )
                        if (tx.balanceAfter != null) {
                            Text(
                                text = "Bal ${formatCurrencyPlain(tx.balanceAfter, tx.currency)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = SlateMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TestParserTab(onIngest: (String, String) -> Unit) {
    var sender by remember { mutableStateOf("VM-HDFCBK") }
    var body by remember {
        mutableStateOf("Dear UPI user A/C X4821 debited by 450.0 on date 05Dec26 trf to SWIGGY Refno 434012345678. Avl Bal Rs. 42,550.00")
    }
    val preview = remember(sender, body) { BankSmsParser.parse(body, sender) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Test Any Bank SMS Offline",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = SlateInk
        )

        OutlinedTextField(
            value = sender,
            onValueChange = { sender = it },
            label = { Text("Sender ID") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = body,
            onValueChange = { body = it },
            label = { Text("Paste Bank SMS Body") },
            minLines = 4,
            modifier = Modifier.fillMaxWidth()
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = BorderStroke(1.dp, BorderLight),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (preview == null) {
                    Text(
                        text = "No transaction detected in this message.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AmberPending
                    )
                } else {
                    Text(
                        text = "Detected: ${NotificationHelper.formatAmount(preview.amount, preview.currency, preview.type == "CREDIT")}",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = SlateInk
                    )
                    Text(
                        text = "${preview.bankName} ••${preview.accountLast4} · ${preview.merchant} · ${preview.category}",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateMuted
                    )
                    if (preview.availableBalance != null) {
                        Text(
                            text = "Available Balance: ${formatCurrencyPlain(preview.availableBalance, preview.currency)}",
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = TealPrimary
                        )
                    }
                }
            }
        }

        Button(
            onClick = { onIngest(sender, body) },
            enabled = preview != null,
            colors = ButtonDefaults.buttonColors(containerColor = TealPrimary),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Save & Show Notification Alert")
        }
    }
}

private fun formatCurrencyPlain(amount: Double, currency: String): String {
    val locale = if (currency == "USD") Locale.US else Locale("en", "IN")
    val symbol = if (currency == "USD") "$" else "₹"
    val formatter = NumberFormat.getNumberInstance(locale).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }
    return if (amount < 0) "-$symbol${formatter.format(-amount)}" else "$symbol${formatter.format(amount)}"
}
