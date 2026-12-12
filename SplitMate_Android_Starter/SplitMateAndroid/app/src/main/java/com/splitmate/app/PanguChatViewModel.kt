package com.splitmate.app

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.DocumentSnapshot
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class PanguChatUiState(
    val isLoading: Boolean = true,
    val isPosting: Boolean = false,
    val isOnline: Boolean = true,
    val error: String? = null,
    val loadingOlder: Boolean = false,
    val hasMore: Boolean = true,
    val servedFromCache: Boolean = false
)

class PanguChatViewModel(
    context: Context,
    private val groupId: String,
    val currentUid: String,
    private val currentName: String,
    private val repository: PanguChatRepository = PanguChatRepository()
) : ViewModel() {
    private val appContext = context.applicationContext
    private val _messagesFlow = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messagesFlow: StateFlow<List<ChatMessage>> = _messagesFlow.asStateFlow()

    private val _groupFlow = MutableStateFlow<PanguGroupDoc?>(null)
    val groupFlow: StateFlow<PanguGroupDoc?> = _groupFlow.asStateFlow()
    private val _groupSpendPaise = MutableStateFlow(0L)
    val groupSpendPaise: StateFlow<Long> = _groupSpendPaise.asStateFlow()

    private val _uiState = MutableStateFlow(PanguChatUiState())
    val uiState: StateFlow<PanguChatUiState> = _uiState.asStateFlow()

    private var lastDocument: DocumentSnapshot? = null
    private val pendingExpenseIds = linkedSetOf<String>()

    init {
        observeGroup()
        observeGroupSpend()
        observeConnectivity()
        loadInitialPage()
    }

    private fun observeGroupSpend() {
        viewModelScope.launch {
            repository.observeGroupSpendPaise(groupId)
                .catch { failure -> _uiState.update { state -> state.copy(error = state.error ?: "Group spend unavailable: ${failure.message}") } }
                .collectLatest { _groupSpendPaise.value = it }
        }
    }
    private fun observeGroup() {
        viewModelScope.launch {
            repository.observeGroup(groupId)
                .catch { failure -> _uiState.update { state -> state.copy(error = state.error ?: "Group summary unavailable: ${failure.message}") } }
                .collectLatest { _groupFlow.value = it }
        }
    }

    private fun observeConnectivity() {
        val manager = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        viewModelScope.launch {
            connectivity(manager).collectLatest { online ->
                _uiState.update { it.copy(isOnline = online) }
                if (online) retryPendingExpenses()
            }
        }
    }

    private fun connectivity(manager: ConnectivityManager) = callbackFlow {
        fun connected(): Boolean {
            val network = manager.activeNetwork ?: return false
            val capabilities = manager.getNetworkCapabilities(network) ?: return false
            return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        }
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { trySend(connected()) }
            override fun onLost(network: Network) { trySend(connected()) }
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                trySend(capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                    capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED))
            }
        }
        trySend(connected())
        manager.registerDefaultNetworkCallback(callback)
        awaitClose { runCatching { manager.unregisterNetworkCallback(callback) } }
    }

    fun loadInitialPage() {
        if (_messagesFlow.value.isNotEmpty()) return
        loadPage(older = false)
    }

    fun loadOlderMessages() = loadPage(older = true)

    private fun loadPage(older: Boolean) {
        val current = _uiState.value
        if (older && (current.loadingOlder || !current.hasMore)) return
        if (!older && !current.isLoading) return
        _uiState.update {
            if (older) it.copy(loadingOlder = true, error = null)
            else it.copy(isLoading = true, error = null)
        }
        viewModelScope.launch {
            runCatching {
                repository.getMessagesPaginated(groupId, 20L, if (older) lastDocument else null)
            }.onSuccess { page ->
                lastDocument = page.lastDocument
                _messagesFlow.update { existing ->
                    if (older) (page.messages + existing).distinctBy { it.id }
                    else (existing + page.messages).distinctBy { it.id }
                }
                _uiState.update {
                    it.copy(isLoading = false, loadingOlder = false, hasMore = page.hasMore,
                        servedFromCache = page.servedFromCache, error = null)
                }
                if (page.messages.any { it is ChatMessage.ExpenseCard && it.isPending }) retryPendingExpenses()
            }.onFailure { failure ->
                _uiState.update { it.copy(isLoading = false, loadingOlder = false,
                    error = failure.localizedMessage ?: "Unable to load chat.") }
            }
        }
    }

    fun postMessage(text: String) {
        val body = text.trim()
        if (body.isEmpty()) return
        val message = ChatMessage.Text(
            senderUid = currentUid, senderName = currentName, text = body, isPending = true
        )
        _messagesFlow.update { it + message }
        _uiState.update { it.copy(isPosting = true, error = null) }
        runCatching { repository.enqueueTextMessage(groupId, message, onSynced = {
                _messagesFlow.update { list -> list.map { if (it.id == message.id) message.copy(isPending = false) else it } }
            }, onFailure = { failure ->
                _uiState.update { it.copy(error = failure.localizedMessage ?: "Message sync failed; it remains queued.") }
            }) }
            .onFailure { failure ->
                _messagesFlow.update { list -> list.filterNot { it.id == message.id } }
                _uiState.update { it.copy(isPosting = false, error = failure.localizedMessage ?: "Message could not be queued.") }
            }
        _uiState.update { it.copy(isPosting = false) }
    }

    fun postExpense(
        description: String,
        totalPaise: Long,
        paidById: String,
        memberShares: Map<String, Long>
    ) {
        val validation = validateShares(totalPaise, paidById, memberShares)
        if (validation != null) {
            _uiState.update { it.copy(error = validation) }
            return
        }
        val group = _groupFlow.value
        val payerName = group?.members?.firstOrNull { it.uid == paidById }?.name ?: currentName
        val expense = ChatMessage.ExpenseCard(
            senderUid = currentUid, senderName = currentName,
            title = description.trim().ifBlank { "Group expense" },
            totalPaise = totalPaise, payerUid = paidById, payerName = payerName,
            sharesPaise = memberShares, isPending = true
        )
        _messagesFlow.update { it + expense }
        pendingExpenseIds += expense.id
        _uiState.update { it.copy(isPosting = true, error = null) }
        if (_uiState.value.isOnline) {
            commitPendingExpense(expense)
        } else {
            repository.enqueueExpenseDraft(groupId, expense)
            _uiState.update { it.copy(isPosting = false, error = "Saved as a pending expense. It will sync when you're online.") }
        }
    }

    private fun validateShares(totalPaise: Long, paidById: String, shares: Map<String, Long>): String? {
        if (totalPaise <= 0L) return "Expense total must be greater than zero."
        if (paidById.isBlank()) return "Select who paid."
        if (shares.isEmpty() || shares.keys.any { it.isBlank() }) return "Add at least one member share."
        if (shares.values.any { it < 0L }) return "Shares cannot be negative."
        val sum = try { shares.values.fold(0L) { sum, value -> Math.addExact(sum, value) } }
        catch (_: ArithmeticException) { return "The share total is too large." }
        if (sum != totalPaise) return "Shares total ₹${formatPaise(sum)} but expense is ₹${formatPaise(totalPaise)}."
        val deltas = mutableMapOf(paidById to totalPaise)
        shares.forEach { (uid, share) ->
            deltas[uid] = try { Math.subtractExact(deltas[uid] ?: 0L, share) }
            catch (_: ArithmeticException) { return "Expense balance is too large." }
        }
        if (deltas.values.fold(0L) { sum, value -> Math.addExact(sum, value) } != 0L) return "Expense does not balance to zero."
        return null
    }

    private fun commitPendingExpense(expense: ChatMessage.ExpenseCard) {
        viewModelScope.launch {
            runCatching { repository.commitExpense(groupId, expense) }
                .onSuccess {
                    pendingExpenseIds.remove(expense.id)
                    _messagesFlow.update { list ->
                        list.map { if (it.id == expense.id) expense.copy(isPending = false) else it }
                    }
                    _uiState.update { it.copy(isPosting = false, error = null) }
                }
                .onFailure { failure ->
                    if (!_uiState.value.isOnline) repository.enqueueExpenseDraft(groupId, expense)
                    _uiState.update { it.copy(isPosting = false,
                        error = if (!_uiState.value.isOnline) "Expense saved offline; it will retry automatically."
                        else (failure.localizedMessage ?: "Expense sync failed. It remains pending.")) }
                }        }
    }

    private fun retryPendingExpenses() {
        if (!_uiState.value.isOnline) return
        val pending = _messagesFlow.value.filterIsInstance<ChatMessage.ExpenseCard>()
            .filter { it.isPending || it.id in pendingExpenseIds }
        pending.forEach { expense -> commitPendingExpense(expense) }
    }

    fun settleUp(recipientId: String, amountPaise: Long, upiTxId: String) {
        val group = _groupFlow.value
        val recipient = group?.members?.firstOrNull { it.uid == recipientId }
        if (recipient == null || amountPaise <= 0L || upiTxId.isBlank()) {
            _uiState.update { it.copy(error = "A valid recipient, amount and UPI transaction ID are required.") }
            return
        }
        if (!_uiState.value.isOnline) {
            _uiState.update { it.copy(error = "Settlement confirmation requires a connection. Your payment reference has not been recorded yet.") }
            return
        }
        val payerBalance = group.netBalances[currentUid] ?: 0L
        val recipientBalance = group.netBalances[recipientId] ?: 0L
        if (payerBalance > -amountPaise || recipientBalance < amountPaise) {
            _uiState.update { it.copy(error = "That amount does not match the current group balances.") }
            return
        }
        val optimistic = ChatMessage.SettlementRequest(
            senderUid = currentUid, senderName = currentName,
            payerUid = currentUid, payerName = currentName,
            payeeUid = recipientId, payeeName = recipient.name,
            amountPaise = amountPaise, status = "settled",
            transactionReference = upiTxId.trim(), isPending = true
        )
        _messagesFlow.update { it + optimistic }
        viewModelScope.launch {
            runCatching {
                repository.commitSettlement(groupId, currentUid, currentName, recipientId,
                    recipient.name, amountPaise, upiTxId, currentUid)
            }.onSuccess { committed ->
                _messagesFlow.update { list ->
                    list.map { if (it.id == optimistic.id || (it is ChatMessage.SettlementRequest &&
                        it.transactionReference == upiTxId)) committed else it }
                }
                _uiState.update { it.copy(error = null) }
            }.onFailure { failure ->
                _messagesFlow.update { list -> list.filterNot { it.id == optimistic.id } }
                _uiState.update { it.copy(error = failure.localizedMessage ?: "Settlement was not recorded.") }
            }
        }
    }

    fun dismissError() = _uiState.update { it.copy(error = null) }

    private fun formatPaise(paise: Long): String =
        java.text.NumberFormat.getNumberInstance(java.util.Locale("en", "IN")).format(paise / 100.0)
}
