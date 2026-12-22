package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.model.GradeSummary
import com.example.model.ProductionEntry
import com.example.model.StockItem
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CsvExporter {

    private fun escape(value: String): String {
        val needsQuote = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
        return if (needsQuote) "\"${value.replace("\"", "\"\"")}\"" else value
    }

    private fun num2(v: Double): String = String.format(Locale.US, "%.2f", v)
    private fun num3(v: Double): String = String.format(Locale.US, "%.3f", v).trimEnd('0').trimEnd('.')

    fun buildDailyLogsCsv(entries: List<ProductionEntry>): String {
        val sb = StringBuilder()
        sb.appendLine(
            "Date,Plant,Size,m2 Per Box,Model,A Grade Boxes,A Grade m2,A Grade %,B Grade Boxes,B Grade m2,B Grade %,Rejection Boxes,Rejection m2,Rejection %,Total Boxes,Total m2,Notes"
        )
        entries.forEach { e ->
            sb.appendLine(
                listOf(
                    escape(e.date),
                    escape(e.plant),
                    escape(e.size),
                    num3(e.sqmPerBox),
                    escape(e.model),
                    e.aGradeBoxes.toString(),
                    num2(e.aGradeSqm),
                    num2(e.aGradePercent),
                    e.bGradeBoxes.toString(),
                    num2(e.bGradeSqm),
                    num2(e.bGradePercent),
                    e.rejectionBoxes.toString(),
                    num2(e.rejectionSqm),
                    num2(e.rejectionPercent),
                    e.totalBoxes.toString(),
                    num2(e.totalSqm),
                    escape(e.notes)
                ).joinToString(",")
            )
        }
        val summary = GradeSummary.fromEntries(entries)
        sb.appendLine(
            listOf(
                "TOTAL", "", "", "", "${entries.size} records",
                summary.aBoxes.toString(), num2(summary.aSqm), num2(summary.aPercent),
                summary.bBoxes.toString(), num2(summary.bSqm), num2(summary.bPercent),
                summary.rejectionBoxes.toString(), num2(summary.rejectionSqm), num2(summary.rejectionPercent),
                summary.totalBoxes.toString(), num2(summary.totalSqm), ""
            ).joinToString(",")
        )
        return sb.toString()
    }

    fun buildStockSummaryCsv(stockItems: List<StockItem>): String {
        val sb = StringBuilder()
        sb.appendLine(
            "Plant,Size,m2 Per Box,Model,Entries,Last Date,A Grade Boxes,A Grade m2,A Grade %,B Grade Boxes,B Grade m2,B Grade %,Rejection Boxes,Rejection m2,Rejection %,Total Boxes,Total m2"
        )
        stockItems.forEach { item ->
            val s = item.summary
            sb.appendLine(
                listOf(
                    escape(item.plant),
                    escape(item.size),
                    num3(item.sqmPerBox),
                    escape(item.model),
                    item.entryCount.toString(),
                    escape(item.lastDate),
                    s.aBoxes.toString(), num2(s.aSqm), num2(s.aPercent),
                    s.bBoxes.toString(), num2(s.bSqm), num2(s.bPercent),
                    s.rejectionBoxes.toString(), num2(s.rejectionSqm), num2(s.rejectionPercent),
                    s.totalBoxes.toString(), num2(s.totalSqm)
                ).joinToString(",")
            )
        }
        val totalA = stockItems.sumOf { it.summary.aSqm }
        val totalB = stockItems.sumOf { it.summary.bSqm }
        val totalR = stockItems.sumOf { it.summary.rejectionSqm }
        val grand = totalA + totalB + totalR
        val pctA = if (grand > 0) totalA / grand * 100 else 0.0
        val pctB = if (grand > 0) totalB / grand * 100 else 0.0
        val pctR = if (grand > 0) totalR / grand * 100 else 0.0
        sb.appendLine(
            listOf(
                "TOTAL", "", "", "${stockItems.size} models", "", "",
                stockItems.sumOf { it.summary.aBoxes }.toString(), num2(totalA), num2(pctA),
                stockItems.sumOf { it.summary.bBoxes }.toString(), num2(totalB), num2(pctB),
                stockItems.sumOf { it.summary.rejectionBoxes }.toString(), num2(totalR), num2(pctR),
                stockItems.sumOf { it.summary.totalBoxes }.toString(), num2(grand)
            ).joinToString(",")
        )
        return sb.toString()
    }

    fun suggestedFileName(prefix: String): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        return "${prefix}_${stamp}.csv"
    }

    fun writeToUri(context: Context, uri: Uri, csvContent: String): Result<Unit> = runCatching {
        context.contentResolver.openOutputStream(uri)?.use { stream ->
            stream.write(csvContent.toByteArray(Charsets.UTF_8))
            stream.flush()
        } ?: throw IllegalStateException("Could not open file destination.")
    }

    fun shareCsv(context: Context, fileName: String, csvContent: String): Result<Unit> = runCatching {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val csvFile = File(exportDir, fileName)
        csvFile.writeText(csvContent, Charsets.UTF_8)
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            csvFile
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, fileName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share Production CSV"))
    }
}
