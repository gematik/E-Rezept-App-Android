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

package de.gematik.ti.erp.app.messages.ui.components

import de.gematik.ti.erp.app.messages.ui.model.MessageType.DISPENSE
import de.gematik.ti.erp.app.messages.ui.model.MessageType.REPLY
import de.gematik.ti.erp.app.mocks.messages.model.MessageMocks.MOCK_MESSAGE_01
import de.gematik.ti.erp.app.mocks.messages.model.MessageMocks.MOCK_MESSAGE_02
import de.gematik.ti.erp.app.mocks.messages.model.MessageMocks.MOCK_ORDER_DETAIL
import de.gematik.ti.erp.app.utils.uistate.UiState
import kotlinx.datetime.Instant
import org.junit.Test
import kotlin.test.assertEquals

class CombineMessagesAndSortTest {

    private val order = UiState.Data(
        MOCK_ORDER_DETAIL.copy(
            sentOn = Instant.parse("2026-10-12T10:00:00Z"),
            taskDetailedBundles = emptyList()
        )
    )

    @Test
    fun `replies are sorted oldest first and the dispense request is on top`() {
        val olderReply = MOCK_MESSAGE_01.copy(sentOn = Instant.parse("2026-10-12T11:00:00Z"))
        val newerReply = MOCK_MESSAGE_02.copy(sentOn = Instant.parse("2026-10-12T12:00:00Z"))

        val result = combineMessagesAndSort(listOf(olderReply, newerReply), order)

        assertEquals(listOf(DISPENSE, REPLY, REPLY), result.map { it.type })
        assertEquals(listOf(olderReply, newerReply), result.mapNotNull { it.message })
    }

    // A pharmacy clock running behind can date a reply before the dispense request it answers
    @Test
    fun `dispense request stays on top when a reply has an earlier timestamp`() {
        val earlierReply = MOCK_MESSAGE_01.copy(sentOn = Instant.parse("2026-10-12T09:00:00Z"))

        val result = combineMessagesAndSort(listOf(earlierReply), order)

        assertEquals(listOf(DISPENSE, REPLY), result.map { it.type })
    }
}
