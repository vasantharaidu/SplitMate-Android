package com.splitmate.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DebtSimplifierTest {
    private val a = Friend("a", "A")
    private val b = Friend("b", "B")
    private val c = Friend("c", "C")
    private val d = Friend("d", "D")

    @Test
    fun settlesOneDebtorAgainstOneCreditor() {
        val result = DebtSimplifier.suggestions(
            members = listOf(a, b),
            balances = mapOf("a" to -40.0, "b" to 40.0)
        )

        assertEquals(1, result.size)
        assertEquals("a", result.single().from.uid)
        assertEquals("b", result.single().to.uid)
        assertEquals(40.0, result.single().amount, 0.000001)
    }

    @Test
    fun settlesMultipleDebtorsAndCreditors() {
        val result = DebtSimplifier.suggestions(
            members = listOf(a, b, c, d),
            balances = mapOf("a" to -30.0, "b" to -20.0, "c" to 25.0, "d" to 25.0)
        )

        assertEquals(3, result.size)
        assertEquals(25.0, result[0].amount, 0.000001)
        assertEquals("a", result[0].from.uid)
        assertEquals("c", result[0].to.uid)
        assertEquals(5.0, result[1].amount, 0.000001)
        assertEquals("a", result[1].from.uid)
        assertEquals("d", result[1].to.uid)
        assertEquals(20.0, result[2].amount, 0.000001)
        assertEquals("b", result[2].from.uid)
        assertEquals("d", result[2].to.uid)
    }

    @Test
    fun includesFormerMemberBalancesWhenTheyArePassedToSettlementCalculation() {
        val formerMember = Friend("former", "Former member")
        val result = DebtSimplifier.suggestions(
            members = listOf(a, formerMember),
            balances = mapOf("a" to 1920.0, "former" to -1920.0)
        )

        assertEquals(1, result.size)
        assertEquals("former", result.single().from.uid)
        assertEquals("a", result.single().to.uid)
        assertEquals(1920.0, result.single().amount, 0.000001)
    }

    @Test
    fun returnsNoSuggestionsWhenEveryoneIsSettled() {
        val result = DebtSimplifier.suggestions(
            members = listOf(a, b, c),
            balances = mapOf("a" to 0.0, "b" to 0.0, "c" to 0.0)
        )

        assertTrue(result.isEmpty())
    }

    @Test
    fun ignoresBalancesAtOrBelowExistingOnePaiseThreshold() {
        val result = DebtSimplifier.suggestions(
            members = listOf(a, b),
            balances = mapOf("a" to -0.009, "b" to 0.009)
        )

        assertTrue(result.isEmpty())
    }
    @Test
    fun refusesSuggestionsWhenExpenseSplitsLeaveGroupSpendUnallocated() {
        val result = DebtSimplifier.suggestions(
            members = listOf(a, b),
            // The positive balance represents group spend that was not allocated to member shares.
            balances = mapOf("a" to 8296.50, "b" to -1200.0)
        )

        assertTrue(result.isEmpty())
    }

    @Test
    fun refusesSuggestionsWhenBalanceMapContainsUnknownMember() {
        val result = DebtSimplifier.suggestions(
            members = listOf(a, b),
            balances = mapOf("a" to -40.0, "b" to 40.0, "unknown" to -8296.50)
        )

        assertTrue(result.isEmpty())
    }

}
