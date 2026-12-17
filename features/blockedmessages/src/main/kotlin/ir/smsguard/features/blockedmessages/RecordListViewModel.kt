package ir.smsguard.features.blockedmessages

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import ir.smsguard.core.common.TimeProvider
import ir.smsguard.detection.model.MessageClassification
import ir.smsguard.domain.models.DetectionRecord
import ir.smsguard.domain.models.FeedbackType
import ir.smsguard.domain.models.HistoryFilter
import ir.smsguard.domain.models.HistorySort
import ir.smsguard.domain.repositories.MessageRepository
import ir.smsguard.domain.usecases.RecordOperations
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

enum class DateRange(val days: Int?) { ALL(null), TODAY(1), WEEK(7), MONTH(30) }

/** User editable filter; converted to a [HistoryFilter] for the repository. */
data class ListFilter(
    val query: String = "",
    val senderKey: String? = null,
    val senderLabel: String? = null,
    val dateRange: DateRange = DateRange.ALL,
    val minScore: Int = 0,
    val classifications: Set<MessageClassification> = emptySet(),
    val sort: HistorySort = HistorySort.NEWEST,
) {
    val active: Boolean get() = senderKey != null || dateRange != DateRange.ALL || minScore > 0 || classifications.isNotEmpty() || sort != HistorySort.NEWEST
}

enum class ListEvent { FEEDBACK_SAVED, SENDER_ALLOWED, SENDER_BLOCKED, DELETED }

/** Shared logic for the blocked-messages and history screens. */
@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
abstract class RecordListViewModel(
    private val messageRepository: MessageRepository,
    private val operations: RecordOperations,
    private val time: TimeProvider,
    private val onlyBlocked: Boolean,
    initialSenderKey: String? = null,
) : ViewModel() {

    private val _filter = MutableStateFlow(ListFilter(senderKey = initialSenderKey, senderLabel = initialSenderKey))
    val filter: StateFlow<ListFilter> = _filter.asStateFlow()

    private val _events = Channel<ListEvent>(Channel.BUFFERED)
    val events: Flow<ListEvent> = _events.receiveAsFlow()

    val items: Flow<PagingData<DetectionRecord>> = _filter
        .debounce(250)
        .flatMapLatest { f ->
            val hf = toHistoryFilter(f)
            if (onlyBlocked) messageRepository.blocked(hf) else messageRepository.history(hf)
        }
        .cachedIn(viewModelScope)

    private fun toHistoryFilter(f: ListFilter): HistoryFilter {
        val from = f.dateRange.days?.let { days ->
            time.today().minusDays((days - 1).toLong()).atStartOfDay(time.zone()).toInstant().toEpochMilli()
        }
        return HistoryFilter(
            query = f.query,
            sender = f.senderKey,
            classifications = f.classifications,
            onlyDismissed = onlyBlocked,
            minScore = f.minScore,
            fromMillis = from,
            sort = f.sort,
        )
    }

    fun updateFilter(transform: (ListFilter) -> ListFilter) {
        _filter.value = transform(_filter.value)
    }

    fun feedback(id: Long, type: FeedbackType) = launch(ListEvent.FEEDBACK_SAVED) { operations.feedback(id, type) }

    fun allowSender(record: DetectionRecord) = launch(ListEvent.SENDER_ALLOWED) { operations.allowSender(record.sender ?: record.senderKey ?: return@launch) }

    fun blockSender(record: DetectionRecord) = launch(ListEvent.SENDER_BLOCKED) { operations.blockSender(record.sender ?: record.senderKey ?: return@launch) }

    fun delete(id: Long) = launch(ListEvent.DELETED) { operations.delete(id) }

    private fun launch(event: ListEvent, block: suspend () -> Unit) {
        viewModelScope.launch {
            block()
            _events.send(event)
        }
    }
}
