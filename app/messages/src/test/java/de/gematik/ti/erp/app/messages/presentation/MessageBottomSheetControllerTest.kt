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

import de.gematik.ti.erp.app.messages.domain.model.OrderUseCaseData
import de.gematik.ti.erp.app.messages.domain.usecase.GetDispenseMessagesByTaskIdUseCase
import de.gematik.ti.erp.app.messages.domain.usecase.GetMessageUsingOrderIdUseCase
import de.gematik.ti.erp.app.messages.domain.usecase.GetRepliedMessagesUseCase
import de.gematik.ti.erp.app.messages.domain.usecase.GetReplyMessagesByTaskIdUseCase
import de.gematik.ti.erp.app.mocks.order.model.TASK_ID
import de.gematik.ti.erp.app.mocks.order.model.communicationDataReply
import de.gematik.ti.erp.app.utils.uistate.UiState.Companion.isDataState
import de.gematik.ti.erp.app.utils.uistate.UiState.Companion.isEmptyState
import de.gematik.ti.erp.app.utils.uistate.UiState.Companion.isErrorState
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.Clock
import org.junit.After
import org.junit.Before
import org.junit.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class MessageBottomSheetControllerTest {
    private val dispatcher = StandardTestDispatcher()
    private val testScope = TestScope(dispatcher)

    private val getMessageUsingOrderIdUseCase = mockk<GetMessageUsingOrderIdUseCase>()
    private val getRepliedMessagesUseCase = mockk<GetRepliedMessagesUseCase>()
    private val getDispenseMessagesByTaskIdUseCase = mockk<GetDispenseMessagesByTaskIdUseCase>()
    private val getReplyMessagesByTaskIdUseCase = mockk<GetReplyMessagesByTaskIdUseCase>()

    private val order = OrderUseCaseData.OrderDetail(
        orderId = ORDER_ID,
        taskDetailedBundles = emptyList(),
        sentOn = Clock.System.now(),
        pharmacy = OrderUseCaseData.Pharmacy(name = "Apotheke", id = PHARMACY_ID)
    )
    private val replies = (1..300).map { communicationDataReply(communicationId = "reply-$it", telematikId = PHARMACY_ID) }

    @Before
    fun setup() {
        Dispatchers.setMain(dispatcher)
        every { getMessageUsingOrderIdUseCase(ORDER_ID) } returns flowOf(order)
        every { getRepliedMessagesUseCase(ORDER_ID, PHARMACY_ID) } returns flowOf(replies)
        every { getDispenseMessagesByTaskIdUseCase(TASK_ID) } returns flowOf(order)
        every { getReplyMessagesByTaskIdUseCase(TASK_ID) } returns flowOf(replies)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun controller(communicationId: String, orderId: String?, taskId: String?) =
        MessageBottomSheetController(
            communicationId = communicationId,
            orderId = orderId,
            taskId = taskId,
            getMessageUsingOrderIdUseCase = getMessageUsingOrderIdUseCase,
            getRepliedMessagesUseCase = getRepliedMessagesUseCase,
            getDispenseMessagesByTaskIdUseCase = getDispenseMessagesByTaskIdUseCase,
            getReplyMessagesByTaskIdUseCase = getReplyMessagesByTaskIdUseCase
        )

    @Test
    fun `finds the selected message of an order among many replies`() = testScope.runTest {
        val controller = controller("reply-250", orderId = ORDER_ID, taskId = null)
        advanceUntilIdle()

        val content = controller.content.value
        assertEquals(true, content.isDataState)
        assertEquals("reply-250", content.data?.message?.communicationId)
        assertEquals(PHARMACY_ID, content.data?.order?.pharmacy?.id)
    }

    @Test
    fun `finds the selected reply of a task without an order`() = testScope.runTest {
        val controller = controller("reply-7", orderId = null, taskId = TASK_ID)
        advanceUntilIdle()

        assertEquals(true, controller.content.value.isDataState)
        assertEquals("reply-7", controller.content.value.data?.message?.communicationId)
    }

    @Test
    fun `an empty order id falls back to the task`() = testScope.runTest {
        val controller = controller("reply-7", orderId = "", taskId = TASK_ID)
        advanceUntilIdle()

        assertEquals("reply-7", controller.content.value.data?.message?.communicationId)
    }

    @Test
    fun `is empty when the message is not part of the order`() = testScope.runTest {
        val controller = controller("unknown", orderId = ORDER_ID, taskId = null)
        advanceUntilIdle()

        assertEquals(true, controller.content.value.isEmptyState)
    }

    @Test
    fun `is empty without an order id and a task id`() = testScope.runTest {
        val controller = controller("reply-1", orderId = null, taskId = null)
        advanceUntilIdle()

        assertEquals(true, controller.content.value.isEmptyState)
    }

    @Test
    fun `is an error when loading fails`() = testScope.runTest {
        every { getMessageUsingOrderIdUseCase(ORDER_ID) } returns flow { error("db failure") }

        val controller = controller("reply-1", orderId = ORDER_ID, taskId = null)
        advanceUntilIdle()

        assertEquals(true, controller.content.value.isErrorState)
    }

    private companion object {
        const val ORDER_ID = "order-1"
        const val PHARMACY_ID = "3-01.2.2023001.16.103"
    }
}
