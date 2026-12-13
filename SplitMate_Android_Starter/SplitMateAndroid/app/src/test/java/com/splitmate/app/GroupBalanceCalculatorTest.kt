package com.splitmate.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GroupBalanceCalculatorTest {
    @Test
    fun selfOnlyExpenseDoesNotCreateAnAmountOwedToThePayer() {
        val expenses = listOf(
            Expense(amount = 250.0, paidBy = "alice", shares = mapOf("alice" to 250.0))
        )

        assertEquals(0.0, GroupBalanceCalculator.balanceFor("alice", expenses, emptyList()), 0.001)
        assertEquals(0.0, GroupBalanceCalculator.balancesFor(listOf(Friend("alice", "Alice")), expenses, emptyList())["alice"]!!, 0.001)
    }

    @Test
    fun payerIsCreditedOnlyForOtherMembersSharesNotTheirOwnShare() {
        val expenses = listOf(
            Expense(amount = 300.0, paidBy = "alice", shares = mapOf("alice" to 100.0, "bob" to 200.0))
        )

        assertEquals(200.0, GroupBalanceCalculator.balanceFor("alice", expenses, emptyList()), 0.001)
        assertEquals(100.0, expenses.sumOf { it.shares["alice"] ?: 0.0 }, 0.001)
    }

    @Test
    fun payerReceivesCreditAndOwnShareIsDeducted() {
        val expenses = listOf(
            Expense(amount = 90.0, paidBy = "alice", shares = mapOf("alice" to 30.0, "bob" to 60.0))
        )

        assertEquals(60.0, GroupBalanceCalculator.balanceFor("alice", expenses, emptyList()), 0.001)
        assertEquals(-60.0, GroupBalanceCalculator.balanceFor("bob", expenses, emptyList()), 0.001)
    }

    @Test
    fun settlementsAdjustBalanceInOppositeDirections() {
        val settlements = listOf(
            Settlement(fromUid = "alice", toUid = "bob", amount = 25.0)
        )

        assertEquals(25.0, GroupBalanceCalculator.balanceFor("alice", emptyList(), settlements), 0.001)
        assertEquals(-25.0, GroupBalanceCalculator.balanceFor("bob", emptyList(), settlements), 0.001)
    }

    @Test
    fun expensesAndSettlementsCanReconcileToZero() {
        val expenses = listOf(
            Expense(amount = 100.0, paidBy = "alice", shares = mapOf("alice" to 50.0, "bob" to 50.0))
        )
        val settlements = listOf(
            Settlement(fromUid = "bob", toUid = "alice", amount = 50.0)
        )

        val balance = GroupBalanceCalculator.balanceFor("bob", expenses, settlements)
        assertEquals(0.0, balance, 0.001)
        assertTrue(GroupBalanceCalculator.canLeave(balance))
    }

    @Test
    fun leaveThresholdRemainsStrictlyBelowOnePaiseUnitOfExistingTolerance() {
        assertTrue(GroupBalanceCalculator.canLeave(0.009))
        assertTrue(GroupBalanceCalculator.canLeave(-0.009))
        assertFalse(GroupBalanceCalculator.canLeave(0.01))
        assertFalse(GroupBalanceCalculator.canLeave(-0.01))
    }

    @Test
    fun groupLedgerUsesMemberNetShareRatherThanTotalGroupSpend() {
        val members = listOf(Friend("payer", "Payer"), Friend("kishore", "Kishore"))
        val expenses = listOf(
            Expense(
                amount = 8296.50,
                paidBy = "payer",
                shares = mapOf("payer" to 2000.0, "kishore" to 6296.50)
            )
        )

        val balances = GroupBalanceCalculator.balancesFor(members, expenses, emptyList())
        val suggestions = DebtSimplifier.suggestions(members, balances)

        assertEquals(6296.50, balances["payer"]!!, 0.001)
        assertEquals(-6296.50, balances["kishore"]!!, 0.001)
        assertEquals(1, suggestions.size)
        assertEquals("kishore", suggestions.single().from.uid)
        assertEquals(6296.50, suggestions.single().amount, 0.001)
        assertTrue(suggestions.single().amount < expenses.sumOf { it.amount })
    }

    @Test
    fun groupLedgerDoesNotApplyPendingSettlementRequests() {
        val members = listOf(Friend("payer", "Payer"), Friend("debtor", "Debtor"))
        val expenses = listOf(
            Expense(amount = 100.0, paidBy = "payer", shares = mapOf("payer" to 40.0, "debtor" to 60.0))
        )
        val pending = listOf(
            Settlement(fromUid = "debtor", toUid = "payer", amount = 25.0, status = "pending")
        )
        val confirmed = listOf(
            Settlement(fromUid = "debtor", toUid = "payer", amount = 25.0, status = "confirmed")
        )

        val pendingBalances = GroupBalanceCalculator.balancesFor(members, expenses, pending)
        val confirmedBalances = GroupBalanceCalculator.balancesFor(members, expenses, confirmed)

        assertEquals(-60.0, pendingBalances["debtor"]!!, 0.001)
        assertEquals(60.0, pendingBalances["payer"]!!, 0.001)
        assertEquals(-35.0, confirmedBalances["debtor"]!!, 0.001)
        assertEquals(35.0, confirmedBalances["payer"]!!, 0.001)
    }

    @Test
    fun individualBalanceIgnoresUnconfirmedSettlementRequests() {
        val expenses = listOf(
            Expense(amount = 100.0, paidBy = "payer", shares = mapOf("payer" to 40.0, "debtor" to 60.0))
        )
        val pending = listOf(
            Settlement(fromUid = "debtor", toUid = "payer", amount = 25.0, status = "pending")
        )
        assertEquals(-60.0, GroupBalanceCalculator.balanceFor("debtor", expenses, pending), 0.001)
        assertEquals(60.0, GroupBalanceCalculator.balanceFor("payer", expenses, pending), 0.001)
    }

    @Test
    fun groupLedgerRetainsFormerMemberBalances() {
        val active = Friend("active", "Active")
        val former = Friend("former", "Former")
        val expenses = listOf(
            Expense(amount = 80.0, paidBy = "active", shares = mapOf("active" to 30.0, "former" to 50.0))
        )

        val balances = GroupBalanceCalculator.balancesFor(listOf(active, former), expenses, emptyList())

        assertEquals(50.0, balances["active"]!!, 0.001)
        assertEquals(-50.0, balances["former"]!!, 0.001)
    }
}
