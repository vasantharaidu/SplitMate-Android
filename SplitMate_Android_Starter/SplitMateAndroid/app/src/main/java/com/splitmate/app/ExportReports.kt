package com.splitmate.app

import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private data class MemberReport(
    val member: Friend,
    val paid: Double,
    val share: Double,
    val net: Double
)

private fun reportMembers(
    expenses: List<Expense>,
    members: List<Friend>,
    settlements: List<Settlement>
): List<MemberReport> = members.map { member ->
    val paid = expenses.filter { it.paidBy == member.uid }.sumOf { it.amount }
    val share = expenses.sumOf { it.shares[member.uid] ?: 0.0 }
    // Only confirmed payments change balances. Pending requests are not money received.
    val settlementAdjustment = settlements.asSequence()
        .filter { it.status == "confirmed" }
        .sumOf { settlement ->
            (if (settlement.fromUid == member.uid) settlement.amount else 0.0) -
                (if (settlement.toUid == member.uid) settlement.amount else 0.0)
        }
    // Positive = receives money; negative = owes money, matching live balances.
    MemberReport(member, paid, share, paid - share + settlementAdjustment)
}

private fun settlementStatusLabel(settlement: Settlement): String = when {
    settlement.statusWasMissing -> "Legacy record (status missing; treated as confirmed)"
    settlement.status == "confirmed" -> "Confirmed"
    settlement.status == "pending" -> "Pending"
    else -> settlement.status.replace('_', ' ').replaceFirstChar { it.uppercase() }
}

private fun settlementActorName(uid: String, members: List<Friend>): String =
    members.firstOrNull { it.uid == uid }?.name ?: if (uid.isBlank()) "Not recorded" else uid

private fun settlementLedgerRows(settlements: List<Settlement>, members: List<Friend>): List<List<String>> =
    settlements.sortedBy { it.createdAt }.map { settlement ->
        listOf(
            settlement.id.ifBlank { "Not recorded" },
            SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(settlement.createdAt)),
            settlement.fromName.ifBlank { settlementActorName(settlement.fromUid, members) },
            settlement.toName.ifBlank { settlementActorName(settlement.toUid, members) },
            money(settlement.amount),
            settlementStatusLabel(settlement),
            settlementActorName(settlement.requestedByUid, members),
            if (settlement.confirmedAt > 0L) SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(settlement.confirmedAt)) else "Not confirmed / not recorded",
            settlementActorName(settlement.confirmedByUid, members),
            settlement.confirmationMode.ifBlank { "Not recorded" }
        )
    }
private fun reportSettlementSuggestions(reports: List<MemberReport>): List<SettlementSuggestion> =
    DebtSimplifier.suggestions(
        reports.map { it.member },
        reports.associate { it.member.uid to it.net }
    )

private fun money(value: Double): String = "%.2f".format(Locale.US, value)
private fun xmlEscape(value: String): String = value
    .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    .replace("\"", "&quot;").replace("'", "&apos;")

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

private fun csvCell(value: String): String = "\"" + value.replace("\"", "\"\"") + "\""

/** CSV includes line-item details followed by a member-wise final summary. */
internal fun buildPanguCsv(
    groupName: String,
    expenses: List<Expense>,
    members: List<Friend>,
    settlements: List<Settlement> = emptyList()
): String {
    val rows = mutableListOf<List<String>>()
    rows.add(listOf("Pangu Expense Report", groupName))
    rows.add(listOf("Generated", SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())))
    rows.add(emptyList())
    rows.add(listOf("Date & time", "Expense", "Category", "Total", "Paid by", "Member", "Share"))
    expenses.sortedBy { it.createdAt }.forEach { expense ->
        expense.shares.toSortedMap().forEach { (memberId, share) ->
            rows.add(listOf(
                SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(expense.createdAt)),
                expense.title, expense.category, money(expense.amount), expense.paidByName,
                members.firstOrNull { it.uid == memberId }?.name ?: "Former member", money(share)
            ))
        }
    }
    val reports = reportMembers(expenses, members, settlements)
    val totalExpenses = expenses.sumOf { it.amount }
    val pending = reports.sumOf { (-it.net).coerceAtLeast(0.0) }
    rows.add(emptyList())
    rows.add(listOf("FINAL SUMMARY"))
    rows.add(listOf("Total group expenses", money(totalExpenses)))
    rows.add(listOf("Confirmed settlements", money(settlements.filter { it.status == "confirmed" }.sumOf { it.amount })))
    rows.add(listOf("Pending settlement requests", money(settlements.filter { it.status == "pending" }.sumOf { it.amount })))
    rows.add(listOf("Outstanding to settle", money(pending)))
    rows.add(emptyList())
    rows.add(listOf("Member", "Total paid", "Expense share", "Net balance", "Status"))
    reports.forEach { report ->
        val status = when {
            report.net > 0.009 -> "Gets back"
            report.net < -0.009 -> "Owes"
            else -> "Settled"
        }
        rows.add(listOf(report.member.name, money(report.paid), money(report.share), money(report.net), status))
    }
    rows.add(emptyList())
    rows.add(listOf("WHO OWES WHOM"))
    rows.add(listOf("From (owes)", "To (receives)", "Amount"))
    val suggestedPayments = reportSettlementSuggestions(reports)
    if (suggestedPayments.isEmpty()) rows.add(listOf("All balances are settled"))
    else suggestedPayments.forEach { payment -> rows.add(listOf(payment.from.name, payment.to.name, money(payment.amount))) }
    rows.add(emptyList())
    rows.add(listOf("SETTLEMENT HISTORY (INDIVIDUAL RECORDS)"))
    rows.add(listOf("Settlement ID", "Created", "From / payer", "To / receiver", "Amount", "Status", "Requested by", "Confirmed at", "Confirmed by", "Confirmation mode"))
    rows.addAll(settlementLedgerRows(settlements, members))
    if (settlements.isEmpty()) rows.add(listOf("No settlement records found"))
    return "\uFEFF" + rows.joinToString("\r\n") { row -> row.joinToString(",") { csvCell(it) } }
}

/** Creates a formatted XLSX expense report with the final summary beneath the details. */
internal fun buildPanguXlsx(
    groupName: String,
    expenses: List<Expense>,
    members: List<Friend>,
    settlements: List<Settlement> = emptyList(),
    memberEvents: List<MemberEvent> = emptyList(),
    expenseEvents: List<ExpenseEvent> = emptyList(),
    customActivityEvents: List<CustomActivityEvent> = emptyList()
): ByteArray {
    val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
    val rows = mutableListOf<List<Pair<String, Int>>>()
    fun row(vararg cells: String, style: Int = 0) { rows += cells.map { it to style } }
    row("PANGU • EXPENSE REPORT", style = 1)
    row("Group", groupName)
    row("Generated", SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date()))
    require(members.size <= 25) { "Pangu reports support a maximum of 25 group members." }
    val orderedMembers = members
    row(*((listOf("Date & time", "Expense", "Category", "Total", "Paid by") + orderedMembers.map { it.name } + listOf("Split method", "Split details")).toTypedArray()), style = 2)
    expenses.sortedBy { it.createdAt }.forEach { expense ->
        val activeShares = orderedMembers.mapNotNull { member -> expense.shares[member.uid]?.let { member to it } }.filter { it.second > 0.009 }
        val amounts = activeShares.map { it.second }
        val isEqual = amounts.size > 1 && amounts.maxOrNull()!! - amounts.minOrNull()!! < 0.01
        val splitMethod = when { activeShares.isEmpty() -> "Not specified"; amounts.size == 1 -> "Single member"; isEqual -> "Equal split"; else -> "Custom split" }
        val splitDetails = when {
            activeShares.isEmpty() -> "No member shares recorded"
            isEqual -> "₹${money(amounts.first())} each across ${activeShares.size} members"
            else -> activeShares.joinToString("; ") { (member, share) -> "${member.name}: ₹${money(share)}" }
        }
        row(*((listOf(dateFormat.format(Date(expense.createdAt)), expense.title, expense.category, money(expense.amount), expense.paidByName) + orderedMembers.map { member -> money(expense.shares[member.uid] ?: 0.0) } + listOf(splitMethod, splitDetails)).toTypedArray()))
    }
    val reports = reportMembers(expenses, members, settlements)
    val totalExpenses = expenses.sumOf { it.amount }
    val pending = reports.sumOf { (-it.net).coerceAtLeast(0.0) }
    row("")
    row("FINAL SUMMARY", style = 3)
    row("Total group expenses", money(totalExpenses), style = 4)
    row("Confirmed settlements", money(settlements.filter { it.status == "confirmed" }.sumOf { it.amount }))
    row("Pending settlement requests", money(settlements.filter { it.status == "pending" }.sumOf { it.amount }))
    row("Outstanding to settle", money(pending), style = 4)
    row("")
    row("Member", "Total paid", "Expense share", "Net balance", "Status", style = 2)
    reports.forEach { report ->
        val status = when {
            report.net > 0.009 -> "Gets back"
            report.net < -0.009 -> "Owes"
            else -> "Settled"
        }
        row(report.member.name, money(report.paid), money(report.share), money(report.net), status)
    }
    row("")
    row("WHO OWES WHOM", style = 3)
    row("From (owes)", "To (receives)", "Amount", style = 2)
    val suggestedPayments = reportSettlementSuggestions(reports)
    if (suggestedPayments.isEmpty()) row("All balances are settled")
    else suggestedPayments.forEach { payment -> row(payment.from.name, payment.to.name, money(payment.amount)) }
    row("")
    row("SETTLEMENT HISTORY (INDIVIDUAL RECORDS)", style = 3)
    row("Settlement ID", "Created", "From / payer", "To / receiver", "Amount", "Status", "Requested by", "Confirmed at", "Confirmed by", "Confirmation mode", style = 2)
    if (settlements.isEmpty()) row("No settlement records found")
    else settlementLedgerRows(settlements, members).forEach { row(*it.toTypedArray()) }


    // Complete activity audit trail: this is separate from financial totals and
    // includes actions even when the related expense is no longer active.
    row("")
    row("ACTIVITY HISTORY • WHO DID WHAT AND WHEN", style = 3)
    row("Date & time", "Activity type", "Action", "Performed by", "Actor UID", "Related person / member", "Expense / settlement ID", "Amount", "Category / mode", "Details / before → after", "Reason", style = 2)
    data class AuditRow(val timestamp: Long, val cells: List<String>)
    val auditRows = mutableListOf<AuditRow>()
    fun auditTime(timestamp: Long) = if (timestamp > 0L) dateFormat.format(Date(timestamp)) else "Not recorded"
    fun snapshotDetails(snapshot: Map<String, Any>): String {
        if (snapshot.isEmpty()) return "No snapshot recorded"
        val title = snapshot["title"]?.toString().orEmpty()
        val amount = (snapshot["amount"] as? Number)?.toDouble()?.let { "₹${money(it)}" }.orEmpty()
        val category = snapshot["category"]?.toString().orEmpty()
        val payer = (snapshot["paidByName"] ?: snapshot["paidBy"])?.toString().orEmpty()
        val shares = (snapshot["shares"] as? Map<*, *>)?.entries
            ?.joinToString("; ") { "${it.key}: ${it.value}" }.orEmpty()
        return listOf(
            title.takeIf { it.isNotBlank() },
            amount.takeIf { it.isNotBlank() },
            category.takeIf { it.isNotBlank() }?.let { "Category: $it" },
            payer.takeIf { it.isNotBlank() }?.let { "Paid by: $it" },
            shares.takeIf { it.isNotBlank() }?.let { "Shares: $it" }
        ).filterNotNull().joinToString(" • ").ifBlank { snapshot.entries.joinToString("; ") { "${it.key}: ${it.value}" } }
    }
    expenseEvents.forEach { event ->
        val details = when (event.action.lowercase()) {
            "edited" -> "Before: ${snapshotDetails(event.before)} | After: ${snapshotDetails(event.after)}"
            "deleted" -> "Deleted expense snapshot: ${snapshotDetails(event.before)}"
            else -> "After: ${snapshotDetails(event.after)}"
        }
        auditRows += AuditRow(event.createdAt, listOf(
            auditTime(event.createdAt), "Expense", event.action.replace('_', ' ').replaceFirstChar { it.uppercase() },
            event.actorName, event.actorUid, "", event.expenseId, money(event.amount), event.category,
            details, event.reason.ifBlank { if (event.action == "deleted") "Reason not recorded (legacy deletion)" else "" }
        ))
    }
    memberEvents.forEach { event ->
        auditRows += AuditRow(event.createdAt, listOf(
            auditTime(event.createdAt), "Membership", event.action.replace('_', ' ').replaceFirstChar { it.uppercase() },
            event.actorName, event.actorUid, event.targetName, event.id, "", "",
            "Member UID: ${event.targetUid}", event.reason
        ))
    }
    customActivityEvents.forEach { event ->
        auditRows += AuditRow(event.createdAt, listOf(
            auditTime(event.createdAt), "Custom activity", "Note added", event.actorName, "",
            "", event.id, "", "", event.note, ""
        ))
    }
    settlements.forEach { settlement ->
        auditRows += AuditRow(settlement.createdAt, listOf(
            auditTime(settlement.createdAt), "Settlement", "Payment reported / requested",
            settlementActorName(settlement.requestedByUid, members), settlement.requestedByUid,
            "${settlement.fromName} → ${settlement.toName}", settlement.id, money(settlement.amount),
            settlement.confirmationMode.ifBlank { "Not recorded" },
            "Status: ${settlementStatusLabel(settlement)}", ""
        ))
        if (settlement.confirmedAt > 0L) {
            auditRows += AuditRow(settlement.confirmedAt, listOf(
                auditTime(settlement.confirmedAt), "Settlement", "Receipt confirmed",
                settlementActorName(settlement.confirmedByUid, members), settlement.confirmedByUid,
                "${settlement.fromName} → ${settlement.toName}", settlement.id, money(settlement.amount),
                settlement.confirmationMode.ifBlank { "Not recorded" },
                "Recipient confirmation recorded; status: ${settlementStatusLabel(settlement)}", ""
            ))
        }
    }
    if (auditRows.isEmpty()) row("No activity history records found")
    else auditRows.sortedBy { it.timestamp }.forEach { audit -> row(*audit.cells.toTypedArray()) }

    val sheetRows = rows.mapIndexed { rowIndex, cells ->
        val cellXml = cells.mapIndexedNotNull { columnIndex, cell ->
            if (cell.first.isEmpty()) null else {
                val reference = "${excelColumn(columnIndex)}${rowIndex + 1}"
                """<c r="$reference" t="inlineStr" s="${cell.second}"><is><t xml:space="preserve">${xmlEscape(cell.first)}</t></is></c>"""
            }
        }.joinToString("")
        """<row r="${rowIndex + 1}">$cellXml</row>"""
    }.joinToString("")
    val columnsXml = buildString {
        val baseWidths = listOf(20, 30, 18, 15, 22)
        baseWidths.forEachIndexed { index, width ->
            append("""<col min="${index + 1}" max="${index + 1}" width="$width" customWidth="1"/>""")
        }
        orderedMembers.forEachIndexed { index, _ ->
            val column = index + 6
            append("""<col min="$column" max="$column" width="16" customWidth="1"/>""")
        }
        val splitMethodColumn = orderedMembers.size + 6
        val splitDetailsColumn = orderedMembers.size + 7
        append("""<col min="$splitMethodColumn" max="$splitMethodColumn" width="18" customWidth="1"/>""")
        append("""<col min="$splitDetailsColumn" max="$splitDetailsColumn" width="48" customWidth="1"/>""")
        val activityStart = splitDetailsColumn + 1
        listOf(20, 20, 24, 22, 24, 28, 24, 14, 22, 70, 40).forEachIndexed { index, width ->
            val column = activityStart + index
            append("""<col min="$column" max="$column" width="$width" customWidth="1"/>""")
        }
    }
    val worksheet = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
<sheetViews><sheetView workbookViewId="0"><pane ySplit="4" topLeftCell="A5" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews>
<cols>$columnsXml</cols>
<sheetData>$sheetRows</sheetData></worksheet>"""
    val styles = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
<fonts count="4"><font><sz val="11"/><name val="Calibri"/></font><font><b/><sz val="16"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font><font><b/><color rgb="FFFFFFFF"/><name val="Calibri"/></font><font><b/><color rgb="FF0B6E4F"/><name val="Calibri"/></font></fonts>
<fills count="4"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill><fill><patternFill patternType="solid"><fgColor rgb="FF0B6E4F"/><bgColor indexed="64"/></patternFill></fill><fill><patternFill patternType="solid"><fgColor rgb="FFE8F3EE"/><bgColor indexed="64"/></patternFill></fill></fills>
<borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>
<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
<cellXfs count="5"><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/><xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/><xf numFmtId="0" fontId="2" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/><xf numFmtId="0" fontId="3" fillId="3" borderId="0" xfId="0" applyFont="1" applyFill="1"/><xf numFmtId="0" fontId="3" fillId="3" borderId="0" xfId="0" applyFont="1" applyFill="1"/></cellXfs>
</styleSheet>"""
    val files = linkedMapOf(
        "[Content_Types].xml" to """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/><Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/><Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/></Types>""",
        "_rels/.rels" to """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>""",
        "xl/workbook.xml" to """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets><sheet name="Pangu Report" sheetId="1" r:id="rId1"/></sheets></workbook>""",
        "xl/_rels/workbook.xml.rels" to """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/><Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/></Relationships>""",
        "xl/styles.xml" to styles,
        "xl/worksheets/sheet1.xml" to worksheet
    )
    return ByteArrayOutputStream().use { output ->
        ZipOutputStream(output).use { zip ->
            files.forEach { (name, value) ->
                zip.putNextEntry(ZipEntry(name)); zip.write(value.toByteArray(Charsets.UTF_8)); zip.closeEntry()
            }
        }
        output.toByteArray()
    }
}

/** Landscape, paginated PDF with readable expense rows and a member-wise final summary. */
internal fun buildPanguPdf(
    groupName: String,
    expenses: List<Expense>,
    members: List<Friend>,
    settlements: List<Settlement> = emptyList()
): ByteArray {
    require(members.size <= 25) { "Pangu reports support a maximum of 25 group members." }
    val document = PdfDocument()
    val pageWidth = 1684
    val pageHeight = 1191
    val left = 36f
    val baseWidths = floatArrayOf(82f, 170f, 90f, 78f, 112f)
    val splitMethodWidth = 105f
    val splitDetailsWidth = 330f
    val memberWidth = if (members.isEmpty()) 0f else ((pageWidth - 2f * left - baseWidths.sum() - splitMethodWidth - splitDetailsWidth) / members.size).coerceIn(28f, 58f)
    val columns = baseWidths + FloatArray(members.size) { memberWidth } + floatArrayOf(splitMethodWidth, splitDetailsWidth)
    val headers = listOf("DATE & TIME", "EXPENSE", "CATEGORY", "TOTAL", "PAID BY") + members.map { it.name.uppercase(Locale.getDefault()) } + listOf("SPLIT METHOD", "SPLIT DETAILS")
    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 25f; isFakeBoldText = true; color = android.graphics.Color.rgb(16, 40, 32) }
    val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 13f; color = android.graphics.Color.rgb(102, 112, 133) }
    val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 10f; isFakeBoldText = true; color = android.graphics.Color.WHITE }
    val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 11f; color = android.graphics.Color.rgb(52, 64, 84) }
    val boldPaint = Paint(bodyPaint).apply { isFakeBoldText = true; color = android.graphics.Color.rgb(16, 40, 32) }
    val green = android.graphics.Color.rgb(11, 110, 79)
    val pale = android.graphics.Color.rgb(242, 247, 244)
    val dateFormat = SimpleDateFormat("dd MMM yyyy, h:mm a", Locale.getDefault())
    var pageNumber = 0
    lateinit var page: PdfDocument.Page
    lateinit var canvas: android.graphics.Canvas
    var y = 0f

    fun startPage() {
        if (pageNumber > 0) document.finishPage(page)
        pageNumber++
        page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        canvas = page.canvas
        canvas.drawText("Pangu Expense Report", left, 42f, titlePaint)
        canvas.drawText("Group: $groupName", left, 66f, subtitlePaint)
        canvas.drawText("Generated: ${SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())}", left, 86f, subtitlePaint)
        y = 112f
        canvas.drawRect(left, y - 15f, pageWidth - left, y + 7f, Paint().apply { color = green })
        var x = left + 5f
        headers.forEachIndexed { index, header ->
            canvas.drawText(header, x, y, headerPaint)
            x += columns[index]
        }
        y += 25f
    }
    fun nextIfNeeded(height: Float = 19f) {
        if (y + height > pageHeight - 34f) startPage()
    }
    fun drawRow(values: List<String>, index: Int) {
        nextIfNeeded()
        if (index % 2 == 1) canvas.drawRect(left, y - 12f, pageWidth - left, y + 6f, Paint().apply { color = pale })
        var x = left + 5f
        values.forEachIndexed { column, value ->
            val maxWidth = columns[column] - 9f
            var shown = value
            while (shown.isNotEmpty() && bodyPaint.measureText(shown) > maxWidth) shown = shown.dropLast(1)
            if (shown != value && shown.length > 2) shown = shown.dropLast(1) + "…"
            canvas.drawText(shown, x, y, bodyPaint)
            x += columns[column]
        }
        y += 19f
    }

    startPage()
    if (expenses.isEmpty()) {
        canvas.drawText("No expenses recorded.", left + 5f, y + 8f, bodyPaint)
        y += 25f
    } else {
        expenses.sortedBy { it.createdAt }.forEachIndexed { rowIndex, expense ->
            val activeShares = members.mapNotNull { member -> expense.shares[member.uid]?.takeIf { it > 0.009 }?.let { member to it } }
            val amounts = activeShares.map { it.second }
            val equal = amounts.size > 1 && amounts.maxOrNull()!! - amounts.minOrNull()!! < 0.01
            val splitMethod = when { activeShares.isEmpty() -> "Not specified"; amounts.size == 1 -> "Single member"; equal -> "Equal split"; else -> "Custom split" }
            val splitDetails = when {
                activeShares.isEmpty() -> "No member shares recorded"
                equal -> "₹${money(amounts.first())} each across ${activeShares.size} members"
                else -> activeShares.joinToString("; ") { (member, share) -> "${member.name}: ₹${money(share)}" }
            }
            val values = listOf(dateFormat.format(Date(expense.createdAt)), expense.title, expense.category, money(expense.amount), expense.paidByName) +
                members.map { money(expense.shares[it.uid] ?: 0.0) } + listOf(splitMethod, splitDetails)
            drawRow(values, rowIndex)
        }
    }
    nextIfNeeded(120f)
    y += 12f
    canvas.drawRect(left, y - 13f, pageWidth - left, y + 7f, Paint().apply { color = pale })
    canvas.drawText("FINAL SUMMARY", left + 7f, y + 1f, boldPaint)
    y += 25f
    val reports = reportMembers(expenses, members, settlements)
    val totalExpenses = expenses.sumOf { it.amount }
    val pending = reports.sumOf { (-it.net).coerceAtLeast(0.0) }
    canvas.drawText("Total group expenses: ₹${money(totalExpenses)}", left + 5f, y, boldPaint); y += 17f
    canvas.drawText("Confirmed settlements: ₹${money(settlements.filter { it.status == "confirmed" }.sumOf { it.amount })}", left + 5f, y, bodyPaint); y += 17f
    canvas.drawText("Pending settlement requests: ₹${money(settlements.filter { it.status == "pending" }.sumOf { it.amount })}", left + 5f, y, bodyPaint); y += 17f
    canvas.drawText("Outstanding to settle: ₹${money(pending)}", left + 5f, y, boldPaint); y += 22f
    canvas.drawText("MEMBER", left + 5f, y, boldPaint)
    canvas.drawText("TOTAL PAID", left + 205f, y, boldPaint)
    canvas.drawText("EXPENSE SHARE", left + 325f, y, boldPaint)
    canvas.drawText("NET BALANCE", left + 485f, y, boldPaint)
    canvas.drawText("STATUS", left + 625f, y, boldPaint)
    y += 17f
    reports.forEach { report ->
        nextIfNeeded(18f)
        val status = when {
            report.net > 0.009 -> "Gets back"
            report.net < -0.009 -> "Owes"
            else -> "Settled"
        }
        canvas.drawText(report.member.name.take(28), left + 5f, y, bodyPaint)
        canvas.drawText("₹${money(report.paid)}", left + 205f, y, bodyPaint)
        canvas.drawText("₹${money(report.share)}", left + 325f, y, bodyPaint)
        canvas.drawText("₹${money(report.net)}", left + 485f, y, bodyPaint)
        canvas.drawText(status, left + 625f, y, bodyPaint)
        y += 18f
    }
    nextIfNeeded(62f)
    y += 10f
    canvas.drawRect(left, y - 13f, pageWidth - left, y + 7f, Paint().apply { color = pale })
    canvas.drawText("WHO OWES WHOM", left + 7f, y + 1f, boldPaint)
    y += 23f
    canvas.drawText("FROM (OWES)", left + 5f, y, boldPaint)
    canvas.drawText("TO (RECEIVES)", left + 245f, y, boldPaint)
    canvas.drawText("AMOUNT", left + 520f, y, boldPaint)
    y += 17f
    val suggestedPayments = reportSettlementSuggestions(reports)
    if (suggestedPayments.isEmpty()) {
        nextIfNeeded()
        canvas.drawText("All balances are settled.", left + 5f, y, bodyPaint)
        y += 18f
    } else {
        suggestedPayments.forEach { payment ->
            nextIfNeeded()
            canvas.drawText(payment.from.name.take(30), left + 5f, y, bodyPaint)
            canvas.drawText(payment.to.name.take(30), left + 245f, y, bodyPaint)
            canvas.drawText("₹${money(payment.amount)}", left + 520f, y, bodyPaint)
            y += 18f
        }
    }
    nextIfNeeded(55f)
    y += 10f
    canvas.drawRect(left, y - 13f, pageWidth - left, y + 7f, Paint().apply { color = pale })
    canvas.drawText("SETTLEMENT HISTORY (INDIVIDUAL RECORDS)", left + 7f, y + 1f, boldPaint)
    y += 22f
    val ledgerHeaders = listOf("CREATED", "FROM / PAYER", "TO / RECEIVER", "AMOUNT", "STATUS", "REQUESTED BY", "CONFIRMED AT", "CONFIRMED BY")
    val ledgerWidths = floatArrayOf(135f, 150f, 150f, 90f, 230f, 145f, 135f, 145f)
    fun drawLedgerLine(values: List<String>, bold: Boolean = false) {
        nextIfNeeded(19f)
        var x = left + 5f
        values.forEachIndexed { index, value ->
            val paint = if (bold) boldPaint else bodyPaint
            var shown = value
            while (shown.isNotEmpty() && paint.measureText(shown) > ledgerWidths[index] - 8f) shown = shown.dropLast(1)
            if (shown != value && shown.length > 2) shown = shown.dropLast(1) + "…"
            canvas.drawText(shown, x, y, paint)
            x += ledgerWidths[index]
        }
        y += 18f
    }
    drawLedgerLine(ledgerHeaders, true)
    if (settlements.isEmpty()) drawLedgerLine(listOf("No settlement records found"))
    else settlements.sortedBy { it.createdAt }.forEach { settlement ->
        drawLedgerLine(listOf(
            SimpleDateFormat("dd MMM yy HH:mm", Locale.US).format(Date(settlement.createdAt)),
            settlement.fromName.ifBlank { settlementActorName(settlement.fromUid, members) },
            settlement.toName.ifBlank { settlementActorName(settlement.toUid, members) },
            "₹" + money(settlement.amount),
            settlementStatusLabel(settlement),
            settlementActorName(settlement.requestedByUid, members),
            if (settlement.confirmedAt > 0L) SimpleDateFormat("dd MMM yy HH:mm", Locale.US).format(Date(settlement.confirmedAt)) else "Not confirmed / not recorded",
            settlementActorName(settlement.confirmedByUid, members)
        ))
    }
    canvas.drawText("Page $pageNumber", pageWidth - 75f, pageHeight - 18f, subtitlePaint)
    document.finishPage(page)
    return ByteArrayOutputStream().use { output ->
        document.writeTo(output); document.close(); output.toByteArray()
    }
}
