package com.splitmate.app

/**
 * Calculates one member's net position using the app's existing balance convention:
 * positive means the group owes the member; negative means the member owes the group.
 */
object GroupBalanceCalculator {
    fun balanceFor(
        uid: String,
        expenses: List<Expense>,
        settlements: List<Settlement>
    ): Double {
        var balance = 0.0
        expenses.forEach { expense ->
            if (expense.paidBy == uid) balance += expense.amount
            balance -= expense.shares[uid] ?: 0.0
        }
        settlements.forEach { settlement ->
            if (settlement.fromUid == uid) balance += settlement.amount
            if (settlement.toUid == uid) balance -= settlement.amount
        }
        return balance
    }

    fun canLeave(balance: Double): Boolean = kotlin.math.abs(balance) < 0.01
}
