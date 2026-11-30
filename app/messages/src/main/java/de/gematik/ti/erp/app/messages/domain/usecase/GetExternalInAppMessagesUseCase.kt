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

package de.gematik.ti.erp.app.messages.domain.usecase

import de.gematik.ti.erp.app.messages.mapper.OrderToInAppMessageMapper
import de.gematik.ti.erp.app.messages.model.InAppMessage
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlin.time.Duration.Companion.milliseconds

class GetExternalInAppMessagesUseCase(
    private val getMessagesUseCase: GetMessagesUseCase,
    private val orderToInAppMessageMapper: OrderToInAppMessageMapper,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    // A sync writes many rows in a row, every write re-emits all orders; only the settled state is of interest
    @OptIn(FlowPreview::class)
    operator fun invoke(): Flow<List<InAppMessage>> =
        getMessagesUseCase.observeOrders()
            .debounce(ORDERS_DEBOUNCE_MILLIS.milliseconds)
            .map { orders ->
                orders.map(orderToInAppMessageMapper::map)
                    .sortedByDescending { it.timeState.timestamp }
            }
            .distinctUntilChanged()
            .flowOn(dispatcher)

    private companion object {
        const val ORDERS_DEBOUNCE_MILLIS = 150
    }
}
