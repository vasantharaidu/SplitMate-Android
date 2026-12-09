package com.splitmate.app

/**
 * Represents the one app-level dialog or overlay that may be active at a time.
 *
 * Account authentication remains a separate screen flow because it replaces
 * the signed-in app content rather than behaving like a modal dialog.
 */
sealed interface PanguDialogState {
    data object None : PanguDialogState
    data object CreateGroup : PanguDialogState
    data class DeleteExpense(val expense: Expense) : PanguDialogState
    data object Exit : PanguDialogState
    data object LeaveGroup : PanguDialogState
    data class RemoveMember(val member: Friend) : PanguDialogState
    data class EditExpense(val expense: Expense) : PanguDialogState
}
