package com.splitmate.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GroupBalanceCalculatorTest {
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
}
