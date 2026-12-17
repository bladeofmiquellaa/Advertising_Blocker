package ir.smsguard.features.blockedmessages

import dagger.hilt.android.lifecycle.HiltViewModel
import ir.smsguard.core.common.TimeProvider
import ir.smsguard.domain.repositories.MessageRepository
import ir.smsguard.domain.usecases.RecordOperations
import javax.inject.Inject

@HiltViewModel
class BlockedMessagesViewModel @Inject constructor(
    messageRepository: MessageRepository,
    operations: RecordOperations,
    time: TimeProvider,
) : RecordListViewModel(messageRepository, operations, time, onlyBlocked = true)
