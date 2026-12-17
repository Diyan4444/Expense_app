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

package app.project.expenseapp.data

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import app.project.expenseapp.util.Money
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** A month's report as a plain A4 PDF: totals, categories, people, and every entry. */
object ReportPdf {
    private const val W = 595 // A4 in points
    private const val H = 842
    private const val MARGIN = 40f

    /** Writes the PDF to [uri]. Returns how many entries it lists. */
    fun write(
        context: Context,
        uri: Uri,
        title: String,
        report: ReportData,
        entries: List<TransactionEntity>,
        nameOf: (String) -> String,
    ): Int {
        val doc = PdfDocument()
        val text = Paint().apply { color = Color.rgb(30, 14, 2); textSize = 10f; isAntiAlias = true }
        val muted = Paint(text).apply { color = Color.rgb(110, 100, 92) }
        val bold = Paint(text).apply { typeface = Typeface.DEFAULT_BOLD }
        val heading = Paint(bold).apply { textSize = 14f }
        val big = Paint(bold).apply { textSize = 22f; color = Color.rgb(232, 100, 27) }
        val line = Paint().apply { color = Color.rgb(230, 222, 212); strokeWidth = 0.8f }

        var pageNo = 0
        var page: PdfDocument.Page? = null
        var y = 0f
        fun newPage() {
            page?.let { doc.finishPage(it) }
            pageNo++
            page = doc.startPage(PdfDocument.PageInfo.Builder(W, H, pageNo).create())
            y = MARGIN
            page!!.canvas.drawText("Family Expenses · $title · page $pageNo", MARGIN, H - 20f, muted)
        }
        fun need(space: Float) { if (page == null || y + space > H - 50f) newPage() }
        fun row(left: String, right: String, paint: Paint = text) {
            need(16f)
            val c = page!!.canvas
            c.drawText(left, MARGIN, y, paint)
            c.drawText(right, W - MARGIN - paint.measureText(right), y, paint)
            y += 16f
        }
        fun section(name: String) {
            need(40f)
            y += 12f
            page!!.canvas.drawText(name, MARGIN, y, heading)
            y += 8f
            page!!.canvas.drawLine(MARGIN, y, W - MARGIN, y, line)
            y += 14f
        }

        newPage()
        page!!.canvas.drawText(title, MARGIN, y + 10f, heading)
        y += 40f
        page!!.canvas.drawText(Money.format(report.spent) + " spent", MARGIN, y, big)
        y += 22f
        row("Income", Money.format(report.income))
        row("Payments", report.payments.toString())
        report.changePercent?.let { row("Compared with the month before", (if (it > 0) "+" else "") + "$it%") }

        if (report.byCategory.isNotEmpty()) {
            section("Where it went")
            report.byCategory.forEach { (name, paise) -> row(name, Money.format(paise)) }
        }
        if (report.byMember.size > 1) {
            section("Who spent")
            report.byMember.forEach { (uid, paise) -> row(nameOf(uid), Money.format(paise)) }
        }
        if (report.byMethod.isNotEmpty()) {
            section("Payment methods")
            report.byMethod.forEach { (method, paise) -> row(method.lowercase().replaceFirstChar { it.uppercase() }, Money.format(paise)) }
        }

        section("All entries")
        val day = SimpleDateFormat("d MMM", Locale.getDefault())
        entries.sortedBy { it.timestamp }.forEach { t ->
            val what = listOf(Totals.categoryName(t), t.note.trim()).filter { it.isNotEmpty() }.joinToString(" · ")
            val shown = if (what.length > 60) what.take(57) + "…" else what
            val amount = (if (t.type == TxnType.DEBIT) "-" else "+") + Money.format(t.amountPaise)
            row("${day.format(Date(t.timestamp))}   $shown", amount)
        }

        page?.let { doc.finishPage(it) }
        try {
            val out = context.contentResolver.openOutputStream(uri) ?: throw IllegalStateException("Couldn't open the file.")
            out.use { doc.writeTo(it) }
        } finally {
            doc.close()
        }
        return entries.size
    }
}
