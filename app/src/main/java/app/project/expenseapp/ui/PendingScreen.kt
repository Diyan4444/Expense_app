/*
 * Copyright 2026 Diyan Shah
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package app.project.expenseapp.ui

import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.project.expenseapp.data.Categories
import app.project.expenseapp.data.CommitmentEntity
import app.project.expenseapp.data.Frequency
import app.project.expenseapp.data.PayMethod
import app.project.expenseapp.data.TxnType
import app.project.expenseapp.family.FamilyPermissions
import app.project.expenseapp.family.FamilyState
import app.project.expenseapp.ui.theme.Palette
import app.project.expenseapp.util.Money
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.ui.platform.LocalLocale

/**
 * Two kinds of "pending":
 *  - Needs details: payments already made (from SMS) that still need a category.
 *  - Bills & EMIs: payments still to be made (rent, EMIs, insurance, subscriptions).
 */
@Composable
fun PendingScreen(vm: MainViewModel, onOpen: (Long) -> Unit) {
    val tab by vm.pendingTab.collectAsStateWithLifecycle()
    val list by vm.pendingTransactions.collectAsStateWithLifecycle()
    val bills by vm.commitments.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<CommitmentEntity?>(null) }
    var adding by remember { mutableStateOf(false) }
    var paying by remember { mutableStateOf<CommitmentEntity?>(null) }
    val family by vm.family.collectAsStateWithLifecycle()
    val role = (family as? FamilyState.Active)?.me?.role
    val canManage = role == null || FamilyPermissions.canManageBills(role)
    val canDelete = role == null || FamilyPermissions.canDeleteBill(role)
    val toPay = bills.filter { it.type == TxnType.DEBIT }
    val incoming = bills.filter { it.type == TxnType.CREDIT }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 120.dp)) {
        item { ScreenTitle("Pending") }
        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(4.dp),
            ) {
                SegmentButton("Needs details", list.size, tab == 0, Modifier.weight(1f)) { vm.pendingTab.value = 0 }
                SegmentButton("Bills & income", bills.size, tab == 1, Modifier.weight(1f)) { vm.pendingTab.value = 1 }
            }
        }

        if (tab == 0) {
            if (list.isEmpty()) {
                item {
                    EmptyState(
                        Icons.Rounded.CheckCircle,
                        "All caught up",
                        "When a UPI, card or bank payment is logged from SMS, it waits here until you choose a category.",
                    )
                }
            } else {
                item {
                    Text(
                        "Payments already made, logged from bank SMS. Tap one to choose its category.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                    )
                }
                items(list, key = { it.id }) { txn -> TransactionCard(txn) { onOpen(txn.id) } }
            }
        } else {
            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Bills and EMIs still to pay, and income still to arrive. Reminders come the day before.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    if (canManage) IconPill(Icons.Rounded.Add, "Add", true, Palette.Tangerine) { adding = true }
                }
            }
            if (bills.isEmpty()) {
                item {
                    EmptyState(
                        Icons.Rounded.ReceiptLong,
                        "Nothing scheduled yet",
                        "Add rent, EMIs, insurance or subscriptions, and regular income like salary or pocket money.",
                    )
                }
            }
            if (toPay.isNotEmpty()) {
                item { SectionHeader("To pay") }
                items(toPay, key = { "c" + it.id }) { bill ->
                    BillRow(bill, onClick = { if (canManage) editing = bill }) {
                        if (canManage) BillAction("Mark paid") { paying = bill }
                    }
                }
                item {
                    val monthly = toPay.sumOf { monthlyEquivalent(it) }
                    Text(
                        "About ${Money.format(monthly)} a month in fixed payments",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                    )
                }
            }
            if (incoming.isNotEmpty()) {
                item { SectionHeader("Expected income") }
                items(incoming, key = { "i" + it.id }) { bill ->
                    BillRow(bill, onClick = { if (canManage) editing = bill }) {
                        if (canManage) BillAction("Mark received") { paying = bill }
                    }
                }
                item {
                    Text(
                        "About ${Money.format(incoming.sumOf { monthlyEquivalent(it) })} a month expected",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }

    if (adding || editing != null) {
        BillSheet(
            existing = editing,
            onDismiss = { adding = false; editing = null },
            onSave = { vm.saveCommitment(it); adding = false; editing = null },
            onDelete = if (canDelete) ({ c: CommitmentEntity -> vm.deleteCommitment(c); editing = null }) else null,
        )
    }

    paying?.let { bill ->
        AlertDialog(
            onDismissRequest = { paying = null },
            title = { Text(if (bill.type == TxnType.DEBIT) "Mark ${bill.title} as paid?" else "Mark ${bill.title} as received?") },
            text = {
                Text(
                    "Logs ${Money.format(bill.amountPaise)} " + (if (bill.type == TxnType.DEBIT) "as an expense" else "as income") +
                        " today and moves the next date to " +
                        SimpleDateFormat("d MMM", LocalLocale.current.platformLocale).format(Date(Frequency.next(bill.nextDue, bill.frequency))) +
                        ". If the bank SMS for it already arrived, that entry is used instead, so nothing is counted twice.",
                )
            },
            confirmButton = {
                TextButton(onClick = { vm.markPaid(bill); paying = null }) {
                    Text(if (bill.type == TxnType.DEBIT) "Mark paid" else "Mark received")
                }
            },
            dismissButton = { TextButton(onClick = { paying = null }) { Text("Cancel") } },
        )
    }
}

private fun monthlyEquivalent(c: CommitmentEntity): Long = when (c.frequency) {
    Frequency.WEEKLY -> c.amountPaise * 52 / 12
    Frequency.QUARTERLY -> c.amountPaise / 3
    Frequency.YEARLY -> c.amountPaise / 12
    else -> c.amountPaise
}

@Composable
private fun BillAction(label: String, onClick: () -> Unit) {
    Text(
        label,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold,
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier.clip(CircleShape).clickable(onClick = onClick).padding(horizontal = 6.dp, vertical = 4.dp),
    )
}

@Composable
private fun SegmentButton(label: String, count: Int, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .heightIn(min = 44.dp)
            .clip(CircleShape)
            .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            if (count > 0) "$label ($count)" else label,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

/** Bottom sheet to add or edit a bill / EMI / subscription. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BillSheet(
    existing: CommitmentEntity?,
    onDismiss: () -> Unit,
    onSave: (CommitmentEntity) -> Unit,
    onDelete: ((CommitmentEntity) -> Unit)?,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var amount by remember { mutableStateOf(existing?.let { Money.toPlainRupees(it.amountPaise) } ?: "") }
    var type by remember { mutableStateOf(existing?.type ?: TxnType.DEBIT) }
    var category by remember { mutableStateOf(existing?.category ?: "Bills & Utilities") }
    var frequency by remember { mutableStateOf(existing?.frequency ?: Frequency.MONTHLY) }
    var method by remember { mutableStateOf(existing?.method ?: PayMethod.UPI) }
    var nextDue by remember { mutableLongStateOf(existing?.nextDue ?: System.currentTimeMillis()) }
    var remaining by remember { mutableStateOf(existing?.remainingCount?.toString() ?: "") }
    var lender by remember { mutableStateOf(existing?.lender ?: "") }
    var subscription by remember { mutableStateOf(existing?.subscription ?: false) }
    var error by remember { mutableStateOf<String?>(null) }
    var showDate by remember { mutableStateOf(false) }

    val billCategories = if (type == TxnType.DEBIT) {
        listOf("Bills & Utilities", "Rent", "EMI & Loans", "Insurance", "Education", "Entertainment", "Health", Categories.OTHER_EXPENSE)
    } else {
        listOf("Salary", "Pocket money", "Rent received", "Interest", "Business", "Freelance", Categories.OTHER_INCOME)
    }
    val fieldColors = OutlinedTextFieldDefaults.colors(
        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
    )

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(
            Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(if (existing == null) "New recurring item" else "Edit", style = MaterialTheme.typography.titleLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconPill(null, "Bill / EMI to pay", type == TxnType.DEBIT, Palette.Coral) {
                    if (type != TxnType.DEBIT) { type = TxnType.DEBIT; category = "Bills & Utilities" }
                }
                IconPill(null, "Income to receive", type == TxnType.CREDIT, Palette.Mint) {
                    if (type != TxnType.CREDIT) { type = TxnType.CREDIT; category = "Salary" }
                }
            }
            OutlinedTextField(
                value = title, onValueChange = { title = it; error = null },
                label = { Text(if (type == TxnType.DEBIT) "Name, e.g. Car EMI, Electricity, Netflix" else "Name, e.g. Salary, Pension, Pocket money") },
                singleLine = true, shape = MaterialTheme.shapes.medium, colors = fieldColors, modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = amount, onValueChange = { amount = it.filter { c -> c.isDigit() || c == '.' || c == ',' }; error = null },
                label = { Text("Amount (₹)") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = MaterialTheme.shapes.medium, colors = fieldColors, modifier = Modifier.fillMaxWidth(),
            )
            Text("Category", style = MaterialTheme.typography.titleSmall)
            CategoryGrid(billCategories, selected = category) {
                category = it
                if (existing == null && it == "Entertainment") subscription = true
            }

            if (type == TxnType.DEBIT) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Subscription", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Netflix, Spotify, apps... Every 2 weeks you get one reminder listing what's still running, so nothing renews unnoticed.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = subscription, onCheckedChange = { subscription = it })
                }
            }

            Text("How often", style = MaterialTheme.typography.titleSmall)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Frequency.ALL.forEach { f -> IconPill(Icons.Rounded.Repeat, Frequency.label(f), frequency == f, Palette.Tangerine) { frequency = f } }
            }

            Text("Next due", style = MaterialTheme.typography.titleSmall)
            IconPill(Icons.Rounded.Event, SimpleDateFormat("EEE, d MMM yyyy", LocalLocale.current.platformLocale).format(Date(nextDue)), false, Palette.Tangerine) {
                showDate = true
            }

            Text("Payment method", style = MaterialTheme.typography.titleSmall)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PayMethod.ALL.forEach { m ->
                    IconPill(CategoryStyle.methodIcon(m), CategoryStyle.methodLabel(m), method == m, Palette.Tangerine) { method = m }
                }
            }

            OutlinedTextField(
                value = lender, onValueChange = { lender = it },
                label = { Text(if (type == TxnType.DEBIT) "Lender / company (optional)" else "From, e.g. employer (optional)") }, singleLine = true,
                shape = MaterialTheme.shapes.medium, colors = fieldColors, modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = remaining, onValueChange = { remaining = it.filter { c -> c.isDigit() } },
                label = { Text("Payments left, e.g. EMIs (optional)") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                supportingText = { Text("Leave empty if it doesn't end, like rent or electricity.") },
                shape = MaterialTheme.shapes.medium, colors = fieldColors, modifier = Modifier.fillMaxWidth(),
            )

            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

            GradientButton("Save", onClick = {
                val paise = Money.parseToPaise(amount)
                when {
                    title.isBlank() -> error = "Give it a name."
                    paise == null -> error = "Enter an amount like 1500."
                    else -> onSave(
                        (existing ?: CommitmentEntity(userId = "", title = "", category = "", amountPaise = 0, method = "", frequency = "", nextDue = 0))
                            .copy(
                                title = title.trim(),
                                amountPaise = paise,
                                category = category,
                                type = type,
                                frequency = frequency,
                                method = method,
                                nextDue = nextDue,
                                remainingCount = remaining.toIntOrNull()?.takeIf { it > 0 },
                                lender = lender.trim().ifEmpty { null },
                                subscription = subscription && type == TxnType.DEBIT,
                            ),
                    )
                }
            })
            if (existing != null && onDelete != null) {
                TextButton(onClick = { onDelete(existing) }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showDate) {
        val state = rememberDatePickerState(initialSelectedDateMillis = localDayToUtcPicker(nextDue))
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { nextDue = utcPickerToLocalDay(it) + 9L * 60 * 60 * 1000 } // 9 am
                    showDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDate = false }) { Text("Cancel") } },
        ) { DatePicker(state = state) }
    }
}
