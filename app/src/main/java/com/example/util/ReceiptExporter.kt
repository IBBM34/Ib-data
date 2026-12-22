package com.example.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.data.model.NairaFormatter
import com.example.data.model.VtuTransaction
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ReceiptExporter {
    private val dateFormatter = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale("en", "NG"))

    fun formatTimestamp(seconds: Long?): String {
        if (seconds == null || seconds <= 0L) return "Pending server timestamp"
        return dateFormatter.format(Date(seconds * 1000L))
    }

    fun buildTransactionReceiptText(tx: VtuTransaction): String {
        val dateStr = formatTimestamp(tx.createdAt?.seconds)
        return buildString {
            appendLine("======================================")
            appendLine("             IB DATA RECEIPT          ")
            appendLine("      Smart Data. Easy Payments.      ")
            appendLine("======================================")
            appendLine("Reference:     ${tx.reference}")
            appendLine("Status:        ${tx.status}")
            appendLine("Date:          $dateStr")
            appendLine("Customer:      ${tx.customerName}")
            appendLine("Email:         ${tx.customerEmail}")
            appendLine("Service:       ${tx.serviceType}")
            appendLine("Provider:      ${tx.provider}")
            appendLine("Package/Plan:  ${tx.planOrPackageName}")
            appendLine("Recipient:     ${tx.recipientTarget}")
            appendLine("Amount:        ${NairaFormatter.formatKoboWithDecimals(tx.amountKobo)}")
            appendLine("Payment:       ${tx.paymentMethod}")
            if (!tx.tokenOrPins.isNullOrBlank()) {
                appendLine("Token / PINs:  ${tx.tokenOrPins}")
            }
            if (!tx.providerResponseMessage.isNullOrBlank()) {
                appendLine("Note:          ${tx.providerResponseMessage}")
            }
            appendLine("======================================")
            appendLine("Thank you for choosing IB DATA Nigeria.")
        }
    }

    fun buildCsvFinancialReport(transactions: List<VtuTransaction>): String {
        val header = "Reference,Date,Customer,Email,Service,Provider,Plan,Recipient,AmountNGN,PaymentMethod,Status"
        val rows = transactions.map { tx ->
            val naira = String.format(Locale.US, "%.2f", tx.amountKobo / 100.0)
            val date = formatTimestamp(tx.createdAt?.seconds).replace(",", " ")
            listOf(
                tx.reference,
                date,
                tx.customerName.replace(",", " "),
                tx.customerEmail.replace(",", " "),
                tx.serviceType,
                tx.provider.replace(",", " "),
                tx.planOrPackageName.replace(",", " "),
                tx.recipientTarget.replace(",", " "),
                naira,
                tx.paymentMethod,
                tx.status
            ).joinToString(",")
        }
        return (listOf(header) + rows).joinToString("\n")
    }

    fun buildHtmlPrintableReport(transactions: List<VtuTransaction>, totalRevenueKobo: Long): String {
        val rowsHtml = transactions.joinToString("\n") { tx ->
            "<tr><td>${tx.reference}</td><td>${tx.customerEmail}</td><td>${tx.serviceType}</td><td>${tx.provider}</td><td>${NairaFormatter.formatKoboWithDecimals(tx.amountKobo)}</td><td>${tx.status}</td></tr>"
        }
        return """
            <!DOCTYPE html>
            <html>
            <head><meta charset="utf-8"><title>IB DATA Financial Report</title>
            <style>body{font-family:sans-serif;padding:24px;}h1{color:#055039;}table{width:100%;border-collapse:collapse;}th,td{border:1px solid #ccc;padding:8px;text-align:left;font-size:12px;}th{background:#055039;color:#fff;}</style>
            </head>
            <body>
            <h1>IB DATA - Financial &amp; VTU Reconciliation Report</h1>
            <p>Total Successful Revenue: <strong>${NairaFormatter.formatKoboWithDecimals(totalRevenueKobo)}</strong> | Total Records: ${transactions.size}</p>
            <table><thead><tr><th>Reference</th><th>Customer</th><th>Service</th><th>Provider</th><th>Amount</th><th>Status</th></tr></thead>
            <tbody>$rowsHtml</tbody></table>
            </body></html>
        """.trimIndent()
    }

    fun copyToClipboard(context: Context, label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun shareText(context: Context, title: String, content: String) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, content)
        }
        val chooser = Intent.createChooser(sendIntent, title)
        context.startActivity(chooser)
    }

    fun openWhatsAppSupport(context: Context, phoneDigits: String, prefillMessage: String) {
        val encoded = Uri.encode(prefillMessage)
        val uri = Uri.parse("https://wa.me/$phoneDigits?text=$encoded")
        val intent = Intent(Intent.ACTION_VIEW, uri)
        runCatching { context.startActivity(intent) }
    }
}
