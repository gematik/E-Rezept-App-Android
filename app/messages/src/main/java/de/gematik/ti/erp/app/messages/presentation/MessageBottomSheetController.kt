/*
 * Copyright (Change Date see Readme), gematik GmbH
 *
 * Licensed under the EUPL, Version 1.2 or - as soon they will be approved by the
 * European Commission – subsequent versions of the EUPL (the "Licence").
 * You may not use this work except in compliance with the Licence.
 *
 * You find a copy of the Licence in the "Licence" file or at
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the Licence is distributed on an "AS IS" basis,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either expressed or implied.
 * In case of changes by gematik GmbH find details in the "Readme" file.
 *
 * See the Licence for the specific language governing permissions and limitations under the Licence.
 *
 * *******
 *
 * For additional notes and disclaimer from gematik and in case of changes by gematik find details in the "Readme" file.
 */

package de.gematik.ti.erp.app.messages.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import de.gematik.ti.erp.app.base.Controller
import de.gematik.ti.erp.app.messages.domain.model.OrderUseCaseData
import de.gematik.ti.erp.app.messages.domain.usecase.GetDispenseMessagesByTaskIdUseCase
import de.gematik.ti.erp.app.messages.domain.usecase.GetMessageUsingOrderIdUseCase
import de.gematik.ti.erp.app.messages.domain.usecase.GetRepliedMessagesUseCase
import de.gematik.ti.erp.app.messages.domain.usecase.GetReplyMessagesByTaskIdUseCase
import de.gematik.ti.erp.app.messages.mapper.toMessage
import de.gematik.ti.erp.app.messages.mapper.toMessageList
import de.gematik.ti.erp.app.utils.uistate.UiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import org.kodein.di.compose.rememberInstance

@Stable
data class MessageBottomSheetContent(
    val order: OrderUseCaseData.OrderDetail,
    val message: OrderUseCaseData.Message
)

/**
 * Loads the one message the bottom sheet shows. The sheet is opened with identifiers only, because an order can
 * have hundreds of communications that must not be put into a navigation route.
 *
 * A message of an order is looked up by [orderId], a reply without an order by [taskId].
 */
@Stable
class MessageBottomSheetController(
    private val communicationId: String,
    private val orderId: String?,
    private val taskId: String?,
    private val getMessageUsingOrderIdUseCase: GetMessageUsingOrderIdUseCase,
    private val getRepliedMessagesUseCase: GetRepliedMessagesUseCase,
    private val getDispenseMessagesByTaskIdUseCase: GetDispenseMessagesByTaskIdUseCase,
    private val getReplyMessagesByTaskIdUseCase: GetReplyMessagesByTaskIdUseCase
) : Controller() {
    private val _content = MutableStateFlow<UiState<MessageBottomSheetContent>>(UiState.Loading())
    val content: StateFlow<UiState<MessageBottomSheetContent>> = _content.asStateFlow()

    init {
        load()
    }

    fun load() {
        controllerScope.launch {
            _content.value = UiState.Loading()
            _content.value = try {
                findContent()?.let { UiState.Data(it) } ?: UiState.Empty()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                UiState.Error(e)
            }
        }
    }

    private suspend fun findContent(): MessageBottomSheetContent? =
        when {
            !orderId.isNullOrEmpty() -> findInOrder(orderId)
            !taskId.isNullOrEmpty() -> findForTask(taskId)
            else -> null
        }

    private suspend fun findInOrder(orderId: String): MessageBottomSheetContent? {
        val order = getMessageUsingOrderIdUseCase(orderId).firstOrNull() ?: return null
        val message = getRepliedMessagesUseCase(orderId, order.pharmacy.id).firstOrNull()
            .orEmpty()
            .toMessageList(order)
            .firstOrNull { it.communicationId == communicationId }
            ?: return null
        return MessageBottomSheetContent(order, message)
    }

    private suspend fun findForTask(taskId: String): MessageBottomSheetContent? {
        val order = getDispenseMessagesByTaskIdUseCase(taskId).firstOrNull() ?: return null
        val message = getReplyMessagesByTaskIdUseCase(taskId).firstOrNull()
            .orEmpty()
            .map { it.toMessage(taskIds = listOf(taskId), isTaskIdCountMatching = false) }
            .firstOrNull { it.communicationId == communicationId }
            ?: return null
        return MessageBottomSheetContent(order, message)
    }
}

@Composable
fun rememberMessageBottomSheetController(
    communicationId: String,
    orderId: String?,
    taskId: String?
): MessageBottomSheetController {
    val getMessageUsingOrderIdUseCase by rememberInstance<GetMessageUsingOrderIdUseCase>()
    val getRepliedMessagesUseCase by rememberInstance<GetRepliedMessagesUseCase>()
    val getDispenseMessagesByTaskIdUseCase by rememberInstance<GetDispenseMessagesByTaskIdUseCase>()
    val getReplyMessagesByTaskIdUseCase by rememberInstance<GetReplyMessagesByTaskIdUseCase>()
    val controller = remember(communicationId, orderId, taskId) {
        MessageBottomSheetController(
            communicationId = communicationId,
            orderId = orderId,
            taskId = taskId,
            getMessageUsingOrderIdUseCase = getMessageUsingOrderIdUseCase,
            getRepliedMessagesUseCase = getRepliedMessagesUseCase,
            getDispenseMessagesByTaskIdUseCase = getDispenseMessagesByTaskIdUseCase,
            getReplyMessagesByTaskIdUseCase = getReplyMessagesByTaskIdUseCase
        )
    }
    controller.CancelScopeOnDispose()
    return controller
}
