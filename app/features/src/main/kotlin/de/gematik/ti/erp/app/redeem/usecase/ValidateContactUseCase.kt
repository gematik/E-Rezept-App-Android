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

package de.gematik.ti.erp.app.redeem.usecase

import de.gematik.ti.erp.app.Requirement
import de.gematik.ti.erp.app.pharmacy.model.OrderOptionErpModel
import de.gematik.ti.erp.app.redeem.model.RequiredContactFields
import de.gematik.ti.erp.app.redeem.model.ContactValidationRules.CityRegex
import de.gematik.ti.erp.app.redeem.model.ContactValidationRules.CountryRegex
import de.gematik.ti.erp.app.redeem.model.ContactValidationRules.HintRegex
import de.gematik.ti.erp.app.redeem.model.ContactValidationRules.MailRegex
import de.gematik.ti.erp.app.redeem.model.ContactValidationRules.NamePartRegex
import de.gematik.ti.erp.app.redeem.model.ContactValidationRules.PostalCodeRegex
import de.gematik.ti.erp.app.redeem.model.ContactValidationRules.StreetRegex
import de.gematik.ti.erp.app.redeem.model.ContactValidationRules.isValidE164Phone
import de.gematik.ti.erp.app.redeem.model.ContactValidationState
import de.gematik.ti.erp.app.redeem.model.ContactValidationState.Error.EmptyCity
import de.gematik.ti.erp.app.redeem.model.ContactValidationState.Error.EmptyCountry
import de.gematik.ti.erp.app.redeem.model.ContactValidationState.Error.EmptyFirstName
import de.gematik.ti.erp.app.redeem.model.ContactValidationState.Error.EmptyLastName
import de.gematik.ti.erp.app.redeem.model.ContactValidationState.Error.EmptyPhoneNumber
import de.gematik.ti.erp.app.redeem.model.ContactValidationState.Error.EmptyPostalCode
import de.gematik.ti.erp.app.redeem.model.ContactValidationState.Error.InvalidCity
import de.gematik.ti.erp.app.redeem.model.ContactValidationState.Error.InvalidCountry
import de.gematik.ti.erp.app.redeem.model.ContactValidationState.Error.InvalidFirstName
import de.gematik.ti.erp.app.redeem.model.ContactValidationState.Error.InvalidLastName
import de.gematik.ti.erp.app.redeem.model.ContactValidationState.Error.InvalidMail
import de.gematik.ti.erp.app.redeem.model.ContactValidationState.Error.InvalidPhoneNumber
import de.gematik.ti.erp.app.redeem.model.ContactValidationState.Error.InvalidPostalCode
import de.gematik.ti.erp.app.shippingInfo.model.ShippingInfoErpModel

@Requirement(
    "O.Source_1#10", // replacement for O.Source_1#4
    sourceSpecification = "BSI-eRp-ePA",
    rationale = "analyse the user input of shipping contact data"
)
class ValidateContactUseCase {
    operator fun invoke(
        contact: ShippingInfoErpModel,
        selectedOrderOption: OrderOptionErpModel?
    ): ContactValidationState {
        val requirements = RequiredContactFields.getRequiredFieldsForOrderOption(selectedOrderOption)

        val errors = buildSet {
            val trimmedPhone = contact.phone.trim().filterNot { it.isWhitespace() }
            val trimmedMail = contact.mail.trim()

            val trimmedFirstname = contact.firstname.trim()
            val trimmedLastname = contact.lastname.trim()

            val trimmedStreet = contact.street.trim()
            val trimmedZip = contact.zip.trim()
            val trimmedCity = contact.city.trim()
            val trimmedCountry = contact.country.trim()

            val trimmedDeliveryInfo = contact.deliveryInfo.trim()

            validate(trimmedPhone.isEmpty() && requirements.isPhoneRequired, EmptyPhoneNumber)
            validate(trimmedPhone.isNotEmpty() && !isValidE164Phone(contact.phone), InvalidPhoneNumber)

            validate(trimmedMail.isEmpty() && requirements.isMailRequired, ContactValidationState.Error.EmptyMail)
            validate(trimmedMail.isNotEmpty() && !trimmedMail.matches(MailRegex), InvalidMail)

            validate(trimmedFirstname.isEmpty() && requirements.isFirstNameRequired, EmptyFirstName)
            validate(trimmedFirstname.isNotEmpty() && !trimmedFirstname.matches(NamePartRegex), InvalidFirstName)

            validate(trimmedLastname.isEmpty() && requirements.isLastNameRequired, EmptyLastName)
            validate(trimmedLastname.isNotEmpty() && !trimmedLastname.matches(NamePartRegex), InvalidLastName)

            validate(trimmedStreet.isEmpty() && requirements.isStreetRequired, ContactValidationState.Error.EmptyStreet)
            validate(trimmedStreet.isNotEmpty() && !trimmedStreet.matches(StreetRegex), ContactValidationState.Error.InvalidStreet)

            validate(trimmedZip.isEmpty() && requirements.isPostalCodeRequired, EmptyPostalCode)
            validate(trimmedZip.isNotEmpty() && !trimmedZip.matches(PostalCodeRegex), InvalidPostalCode)

            validate(trimmedCity.isEmpty() && requirements.isCityRequired, EmptyCity)
            validate(trimmedCity.isNotEmpty() && !trimmedCity.matches(CityRegex), InvalidCity)

            validate(trimmedCountry.isEmpty() && requirements.isCountryRequired, EmptyCountry)
            validate(trimmedCountry.isNotEmpty() && !trimmedCountry.matches(CountryRegex), InvalidCountry)

            validate(
                trimmedDeliveryInfo.isEmpty() && requirements.isDeliveryInfoRequired,
                ContactValidationState.Error.EmptyDeliveryInformation
            )
            validate(
                trimmedDeliveryInfo.isNotEmpty() && !trimmedDeliveryInfo.matches(HintRegex),
                ContactValidationState.Error.InvalidDeliveryInformation
            )
        }

        return if (errors.isEmpty()) {
            ContactValidationState.Valid(selectedOrderOption)
        } else {
            ContactValidationState.Invalid(selectedOrderOption, errors)
        }
    }

    private fun MutableSet<ContactValidationState.Error>.validate(
        condition: Boolean,
        error: ContactValidationState.Error
    ) {
        if (condition) add(error)
    }
}
