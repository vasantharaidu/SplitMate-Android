package com.splitmate.app

import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private fun xmlEscape(value: String): String = value
    .replace("&", "&amp;")
    .replace("<", "&lt;")
    .replace(">", "&gt;")
    .replace("\"", "&quot;")
    .replace("'", "&apos;")

private fun excelColumn(index: Int): String {
    var value = index + 1
    val result = StringBuilder()
    while (value > 0) {
        val remainder = (value - 1) % 26
        result.insert(0, ('A'.code + remainder).toChar())
        value = (value - 1) / 26
    }
    return result.toString()
}

/**
 * Creates a small, standards-compliant XLSX workbook without an external spreadsheet dependency.
 * Every exported cell is text so expense titles and member names are preserved exactly.
 */
internal fun buildPanguXlsx(
    groupName: String,
    expenses: List<Expense>,
    members: List<Friend>
): ByteArray {
    val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
    val rows = mutableListOf<List<String>>()
    rows += listOf("Group", groupName)
    rows += listOf("Date", "Expense", "Category", "Total", "Paid by", "Member", "Share")
    expenses.sortedBy { it.createdAt }.forEach { expense ->
        expense.shares.forEach { (memberId, share) ->
            val memberName = members.firstOrNull { it.uid == memberId }?.name ?: "Former member"
            rows += listOf(
                dateFormat.format(Date(expense.createdAt)),
                expense.title,
                expense.category,
                "%.2f".format(Locale.US, expense.amount),
                expense.paidByName,
                memberName,
                "%.2f".format(Locale.US, share)
            )
        }
    }

    val sheetRows = rows.mapIndexed { rowIndex, cells ->
        val cellXml = cells.mapIndexed { columnIndex, value ->
            val reference = "${excelColumn(columnIndex)}${rowIndex + 1}"
            """<c r="$reference" t="inlineStr"><is><t xml:space="preserve">${xmlEscape(value)}</t></is></c>"""
        }.joinToString("")
        """<row r="${rowIndex + 1}">$cellXml</row>"""
    }.joinToString("")

    val worksheet = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>$sheetRows</sheetData></worksheet>"""
    val files = linkedMapOf(
        "[Content_Types].xml" to """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/><Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/></Types>""",
        "_rels/.rels" to """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>""",
        "xl/workbook.xml" to """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets><sheet name="Pangu Expenses" sheetId="1" r:id="rId1"/></sheets></workbook>""",
        "xl/_rels/workbook.xml.rels" to """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/></Relationships>""",
        "xl/worksheets/sheet1.xml" to worksheet
    )

    return ByteArrayOutputStream().use { output ->
        ZipOutputStream(output).use { zip ->
            files.forEach { (path, contents) ->
                zip.putNextEntry(ZipEntry(path))
                zip.write(contents.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }
        output.toByteArray()
    }
}

/** Creates a paginated PDF expense report using Android's built-in PDF renderer. */
internal fun buildPanguPdf(
    groupName: String,
    expenses: List<Expense>,
    members: List<Friend>
): ByteArray {
    val document = PdfDocument()
    val pageWidth = 595
    val pageHeight = 842
    val left = 40f
    val lineHeight = 18f
    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 18f
        isFakeBoldText = true
    }
    val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 10f }
    val dateFormat = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
    val lines = mutableListOf<String>()
    lines += "Group: $groupName"
    lines += "Generated: ${dateFormat.format(Date())}"
    lines += ""
    lines += "DATE | EXPENSE | CATEGORY | TOTAL | PAID BY | MEMBER SHARE"
    expenses.sortedBy { it.createdAt }.forEach { expense ->
        val date = dateFormat.format(Date(expense.createdAt))
        expense.shares.forEach { (memberId, share) ->
            val memberName = members.firstOrNull { it.uid == memberId }?.name ?: "Former member"
            lines += "$date | ${expense.title} | ${expense.category} | ${"%.2f".format(Locale.US, expense.amount)} | ${expense.paidByName} | $memberName: ${"%.2f".format(Locale.US, share)}"
        }
    }
    if (lines.size <= 4) lines += "No expenses recorded."

    var pageNumber = 1
    var page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
    var canvas = page.canvas
    var y = 50f
    canvas.drawText("Pangu Expense Report", left, y, titlePaint)
    y += 28f
    lines.forEachIndexed { index, line ->
        if (y > pageHeight - 45f) {
            document.finishPage(page)
            pageNumber += 1
            page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            canvas = page.canvas
            y = 50f
        }
        canvas.drawText(line.take(105), left, y, if (index == 0) titlePaint else bodyPaint)
        y += if (index == 0) lineHeight + 4f else lineHeight
    }
    document.finishPage(page)
    return ByteArrayOutputStream().use { output ->
        document.writeTo(output)
        document.close()
        output.toByteArray()
    }
}
