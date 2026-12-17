package ir.smsguard.features.senderlists

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import ir.smsguard.detection.reputation.SenderIdentity
import ir.smsguard.domain.models.SenderListEntry
import ir.smsguard.domain.models.SenderListType
import ir.smsguard.domain.models.SenderReputation
import ir.smsguard.domain.repositories.SenderRepository
import ir.smsguard.domain.usecases.ManageSenderListsUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class SenderTab { ALLOWED, BLOCKED, AUTO }

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SenderListsViewModel @Inject constructor(
    private val repository: SenderRepository,
    private val manage: ManageSenderListsUseCase,
) : ViewModel() {
    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _selected = MutableStateFlow<String?>(null)

    val allowed: StateFlow<List<SenderListEntry>> = _query.flatMapLatest { repository.list(SenderListType.ALLOWED, it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val blocked: StateFlow<List<SenderListEntry>> = _query.flatMapLatest { repository.list(SenderListType.BLOCKED, it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val auto: StateFlow<List<SenderReputation>> = _query.flatMapLatest { repository.autoPromotional(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Statistics of the sender currently shown in the detail sheet. */
    val selected: StateFlow<SenderReputation?> = _selected.flatMapLatest { key -> if (key == null) flowOf(null) else repository.observeReputation(key) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _events = Channel<Int>(Channel.BUFFERED)
    val events: Flow<Int> = _events.receiveAsFlow()

    fun setQuery(q: String) {
        _query.value = q
    }

    fun select(key: String?) {
        _selected.value = key
    }

    fun isValid(raw: String) = SenderIdentity.normalize(raw) != null

    fun add(type: SenderListType, raw: String, note: String?) = viewModelScope.launch {
        if (manage.add(type, raw, note)) {
            _events.send(if (type == SenderListType.ALLOWED) ir.smsguard.core.localization.R.string.sender_allowed_done else ir.smsguard.core.localization.R.string.sender_blocked_done)
        }
    }

    fun remove(type: SenderListType, key: String) = viewModelScope.launch { manage.remove(type, key) }

    fun markNotPromotional(key: String) = viewModelScope.launch {
        manage.markNotPromotional(key)
        _events.send(ir.smsguard.core.localization.R.string.done)
    }
}
