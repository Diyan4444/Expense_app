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

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.LocalGroceryStore
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Redeem
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material.icons.rounded.Yard
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import app.project.expenseapp.data.Categories
import app.project.expenseapp.data.PayMethod
import app.project.expenseapp.data.TransactionEntity
import app.project.expenseapp.data.TxnStatus
import app.project.expenseapp.data.TxnType
import app.project.expenseapp.ui.theme.Palette

/** Icon + colour for a category, so every list, chart and picker looks the same. */
data class CategoryLook(val icon: ImageVector, val color: Color)

object CategoryStyle {

    private val looks: Map<String, CategoryLook> = mapOf(
        "Groceries" to CategoryLook(Icons.Rounded.LocalGroceryStore, Palette.Mint),
        "Vegetables" to CategoryLook(Icons.Rounded.Eco, Palette.Lime),
        "Fruits" to CategoryLook(Icons.Rounded.Yard, Palette.Coral),
        "Snacks" to CategoryLook(Icons.Rounded.LocalCafe, Palette.Amber),
        "Food & Dining" to CategoryLook(Icons.Rounded.Restaurant, Palette.Tangerine),
        "Fuel" to CategoryLook(Icons.Rounded.LocalGasStation, Palette.Amber),
        "Transport" to CategoryLook(Icons.Rounded.DirectionsCar, Palette.Sky),
        "Bills & Utilities" to CategoryLook(Icons.Rounded.Bolt, Palette.Teal),
        "Rent" to CategoryLook(Icons.Rounded.Home, Palette.Sand),
        "Household" to CategoryLook(Icons.Rounded.Home, Palette.Teal),
        "Shopping" to CategoryLook(Icons.Rounded.ShoppingBag, Palette.Pink),
        "Clothes" to CategoryLook(Icons.Rounded.Checkroom, Palette.Pink),
        "Health" to CategoryLook(Icons.Rounded.LocalHospital, Palette.Coral),
        "Education" to CategoryLook(Icons.Rounded.School, Palette.Sky),
        "EMI & Loans" to CategoryLook(Icons.Rounded.AccountBalance, Palette.Sky),
        "Insurance" to CategoryLook(Icons.Rounded.Shield, Palette.Teal),
        "Entertainment" to CategoryLook(Icons.Rounded.Movie, Palette.Pink),
        "Travel" to CategoryLook(Icons.Rounded.Flight, Palette.Sky),
        "Gifts" to CategoryLook(Icons.Rounded.CardGiftcard, Palette.Coral),
        "Personal care" to CategoryLook(Icons.Rounded.Spa, Palette.Pink),
        Categories.OTHER_EXPENSE to CategoryLook(Icons.Rounded.Category, Palette.Sand),
        "Salary" to CategoryLook(Icons.Rounded.Work, Palette.Mint),
        "Business" to CategoryLook(Icons.Rounded.Storefront, Palette.Mint),
        "Freelance" to CategoryLook(Icons.Rounded.Business, Palette.Teal),
        "Interest" to CategoryLook(Icons.Rounded.Savings, Palette.Amber),
        "Rent received" to CategoryLook(Icons.Rounded.Home, Palette.Mint),
        "Refund" to CategoryLook(Icons.Rounded.Undo, Palette.Teal),
        "Gift received" to CategoryLook(Icons.Rounded.Redeem, Palette.Pink),
        "Pocket money" to CategoryLook(Icons.Rounded.AccountBalanceWallet, Palette.Amber),
        Categories.OTHER_INCOME to CategoryLook(Icons.Rounded.Payments, Palette.Mint),
        Categories.PAID_BACK to CategoryLook(Icons.Rounded.People, Palette.Mint),
        "Reimbursement" to CategoryLook(Icons.Rounded.Payments, Palette.Teal),
        "Cashback" to CategoryLook(Icons.Rounded.Redeem, Palette.Amber),
        "Deposit returned" to CategoryLook(Icons.Rounded.Savings, Palette.Teal),
        "Stipend" to CategoryLook(Icons.Rounded.School, Palette.Mint),
        "Investments" to CategoryLook(Icons.Rounded.Savings, Palette.Lime),
        "Sold something" to CategoryLook(Icons.Rounded.Storefront, Palette.Coral),
        "Prize & scholarship" to CategoryLook(Icons.Rounded.EmojiEvents, Palette.Amber),
        Categories.SELF_TRANSFER to CategoryLook(Icons.Rounded.SwapHoriz, Palette.Sand),
        Categories.BORROWED to CategoryLook(Icons.Rounded.AccountBalance, Palette.Sand),
    )

    val PendingLook = CategoryLook(Icons.Rounded.HourglassTop, Palette.Amber)

    fun lookFor(category: String): CategoryLook {
        val name = Categories.resolve(category)
        return looks[name] ?: CategoryLook(
            Icons.Rounded.Category,
            Palette.Categories[(name.hashCode() and Int.MAX_VALUE) % Palette.Categories.size],
        )
    }

    fun lookFor(txn: TransactionEntity): CategoryLook =
        if (txn.category.isBlank() && txn.status == TxnStatus.PENDING_DETAILS) PendingLook else lookFor(categoryOf(txn))

    /** Category name to show and chart a transaction under. */
    fun categoryOf(txn: TransactionEntity): String =
        Categories.resolve(txn.category).ifEmpty { if (txn.type == TxnType.CREDIT) Categories.OTHER_INCOME else "Uncategorised" }

    fun tagsOf(txn: TransactionEntity): List<String> =
        txn.tags.split(",").map { it.trim() }.filter { it.isNotEmpty() && !it.equals(txn.category, ignoreCase = true) }

    fun methodIcon(method: String): ImageVector = when (method) {
        PayMethod.CASH -> Icons.Rounded.Payments
        PayMethod.UPI -> Icons.Rounded.Smartphone
        PayMethod.CARD -> Icons.Rounded.CreditCard
        PayMethod.BANK -> Icons.Rounded.AccountBalance
        else -> Icons.Rounded.SwapHoriz
    }

    fun methodLabel(method: String) = when (method) {
        PayMethod.CASH -> "Cash"
        PayMethod.UPI -> "UPI"
        PayMethod.CARD -> "Card"
        PayMethod.BANK -> "Bank"
        else -> "Other"
    }

    /** True if [query] matches [txn]; see [app.project.expenseapp.data.Search] for what it understands. */
    fun matches(txn: TransactionEntity, query: String): Boolean =
        app.project.expenseapp.data.Search.matches(txn, app.project.expenseapp.data.Search.parse(query))
}
