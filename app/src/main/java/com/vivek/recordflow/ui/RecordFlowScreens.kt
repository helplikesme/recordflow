package com.vivek.recordflow.ui

import android.Manifest
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.vivek.recordflow.data.local.BankAccountEntity
import com.vivek.recordflow.data.local.BankTransactionEntity
import com.vivek.recordflow.data.local.BillRecordEntity
import com.vivek.recordflow.data.local.CreditCardEntity
import com.vivek.recordflow.data.local.RecordCategory
import org.json.JSONObject
import java.io.File
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LockScreen(onUnlockClick: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Rounded.Lock,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(64.dp)
        )
        Spacer(Modifier.height(16.dp))
        Text("RecordFlow Vault", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(
            "100% Offline Financial & Document Vault",
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onUnlockClick) {
            Icon(Icons.Rounded.Fingerprint, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Unlock Vault")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordFlowApp(viewModel: RecordFlowViewModel) {
    val state by viewModel.uiState.collectAsState()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showAddBillDialog by remember { mutableStateOf(false) }
    var showAddBankDialog by remember { mutableStateOf(false) }
    var showAddCardDialog by remember { mutableStateOf(false) }
    var recordPendingDelete by remember { mutableStateOf<BillRecordEntity?>(null) }
    var bankForImport by remember { mutableStateOf<BankAccountEntity?>(null) }
    var cardForSpend by remember { mutableStateOf<CreditCardEntity?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) viewModel.exportBackup(uri)
    }

    val statementLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        val targetBank = bankForImport
        bankForImport = null
        if (uri != null && targetBank != null) {
            viewModel.importStatementForBank(targetBank, uri)
        }
    }

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearStatusMessage()
    }

    if (showAddBillDialog) {
        AddBillDialog(
            state = state,
            onScanImage = viewModel::scanBillImage,
            onScanPdf = viewModel::scanBillPdf,
            onDismiss = {
                viewModel.clearPendingScan()
                showAddBillDialog = false
            },
            onSave = { title, merchant, billedTo, cat, amt, dateMs, warrantyMonths, source, customFields, notes ->
                viewModel.saveRecord(title, merchant, billedTo, cat, amt, dateMs, warrantyMonths, source, customFields, notes)
                showAddBillDialog = false
            }
        )
    }

    if (showAddBankDialog) {
        AddBankDialog(
            onDismiss = { showAddBankDialog = false },
            onSave = { name, last4, type, bal ->
                viewModel.addBankAccount(name, last4, type, bal)
                showAddBankDialog = false
            }
        )
    }

    if (showAddCardDialog) {
        AddCardDialog(
            state = state,
            onScanCard = viewModel::scanCreditCardImage,
            onDismiss = {
                viewModel.clearPendingCardScan()
                showAddCardDialog = false
            },
            onSave = { name, bank, last4, limit, spend, billDay, dueDay ->
                viewModel.addCreditCard(name, bank, last4, limit, spend, billDay, dueDay)
                showAddCardDialog = false
            }
        )
    }

    recordPendingDelete?.let { rec ->
        AlertDialog(
            onDismissRequest = { recordPendingDelete = null },
            icon = { Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Delete this record?") },
            text = { Text("Warning: '${rec.title}' and its attached bill file will be permanently deleted.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteRecord(rec)
                        recordPendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { recordPendingDelete = null }) { Text("Cancel") }
            }
        )
    }

    cardForSpend?.let { card ->
        AddCardSpendDialog(
            card = card,
            onDismiss = { cardForSpend = null },
            onConfirm = { amt ->
                viewModel.addCardSpend(card, amt)
                cardForSpend = null
            }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = when (selectedTab) {
                            0 -> "RecordFlow"
                            1 -> "Bills & Docs"
                            2 -> "Bank Accounts"
                            else -> "Credit Cards"
                        },
                        fontWeight = FontWeight.Bold
                    )
                },
                actions = {
                    IconButton(onClick = {
                        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                        exportLauncher.launch("RecordFlow_Backup_$stamp.zip")
                    }) {
                        Icon(Icons.Rounded.Backup, contentDescription = "Export Backup ZIP")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    when (selectedTab) {
                        0, 1 -> showAddBillDialog = true
                        2 -> showAddBankDialog = true
                        else -> showAddCardDialog = true
                    }
                }
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add")
            }
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Rounded.Dashboard, contentDescription = null) },
                    label = { Text("Overview") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Rounded.ReceiptLong, contentDescription = null) },
                    label = { Text("Bills") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Rounded.AccountBalance, contentDescription = null) },
                    label = { Text("Banks") }
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Rounded.CreditCard, contentDescription = null) },
                    label = { Text("Cards") }
                )
            }
        }
    ) { innerPadding ->
        when (selectedTab) {
            0 -> OverviewTab(
                modifier = Modifier.padding(innerPadding),
                state = state,
                onScanBill = { showAddBillDialog = true },
                onExportBackup = {
                    val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                    exportLauncher.launch("RecordFlow_Backup_$stamp.zip")
                }
            )
            1 -> BillsTab(
                modifier = Modifier.padding(innerPadding),
                records = state.records,
                onDelete = { recordPendingDelete = it }
            )
            2 -> BanksTab(
                modifier = Modifier.padding(innerPadding),
                accounts = state.bankAccounts,
                transactions = state.recentTransactions,
                onImportStatement = { bank ->
                    bankForImport = bank
                    statementLauncher.launch(arrayOf("application/pdf", "text/csv", "text/comma-separated-values", "text/plain", "*/*"))
                },
                onDeleteBank = viewModel::deleteBankAccount
            )
            else -> CardsTab(
                modifier = Modifier.padding(innerPadding),
                cards = state.creditCards,
                onAddSpend = { cardForSpend = it },
                onDeleteCard = viewModel::deleteCreditCard
            )
        }
    }
}

@Composable
private fun OverviewTab(
    modifier: Modifier = Modifier,
    state: RecordFlowUiState,
    onScanBill: () -> Unit,
    onExportBackup: () -> Unit
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text("Total Bank Balance", style = MaterialTheme.typography.labelLarge)
                    Text(
                        formatInr(state.totalBankBalanceInr),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "${state.bankAccounts.size} Bank Accounts • ${state.creditCards.size} Credit Cards • 100% Offline",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Card(modifier = Modifier.weight(1f), shape = RoundedCornerShape(16.dp)) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("This Month Bills", style = MaterialTheme.typography.labelMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(formatInr(state.monthlyBillsTotalInr), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("${state.records.size} total saved", style = MaterialTheme.typography.bodySmall)
                    }
                }
                Card(modifier = Modifier.weight(1f), shape = RoundedCornerShape(16.dp)) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Card Spend", style = MaterialTheme.typography.labelMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(formatInr(state.totalCardSpendInr), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("Limit ${formatInr(state.totalCardLimitInr)}", style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = onScanBill, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.DocumentScanner, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Scan Bill / PDF")
                }
                OutlinedButton(onClick = onExportBackup, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Backup, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Backup ZIP")
                }
            }
        }

        if (state.expiringSoonRecords.isNotEmpty()) {
            item {
                Text("Expiring in Next 30 Days", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            items(state.expiringSoonRecords, key = { "exp_${it.id}" }) { rec ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                ) {
                    Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rec.title, fontWeight = FontWeight.SemiBold)
                            Text("${rec.merchant} • Expires ${formatDate(rec.expiryDateMillis ?: 0L)}", style = MaterialTheme.typography.bodySmall)
                        }
                        Text(formatInr(rec.amountInr), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun BillsTab(
    modifier: Modifier = Modifier,
    records: List<BillRecordEntity>,
    onDelete: (BillRecordEntity) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var selectedCat by remember { mutableStateOf<RecordCategory?>(null) }

    val filtered = remember(records, query, selectedCat) {
        records.filter { rec ->
            val matchesCat = selectedCat == null || rec.category == selectedCat
            val matchesQuery = query.isBlank() ||
                rec.title.contains(query, ignoreCase = true) ||
                rec.merchant.contains(query, ignoreCase = true) ||
                rec.billedTo.contains(query, ignoreCase = true) ||
                rec.customFieldsJson.contains(query, ignoreCase = true) ||
                rec.notes.contains(query, ignoreCase = true)
            matchesCat && matchesQuery
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Search bills, customer name, invoice no...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedCat == null,
                    onClick = { selectedCat = null },
                    label = { Text("All") }
                )
                RecordCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCat == cat,
                        onClick = { selectedCat = cat },
                        label = { Text(cat.label) }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                Text("No records yet. Tap + to scan a bill photo or PDF.", style = MaterialTheme.typography.bodyMedium)
            }
        }

        items(filtered, key = { it.id }) { rec ->
            val extraFields = remember(rec.customFieldsJson) { parseCustomFields(rec.customFieldsJson) }
            Card(shape = RoundedCornerShape(14.dp)) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rec.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("From: ${rec.merchant} • ${rec.category.label}", style = MaterialTheme.typography.bodySmall)
                            if (rec.billedTo.isNotBlank()) {
                                Text("Billed To: ${rec.billedTo}", style = MaterialTheme.typography.bodySmall)
                            }
                            Text("${formatDate(rec.recordDateMillis)} • ${rec.paymentSource}", style = MaterialTheme.typography.labelSmall)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(formatInr(rec.amountInr), fontWeight = FontWeight.Bold)
                            IconButton(onClick = { onDelete(rec) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                    if (extraFields.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        extraFields.forEach { (k, v) ->
                            Text("$k: $v", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BanksTab(
    modifier: Modifier = Modifier,
    accounts: List<BankAccountEntity>,
    transactions: List<BankTransactionEntity>,
    onImportStatement: (BankAccountEntity) -> Unit,
    onDeleteBank: (BankAccountEntity) -> Unit
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Your Bank Accounts", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        if (accounts.isEmpty()) {
            item {
                Text("Tap + to add your bank account (HDFC, SBI, ICICI, etc.) and import its PDF or CSV statement.", style = MaterialTheme.typography.bodySmall)
            }
        }
        items(accounts, key = { it.id }) { acc ->
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("${acc.bankName} (••${acc.lastFourDigits})", fontWeight = FontWeight.Bold)
                            Text(acc.accountType, style = MaterialTheme.typography.bodySmall)
                        }
                        Text(formatInr(acc.balanceInr), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onImportStatement(acc) }) {
                            Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Import PDF / CSV")
                        }
                        TextButton(onClick = { onDeleteBank(acc) }) {
                            Text("Remove", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }

        if (transactions.isNotEmpty()) {
            item {
                Spacer(Modifier.height(6.dp))
                Text("Recent Imported Transactions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            items(transactions.take(25), key = { "tx_${it.id}" }) { tx ->
                Card(shape = RoundedCornerShape(12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tx.description, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                            Text(formatDate(tx.dateMillis), style = MaterialTheme.typography.labelSmall)
                        }
                        Text(
                            text = (if (tx.isCredit) "+" else "-") + formatInr(tx.amountInr),
                            fontWeight = FontWeight.Bold,
                            color = if (tx.isCredit) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CardsTab(
    modifier: Modifier = Modifier,
    cards: List<CreditCardEntity>,
    onAddSpend: (CreditCardEntity) -> Unit,
    onDeleteCard: (CreditCardEntity) -> Unit
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Credit Cards & Due Dates", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        if (cards.isEmpty()) {
            item {
                Text("Tap + to scan your credit card or add it manually.", style = MaterialTheme.typography.bodySmall)
            }
        }
        items(cards, key = { it.id }) { card ->
            val ratio = if (card.creditLimitInr > 0) (card.currentSpendInr / card.creditLimitInr).toFloat().coerceIn(0f, 1f) else 0f
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("${card.cardName} (••${card.lastFourDigits})", fontWeight = FontWeight.Bold)
                            Text("${card.issuerBank} • Bill Day ${card.billingDay} • Due Day ${card.dueDay}", style = MaterialTheme.typography.bodySmall)
                        }
                        Text(formatInr(card.currentSpendInr), fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(progress = { ratio }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(4.dp))
                    Text("Limit: ${formatInr(card.creditLimitInr)} (${(ratio * 100).toInt()}% used)", style = MaterialTheme.typography.labelSmall)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onAddSpend(card) }) { Text("Log Spend") }
                        TextButton(onClick = { onDeleteCard(card) }) {
                            Text("Remove", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddBillDialog(
    state: RecordFlowUiState,
    onScanImage: (Uri) -> Unit,
    onScanPdf: (Uri) -> Unit,
    onDismiss: () -> Unit,
    onSave: (String, String, String, RecordCategory, Double, Long, Int?, String, Map<String, String>, String) -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var merchant by remember { mutableStateOf("") }
    var billedTo by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var warrantyMonths by remember { mutableStateOf("") }
    var paymentSource by remember { mutableStateOf("Cash / UPI") }
    var notes by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(RecordCategory.BILLS_WARRANTY) }
    var tempCameraUri by remember { mutableStateOf<Uri?>(null) }

    val dynamicFields = remember { mutableStateListOf<Pair<String, String>>() }
    var newFieldKey by remember { mutableStateOf("") }
    var newFieldValue by remember { mutableStateOf("") }

    LaunchedEffect(state.lastOcrResult) {
        val ocr = state.lastOcrResult ?: return@LaunchedEffect
        if (!ocr.suggestedMerchant.isNullOrBlank()) {
            merchant = ocr.suggestedMerchant
            if (title.isBlank()) title = ocr.suggestedMerchant
        }
        if (!ocr.suggestedBilledTo.isNullOrBlank()) {
            billedTo = ocr.suggestedBilledTo
        }
        if (ocr.suggestedAmountInr != null) {
            amount = ocr.suggestedAmountInr.toString()
        }
        if (ocr.extractedFields.isNotEmpty()) {
            dynamicFields.clear()
            ocr.extractedFields.forEach { (k, v) -> dynamicFields.add(k to v) }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onScanImage(uri)
    }

    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onScanPdf(uri)
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = tempCameraUri
        if (ok && uri != null) onScanImage(uri)
    }

    val cameraPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val uri = createTempScanUri(context)
            tempCameraUri = uri
            cameraLauncher.launch(uri)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Offline Bill / PDF") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = { cameraPermLauncher.launch(Manifest.permission.CAMERA) },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Camera", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { galleryLauncher.launch("image/*") },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Gallery", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { pdfLauncher.launch(arrayOf("application/pdf")) },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("PDF", maxLines = 1)
                    }
                }
                if (state.isScanningOcr) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title (e.g. AC Bill)") }, singleLine = true)
                OutlinedTextField(value = merchant, onValueChange = { merchant = it }, label = { Text("From / Sender / Shop") }, singleLine = true)
                OutlinedTextField(value = billedTo, onValueChange = { billedTo = it }, label = { Text("Billed To (Customer Name)") }, singleLine = true)
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("Amount (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RecordCategory.entries.forEach { cat ->
                        FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat.label) })
                    }
                }

                // Flexible Bill-Specific Fields
                Text("Flexible Fields (Auto + Custom)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                dynamicFields.forEachIndexed { idx, (k, v) ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("$k: $v", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                        IconButton(onClick = { dynamicFields.removeAt(idx) }, modifier = Modifier.size(24.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Remove", modifier = Modifier.size(16.dp))
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newFieldKey,
                        onValueChange = { newFieldKey = it },
                        label = { Text("Field") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = newFieldValue,
                        onValueChange = { newFieldValue = it },
                        label = { Text("Value") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    IconButton(onClick = {
                        if (newFieldKey.isNotBlank() && newFieldValue.isNotBlank()) {
                            dynamicFields.add(newFieldKey.trim() to newFieldValue.trim())
                            newFieldKey = ""
                            newFieldValue = ""
                        }
                    }) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add Field")
                    }
                }

                OutlinedTextField(
                    value = warrantyMonths,
                    onValueChange = { warrantyMonths = it },
                    label = { Text("Warranty / Expiry (months, optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                OutlinedTextField(value = paymentSource, onValueChange = { paymentSource = it }, label = { Text("Paid via (Cash / Card / Bank)") }, singleLine = true)
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes (optional)") })
            }
        },
        confirmButton = {
            Button(onClick = {
                val amt = amount.toDoubleOrNull() ?: 0.0
                val dateMs = state.lastOcrResult?.suggestedDateMillis ?: System.currentTimeMillis()
                onSave(
                    title,
                    merchant,
                    billedTo,
                    category,
                    amt,
                    dateMs,
                    warrantyMonths.toIntOrNull(),
                    paymentSource,
                    dynamicFields.toMap(),
                    notes
                )
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AddBankDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, Double) -> Unit
) {
    var bankName by remember { mutableStateOf("") }
    var lastFour by remember { mutableStateOf("") }
    var accountType by remember { mutableStateOf("Savings") }
    var balance by remember { mutableStateOf("") }
    val quickBanks = listOf("HDFC", "SBI", "ICICI", "Axis", "Canara", "Kotak")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Bank Account") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    quickBanks.forEach { bank ->
                        FilterChip(selected = bankName == bank, onClick = { bankName = bank }, label = { Text(bank) })
                    }
                }
                OutlinedTextField(value = bankName, onValueChange = { bankName = it }, label = { Text("Bank Name") }, singleLine = true)
                OutlinedTextField(
                    value = lastFour,
                    onValueChange = { if (it.length <= 4) lastFour = it },
                    label = { Text("Last 4 Digits") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                OutlinedTextField(value = accountType, onValueChange = { accountType = it }, label = { Text("Type (Savings / Current)") }, singleLine = true)
                OutlinedTextField(
                    value = balance,
                    onValueChange = { balance = it },
                    label = { Text("Opening Balance (₹, optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                enabled = bankName.isNotBlank(),
                onClick = { onSave(bankName, lastFour.ifBlank { "0000" }, accountType, balance.toDoubleOrNull() ?: 0.0) }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AddCardDialog(
    state: RecordFlowUiState,
    onScanCard: (Uri) -> Unit,
    onDismiss: () -> Unit,
    onSave: (String, String, String, Double, Double, Int, Int) -> Unit
) {
    val context = LocalContext.current
    var cardName by remember { mutableStateOf("") }
    var issuer by remember { mutableStateOf("") }
    var lastFour by remember { mutableStateOf("") }
    var limit by remember { mutableStateOf("") }
    var spend by remember { mutableStateOf("") }
    var billDay by remember { mutableStateOf("1") }
    var dueDay by remember { mutableStateOf("20") }
    var tempCameraUri by remember { mutableStateOf<Uri?>(null) }

    LaunchedEffect(state.lastCardOcrResult) {
        val cardOcr = state.lastCardOcrResult ?: return@LaunchedEffect
        if (!cardOcr.lastFourDigits.isNullOrBlank()) lastFour = cardOcr.lastFourDigits
        if (!cardOcr.suggestedIssuer.isNullOrBlank() && issuer.isBlank()) issuer = cardOcr.suggestedIssuer
        if (!cardOcr.suggestedCardName.isNullOrBlank() && cardName.isBlank()) cardName = cardOcr.suggestedCardName
    }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onScanCard(uri)
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = tempCameraUri
        if (ok && uri != null) onScanCard(uri)
    }

    val cameraPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val uri = createTempScanUri(context)
            tempCameraUri = uri
            cameraLauncher.launch(uri)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add / Scan Credit Card") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { cameraPermLauncher.launch(Manifest.permission.CAMERA) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Scan Card")
                    }
                    OutlinedButton(
                        onClick = { galleryLauncher.launch("image/*") },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Gallery")
                    }
                }
                if (state.isScanningOcr) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                OutlinedTextField(value = cardName, onValueChange = { cardName = it }, label = { Text("Card Name (e.g. HDFC Visa)") }, singleLine = true)
                OutlinedTextField(value = issuer, onValueChange = { issuer = it }, label = { Text("Bank (e.g. HDFC)") }, singleLine = true)
                OutlinedTextField(
                    value = lastFour,
                    onValueChange = { if (it.length <= 4) lastFour = it },
                    label = { Text("Last 4 Digits") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                OutlinedTextField(
                    value = limit,
                    onValueChange = { limit = it },
                    label = { Text("Credit Limit (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                OutlinedTextField(
                    value = spend,
                    onValueChange = { spend = it },
                    label = { Text("Current Spend (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = billDay,
                        onValueChange = { billDay = it },
                        label = { Text("Bill Day") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = dueDay,
                        onValueChange = { dueDay = it },
                        label = { Text("Due Day") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = cardName.isNotBlank(),
                onClick = {
                    onSave(
                        cardName,
                        issuer.ifBlank { "Bank" },
                        lastFour.ifBlank { "0000" },
                        limit.toDoubleOrNull() ?: 100000.0,
                        spend.toDoubleOrNull() ?: 0.0,
                        billDay.toIntOrNull() ?: 1,
                        dueDay.toIntOrNull() ?: 20
                    )
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AddCardSpendDialog(
    card: CreditCardEntity,
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit
) {
    var amount by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log Spend: ${card.cardName}") },
        text = {
            OutlinedTextField(
                value = amount,
                onValueChange = { amount = it },
                label = { Text("Amount (₹) — use negative to record payment") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true
            )
        },
        confirmButton = {
            Button(onClick = { onConfirm(amount.toDoubleOrNull() ?: 0.0) }) { Text("Update") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

private fun parseCustomFields(json: String): Map<String, String> {
    if (json.isBlank() || json == "{}") return emptyMap()
    return runCatching {
        val obj = JSONObject(json)
        val map = linkedMapOf<String, String>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            map[k] = obj.optString(k)
        }
        map
    }.getOrDefault(emptyMap())
}

private fun createTempScanUri(context: Context): Uri {
    val dir = File(context.cacheDir, "scans").apply { mkdirs() }
    val file = File(dir, "scan_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

private fun formatInr(amount: Double): String {
    val fmt = NumberFormat.getCurrencyInstance(Locale("en", "IN"))
    fmt.maximumFractionDigits = 0
    return fmt.format(amount)
}

private fun formatDate(millis: Long): String {
    if (millis <= 0L) return ""
    return SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date(millis))
}
