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

import android.content.Context
import de.gematik.ti.erp.app.analytics.tracker.Tracker
import de.gematik.ti.erp.app.base.presentation.RefreshResourcesDependencies
import de.gematik.ti.erp.app.communication.model.CommunicationErpModel
import de.gematik.ti.erp.app.messages.domain.usecase.GetArchivedMessageKeysUseCase
import de.gematik.ti.erp.app.messages.domain.usecase.GetCombinedMessagesAsInAppMessageUseCase
import de.gematik.ti.erp.app.messages.domain.usecase.GetHideCompletedUseCase
import de.gematik.ti.erp.app.messages.domain.usecase.SetCompletedMessageStateUseCase
import de.gematik.ti.erp.app.messages.domain.usecase.SetHideCompletedUseCase
import de.gematik.ti.erp.app.messages.model.InAppMessage
import de.gematik.ti.erp.app.messages.model.LastMessage
import de.gematik.ti.erp.app.messages.model.LastMessageDetails
import de.gematik.ti.erp.app.timestate.TimeState
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.Instant
import org.junit.After
import org.junit.Before
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class CommResV3MessageListControllerTest {

    private val dispatcher = StandardTestDispatcher()

    private val getCombinedMessagesUseCase: GetCombinedMessagesAsInAppMessageUseCase = mockk()
    private val getArchivedMessageKeysUseCase: GetArchivedMessageKeysUseCase = mockk()
    private val getHideCompletedUseCase: GetHideCompletedUseCase = mockk()
    private val setCompletedMessageStateUseCase: SetCompletedMessageStateUseCase = mockk(relaxed = true)
    private val context: Context = mockk(relaxed = true)
    private val refreshDependencies = RefreshResourcesDependencies(
        getProfileByIdUseCase = mockk { every { this@mockk.invoke(any()) } returns emptyFlow() },
        getProfilesUseCase = mockk { every { this@mockk.invoke() } returns emptyFlow() },
        getActiveProfileUseCase = mockk { every { this@mockk.invoke() } returns emptyFlow() },
        chooseAuthenticationDataUseCase = mockk(relaxed = true),
        networkStatusTracker = mockk { every { networkStatus } returns flowOf(true) },
        biometricAuthenticator = mockk(relaxed = true),
        downloadAllResourcesUseCase = mockk(relaxed = true)
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        every { context.resources.configuration.locales[0].language } returns "de"
        every { getArchivedMessageKeysUseCase.invoke() } returns flowOf(emptySet())
        every { getHideCompletedUseCase.invoke() } returns flowOf(false)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun controller() = CommResV3MessageListController(
        getCombinedMessagesAsInAppMessageUseCase = getCombinedMessagesUseCase,
        getArchivedMessageKeysUseCase = getArchivedMessageKeysUseCase,
        setCompletedMessageStateUseCase = setCompletedMessageStateUseCase,
        getHideCompletedUseCase = getHideCompletedUseCase,
        setHideCompletedUseCase = mockk<SetHideCompletedUseCase>(relaxed = true),
        tracker = mockk<Tracker>(relaxed = true),
        context = context,
        refreshDependencies = refreshDependencies,
        dispatcher = dispatcher
    )

    /** Like the database flow behind the use case: the messages arrive when the test emits them. */
    private val messagesSource = MutableSharedFlow<List<InAppMessage>>()

    // A pull to refresh reloads the list, which must not flash the loading shimmer in between
    @Test
    fun `reloading the messages keeps the current list instead of showing the loading state`() = runTest(dispatcher) {
        every { getCombinedMessagesUseCase.invoke("de") } returns messagesSource
        val controller = controller()
        // Keeps the screen state subscribed, like the screen does
        backgroundScope.launch { controller.screenState.collect() }
        val visibleMessages = { controller.screenState.value.visibleMessages }
        advanceUntilIdle()
        messagesSource.emit(listOf(MESSAGE))
        advanceUntilIdle()
        assertEquals(listOf(MESSAGE), visibleMessages().data)

        controller.retryFetchMessagesList()
        advanceUntilIdle()

        // Until the reloaded messages arrive the current list stays
        assertEquals(listOf(MESSAGE), visibleMessages().data)
        assertFalse(visibleMessages().isLoading)

        messagesSource.emit(listOf(MESSAGE, NEW_MESSAGE))
        advanceUntilIdle()
        assertEquals(listOf(MESSAGE, NEW_MESSAGE), visibleMessages().data)
    }

    @Test
    fun `retrying after an error shows the loading state again`() = runTest(dispatcher) {
        every { getCombinedMessagesUseCase.invoke("de") } returns
            flow { throw IllegalStateException("database not ready") } andThen messagesSource
        val controller = controller()
        // Keeps the screen state subscribed, like the screen does
        backgroundScope.launch { controller.screenState.collect() }
        val visibleMessages = { controller.screenState.value.visibleMessages }
        advanceUntilIdle()
        assertNotNull(visibleMessages().error)

        controller.retryFetchMessagesList()
        advanceUntilIdle()
        assertTrue(visibleMessages().isLoading)

        messagesSource.emit(listOf(MESSAGE))
        advanceUntilIdle()
        assertEquals(listOf(MESSAGE), visibleMessages().data)
    }

    @Test
    fun `total thread count includes completed and filtered out threads`() = runTest(dispatcher) {
        every { getArchivedMessageKeysUseCase.invoke() } returns flowOf(setOf(MESSAGE.archiveKey()))
        every { getHideCompletedUseCase.invoke() } returns flowOf(true)
        every { getCombinedMessagesUseCase.invoke("de") } returns flowOf(listOf(MESSAGE, NEW_MESSAGE))
        val controller = controller()
        backgroundScope.launch { controller.screenState.collect() }
        runCurrent()

        assertEquals(listOf(NEW_MESSAGE), controller.screenState.value.visibleMessages.data)
        assertEquals(2, controller.screenState.value.totalThreadCount)

        controller.onSearchValueChange("no matching threads")
        controller.onSelectionModeChange(true)
        runCurrent()

        assertTrue(controller.screenState.value.visibleMessages.data.orEmpty().isEmpty())
        assertEquals(2, controller.screenState.value.totalThreadCount)
    }

    @Test
    fun `select all stages only matching messages and preserves previously completed messages`() = runTest(dispatcher) {
        val completedKey = "InApp:previously-completed"
        every { getArchivedMessageKeysUseCase.invoke() } returns flowOf(setOf(completedKey))
        every { getCombinedMessagesUseCase.invoke("de") } returns flowOf(listOf(MESSAGE, NEW_MESSAGE))
        val controller = controller()
        backgroundScope.launch { controller.screenState.collect() }
        controller.onSearchValueChange("unterwegs")
        runCurrent()

        controller.onSelectionModeChange(true)
        runCurrent()
        controller.toggleAllVisibleMessages()
        runCurrent()

        assertEquals(setOf(completedKey, NEW_MESSAGE.archiveKey()), controller.screenState.value.pendingCompletedMessageKeys)
        coVerify(exactly = 0) { setCompletedMessageStateUseCase.invoke(any<Set<String>>(), any()) }

        controller.applyArchivedStatusChanges()
        runCurrent()
        coVerify(exactly = 1) { setCompletedMessageStateUseCase.invoke(setOf(NEW_MESSAGE.archiveKey()), true) }
        coVerify(exactly = 0) { setCompletedMessageStateUseCase.invoke(any<Set<String>>(), false) }
    }

    @Test
    fun `select all checkbox deselects visible threads without changing hidden completed threads`() = runTest(dispatcher) {
        every { getArchivedMessageKeysUseCase.invoke() } returns flowOf(setOf(MESSAGE.archiveKey()))
        every { getHideCompletedUseCase.invoke() } returns flowOf(true)
        every { getCombinedMessagesUseCase.invoke("de") } returns flowOf(listOf(MESSAGE, NEW_MESSAGE))
        val controller = controller()
        backgroundScope.launch { controller.screenState.collect() }
        runCurrent()
        controller.onSelectionModeChange(true)
        runCurrent()

        assertEquals(0, controller.screenState.value.selectedThreadCount)
        controller.toggleAllVisibleMessages()
        runCurrent()
        assertEquals(1, controller.screenState.value.selectedThreadCount)
        assertEquals(
            setOf(MESSAGE.archiveKey(), NEW_MESSAGE.archiveKey()),
            controller.screenState.value.pendingCompletedMessageKeys
        )

        controller.toggleAllVisibleMessages()
        runCurrent()
        assertEquals(setOf(MESSAGE.archiveKey()), controller.screenState.value.pendingCompletedMessageKeys)
        assertEquals(0, controller.screenState.value.selectedThreadCount)
    }

    companion object {
        private val MESSAGE = InAppMessage(
            id = "message-1",
            from = "Apotheke am Rathaus",
            text = "Ihre Bestellung ist da.",
            timeState = TimeState.ShowDate(timestamp = Instant.parse("2026-10-15T10:00:00Z")),
            prescriptionsCount = 1,
            tag = "",
            isUnread = false,
            lastMessage = LastMessage(
                profile = CommunicationErpModel.CommunicationProfile.ErxCommunicationReply,
                lastMessageDetails = LastMessageDetails(
                    content = "Ihre Bestellung ist da.",
                    pickUpCodeDMC = null,
                    pickUpCodeHR = null,
                    link = null
                )
            ),
            messageProfile = CommunicationErpModel.CommunicationProfile.ErxCommunicationReply,
            version = "3",
            threadOrderId = "order-1",
            threadStart = Instant.parse("2026-10-15T09:00:00Z"),
            threadEnd = Instant.parse("2026-10-15T10:00:00Z")
        )
        private val NEW_MESSAGE = MESSAGE.copy(id = "message-2", threadOrderId = "order-2", text = "Ihre Lieferung ist unterwegs.")
    }
}
