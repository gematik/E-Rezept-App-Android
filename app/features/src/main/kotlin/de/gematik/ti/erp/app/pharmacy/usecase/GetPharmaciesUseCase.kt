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

package de.gematik.ti.erp.app.pharmacy.usecase

import de.gematik.ti.erp.app.pharmacy.model.PharmacyErpModel
import de.gematik.ti.erp.app.pharmacy.repository.PharmacyRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

private const val LAST_USED_PHARMACIES_COUNT = 5

class GetPharmaciesUseCase(
    private val repository: PharmacyRepository,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    operator fun invoke(): Flow<List<PharmacyErpModel>> = repository.loadPharmacies()
        .map { pharmacies ->
            val favourites = pharmacies
                .filter { it.isFavorite }
                .sortedByDescending { it.lastUsed }
            val remainingListItemSlots = LAST_USED_PHARMACIES_COUNT - favourites.size
            if (remainingListItemSlots > 0) {
                val oftenUsed = pharmacies
                    .filter { it.isOftenUsed && !it.isFavorite }
                    .sortedByDescending { it.lastUsed }
                    .take(remainingListItemSlots)
                favourites + oftenUsed
            } else {
                favourites
            }
        }
        .flowOn(dispatcher)
}
