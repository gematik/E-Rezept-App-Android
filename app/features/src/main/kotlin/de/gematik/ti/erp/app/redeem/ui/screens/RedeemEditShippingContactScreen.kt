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

package de.gematik.ti.erp.app.redeem.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.Button
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.max
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import de.gematik.ti.erp.app.Requirement
import de.gematik.ti.erp.app.core.R
import de.gematik.ti.erp.app.error.ErrorScreenComponent
import de.gematik.ti.erp.app.navigation.Screen
import de.gematik.ti.erp.app.pharmacy.ui.components.CountryCallingCodeBottomSheet
import de.gematik.ti.erp.app.pharmacy.ui.components.CountrySelectionBottomSheet
import de.gematik.ti.erp.app.pharmacy.ui.components.cityInputField
import de.gematik.ti.erp.app.pharmacy.ui.components.countryInputField
import de.gematik.ti.erp.app.pharmacy.ui.components.deliveryInformationInputField
import de.gematik.ti.erp.app.pharmacy.ui.components.firstNameInputField
import de.gematik.ti.erp.app.pharmacy.ui.components.getAvailableCountryCallingCodes
import de.gematik.ti.erp.app.pharmacy.ui.components.lastNameInputField
import de.gematik.ti.erp.app.pharmacy.ui.components.mailInputField
import de.gematik.ti.erp.app.pharmacy.ui.components.parsePhoneToCallingCodeAndNationalNumber
import de.gematik.ti.erp.app.pharmacy.ui.components.phoneNumberInputField
import de.gematik.ti.erp.app.pharmacy.ui.components.postalCodeInputField
import de.gematik.ti.erp.app.pharmacy.ui.components.streetAndNumberInputField
import de.gematik.ti.erp.app.redeem.model.RequiredContactFields
import de.gematik.ti.erp.app.redeem.model.ContactValidationState
import de.gematik.ti.erp.app.redeem.model.ContactValidationState.Error.EmptyCity
import de.gematik.ti.erp.app.redeem.model.ContactValidationState.Error.EmptyCountry
import de.gematik.ti.erp.app.redeem.model.ContactValidationState.Error.EmptyFirstName
import de.gematik.ti.erp.app.redeem.model.ContactValidationState.Error.EmptyLastName
import de.gematik.ti.erp.app.redeem.model.ContactValidationState.Error.EmptyPhoneNumber
import de.gematik.ti.erp.app.redeem.model.ContactValidationState.Error.EmptyPostalCode
import de.gematik.ti.erp.app.redeem.model.ContactValidationState.Error.InvalidCity
import de.gematik.ti.erp.app.redeem.model.ContactValidationState.Error.InvalidCountry
import de.gematik.ti.erp.app.redeem.model.ContactValidationState.Error.InvalidDeliveryInformation
import de.gematik.ti.erp.app.redeem.model.ContactValidationState.Error.InvalidFirstName
import de.gematik.ti.erp.app.redeem.model.ContactValidationState.Error.InvalidLastName
import de.gematik.ti.erp.app.redeem.model.ContactValidationState.Error.InvalidMail
import de.gematik.ti.erp.app.redeem.model.ContactValidationState.Error.InvalidPhoneNumber
import de.gematik.ti.erp.app.redeem.model.ContactValidationState.Error.InvalidPostalCode
import de.gematik.ti.erp.app.redeem.navigation.RedeemRouteBackStackEntryArguments
import de.gematik.ti.erp.app.redeem.presentation.rememberRedeemEditShippingContactController
import de.gematik.ti.erp.app.redeem.ui.model.EditShippingScreenActions
import de.gematik.ti.erp.app.redeem.ui.model.PhoneInput
import de.gematik.ti.erp.app.redeem.ui.preview.RedeemEditShippingPreviewParameter
import de.gematik.ti.erp.app.redeem.ui.preview.ShippingContactPreviewData
import de.gematik.ti.erp.app.shippingInfo.model.ShippingInfoErpModel
import de.gematik.ti.erp.app.theme.AppTheme
import de.gematik.ti.erp.app.theme.PaddingDefaults
import de.gematik.ti.erp.app.utils.SpacerLarge
import de.gematik.ti.erp.app.utils.SpacerSmall
import de.gematik.ti.erp.app.utils.compose.AnimatedElevationScaffold
import de.gematik.ti.erp.app.utils.compose.BottomAppBar
import de.gematik.ti.erp.app.utils.compose.ComposableEvent
import de.gematik.ti.erp.app.utils.compose.ErezeptAlertDialog
import de.gematik.ti.erp.app.utils.compose.LightDarkLongPreview
import de.gematik.ti.erp.app.utils.compose.NavigationBarMode
import de.gematik.ti.erp.app.utils.compose.preview.PreviewAppTheme
import de.gematik.ti.erp.app.utils.extensions.DialogScaffold
import de.gematik.ti.erp.app.utils.extensions.LocalDialog
import de.gematik.ti.erp.app.utils.uistate.UiState.Companion.isDataState

data class ValidationResult(
    val isEmpty: Boolean,
    val isInvalid: Boolean
)

@Requirement(
    "O.Purp_2#5",
    sourceSpecification = "BSI-eRp-ePA",
    rationale = "Contact information is collected when needed for redeeming."
)
class RedeemEditShippingContactScreen(
    override val navController: NavController,
    override val navBackStackEntry: NavBackStackEntry
) : Screen() {

    @Composable
    override fun Content() {
        val listState = rememberLazyListState()
        val orderOption = remember(navBackStackEntry) {
            RedeemRouteBackStackEntryArguments(navBackStackEntry).getOrderOption()
        }
        val controller = rememberRedeemEditShippingContactController(orderOption)

        val uiState by controller.uiState.collectAsStateWithLifecycle()
        val validationState by controller.validationState.collectAsStateWithLifecycle()
        val phoneInput by controller.phoneInput.collectAsStateWithLifecycle()
        val showCountryPicker by controller.showCountryPicker.collectAsStateWithLifecycle()
        val showCallingCodePicker by controller.showCallingCodePicker.collectAsStateWithLifecycle()

        val actions = remember(controller) {
            EditShippingScreenActions(
                onFirstNameChange = controller::updateFirstName,
                onLastNameChange = controller::updateLastName,
                onStreetChange = controller::updateStreet,
                onPostalCodeChange = controller::updatePostalCode,
                onCityChange = controller::updateCity,
                onCountryChange = controller::updateCountry,
                onMailChange = controller::updateMail,
                onDeliveryInfoChange = controller::updateDeliveryInfo,
                onPhoneNumberChange = controller::updatePhoneNumber,
                onCallingCodeSelected = controller::updateCallingCode,
                onSave = controller::onSave,
                onBack = controller::onBack,
                onDiscardChanges = controller::onDiscardChanges,
                onShowCountryPicker = controller::showCountryPicker,
                onDismissCountryPicker = controller::dismissCountryPicker,
                onShowCallingCodePicker = controller::showCallingCodePicker,
                onDismissCallingCodePicker = controller::dismissCallingCodePicker
            )
        }

        controller.navigateBackEvent.listen { navController.popBackStack() }

        CheckAddressChangeDialog(
            event = controller.showUnsavedChangesDialogEvent,
            dialogScaffold = LocalDialog.current,
            onBack = actions.onDiscardChanges
        )

        val contact = uiState.data
        when {
            uiState.error != null -> ErrorScreenComponent(
                titleText = stringResource(R.string.generic_error_title),
                bodyText = stringResource(R.string.generic_error_info),
                tryAgainText = stringResource(R.string.cdw_fasttrack_try_again)
            )
            uiState.isDataState && contact != null -> RedeemEditShippingContactScreenContent(
                state = validationState,
                fieldRequirements = controller.fieldRequirements,
                notNullContact = contact,
                phoneInput = phoneInput,
                showCountryPicker = showCountryPicker,
                showCallingCodePicker = showCallingCodePicker,
                listState = listState,
                actions = actions
            )
        }
    }
}

@Suppress("LongMethod", "LongParameterList")
@Composable
fun RedeemEditShippingContactScreenContent(
    state: ContactValidationState,
    fieldRequirements: RequiredContactFields,
    notNullContact: ShippingInfoErpModel,
    phoneInput: PhoneInput,
    showCountryPicker: Boolean,
    showCallingCodePicker: Boolean,
    listState: LazyListState,
    actions: EditShippingScreenActions
) {
    CountryCallingCodeBottomSheet(
        visible = showCallingCodePicker,
        selectedCallingCode = phoneInput.callingCode,
        onDismissRequest = actions.onDismissCallingCodePicker,
        onCallingCodeSelected = actions.onCallingCodeSelected
    )

    CountrySelectionBottomSheet(
        visible = showCountryPicker,
        onDismissRequest = actions.onDismissCountryPicker,
        onCountrySelected = { selectedCountry -> actions.onCountryChange(selectedCountry.code) }
    )

    AnimatedElevationScaffold(
        navigationMode = NavigationBarMode.Back,
        backLabel = stringResource(R.string.back),
        closeLabel = stringResource(R.string.cancel),
        bottomBar = {
            @Requirement(
                "O.Data_6#7",
                sourceSpecification = "BSI-eRp-ePA",
                rationale = "Contact information is collected when needed for redeeming."
            )
            SaveContactInformationBottomBar(
                enabled = state.isValid(),
                onClick = actions.onSave
            )
        },
        topBarTitle = stringResource(R.string.edit_shipping_contact_top_bar_title),
        listState = listState,
        onBack = actions.onBack
    ) { padding ->

        val imePadding = WindowInsets.ime.asPaddingValues()
        val focusManager = LocalFocusManager.current

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            verticalArrangement = Arrangement.spacedBy(PaddingDefaults.Medium),
            contentPadding = PaddingValues(
                top = PaddingDefaults.Medium + padding.calculateTopPadding(),
                bottom = PaddingDefaults.Medium + max(
                    imePadding.calculateBottomPadding(),
                    padding.calculateBottomPadding()
                ),
                start = PaddingDefaults.Medium,
                end = PaddingDefaults.Medium
            )
        ) {
            item { ContactNumberHeader() }
            phoneNumberInputField(
                listState = listState,
                value = phoneInput.nationalNumber,
                selectedCallingCode = phoneInput.callingCode,
                validationResult = ValidationResult(
                    isEmpty = state.hasError(EmptyPhoneNumber),
                    isInvalid = state.hasError(InvalidPhoneNumber)
                ),
                onCallingCodeClick = actions.onShowCallingCodePicker,
                onValueChange = actions.onPhoneNumberChange,
                onSubmit = { focusManager.moveFocus(FocusDirection.Down) },
                isRequired = fieldRequirements.isPhoneRequired
            )
            mailInputField(
                listState = listState,
                value = notNullContact.mail,
                validationResult = ValidationResult(
                    isEmpty = state.hasError(ContactValidationState.Error.EmptyMail),
                    isInvalid = state.hasError(InvalidMail)
                ),
                onValueChange = actions.onMailChange,
                onSubmit = { focusManager.moveFocus(FocusDirection.Down) },
                isRequired = fieldRequirements.isMailRequired
            )
            item { DeliveryAddressHeader() }

            firstNameInputField(
                listState = listState,
                value = notNullContact.firstname,
                onValueChange = actions.onFirstNameChange,
                onSubmit = { focusManager.moveFocus(FocusDirection.Down) },
                validationResult = ValidationResult(
                    isEmpty = state.hasError(EmptyFirstName),
                    isInvalid = state.hasError(InvalidFirstName)
                ),
                isRequired = fieldRequirements.isFirstNameRequired
            )

            lastNameInputField(
                listState = listState,
                value = notNullContact.lastname,
                onValueChange = actions.onLastNameChange,
                onSubmit = { focusManager.moveFocus(FocusDirection.Down) },
                validationResult = ValidationResult(
                    isEmpty = state.hasError(EmptyLastName),
                    isInvalid = state.hasError(InvalidLastName)
                ),
                isRequired = fieldRequirements.isLastNameRequired
            )

            streetAndNumberInputField(
                listState = listState,
                value = notNullContact.street,
                onValueChange = actions.onStreetChange,
                onSubmit = { focusManager.moveFocus(FocusDirection.Down) },
                validationResult = ValidationResult(
                    isEmpty = state.hasError(ContactValidationState.Error.EmptyStreet),
                    isInvalid = state.hasError(ContactValidationState.Error.InvalidStreet)
                ),
                isRequired = fieldRequirements.isStreetRequired
            )

            postalCodeInputField(
                listState = listState,
                value = notNullContact.zip,
                onValueChange = actions.onPostalCodeChange,
                validationResult = ValidationResult(
                    isEmpty = state.hasError(EmptyPostalCode),
                    isInvalid = state.hasError(InvalidPostalCode)
                ),
                onSubmit = { focusManager.moveFocus(FocusDirection.Down) },
                isRequired = fieldRequirements.isPostalCodeRequired
            )

            cityInputField(
                listState = listState,
                value = notNullContact.city,
                onValueChange = actions.onCityChange,
                onSubmit = { focusManager.moveFocus(FocusDirection.Down) },
                validationResult = ValidationResult(
                    isEmpty = state.hasError(EmptyCity),
                    isInvalid = state.hasError(InvalidCity)
                ),
                isRequired = fieldRequirements.isCityRequired
            )

            countryInputField(
                listState = listState,
                value = notNullContact.country,
                onValueChange = actions.onCountryChange,
                onSubmit = { focusManager.moveFocus(FocusDirection.Down) },
                validationResult = ValidationResult(
                    isEmpty = state.hasError(EmptyCountry),
                    isInvalid = state.hasError(InvalidCountry)
                ),
                onClick = actions.onShowCountryPicker,
                isRequired = fieldRequirements.isCountryRequired
            )

            deliveryInformationInputField(
                listState = listState,
                value = notNullContact.deliveryInfo,
                validationResult = ValidationResult(
                    isEmpty = false, // optional,
                    isInvalid = state.hasError(InvalidDeliveryInformation)
                ),
                onValueChange = actions.onDeliveryInfoChange,
                onSubmit = { focusManager.clearFocus() },
                isRequired = fieldRequirements.isDeliveryInfoRequired
            )
        }
    }
}

@Composable
fun SaveContactInformationBottomBar(enabled: Boolean, onClick: () -> Unit) {
    BottomAppBar(backgroundColor = MaterialTheme.colors.surface) {
        Spacer(Modifier.weight(1f))
        Button(
            onClick = onClick,
            enabled = enabled
        ) {
            Text(stringResource(R.string.edit_shipping_contact_save))
        }
        SpacerSmall()
    }
}

@Composable
private fun DeliveryAddressHeader() {
    SpacerLarge()
    Text(
        stringResource(R.string.edit_shipping_contact_title_address),
        style = AppTheme.typography.h6
    )
}

@Composable
fun CheckAddressChangeDialog(
    event: ComposableEvent<Unit>,
    dialogScaffold: DialogScaffold,
    onBack: () -> Unit
) {
    event.listen {
        dialogScaffold.show {
            ErezeptAlertDialog(
                title = stringResource(R.string.edit_contact_back_alert_header),
                bodyText = stringResource(R.string.edit_contact_back_alert_information),
                dismissText = stringResource(R.string.edit_contact_back_alert_change),
                confirmText = stringResource(R.string.edit_contact_back_alert_action),
                onDismissRequest = {
                    it.dismiss()
                },
                onConfirmRequest = {
                    it.dismiss()
                    onBack()
                }
            )
        }
    }
}

@Composable
fun ContactNumberHeader() {
    Text(
        stringResource(R.string.edit_shipping_contact_title_contact),
        style = AppTheme.typography.h6
    )
}

@LightDarkLongPreview
@Composable
fun RedeemEditShippingScreenPreview(
    @PreviewParameter(RedeemEditShippingPreviewParameter::class) shippingContactPreviewData: ShippingContactPreviewData
) {
    PreviewAppTheme {
        RedeemEditShippingContactScreenContent(
            state = shippingContactPreviewData.contactValidationState,
            fieldRequirements = shippingContactPreviewData.fieldRequirements,
            notNullContact = shippingContactPreviewData.shippingContact,
            phoneInput = remember {
                val (callingCode, nationalNumber) = parsePhoneToCallingCodeAndNationalNumber(
                    phone = shippingContactPreviewData.shippingContact.phone,
                    allCallingCodes = getAvailableCountryCallingCodes()
                )
                PhoneInput(callingCode, nationalNumber)
            },
            showCountryPicker = false,
            showCallingCodePicker = false,
            listState = rememberLazyListState(),
            actions = EditShippingScreenActions()
        )
    }
}
