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

package de.gematik.ti.erp.app.redeem.ui.preview

import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import de.gematik.ti.erp.app.pharmacy.model.OrderOptionErpModel
import de.gematik.ti.erp.app.redeem.model.RequiredContactFields
import de.gematik.ti.erp.app.redeem.model.ContactValidationState
import de.gematik.ti.erp.app.shippingInfo.model.ShippingInfoErpModel

data class ShippingContactPreviewData(
    val name: String,
    val contactValidationState: ContactValidationState,
    val fieldRequirements: RequiredContactFields,
    val shippingContact: ShippingInfoErpModel
)

class RedeemEditShippingPreviewParameter : PreviewParameterProvider<ShippingContactPreviewData> {

    override val values: Sequence<ShippingContactPreviewData>
        get() = sequenceOf(
            ShippingContactPreviewData(
                name = "ValidShippingState",
                contactValidationState = ContactValidationState.Valid(OrderOptionErpModel.Online),
                fieldRequirements = RequiredContactFields.getRequiredFieldsForOrderOption(OrderOptionErpModel.Online),
                shippingContact = ShippingInfoErpModel(
                    name = "John Doe",
                    firstname = "John",
                    lastname = "Doe",
                    country = "DE",
                    street = "123 Main St",
                    zip = "12345",
                    city = "Metropolis",
                    phone = "+49 555 1234",
                    mail = "john.doe@example.com",
                    deliveryInfo = "Leave at the front door"
                )
            ),
            ShippingContactPreviewData(
                name = "InvalidShippingState",
                contactValidationState = ContactValidationState.Invalid(
                    selectedOrderOption = OrderOptionErpModel.Online,
                    errors = setOf(
                        ContactValidationState.Error.InvalidFirstName,
                        ContactValidationState.Error.InvalidLastName,
                        ContactValidationState.Error.InvalidStreet,
                        ContactValidationState.Error.InvalidPostalCode,
                        ContactValidationState.Error.InvalidCity,
                        ContactValidationState.Error.InvalidPhoneNumber,
                        ContactValidationState.Error.InvalidMail,
                        ContactValidationState.Error.InvalidDeliveryInformation
                    )
                ),
                fieldRequirements = RequiredContactFields.getRequiredFieldsForOrderOption(OrderOptionErpModel.Online),
                shippingContact = ShippingInfoErpModel(
                    name = "!@#$%^&*()",
                    firstname = "!@#$",
                    lastname = "%^&*()",
                    country = "@@",
                    street = "@#@#",
                    zip = "1",
                    city = "@",
                    phone = "#$#$",
                    mail = "not-an-email",
                    deliveryInfo = "!!#@!@#"
                )
            ),
            ShippingContactPreviewData(
                name = "ErrorShippingState",
                contactValidationState = ContactValidationState.Invalid(
                    selectedOrderOption = OrderOptionErpModel.Pickup,
                    errors = setOf(
                        ContactValidationState.Error.EmptyPhoneNumber
                    )
                ),
                fieldRequirements = RequiredContactFields.getRequiredFieldsForOrderOption(OrderOptionErpModel.Pickup),
                shippingContact = ShippingInfoErpModel(
                    name = "",
                    firstname = "",
                    lastname = "",
                    country = "",
                    street = "",
                    zip = "",
                    city = "",
                    phone = "",
                    mail = "",
                    deliveryInfo = ""
                )
            )
        )
}
