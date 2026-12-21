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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.project.expenseapp.data.PayMethod
import app.project.expenseapp.data.TransactionEntity
import app.project.expenseapp.data.TxnSource
import app.project.expenseapp.data.TxnType
import app.project.expenseapp.ui.theme.ExpenseTheme
import java.util.Calendar

/** Sample spending across a month, for previews only. */
private fun sampleMonth(): Pair<Long, List<TransactionEntity>> {
    val cal = Calendar.getInstance().apply {
        set(2026, Calendar.DECEMBER, 1, 0, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val start = cal.timeInMillis
    val amounts = mapOf(2 to 450_00L, 3 to 120_00L, 7 to 2_300_00L, 8 to 80_00L, 12 to 640_00L, 15 to 1_200_00L, 21 to 300_00L, 22 to 95_00L)
    val txns = amounts.map { (day, paise) ->
        TransactionEntity(
            userId = "me",
            amountPaise = paise,
            type = TxnType.DEBIT,
            method = PayMethod.UPI,
            timestamp = start + (day - 1) * 24L * 60 * 60 * 1000 + 12L * 60 * 60 * 1000,
            source = TxnSource.MANUAL,
            category = "Groceries",
        )
    }
    return start to txns
}

@Preview(name = "Spending calendar - dark", showBackground = true, widthDp = 384, heightDp = 460)
@Composable
private fun SpendCalendarDarkPreview() {
    val (start, txns) = sampleMonth()
    ExpenseTheme(dark = true, fullScreen = false) { SpendCalendar(start, txns, Modifier.padding(16.dp)) }
}

@Preview(name = "Spending calendar - light", showBackground = true, widthDp = 360, heightDp = 440)
@Composable
private fun SpendCalendarLightPreview() {
    val (start, txns) = sampleMonth()
    ExpenseTheme(dark = false, fullScreen = false) { SpendCalendar(start, txns, Modifier.padding(16.dp)) }
}

@Preview(name = "Receipt section", showBackground = true, widthDp = 384, heightDp = 200)
@Composable
private fun ReceiptSectionPreview() {
    ExpenseTheme(dark = true, fullScreen = false) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ReceiptSection(name = "", editable = true) {}
        }
    }
}
