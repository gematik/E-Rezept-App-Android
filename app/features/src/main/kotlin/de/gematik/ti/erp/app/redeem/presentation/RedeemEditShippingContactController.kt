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

package de.gematik.ti.erp.app.redeem.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import de.gematik.ti.erp.app.base.Controller
import de.gematik.ti.erp.app.pharmacy.model.OrderOptionErpModel
import de.gematik.ti.erp.app.pharmacy.ui.components.CountryCallingCode
import de.gematik.ti.erp.app.pharmacy.ui.components.getAvailableCountryCallingCodes
import de.gematik.ti.erp.app.pharmacy.ui.components.parsePhoneToCallingCodeAndNationalNumber
import de.gematik.ti.erp.app.pharmacy.usecase.GetOrderStateUseCase
import de.gematik.ti.erp.app.pharmacy.usecase.SaveShippingContactUseCase
import de.gematik.ti.erp.app.redeem.model.ContactValidationState
import de.gematik.ti.erp.app.redeem.model.RequiredContactFields
import de.gematik.ti.erp.app.redeem.ui.model.PhoneInput
import de.gematik.ti.erp.app.redeem.usecase.ValidateContactUseCase
import de.gematik.ti.erp.app.shippingInfo.model.ShippingInfoErpModel
import de.gematik.ti.erp.app.shippingInfo.model.ShippingInfoErpModel.Companion.EmptyShippingInfoErpModel
import de.gematik.ti.erp.app.utils.compose.ComposableEvent
import de.gematik.ti.erp.app.utils.compose.ComposableEvent.Companion.trigger
import de.gematik.ti.erp.app.utils.uistate.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.kodein.di.compose.rememberInstance

/**
 * Screen-scoped controller of the RedeemEditShippingContactScreen.
 *
 * The draft is initialized once from the resolved order contact, including prescription fallback.
 * Later order updates do not overwrite local edits.
 * Saving writes to the database, every other consumer of the shipping contact (e.g. the order state)
 * is updated through the database flow.
 *
 * @param selectedOrderOption the order option from the navigation arguments, null if it is missing (results in an error state)
 */
@Stable
class RedeemEditShippingContactController(
    private val getOrderStateUseCase: GetOrderStateUseCase,
    private val validateContactUseCase: ValidateContactUseCase,
    private val saveShippingContactUseCase: SaveShippingContactUseCase,
    private val selectedOrderOption: OrderOptionErpModel?
) : Controller() {

    private val allCallingCodes = getAvailableCountryCallingCodes()

    private val _uiState = MutableStateFlow<UiState<ShippingInfoErpModel>>(UiState.Loading())

    private val _phoneInput = MutableStateFlow(parsePhone(EmptyShippingInfoErpModel.phone))
    private val _showCountryPicker = MutableStateFlow(false)
    private val _showCallingCodePicker = MutableStateFlow(false)

    val showUnsavedChangesDialogEvent = ComposableEvent<Unit>()
    val navigateBackEvent = ComposableEvent<Unit>()

    val fieldRequirements: RequiredContactFields = RequiredContactFields.getRequiredFieldsForOrderOption(selectedOrderOption)

    val uiState: StateFlow<UiState<ShippingInfoErpModel>> = _uiState.asStateFlow()

    val validationState: StateFlow<ContactValidationState> = _uiState
        .map { state -> validateContactUseCase(state.data ?: EmptyShippingInfoErpModel, selectedOrderOption) }
        .stateIn(
            controllerScope,
            SharingStarted.Eagerly,
            validateContactUseCase(EmptyShippingInfoErpModel, selectedOrderOption)
        )

    val phoneInput: StateFlow<PhoneInput> = _phoneInput.asStateFlow()
    val showCountryPicker: StateFlow<Boolean> = _showCountryPicker.asStateFlow()
    val showCallingCodePicker: StateFlow<Boolean> = _showCallingCodePicker.asStateFlow()

    init {
        if (selectedOrderOption == null) {
            _uiState.value = UiState.Error(IllegalStateException("Missing order option navigation argument"))
        } else {
            controllerScope.launch {
                getOrderStateUseCase()
                    .map { order -> normalizeContact(order.contact) }
                    .catch { _uiState.value = UiState.Error(it) }
                    .collect { contact ->
                        _uiState.value = UiState.Data(contact)
                        _phoneInput.value = parsePhone(contact.phone)
                    }
            }
        }
    }

    fun updateFirstName(firstName: String) {
        updateShippingInfo { it.copy(firstname = firstName, name = fullName(firstName, it.lastname)) }
    }

    fun updateLastName(lastName: String) {
        updateShippingInfo { it.copy(lastname = lastName, name = fullName(it.firstname, lastName)) }
    }

    fun updateStreet(street: String) {
        updateShippingInfo { it.copy(street = street) }
    }

    fun updatePostalCode(postalCode: String) {
        updateShippingInfo { it.copy(zip = postalCode) }
    }

    fun updateCity(city: String) {
        updateShippingInfo { it.copy(city = city) }
    }

    fun updateCountry(country: String) {
        updateShippingInfo { it.copy(country = country) }
    }

    fun updateMail(mail: String) {
        updateShippingInfo { it.copy(mail = mail) }
    }

    fun updateDeliveryInfo(deliveryInfo: String) {
        updateShippingInfo { it.copy(deliveryInfo = deliveryInfo) }
    }

    fun updatePhoneNumber(input: String) {
        val current = _phoneInput.value
        if (input.startsWith("+")) {
            val pasted = parsePhone(input)
            applyPhone(
                fullPhone = pasted.callingCode.displayCallingCode + pasted.nationalNumber,
                callingCode = pasted.callingCode,
                nationalNumber = pasted.nationalNumber,
                reparse = true
            )
        } else {
            applyPhone(
                fullPhone = current.callingCode.displayCallingCode + input.trim().removePrefix("0"),
                callingCode = current.callingCode,
                nationalNumber = input
            )
        }
    }

    fun updateCallingCode(callingCode: CountryCallingCode) {
        val national = _phoneInput.value.nationalNumber
        applyPhone(
            fullPhone = callingCode.displayCallingCode + national.trim().removePrefix("0"),
            callingCode = callingCode,
            nationalNumber = national
        )
    }

    fun showCountryPicker() {
        _showCountryPicker.value = true
    }

    fun dismissCountryPicker() {
        _showCountryPicker.value = false
    }

    fun showCallingCodePicker() {
        _showCallingCodePicker.value = true
    }

    fun dismissCallingCodePicker() {
        _showCallingCodePicker.value = false
    }

    fun onSave() {
        if (validationState.value.isValid()) {
            saveContact()
            navigateBackEvent.trigger()
        }
    }

    fun onBack() {
        if (validationState.value.isValid()) {
            onSave()
        } else {
            showUnsavedChangesDialogEvent.trigger()
        }
    }

    fun onDiscardChanges() {
        navigateBackEvent.trigger()
    }

    private fun saveContact() {
        val current = _uiState.value.data ?: return
        val trimmed = current.copy(
            firstname = current.firstname.trim(),
            lastname = current.lastname.trim(),
            name = current.name.trim(),
            street = current.street.trim(),
            zip = current.zip.trim(),
            city = current.city.trim(),
            phone = current.phone.trim(),
            mail = current.mail.trim(),
            deliveryInfo = current.deliveryInfo.trim()
        )
        val contactToSave = trimmed.copy(name = fullName(trimmed.firstname, trimmed.lastname).ifBlank { trimmed.name })
        controllerScope.launch {
            saveShippingContactUseCase(contactToSave)
        }
    }

    private fun applyPhone(
        fullPhone: String,
        callingCode: CountryCallingCode,
        nationalNumber: String,
        reparse: Boolean = false
    ) {
        updateShippingInfo { it.copy(phone = fullPhone) }
        _phoneInput.value = if (reparse) parsePhone(fullPhone) else PhoneInput(callingCode, nationalNumber)
    }

    // ignored until the resolved contact has been loaded
    private fun updateShippingInfo(transform: (ShippingInfoErpModel) -> ShippingInfoErpModel) {
        _uiState.update { state -> state.data?.let { UiState.Data(transform(it)) } ?: state }
    }

    private fun parsePhone(phone: String): PhoneInput {
        val (callingCode, nationalNumber) = parsePhoneToCallingCodeAndNationalNumber(
            phone = phone,
            allCallingCodes = allCallingCodes
        )
        return PhoneInput(callingCode, nationalNumber)
    }

    private fun fullName(firstName: String, lastName: String) =
        listOf(firstName, lastName).filter { it.isNotBlank() }.joinToString(" ")

    private fun normalizeContact(contact: ShippingInfoErpModel): ShippingInfoErpModel {
        var updated = contact
        updated = when {
            updated.phone.isEmpty() -> updated.copy(phone = "+49")
            !updated.phone.startsWith("+") -> updated.copy(phone = "+49" + updated.phone.removePrefix("0"))
            else -> updated
        }
        if (updated.firstname.isEmpty() && updated.lastname.isEmpty() && updated.name.isNotEmpty()) {
            val (first, last) = ShippingInfoErpModel.splitFullName(updated.name)
            updated = updated.copy(firstname = first, lastname = last)
        }
        return updated
    }
}

@Composable
fun rememberRedeemEditShippingContactController(
    selectedOrderOption: OrderOptionErpModel?
): RedeemEditShippingContactController {
    val getOrderStateUseCase by rememberInstance<GetOrderStateUseCase>()
    val validateContactUseCase by rememberInstance<ValidateContactUseCase>()
    val saveShippingContactUseCase by rememberInstance<SaveShippingContactUseCase>()
    return remember(selectedOrderOption) {
        RedeemEditShippingContactController(
            getOrderStateUseCase = getOrderStateUseCase,
            validateContactUseCase = validateContactUseCase,
            saveShippingContactUseCase = saveShippingContactUseCase,
            selectedOrderOption = selectedOrderOption
        )
    }
}
