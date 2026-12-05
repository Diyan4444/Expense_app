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

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.project.expenseapp.data.BudgetEntity
import app.project.expenseapp.data.BudgetLevel
import app.project.expenseapp.data.BudgetMath
import app.project.expenseapp.data.BudgetUsage
import app.project.expenseapp.data.Categories
import app.project.expenseapp.family.FamilyPermissions
import app.project.expenseapp.family.FamilyState
import app.project.expenseapp.ui.theme.Palette
import app.project.expenseapp.util.Money

/** Overall monthly budget plus optional per-category limits, with this month's usage. */
@Composable
fun BudgetsScreen(vm: MainViewModel, onBack: () -> Unit) {
    val list by vm.budgetTransactions.collectAsStateWithLifecycle()
    val budgets by vm.budgets.collectAsStateWithLifecycle()
    val family by vm.family.collectAsStateWithLifecycle()
    val fam = family as? FamilyState.Active
    val canEdit = fam == null || FamilyPermissions.canManageBudgets(fam.me.role)
    val monthStart = remember { BudgetMath.monthStart() }
    val usage = remember(list, budgets) { BudgetMath.usage(budgets, app.project.expenseapp.data.Spread.forMonth(list, monthStart)) }
    val overall = usage.firstOrNull { it.budget.category.isEmpty() }
    val perCategory = usage.filter { it.budget.category.isNotEmpty() }

    // null = sheet closed; "" = overall budget; otherwise a category ("+" uses NEW_CATEGORY)
    var editing by remember { mutableStateOf<String?>(null) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 48.dp)) {
        item {
            ScreenTitle(
                if (fam != null) "Family budgets" else "Budgets",
                subtitle = if (fam != null && !canEdit) "Set by the family's admins" else "Limits reset on the 1st of each month",
                onBack = onBack,
            )
        }

        item {
            SoftCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp), onClick = if (canEdit) ({ editing = "" }) else null) {
                Column(Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconTile(Icons.Rounded.Savings, Palette.Tangerine, size = 44.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Monthly budget", style = MaterialTheme.typography.titleMedium)
                            Text(
                                overall?.let { "${Money.format(it.spentPaise)} of ${Money.format(it.budget.limitPaise)} spent" }
                                    ?: "Not set: tap to set one",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (canEdit) Text(if (overall == null) "Set" else "Edit", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                    if (overall != null) {
                        Spacer(Modifier.height(14.dp))
                        UsageBar(overall.fraction, usageColor(overall.fraction), height = 10.dp)
                        Spacer(Modifier.height(8.dp))
                        UsageCaption(overall)
                    }
                }
            }
        }

        item { SectionHeader("Category limits", if (canEdit) "Add" else null, if (canEdit) ({ editing = NEW_CATEGORY }) else null) }
        if (perCategory.isEmpty()) {
            item {
                Text(
                    "Optional. Set a limit for categories you want to watch, like Food & Dining or Shopping. " +
                        "You'll get a notification at 80% and when it's crossed.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
            }
        }
        items(perCategory, key = { it.budget.id }) { u ->
            val look = CategoryStyle.lookFor(u.budget.category)
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(enabled = canEdit) { editing = u.budget.category }
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconTile(look.icon, look.color, size = 42.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(u.budget.category, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        if (u.level != BudgetLevel.OK) {
                            Icon(Icons.Rounded.Warning, contentDescription = "Near or over limit", tint = usageColor(u.fraction), modifier = Modifier.padding(end = 4.dp))
                        }
                        Text("${Money.format(u.spentPaise)} / ${Money.format(u.budget.limitPaise)}", style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(Modifier.height(6.dp))
                    UsageBar(u.fraction, usageColor(u.fraction))
                    Spacer(Modifier.height(4.dp))
                    UsageCaption(u)
                }
            }
        }
    }

    editing?.let { key ->
        val existing: BudgetEntity? = budgets.firstOrNull { key != NEW_CATEGORY && it.category == key }
        BudgetSheet(
            isOverall = key.isEmpty(),
            existing = existing,
            taken = budgets.map { it.category }.toSet(),
            onDismiss = { editing = null },
            onSave = { category, paise -> vm.setBudget(category, paise); editing = null },
            onDelete = { vm.deleteBudget(it); editing = null },
        )
    }
}

private const val NEW_CATEGORY = "\u0000new"

@Composable
private fun UsageCaption(u: BudgetUsage) {
    val text = when (u.level) {
        BudgetLevel.OVER -> "Over by ${Money.format(-u.remainingPaise)}"
        BudgetLevel.NEAR -> "${Money.format(u.remainingPaise)} left · ${(u.fraction * 100).toInt()}% used"
        BudgetLevel.OK -> "${Money.format(u.remainingPaise)} left"
    }
    Text(text, style = MaterialTheme.typography.bodySmall, color = if (u.level == BudgetLevel.OK) MaterialTheme.colorScheme.onSurfaceVariant else usageColor(u.fraction))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BudgetSheet(
    isOverall: Boolean,
    existing: BudgetEntity?,
    taken: Set<String>,
    onDismiss: () -> Unit,
    onSave: (String, Long) -> Unit,
    onDelete: (BudgetEntity) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var amount by remember { mutableStateOf(existing?.let { Money.toPlainRupees(it.limitPaise) } ?: "") }
    var category by remember { mutableStateOf(existing?.category ?: "") }
    var error by remember { mutableStateOf<String?>(null) }
    val choices = Categories.EXPENSE.filter { it == existing?.category || it !in taken }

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
            Text(
                when {
                    isOverall -> "Monthly budget"
                    existing != null -> "${existing.category} limit"
                    else -> "New category limit"
                },
                style = MaterialTheme.typography.titleLarge,
            )
            if (!isOverall && existing == null) {
                Text("Category", style = MaterialTheme.typography.titleSmall)
                CategoryGrid(choices, selected = category) { category = it; error = null }
            }
            OutlinedTextField(
                value = amount,
                onValueChange = { amount = it.filter { c -> c.isDigit() || c == '.' || c == ',' }; error = null },
                label = { Text("Limit per month (₹)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = MaterialTheme.shapes.medium,
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            GradientButton("Save", onClick = {
                val paise = Money.parseToPaise(amount)
                val cat = if (isOverall) "" else category
                when {
                    !isOverall && cat.isEmpty() -> error = "Choose a category."
                    paise == null -> error = "Enter an amount like 15000."
                    else -> onSave(cat, paise)
                }
            })
            if (existing != null) {
                TextButton(onClick = { onDelete(existing) }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text("Remove this budget", color = MaterialTheme.colorScheme.error)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
