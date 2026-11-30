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

import de.gematik.ti.erp.app.pharmacy.model.OrderOptionErpModel
import de.gematik.ti.erp.app.redeem.model.ContactValidationState
import de.gematik.ti.erp.app.redeem.model.ContactValidationState.Error
import de.gematik.ti.erp.app.shippingInfo.model.ShippingInfoErpModel
import kotlin.test.Test
import kotlin.test.assertEquals

private val VALID_CONTACT = ShippingInfoErpModel(
    name = "John Doe",
    firstname = "John",
    lastname = "Doe",
    street = "Main Street 123",
    zip = "12345",
    city = "Berlin",
    country = "DE",
    phone = "+49301234567",
    mail = "john.doe@example.com",
    deliveryInfo = "Please ring the bell"
)

private val EMPTY_CONTACT = ShippingInfoErpModel()

private val INVALID_CONTACT = ShippingInfoErpModel(
    name = "!",
    firstname = "!",
    lastname = "!",
    street = "AB",
    zip = "12",
    city = "A",
    country = "GER",
    phone = "0049",
    mail = "invalid-email",
    deliveryInfo = ":)"
)

private val EMPTY_ERRORS_PICKUP = setOf(Error.EmptyPhoneNumber)

private val EMPTY_ERRORS_DELIVERY_AND_ONLINE = setOf(
    Error.EmptyFirstName,
    Error.EmptyLastName,
    Error.EmptyCountry,
    Error.EmptyStreet,
    Error.EmptyPostalCode,
    Error.EmptyCity,
    Error.EmptyPhoneNumber
)

private val INVALID_ERRORS = setOf(
    Error.InvalidFirstName,
    Error.InvalidLastName,
    Error.InvalidCountry,
    Error.InvalidStreet,
    Error.InvalidPostalCode,
    Error.InvalidCity,
    Error.InvalidPhoneNumber,
    Error.InvalidMail,
    Error.InvalidDeliveryInformation
)

class ValidateContactUseCaseTest {
    private val useCase = ValidateContactUseCase()

    @Test
    fun `pickup with empty contact returns Invalid with only EmptyPhoneNumber`() {
        val result = useCase(EMPTY_CONTACT, OrderOptionErpModel.Pickup)
        assertEquals(ContactValidationState.Invalid(OrderOptionErpModel.Pickup, EMPTY_ERRORS_PICKUP), result)
    }

    @Test
    fun `pickup with invalid contact returns Invalid with all invalid errors`() {
        val result = useCase(INVALID_CONTACT, OrderOptionErpModel.Pickup)
        assertEquals(ContactValidationState.Invalid(OrderOptionErpModel.Pickup, INVALID_ERRORS), result)
    }

    @Test
    fun `pickup with valid contact returns Valid`() {
        val result = useCase(VALID_CONTACT, OrderOptionErpModel.Pickup)
        assertEquals(ContactValidationState.Valid(OrderOptionErpModel.Pickup), result)
    }

    @Test
    fun `delivery with empty contact returns Invalid with all required empty errors`() {
        val result = useCase(EMPTY_CONTACT, OrderOptionErpModel.Delivery)
        assertEquals(ContactValidationState.Invalid(OrderOptionErpModel.Delivery, EMPTY_ERRORS_DELIVERY_AND_ONLINE), result)
    }

    @Test
    fun `delivery with invalid contact returns Invalid with all invalid errors`() {
        val result = useCase(INVALID_CONTACT, OrderOptionErpModel.Delivery)
        assertEquals(ContactValidationState.Invalid(OrderOptionErpModel.Delivery, INVALID_ERRORS), result)
    }

    @Test
    fun `delivery with valid contact returns Valid`() {
        val result = useCase(VALID_CONTACT, OrderOptionErpModel.Delivery)
        assertEquals(ContactValidationState.Valid(OrderOptionErpModel.Delivery), result)
    }

    @Test
    fun `online with empty contact returns Invalid with all required empty errors`() {
        val result = useCase(EMPTY_CONTACT, OrderOptionErpModel.Online)
        assertEquals(ContactValidationState.Invalid(OrderOptionErpModel.Online, EMPTY_ERRORS_DELIVERY_AND_ONLINE), result)
    }

    @Test
    fun `online with invalid contact returns Invalid with all invalid errors`() {
        val result = useCase(INVALID_CONTACT, OrderOptionErpModel.Online)
        assertEquals(ContactValidationState.Invalid(OrderOptionErpModel.Online, INVALID_ERRORS), result)
    }

    @Test
    fun `online with valid contact returns Valid`() {
        val result = useCase(VALID_CONTACT, OrderOptionErpModel.Online)
        assertEquals(ContactValidationState.Valid(OrderOptionErpModel.Online), result)
    }

    @Test
    fun `phone number with up to 32 backend characters is valid`() {
        // "+49" -> "0049" (4 chars) + 28 national digits = 32 chars in backend format
        val maxPhone = "+49" + "1".repeat(28)
        val result = useCase(VALID_CONTACT.copy(phone = maxPhone), OrderOptionErpModel.Online)
        assertEquals(ContactValidationState.Valid(OrderOptionErpModel.Online), result)
    }

    @Test
    fun `phone number exceeding 32 backend characters is invalid`() {
        // "+49" -> "0049" (4 chars) + 29 national digits = 33 chars in backend format
        val tooLongPhone = "+49" + "1".repeat(29)
        val result = useCase(VALID_CONTACT.copy(phone = tooLongPhone), OrderOptionErpModel.Online)
        assertEquals(
            ContactValidationState.Invalid(OrderOptionErpModel.Online, setOf(Error.InvalidPhoneNumber)),
            result
        )
    }

    @Test
    fun `phone number with fewer than 4 national digits is invalid`() {
        val tooShortPhone = "+49123"
        val result = useCase(VALID_CONTACT.copy(phone = tooShortPhone), OrderOptionErpModel.Online)
        assertEquals(
            ContactValidationState.Invalid(OrderOptionErpModel.Online, setOf(Error.InvalidPhoneNumber)),
            result
        )
    }

    @Test
    fun `phone number with minimum 4 national digits is valid`() {
        val minPhone = "+491234"
        val result = useCase(VALID_CONTACT.copy(phone = minPhone), OrderOptionErpModel.Online)
        assertEquals(ContactValidationState.Valid(OrderOptionErpModel.Online), result)
    }

    @Test
    fun `phone number with separators dash slash apostrophe or plus inside is invalid`() {
        listOf("+49123-4567", "+49 30 / 1234567", "+49'30'1234567", "+49-30-1234567", "+49+301234567", "-/'")
            .forEach { phone ->
                val result = useCase(VALID_CONTACT.copy(phone = phone), OrderOptionErpModel.Online)
                assertEquals(
                    ContactValidationState.Invalid(OrderOptionErpModel.Online, setOf(Error.InvalidPhoneNumber)),
                    result,
                    "phone: $phone"
                )
            }
    }

    @Test
    fun `phone number with digits and whitespace only is valid`() {
        listOf("+49301234567", "+49 30 1234567").forEach { phone ->
            val result = useCase(VALID_CONTACT.copy(phone = phone), OrderOptionErpModel.Online)
            assertEquals(ContactValidationState.Valid(OrderOptionErpModel.Online), result, "phone: $phone")
        }
    }

    @Test
    fun `phone number with letters or other characters is invalid`() {
        listOf("+49123a4567", "+49123.4567", "+49(123)4567", "+49123*4567").forEach { phone ->
            val result = useCase(VALID_CONTACT.copy(phone = phone), OrderOptionErpModel.Online)
            assertEquals(
                ContactValidationState.Invalid(OrderOptionErpModel.Online, setOf(Error.InvalidPhoneNumber)),
                result,
                "phone: $phone"
            )
        }
    }

    @Test
    fun `plus sign is only valid as leading character of the phone number`() {
        listOf("+49+1234567", "49+1234567", "004930-1234567").forEach { phone ->
            val result = useCase(VALID_CONTACT.copy(phone = phone), OrderOptionErpModel.Online)
            assertEquals(
                ContactValidationState.Invalid(OrderOptionErpModel.Online, setOf(Error.InvalidPhoneNumber)),
                result,
                "phone: $phone"
            )
        }
    }
}
