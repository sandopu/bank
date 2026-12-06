package com.bankflow.app.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bankflow.app.data.BankFlowDatabase
import com.bankflow.app.data.MerchantRuleEntity
import com.bankflow.app.data.TransactionEntity
import com.bankflow.app.notification.NotificationHelper
import com.bankflow.app.sms.BankSmsParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class QuickCategoryPickerActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val txId = intent.getLongExtra(NotificationHelper.EXTRA_TX_ID, -1L)
        if (txId <= 0L) {
            finish()
            return
        }

        setContent {
            MaterialTheme {
                QuickCategoryPickerDialog(
                    txId = txId,
                    onDone = { finish() }
                )
            }
        }
    }

    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    private fun QuickCategoryPickerDialog(txId: Long, onDone: () -> Unit) {
        val dao = remember { BankFlowDatabase.getInstance(applicationContext).dao() }
        val scope = rememberCoroutineScope()

        var tx by remember { mutableStateOf<TransactionEntity?>(null) }
        var selectedCategory by remember { mutableStateOf("Uncategorized") }
        var saveRule by remember { mutableStateOf(true) }

        LaunchedEffect(txId) {
            val loaded = withContext(Dispatchers.IO) { dao.getTransactionById(txId) }
            if (loaded == null) {
                onDone()
            } else {
                tx = loaded
                selectedCategory = loaded.category
            }
        }

        val currentTx = tx ?: return

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = Color.White
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "Pick Category",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF0F172A)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${currentTx.merchant} · ${NotificationHelper.formatAmount(currentTx.amount, currentTx.currency, currentTx.type == "CREDIT")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF475569)
                )

                Spacer(modifier = Modifier.height(14.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BankSmsParser.ALL_CATEGORIES.forEach { category ->
                        FilterChip(
                            selected = selectedCategory == category,
                            onClick = { selectedCategory = category },
                            label = { Text(category) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = saveRule,
                        onCheckedChange = { saveRule = it }
                    )
                    Text(
                        text = "Always categorize \"${currentTx.merchant}\" as $selectedCategory",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF334155)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDone) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            scope.launch(Dispatchers.IO) {
                                dao.updateCategoryAndConfirm(currentTx.id, selectedCategory)
                                if (saveRule && currentTx.merchant.length >= 2) {
                                    dao.upsertRule(
                                        MerchantRuleEntity(
                                            patternLower = currentTx.merchant.lowercase(Locale.ROOT),
                                            displayPattern = currentTx.merchant,
                                            category = selectedCategory
                                        )
                                    )
                                }
                                NotificationHelper.cancelNotification(applicationContext, currentTx.id)
                                withContext(Dispatchers.Main) { onDone() }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F766E))
                    ) {
                        Text("Save & Confirm")
                    }
                }
            }
        }
    }
}
