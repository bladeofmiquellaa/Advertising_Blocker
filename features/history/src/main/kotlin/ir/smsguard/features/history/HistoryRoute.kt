package ir.smsguard.features.history

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import dagger.hilt.android.lifecycle.HiltViewModel
import ir.smsguard.core.common.TimeProvider
import ir.smsguard.core.localization.R
import ir.smsguard.domain.repositories.MessageRepository
import ir.smsguard.domain.usecases.RecordOperations
import ir.smsguard.features.blockedmessages.RecordListScreen
import ir.smsguard.features.blockedmessages.RecordListViewModel
import javax.inject.Inject

/** Navigation argument carrying an optional sender key to pre-filter the history. */
const val HISTORY_SENDER_ARG = "sender"

@HiltViewModel
class HistoryViewModel @Inject constructor(
    messageRepository: MessageRepository,
    operations: RecordOperations,
    time: TimeProvider,
    savedStateHandle: SavedStateHandle,
) : RecordListViewModel(
    messageRepository,
    operations,
    time,
    onlyBlocked = false,
    initialSenderKey = savedStateHandle.get<String>(HISTORY_SENDER_ARG)?.takeIf { it.isNotBlank() },
)

@Composable
fun HistoryRoute(
    onOpenDetails: (Long) -> Unit,
    snackbarHostState: SnackbarHostState,
    contentPadding: PaddingValues,
    viewModel: HistoryViewModel = hiltViewModel(),
) {
    RecordListScreen(
        viewModel = viewModel,
        onOpenDetails = onOpenDetails,
        emptyText = stringResource(R.string.history_empty),
        showClassificationFilter = true,
        snackbarHostState = snackbarHostState,
        contentPadding = contentPadding,
    )
}
