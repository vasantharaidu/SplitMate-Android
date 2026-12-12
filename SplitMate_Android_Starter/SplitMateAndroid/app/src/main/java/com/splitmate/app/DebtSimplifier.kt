package com.splitmate.app

/**
 * Pure debt-settlement calculations.
 *
 * Balances are signed amounts: negative means the member owes money,
 * positive means the member is owed money. This implementation deliberately
 * preserves the app's existing Double precision and 0.01 threshold so this
 * extraction does not alter existing settlement behaviour.
 */
object DebtSimplifier {
    private const val MIN_SETTLEMENT_AMOUNT = 0.01

    fun suggestions(
        members: List<Friend>,
        balances: Map<String, Double>
    ): List<SettlementSuggestion> {
        // A valid expense ledger must net to zero across all members. If it does not,
        // a missing/invalid expense split could turn total group spend into a false debt.
        val netTotal = balances.values.sum()
        if (!netTotal.isFinite() || kotlin.math.abs(netTotal) >= MIN_SETTLEMENT_AMOUNT) {
            return emptyList()
        }

        val memberIds = members.mapTo(hashSetOf()) { it.uid }
        if (balances.keys.any { it !in memberIds }) return emptyList()

        val debtors = members.mapNotNull { member ->
            (-(balances[member.uid] ?: 0.0))
                .takeIf { it > MIN_SETTLEMENT_AMOUNT }
                ?.let { member to it }
        }.toMutableList()

        val creditors = members.mapNotNull { member ->
            (balances[member.uid] ?: 0.0)
                .takeIf { it > MIN_SETTLEMENT_AMOUNT }
                ?.let { member to it }
        }.toMutableList()

        val result = mutableListOf<SettlementSuggestion>()
        var debtorIndex = 0
        var creditorIndex = 0

        while (debtorIndex < debtors.size && creditorIndex < creditors.size) {
            val amount = minOf(
                debtors[debtorIndex].second,
                creditors[creditorIndex].second
            )
            result += SettlementSuggestion(
                from = debtors[debtorIndex].first,
                to = creditors[creditorIndex].first,
                amount = amount
            )

            debtors[debtorIndex] =
                debtors[debtorIndex].first to (debtors[debtorIndex].second - amount)
            creditors[creditorIndex] =
                creditors[creditorIndex].first to (creditors[creditorIndex].second - amount)

            if (debtors[debtorIndex].second < MIN_SETTLEMENT_AMOUNT) debtorIndex++
            if (creditors[creditorIndex].second < MIN_SETTLEMENT_AMOUNT) creditorIndex++
        }

        return result
    }
}
