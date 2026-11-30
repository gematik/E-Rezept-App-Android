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

import io.github.aakira.napier.Napier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transformWhile
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

/**
 * Decides whether the database bridges use Room or Realm, without blocking the caller.
 *
 * Every bridge asks for every database operation, so the decision must not be read from storage each time: a
 * blocking read per operation starves the dispatcher threads when many flows are created at once (e.g. the message
 * list) and freezes the main thread when it asks at the same time.
 *
 * The decision is loaded once in the background and follows the porting flag afterwards. Room stays selected once
 * it is: data written to Room must never be routed to Realm again. Only a caller asking before the first decision is
 * loaded waits for it.
 */
class RoomBackendSelector(
    scope: CoroutineScope,
    private val isDataPortedToRoom: () -> Flow<Boolean>,
    private val isMigrationRequired: suspend () -> Boolean
) : RoomFeatureToggle {

    // null until the first decision is loaded
    private val useRoom = MutableStateFlow<Boolean?>(null)

    init {
        scope.launch {
            isDataPortedToRoom()
                .catch { e ->
                    Napier.e(e) { "error on reading whether the data is ported to room" }
                    emit(false)
                }
                .map { isPorted -> isPorted || !isMigrationRequiredOrTrue() }
                .transformWhile { isRoom ->
                    emit(isRoom)
                    !isRoom
                }
                .collect { isRoom -> useRoom.update { current -> current == true || isRoom } }
        }
    }

    override fun isEnabled(): Boolean =
        useRoom.value ?: runBlocking { useRoom.filterNotNull().first() }

    override fun onDataPortedToRoom() {
        useRoom.value = true
    }

    private suspend fun isMigrationRequiredOrTrue(): Boolean =
        runCatching { isMigrationRequired() }.getOrDefault(true)
}
