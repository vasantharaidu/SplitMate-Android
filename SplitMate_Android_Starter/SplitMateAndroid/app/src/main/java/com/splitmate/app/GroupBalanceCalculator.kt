package com.splitmate.app

/**
 * Calculates one member's net position using the app's existing balance convention:
 * positive means the group owes the member; negative means the member owes the group.
 */
object GroupBalanceCalculator {
    /**
     * Builds the full signed ledger for all active and historical members.
     * Pending settlement requests are excluded until the recipient confirms receipt.
     */
    fun balancesFor(
        members: List<Friend>,
        expenses: List<Expense>,
        settlements: List<Settlement>
    ): Map<String, Double> {
        val net = members.associate { it.uid to 0.0 }.toMutableMap()
        expenses.forEach { expense ->
            net[expense.paidBy] = (net[expense.paidBy] ?: 0.0) + expense.amount
            expense.shares.forEach { (memberId, share) ->
                net[memberId] = (net[memberId] ?: 0.0) - share
            }
        }
        settlements.filter { it.status == "confirmed" }.forEach { settlement ->
            net[settlement.fromUid] = (net[settlement.fromUid] ?: 0.0) + settlement.amount
            net[settlement.toUid] = (net[settlement.toUid] ?: 0.0) - settlement.amount
        }
        return net
    }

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
        settlements.filter { it.status == "confirmed" }.forEach { settlement ->
            if (settlement.fromUid == uid) balance += settlement.amount
            if (settlement.toUid == uid) balance -= settlement.amount
        }
        return balance
    }

    fun canLeave(balance: Double): Boolean = kotlin.math.abs(balance) < 0.01
}
