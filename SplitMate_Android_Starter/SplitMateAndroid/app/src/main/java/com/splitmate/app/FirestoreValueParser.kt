package com.splitmate.app

/**
 * Normalizes Firestore numeric maps without assuming every stored number is a Double.
 * Firestore may expose integral values as Int/Long and decimal values as Double.
 * Invalid entries are excluded so the ledger reconciliation guard can stop unsafe nudges.
 */
internal object FirestoreValueParser {
    fun toDoubleMap(value: Any?): Map<String, Double> {
        val source = value as? Map<*, *> ?: return emptyMap()
        return source.mapNotNull { (key, rawValue) ->
            val memberId = key as? String ?: return@mapNotNull null
            val amount = (rawValue as? Number)?.toDouble()
                ?.takeIf { it.isFinite() }
                ?: return@mapNotNull null
            memberId to amount
        }.toMap()
    }
}
