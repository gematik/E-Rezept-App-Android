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

package de.gematik.ti.erp.app.database.datastore.featuretoggle

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RoomBackendSelectorTest {

    private var migrationRequiredCalls = 0

    private fun TestScope.selector(
        isDataPortedToRoom: Flow<Boolean>,
        isMigrationRequired: () -> Boolean = { true }
    ) = RoomBackendSelector(
        scope = backgroundScope,
        isDataPortedToRoom = { isDataPortedToRoom },
        isMigrationRequired = {
            migrationRequiredCalls++
            isMigrationRequired()
        }
    ).also { runCurrent() }

    @Test
    fun `uses room when the data is ported`() = runTest {
        val selector = selector(flowOf(true))

        assertTrue(selector.isEnabled())
        assertEquals(0, migrationRequiredCalls)
    }

    @Test
    fun `uses room when no migration is required`() = runTest {
        val selector = selector(flowOf(false), isMigrationRequired = { false })

        assertTrue(selector.isEnabled())
    }

    @Test
    fun `uses realm until the data is ported`() = runTest {
        val isPorted = MutableStateFlow(false)
        val selector = selector(isPorted)

        assertFalse(selector.isEnabled())

        isPorted.value = true
        runCurrent()

        assertTrue(selector.isEnabled())
    }

    @Test
    fun `answers without reading the storage again`() = runTest {
        val selector = selector(flowOf(false))

        repeat(100) { selector.isEnabled() }

        assertEquals(1, migrationRequiredCalls)
    }

    @Test
    fun `uses room right away when the migration is completed`() = runTest {
        val selector = selector(MutableStateFlow(false))

        selector.onDataPortedToRoom()

        assertTrue(selector.isEnabled())
    }

    @Test
    fun `stays with room once it is selected`() = runTest {
        val isPorted = MutableStateFlow(false)
        val selector = selector(isPorted)

        selector.onDataPortedToRoom()
        isPorted.value = false
        runCurrent()

        assertTrue(selector.isEnabled())
    }

    @Test
    fun `uses realm when neither the porting flag nor the migration state can be read`() = runTest {
        val selector = selector(
            isDataPortedToRoom = flow { throw IllegalStateException("datastore") },
            isMigrationRequired = { throw IllegalStateException("realm") }
        )

        assertFalse(selector.isEnabled())
    }

    @Test
    fun `waits for the first decision when asked before it is loaded`() {
        val scope = CoroutineScope(Dispatchers.Default)
        try {
            val selector = RoomBackendSelector(
                scope = scope,
                isDataPortedToRoom = { flowOf(true) },
                isMigrationRequired = { true }
            )

            assertTrue(selector.isEnabled())
        } finally {
            scope.cancel()
        }
    }
}
