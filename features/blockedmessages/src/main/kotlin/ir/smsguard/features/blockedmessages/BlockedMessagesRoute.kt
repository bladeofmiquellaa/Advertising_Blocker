package ir.smsguard.features.blockedmessages

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import ir.smsguard.core.localization.R

@Composable
fun BlockedMessagesRoute(
    onOpenDetails: (Long) -> Unit,
    snackbarHostState: SnackbarHostState,
    contentPadding: PaddingValues,
    viewModel: BlockedMessagesViewModel = hiltViewModel(),
) {
    RecordListScreen(
        viewModel = viewModel,
        onOpenDetails = onOpenDetails,
        emptyText = stringResource(R.string.blocked_empty),
        showClassificationFilter = false,
        snackbarHostState = snackbarHostState,
        contentPadding = contentPadding,
    )
}
