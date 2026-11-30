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

import de.gematik.ti.erp.app.api.ApiCallException
import de.gematik.ti.erp.app.api.HttpErrorState
import de.gematik.ti.erp.app.api.httpErrorState
import de.gematik.ti.erp.app.communication.model.payload.DispenseRequestCommunicationPayloadV1ErpModel
import de.gematik.ti.erp.app.communication.model.payload.DispenseRequestCommunicationPayloadV3ErpModel
import de.gematik.ti.erp.app.debug.repository.CommunicationVersionRepository
import de.gematik.ti.erp.app.fhir.communication.CommunicationDispenseRequest.createCommunicationDispenseRequest
import de.gematik.ti.erp.app.fhir.constant.communication.FhirCommunicationConstants
import de.gematik.ti.erp.app.fhir.constant.communication.FhirCommunicationVersions.CommunicationPayloadVersion
import de.gematik.ti.erp.app.pharmacy.mapper.toRedeemOption
import de.gematik.ti.erp.app.pharmacy.model.OrderOptionErpModel
import de.gematik.ti.erp.app.pharmacy.model.PharmacyDetailsErpModel
import de.gematik.ti.erp.app.pharmacy.model.PharmacyDetailsErpModel.Companion.toPharmacyErpModel
import de.gematik.ti.erp.app.pharmacy.model.PrescriptionInOrderErpModel
import de.gematik.ti.erp.app.pharmacy.repository.PharmacyRepository
import de.gematik.ti.erp.app.prescription.repository.TaskOperationsRepository
import de.gematik.ti.erp.app.profile.repository.ProfileIdentifier
import de.gematik.ti.erp.app.redeem.model.BaseRedeemState
import de.gematik.ti.erp.app.redeem.model.ContactValidationRules.COUNTRY_CODE_LENGTH
import de.gematik.ti.erp.app.redeem.model.ContactValidationRules.MAX_CITY_LENGTH
import de.gematik.ti.erp.app.redeem.model.ContactValidationRules.MAX_HINT_TEXT_LENGTH
import de.gematik.ti.erp.app.redeem.model.ContactValidationRules.MAX_MAIL_LENGTH
import de.gematik.ti.erp.app.redeem.model.ContactValidationRules.MAX_NAME_PART_LENGTH
import de.gematik.ti.erp.app.redeem.model.ContactValidationRules.MAX_PHONE_LENGTH
import de.gematik.ti.erp.app.redeem.model.ContactValidationRules.MAX_POSTAL_CODE_LENGTH
import de.gematik.ti.erp.app.redeem.model.ContactValidationRules.MAX_STREET_LENGTH
import de.gematik.ti.erp.app.redeem.model.RedeemedPrescriptionState
import de.gematik.ti.erp.app.shippingInfo.model.ShippingInfoErpModel
import de.gematik.ti.erp.app.utils.formatPhoneForBackend
import io.github.aakira.napier.Napier
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.cancellable
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * 1. Inform the UI on the process start
 * 2. Create the communication message in the FHIR Json format
 * 3. Send the encrypted message to the pharmacy with the prescription information in an async manner
 * 4. Collect the results on the responses for all the prescriptions
 * 5. Inform the UI on the process end
 * 6. Combine the results together in [RedeemedPrescriptionState.OrderCompleted] and return the flow
 */
class RedeemPrescriptionsOnLoggedInUseCase(
    private val taskOperationsRepository: TaskOperationsRepository,
    private val pharmacyRepository: PharmacyRepository,
    private val communicationVersionRepository: CommunicationVersionRepository,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    /**
     * Sanitizes patient/user names to comply with German e-prescription (eRp) API constraints.
     *
     * The eRp FHIR Communication payload schema enforces a maximum length of 100 characters
     * for the name field (CommunicationDispReqPayload.json#/properties/name/maxLength).
     * Names exceeding this limit will cause a 400 Bad Request error with validation failure.
     *
     * This function truncates long names and appends "..." to indicate truncation, preserving
     * 97 characters of the original name to stay within the 100-character limit.
     *
     *
     **/
    private fun sanitizeName(name: String, maxLength: Int = 100): String {
        return when {
            name.length > maxLength -> name.take(maxLength - 3) + "..."
            else -> name
        }
    }

    /**
     * Truncates a value to comply with a Communication Payload V3 field's max length.
     * Unlike [sanitizeName], this does not append an ellipsis, since fields like
     * postcode/country/phone must not contain extra characters.
     */
    private fun truncate(value: String, maxLength: Int): String =
        if (value.length > maxLength) value.take(maxLength) else value

    operator fun invoke(
        profileId: ProfileIdentifier,
        redeemOption: OrderOptionErpModel,
        orderId: String,
        prescriptionOrderInfos: List<PrescriptionInOrderErpModel>,
        contact: ShippingInfoErpModel,
        pharmacy: PharmacyDetailsErpModel,
        onRedeemProcessStart: () -> Unit = {},
        onRedeemProcessEnd: () -> Unit = {}
    ): Flow<RedeemedPrescriptionState.OrderCompleted> =
        flow {
            withContext(dispatcher) {
                onRedeemProcessStart()

                val communicationVersion = communicationVersionRepository.getCommunicationVersion()
                Napier.i(tag = "fhir-parser") { "Communication version used for dispense request: $communicationVersion" }

                val communicationPayloadVersion = CommunicationPayloadVersion.PRODUCTION_DEFAULT

                prescriptionOrderInfos
                    .map { prescriptionOrderInfo ->
                        async {
                            val (flowTypeCode, flowTypeDisplay) = FhirCommunicationConstants.determineFlowType(prescriptionOrderInfo.taskId)

                            val payloadContent = if (communicationPayloadVersion == CommunicationPayloadVersion.V_3) {
                                val firstnameStr = contact.resolvedFirstname().trim().takeUnless { it.isBlank() }
                                val lastnameStr = contact.resolvedLastname().trim().takeUnless { it.isBlank() }
                                val country = contact.country.trim().uppercase().takeUnless { it.isBlank() }
                                val addressStr = contact.street.trim().takeUnless { it.isBlank() }
                                val postcodeStr = contact.zip.trim().takeUnless { it.isBlank() }
                                val cityStr = contact.city.trim().takeUnless { it.isBlank() }
                                val hintStr = contact.deliveryInfo.trim().takeUnless { it.isBlank() }
                                val mailStr = contact.mail.trim().takeUnless { it.isBlank() }
                                DispenseRequestCommunicationPayloadV3ErpModel(
                                    // every task of the order gets its own transactionID, the pharmacy replies per task with it
                                    transactionID = UUID.randomUUID().toString(),
                                    supplyOptionsType = redeemOption.toRedeemOption(),
                                    firstname = firstnameStr?.let { truncate(it, MAX_NAME_PART_LENGTH) },
                                    lastname = lastnameStr?.let { truncate(it, MAX_NAME_PART_LENGTH) },
                                    address = addressStr?.let { truncate(it, MAX_STREET_LENGTH) },
                                    postcode = postcodeStr?.let { truncate(it, MAX_POSTAL_CODE_LENGTH) },
                                    city = cityStr?.let { truncate(it, MAX_CITY_LENGTH) },
                                    country = country?.let { truncate(country, COUNTRY_CODE_LENGTH) },
                                    hint = hintStr?.let { truncate(it, MAX_HINT_TEXT_LENGTH) },
                                    phone = truncate(contact.phone.formatPhoneForBackend(), MAX_PHONE_LENGTH),
                                    mail = mailStr?.let { truncate(it, MAX_MAIL_LENGTH) }
                                )
                            } else {
                                DispenseRequestCommunicationPayloadV1ErpModel(
                                    supplyOptionsType = redeemOption.toRedeemOption(),
                                    name = sanitizeName(contact.resolvedName()),
                                    address = listOf(contact.street, contact.zip, contact.city),
                                    phone = contact.phone.formatPhoneForBackend(),
                                    hint = contact.deliveryInfo
                                )
                            }

                            val communicationDispenseRequestJson = createCommunicationDispenseRequest(
                                orderId = orderId,
                                taskId = prescriptionOrderInfo.taskId,
                                accessCode = prescriptionOrderInfo.accessCode,
                                communicationPayloadVersion = communicationPayloadVersion,
                                recipientId = pharmacy.telematikId,
                                payloadContent = payloadContent,
                                flowTypeCode = flowTypeCode,
                                flowTypeDisplay = flowTypeDisplay,
                                version = communicationVersion
                            )

                            // save the pharmacy as often used when the prescription was redeemed successfully
                            launch { pharmacyRepository.markPharmacyAsOftenUsed(pharmacy.toPharmacyErpModel()) }

                            // redeem the prescription
                            prescriptionOrderInfo to taskOperationsRepository.redeem(
                                profileId = profileId,
                                communication = communicationDispenseRequestJson,
                                accessCode = prescriptionOrderInfo.accessCode
                            )
                        }
                    }
                    .awaitAll()
                    .toMap()
                    .mapValues { (prescriptionOrderInfo, redeemResult) ->
                        redeemResult.fold(
                            onSuccess = { jsonElement ->
                                Napier.i { "Prescription redeemed successfully (${prescriptionOrderInfo.title} ): $jsonElement" }
                                onRedeemProcessEnd()
                                BaseRedeemState.Success
                            },
                            onFailure = { error ->
                                Napier.e { "Error on prescription redemption (${prescriptionOrderInfo.title}) ${error.stackTraceToString()}" }
                                onRedeemProcessEnd()
                                when (error) {
                                    is ApiCallException -> BaseRedeemState.Error(
                                        errorState = error.response.httpErrorState()
                                    )

                                    else -> BaseRedeemState.Error(
                                        errorState = HttpErrorState.ErrorWithCause(error.message ?: "Unknown error")
                                    )
                                }
                            }
                        )
                    }
            }.also { emit(it) }
        }
            .map { RedeemedPrescriptionState.OrderCompleted(orderId = orderId, results = it) }
            .cancellable()
}
