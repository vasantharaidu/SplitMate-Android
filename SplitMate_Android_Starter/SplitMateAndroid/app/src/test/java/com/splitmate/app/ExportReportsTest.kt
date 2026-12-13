package com.splitmate.app

import org.junit.Assert.assertTrue
import org.junit.Test

class ExportReportsTest {
    @Test
    fun pendingSettlementRequestsDoNotChangeBalances() {
        val members = listOf(Friend("alice", "Alice"), Friend("bob", "Bob"))
        val expenses = listOf(Expense(amount = 100.0, paidBy = "alice", shares = mapOf("alice" to 40.0, "bob" to 60.0)))
        val settlements = listOf(Settlement(fromUid = "bob", toUid = "alice", amount = 500.0, status = "pending"))
        val csv = buildPanguCsv("Test", expenses, members, settlements)
        assertTrue(csv.contains("\"Alice\",\"100.00\",\"40.00\",\"60.00\",\"Gets back\""))
        assertTrue(csv.contains("\"Bob\",\"0.00\",\"60.00\",\"-60.00\",\"Owes\""))
        assertTrue(csv.contains("\"Pending settlement requests\",\"500.00\""))
        assertTrue(csv.contains("\"Outstanding to settle\",\"60.00\""))
        assertTrue(csv.contains("\"SETTLEMENT HISTORY (INDIVIDUAL RECORDS)\""))
        assertTrue(csv.contains("\"Bob\",\"Alice\",\"500.00\",\"Pending\""))
    }

    @Test
    fun confirmedSettlementAdjustsBalances() {
        val members = listOf(Friend("alice", "Alice"), Friend("bob", "Bob"))
        val expenses = listOf(Expense(amount = 100.0, paidBy = "alice", shares = mapOf("alice" to 40.0, "bob" to 60.0)))
        val settlements = listOf(Settlement(fromUid = "bob", toUid = "alice", amount = 25.0, status = "confirmed"))
        val csv = buildPanguCsv("Test", expenses, members, settlements)
        assertTrue(csv.contains("\"Alice\",\"100.00\",\"40.00\",\"35.00\",\"Gets back\""))
        assertTrue(csv.contains("\"Bob\",\"0.00\",\"60.00\",\"-35.00\",\"Owes\""))
        assertTrue(csv.contains("\"Confirmed\""))
    }
}
