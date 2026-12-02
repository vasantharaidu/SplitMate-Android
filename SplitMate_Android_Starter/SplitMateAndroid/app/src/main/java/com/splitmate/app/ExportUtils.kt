package com.splitmate.app

import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import java.io.ByteArrayOutputStream
import java.util.Date
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private fun xmlEscape(value: String): String = value
    .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    .replace("\"", "&quot;").replace("'", "&apos;")

fun buildPanguXlsx(groupName: String, expenses: List<Expense>, members: List<Friend>): ByteArray {
    val rows = mutableListOf<List<String>>()
    rows += listOf("Date", "Expense", "Category", "Amount (INR)", "Paid by", "Split details")
    val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
    expenses.sortedBy { it.createdAt }.forEach { expense ->
        val split = expense.shares.entries.joinToString("; ") { (uid, value) ->
            val name = members.firstOrNull { it.uid == uid }?.name ?: uid
            "$name: ₹${"%.2f".format(Locale.US, value)}"
        }
        rows += listOf(
            dateFormat.format(Date(expense.createdAt)), expense.title, expense.category,
            "%.2f".format(Locale.US, expense.amount), expense.paidByName, split
        )
    }
    val sheetRows = rows.mapIndexed { rowIndex, row ->
        val cells = row.mapIndexed { colIndex, value ->
            val cellRef = "${columnName(colIndex + 1)}${rowIndex + 1}"
            if (rowIndex == 0) {
                """<c r="$cellRef" t="inlineStr"><is><t>${xmlEscape(value)}</t></is></c>"""
            } else if (colIndex == 3) {
                """<c r="$cellRef"><v>${value.toDoubleOrNull() ?: 0.0}</v></c>"""
            } else {
                """<c r="$cellRef" t="inlineStr"><is><t xml:space="preserve">${xmlEscape(value)}</t></is></c>"""
            }
        }.joinToString("")
        """<row r="${rowIndex + 1}">$cells</row>"""
    }.joinToString("")
    val sheet = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>$sheetRows</sheetData></worksheet>"""
    val workbook = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets><sheet name="${xmlEscape(groupName.take(31).ifBlank { "Pangu" })}" sheetId="1" r:id="rId1"/></sheets></workbook>"""
    val types = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/><Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/></Types>"""
    val rootRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>"""
    val workbookRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/></Relationships>"""
    return ByteArrayOutputStream().use { output ->
        ZipOutputStream(output).use { zip ->
            fun entry(name: String, data: String) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(data.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            entry("[Content_Types].xml", types)
            entry("_rels/.rels", rootRels)
            entry("xl/workbook.xml", workbook)
            entry("xl/_rels/workbook.xml.rels", workbookRels)
            entry("xl/worksheets/sheet1.xml", sheet)
        }
        output.toByteArray()
    }
}

private fun columnName(number: Int): String {
    var n = number
    val result = StringBuilder()
    while (n > 0) {
        val rem = (n - 1) % 26
        result.insert(0, ('A'.code + rem).toChar())
        n = (n - 1) / 26
    }
    return result.toString()
}

fun buildPanguPdf(groupName: String, expenses: List<Expense>, members: List<Friend>): ByteArray {
    val document = PdfDocument()
    val titlePaint = Paint().apply { textSize = 18f; isFakeBoldText = true }
    val headerPaint = Paint().apply { textSize = 10f; isFakeBoldText = true }
    val bodyPaint = Paint().apply { textSize = 9f }
    val smallPaint = Paint().apply { textSize = 8f }
    val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
    val sorted = expenses.sortedByDescending { it.createdAt }
    val rowsPerPage = 42
    val pages = maxOf(1, (sorted.size + rowsPerPage - 1) / rowsPerPage)
    for (pageIndex in 0 until pages) {
        val page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, pageIndex + 1).create())
        val canvas = page.canvas
        canvas.drawText("Pangu - $groupName", 32f, 42f, titlePaint)
        canvas.drawText("Expense report  |  ${dateFormat.format(Date())}  |  Total: ₹${"%.2f".format(Locale.US, sorted.sumOf { it.amount })}", 32f, 62f, bodyPaint)
        canvas.drawText("DATE", 32f, 92f, headerPaint)
        canvas.drawText("DESCRIPTION", 112f, 92f, headerPaint)
        canvas.drawText("CATEGORY", 300f, 92f, headerPaint)
        canvas.drawText("PAID BY", 405f, 92f, headerPaint)
        canvas.drawText("AMOUNT", 510f, 92f, headerPaint)
        canvas.drawLine(32f, 100f, 563f, 100f, bodyPaint)
        val start = pageIndex * rowsPerPage
        val end = minOf(sorted.size, start + rowsPerPage)
        var y = 118f
        for (i in start until end) {
            val expense = sorted[i]
            canvas.drawText(dateFormat.format(Date(expense.createdAt)), 32f, y, smallPaint)
            canvas.drawText(expense.title.take(30), 112f, y, bodyPaint)
            canvas.drawText(expense.category.take(16), 300f, y, bodyPaint)
            canvas.drawText(expense.paidByName.take(15), 405f, y, bodyPaint)
            canvas.drawText("%.2f".format(Locale.US, expense.amount), 510f, y, bodyPaint)
            y += 16f
        }
        if (sorted.isEmpty()) canvas.drawText("No expenses recorded.", 32f, 125f, bodyPaint)
        canvas.drawText("Page ${pageIndex + 1} of $pages", 500f, 820f, smallPaint)
        document.finishPage(page)
    }
    return ByteArrayOutputStream().use { output ->
        document.writeTo(output)
        document.close()
        output.toByteArray()
    }
}
