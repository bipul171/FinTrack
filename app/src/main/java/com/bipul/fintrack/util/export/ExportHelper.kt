package com.bipul.fintrack.util.export

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.widget.Toast
import androidx.core.content.FileProvider
import com.bipul.fintrack.data.model.TransactionExportItem
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Production-ready utility helper for generating and sharing CSV and multi-page PDF financial reports.
 */
object ExportHelper {

    /**
     * Generates a CSV file of all transactions and launches the system share sheet.
     */
    fun generateAndShareCsv(context: Context, transactions: List<TransactionExportItem>) {
        if (transactions.isEmpty()) {
            Toast.makeText(context, "No transactions available to export.", Toast.LENGTH_SHORT).show()
            return
        }

        try {
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val file = File(context.cacheDir, "FinTrack_Transactions_$timestamp.csv")
            val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)

            val csvContent = StringBuilder().apply {
                append("ID,Date,Category,Type,Amount,Note,SyncStatus\n")
                transactions.forEach { item ->
                    append(item.transactionId).append(",")
                    append("\"").append(dateFormat.format(Date(item.date))).append("\",")
                    append(escapeCsv(item.categoryName)).append(",")
                    append(item.transactionType).append(",")
                    append(String.format(Locale.US, "%.2f", item.amount)).append(",")
                    append(escapeCsv(item.note)).append(",")
                    append(item.syncStatus).append("\n")
                }
            }.toString()

            file.writeText(csvContent, Charsets.UTF_8)

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "FinTrack Transactions Export")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            val chooser = Intent.createChooser(shareIntent, "Share Transactions CSV").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)

        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(context, "Failed to generate CSV export: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
        }
    }

    /**
     * Generates a multi-page styled A4 PDF financial report using native Android PdfDocument and launches share sheet.
     */
    fun generateAndSharePdf(context: Context, transactions: List<TransactionExportItem>, userName: String) {
        if (transactions.isEmpty()) {
            Toast.makeText(context, "No transactions available to export.", Toast.LENGTH_SHORT).show()
            return
        }

        try {
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val exportDate = SimpleDateFormat("MMMM dd, yyyy HH:mm", Locale.US).format(Date())
            val rowDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val file = File(context.cacheDir, "FinTrack_Report_$timestamp.pdf")

            // Calculate totals
            val totalIncome = transactions.filter { it.transactionType.equals("Income", true) }.sumOf { it.amount }
            val totalExpense = transactions.filter { it.transactionType.equals("Expense", true) }.sumOf { it.amount }
            val netBalance = totalIncome - totalExpense

            val pdfDocument = PdfDocument()

            // Page 1 Setup (A4: 595 x 842 pt)
            var pageNumber = 1
            var pageInfo = PdfDocument.PageInfo.Builder(595, 842, pageNumber).create()
            var page = pdfDocument.startPage(pageInfo)
            var canvas = page.canvas

            // Paints setup
            val primaryPaint = Paint().apply {
                color = Color.parseColor("#1E88E5")
                textSize = 20f
                isFakeBoldText = true
                isAntiAlias = true
            }

            val subtitlePaint = Paint().apply {
                color = Color.parseColor("#555555")
                textSize = 11f
                isAntiAlias = true
            }

            val cardBgPaint = Paint().apply {
                color = Color.parseColor("#F5F5F5")
            }

            val textBoldPaint = Paint().apply {
                color = Color.parseColor("#212121")
                textSize = 11f
                isFakeBoldText = true
                isAntiAlias = true
            }

            val textRegularPaint = Paint().apply {
                color = Color.parseColor("#333333")
                textSize = 10f
                isAntiAlias = true
            }

            val incomePaint = Paint().apply {
                color = Color.parseColor("#2E7D32")
                textSize = 10f
                isFakeBoldText = true
                isAntiAlias = true
            }

            val expensePaint = Paint().apply {
                color = Color.parseColor("#C62828")
                textSize = 10f
                isFakeBoldText = true
                isAntiAlias = true
            }

            val headerBgPaint = Paint().apply {
                color = Color.parseColor("#1565C0")
            }

            val headerTextPaint = Paint().apply {
                color = Color.WHITE
                textSize = 11f
                isFakeBoldText = true
                isAntiAlias = true
            }

            val linePaint = Paint().apply {
                color = Color.parseColor("#E0E0E0")
                strokeWidth = 1f
            }

            // Draw Document Header
            val marginLeft = 36f
            var y = 45f

            canvas.drawText("FinTrack Financial Report", marginLeft, y, primaryPaint)
            y += 18f
            canvas.drawText("Account Holder: $userName  |  Export Date: $exportDate", marginLeft, y, subtitlePaint)
            y += 20f

            // Summary Card
            canvas.drawRect(marginLeft, y, 559f, y + 55f, cardBgPaint)
            val summaryY = y + 22f

            canvas.drawText("Total Income", marginLeft + 16f, summaryY, subtitlePaint)
            canvas.drawText("৳ ${String.format(Locale.US, "%.2f", totalIncome)}", marginLeft + 16f, summaryY + 18f, incomePaint)

            canvas.drawText("Total Expense", marginLeft + 180f, summaryY, subtitlePaint)
            canvas.drawText("৳ ${String.format(Locale.US, "%.2f", totalExpense)}", marginLeft + 180f, summaryY + 18f, expensePaint)

            canvas.drawText("Net Balance", marginLeft + 350f, summaryY, subtitlePaint)
            val balanceColor = if (netBalance >= 0) incomePaint else expensePaint
            canvas.drawText("৳ ${String.format(Locale.US, "%.2f", netBalance)}", marginLeft + 350f, summaryY + 18f, balanceColor)

            y += 75f

            // Table Header Function
            fun drawTableHeader(currentCanvas: android.graphics.Canvas, currentY: Float): Float {
                currentCanvas.drawRect(marginLeft, currentY, 559f, currentY + 24f, headerBgPaint)
                val textY = currentY + 16f
                currentCanvas.drawText("Date", marginLeft + 8f, textY, headerTextPaint)
                currentCanvas.drawText("Category", marginLeft + 95f, textY, headerTextPaint)
                currentCanvas.drawText("Type", marginLeft + 215f, textY, headerTextPaint)
                currentCanvas.drawText("Note", marginLeft + 275f, textY, headerTextPaint)
                currentCanvas.drawText("Amount (৳)", marginLeft + 440f, textY, headerTextPaint)
                return currentY + 28f
            }

            y = drawTableHeader(canvas, y)

            // Draw Table Rows
            val maxY = 790f
            val rowHeight = 22f

            transactions.forEachIndexed { _, item ->
                if (y + rowHeight > maxY) {
                    pdfDocument.finishPage(page)
                    pageNumber++
                    pageInfo = PdfDocument.PageInfo.Builder(595, 842, pageNumber).create()
                    page = pdfDocument.startPage(pageInfo)
                    canvas = page.canvas
                    y = 40f
                    y = drawTableHeader(canvas, y)
                }

                val rowTextY = y + 14f
                val isIncome = item.transactionType.equals("Income", true)

                // Date
                val formattedDate = rowDateFormat.format(Date(item.date))
                canvas.drawText(formattedDate, marginLeft + 8f, rowTextY, textRegularPaint)

                // Category
                val catText = truncateText(item.categoryName, 18)
                canvas.drawText(catText, marginLeft + 95f, rowTextY, textRegularPaint)

                // Type
                canvas.drawText(item.transactionType, marginLeft + 215f, rowTextY, if (isIncome) incomePaint else expensePaint)

                // Note
                val noteText = truncateText(item.note.ifBlank { "-" }, 26)
                canvas.drawText(noteText, marginLeft + 275f, rowTextY, textRegularPaint)

                // Amount
                val amountStr = "${if (isIncome) "+" else "-"} ৳ ${String.format(Locale.US, "%.2f", item.amount)}"
                canvas.drawText(amountStr, marginLeft + 440f, rowTextY, if (isIncome) incomePaint else expensePaint)

                y += rowHeight
                canvas.drawLine(marginLeft, y, 559f, y, linePaint)
                y += 2f
            }

            pdfDocument.finishPage(page)

            FileOutputStream(file).use { out ->
                pdfDocument.writeTo(out)
            }
            pdfDocument.close()

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "FinTrack Financial Report")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            val chooser = Intent.createChooser(shareIntent, "Share Financial Report PDF").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)

        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(context, "Failed to generate PDF report: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
        }
    }

    private fun escapeCsv(text: String): String {
        return if (text.contains(",") || text.contains("\"") || text.contains("\n")) {
            "\"${text.replace("\"", "\"\"")}\""
        } else {
            text
        }
    }

    private fun truncateText(text: String, maxLength: Int): String {
        return if (text.length > maxLength) {
            text.substring(0, maxLength - 2) + ".."
        } else {
            text
        }
    }
}
