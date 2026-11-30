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

package de.gematik.ti.erp.app.redeem.model

import de.gematik.ti.erp.app.pharmacy.model.OrderOptionErpModel

sealed class RequiredContactFields(
    val isFirstNameRequired: Boolean,
    val isLastNameRequired: Boolean,
    val isCountryRequired: Boolean,
    val isStreetRequired: Boolean,
    val isPostalCodeRequired: Boolean,
    val isCityRequired: Boolean,
    val isPhoneRequired: Boolean = true,
    val isMailRequired: Boolean = false,
    val isDeliveryInfoRequired: Boolean = false
) {
    data object Pickup : RequiredContactFields(
        isFirstNameRequired = false,
        isLastNameRequired = false,
        isCountryRequired = false,
        isStreetRequired = false,
        isPostalCodeRequired = false,
        isCityRequired = false
    )

    data object Delivery : RequiredContactFields(
        isFirstNameRequired = true,
        isLastNameRequired = true,
        isCountryRequired = true,
        isStreetRequired = true,
        isPostalCodeRequired = true,
        isCityRequired = true
    )

    data object Online : RequiredContactFields(
        isFirstNameRequired = true,
        isLastNameRequired = true,
        isCountryRequired = true,
        isStreetRequired = true,
        isPostalCodeRequired = true,
        isCityRequired = true
    )

    companion object {
        fun getRequiredFieldsForOrderOption(selectedOrderOption: OrderOptionErpModel?): RequiredContactFields =
            when (selectedOrderOption) {
                OrderOptionErpModel.Pickup -> Pickup
                OrderOptionErpModel.Delivery -> Delivery
                OrderOptionErpModel.Online -> Online
                null -> Pickup
            }
    }
}
