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

import de.gematik.ti.erp.app.communication.model.CommunicationErpModel
import de.gematik.ti.erp.app.communication.model.payload.CommunicationReplyDeliveryStatusPayloadErpModel
import de.gematik.ti.erp.app.communication.model.payload.CommunicationReplyReservationStatusPayloadErpModel
import de.gematik.ti.erp.app.communication.model.payload.CommunicationSupplyOptionTypeErpModel
import de.gematik.ti.erp.app.communication.model.payload.DispenseRequestCommunicationPayloadV1ErpModel
import de.gematik.ti.erp.app.communication.model.payload.DispenseRequestDeliveryPayloadErpModel
import de.gematik.ti.erp.app.communication.model.payload.DispenseRequestReservationPayloadErpModel
import de.gematik.ti.erp.app.communication.model.payload.DispenseRequestShipmentPayloadErpModel
import de.gematik.ti.erp.app.invoice.model.PKVInvoiceErpModel
import de.gematik.ti.erp.app.invoice.repository.InvoiceRepository
import de.gematik.ti.erp.app.messages.domain.model.OrderUseCaseData
import de.gematik.ti.erp.app.messages.mapper.generatePreviewMessage
import de.gematik.ti.erp.app.messages.mapper.groupByPayloadForPreview
import de.gematik.ti.erp.app.messages.model.LastMessage
import de.gematik.ti.erp.app.messages.repository.CommunicationRepository
import de.gematik.ti.erp.app.pharmacy.repository.PharmacyRepository
import de.gematik.ti.erp.app.profiles.repository.ProfileRepository
import de.gematik.ti.erp.app.task.model.TaskErpModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.datetime.Instant
import java.util.concurrent.ConcurrentHashMap

/**
 * All communications of all profiles, loaded with one query per profile and kind.
 * Everything that belongs to a single order is derived from these lists in memory instead of observing the
 * database again for every order.
 */
private data class ProfileCommunications(
    val dispenseRequests: List<CommunicationErpModel>,
    val replies: List<CommunicationErpModel>
)

class GetMessagesUseCase(
    private val communicationRepository: CommunicationRepository,
    private val invoiceRepository: InvoiceRepository,
    private val profileRepository: ProfileRepository,
    private val pharmacyRepository: PharmacyRepository,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    companion object {
        private const val DEFAULT_PHARMACY_NAME = "Unbekannte Apotheke"
    }

    // Pharmacy names by telematik id, looked up once for all orders of a pharmacy. A failed lookup is kept as an
    // empty name, so it is not repeated every time the communications change.
    private val pharmacyNames = ConcurrentHashMap<String, String>()

    /**
     * Observes the list of order-related communications by reactively following profile,
     * dispense-request and reply changes, so later status changes (e.g. a reply arriving)
     * are emitted without requiring the screen to be reopened.
     *
     * @return A [Flow] of [CommunicationErpModel] lists, sorted by the latest sent date and distinct by order ID.
     */
    fun observe(): Flow<List<CommunicationErpModel>> =
        observeProfileCommunications()
            .map { groupCommunications(it) }
            .distinctUntilChanged()

    /**
     * Observes all orders at once. The communications of every order come from the per-profile queries, only
     * prescriptions and invoices are observed per task.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeOrders(): Flow<List<OrderUseCaseData.Order>> =
        observeProfileCommunications().flatMapLatest { all ->
            val communications = groupCommunications(all)
            resolveMissingPharmacyNames(communications)
            val orderFlows = communications.map { observeOrder(it, all) }
            if (orderFlows.isEmpty()) {
                flowOf(emptyList())
            } else {
                combine(orderFlows) { orders -> orders.toList() }
            }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeProfileCommunications(): Flow<ProfileCommunications> =
        profileRepository.profiles().flatMapLatest { profiles ->
            combine(
                combineCommunicationList(profiles.map { communicationRepository.loadDispReqCommunicationsByProfileId(it.id) }),
                combineCommunicationList(profiles.map { communicationRepository.loadRepliedCommunicationsByProfileId(it.id) })
            ) { dispenseRequests, replies ->
                ProfileCommunications(dispenseRequests = dispenseRequests, replies = replies)
            }
        }.distinctUntilChanged()

    /**
     * Looks up the names of all pharmacies without a stored name, once per pharmacy. The names are not written back
     * to the communications: every write would re-emit the communications and rebuild all orders.
     */
    private suspend fun resolveMissingPharmacyNames(communications: List<CommunicationErpModel>) {
        val telematikIds = communications
            .filter { it.pharmacyName.isNullOrBlank() }
            .map { it.pharmacyTelematikId() }
            .filter { it.isNotBlank() && !pharmacyNames.containsKey(it) }
            .distinct()

        coroutineScope {
            telematikIds.map { telematikId ->
                async { telematikId to findPharmacyName(pharmacyRepository, telematikId).orEmpty() }
            }.awaitAll()
        }.forEach { (telematikId, name) -> pharmacyNames[telematikId] = name }
    }

    private fun CommunicationErpModel.pharmacyTelematikId(): String =
        when (profile) {
            CommunicationErpModel.CommunicationProfile.ErxCommunicationDispReq -> recipient
            CommunicationErpModel.CommunicationProfile.ErxCommunicationReply -> senderTelematikId
            else -> ""
        }

    private fun observeOrder(
        communication: CommunicationErpModel,
        all: ProfileCommunications
    ): Flow<OrderUseCaseData.Order> =
        flow {
            val pharmacyName = communication.pharmacyName?.takeIf { it.isNotBlank() }
                ?: pharmacyNames[communication.pharmacyTelematikId()].orEmpty()

            when (communication.profile) {
                CommunicationErpModel.CommunicationProfile.ErxCommunicationDispReq ->
                    emitAll(observeDispenseOrder(communication, pharmacyName, all))

                CommunicationErpModel.CommunicationProfile.ErxCommunicationReply ->
                    emitAll(observeReplyOrder(communication, pharmacyName, all))

                else -> Unit
            }
        }.distinctUntilChanged()

    private fun observeDispenseOrder(
        communication: CommunicationErpModel,
        pharmacyName: String,
        all: ProfileCommunications
    ): Flow<OrderUseCaseData.Order> {
        val orderId = communication.orderId
        val orderCommunications = (all.dispenseRequests + all.replies).filter { it.orderId == orderId }
        val taskIds = orderCommunications.map { it.taskId }.distinct()
        val replies = all.replies.filter { it.orderId == orderId }
        val dispenseRequests = all.dispenseRequests.filter { it.orderId == orderId }
        val hasUnreadCommunications = orderCommunications.any { !it.consumed }
        val latestCommunicationMessage = buildLastMessage(
            communications = replies + dispenseRequests,
            pharmacyName = pharmacyName,
            latestOf = { it.latestOfOrder() }
        )
        val latestRepliedTimestamp = latestRepliedTimestamp(replies, communication)
        val supplyOption = supplyOptionOf(communication)

        return combine(
            observePrescriptions(taskIds),
            invoiceRepository.hasUnreadInvoiceMessagesOrFalse(taskIds),
            observeLatestInvoice(taskIds)
        ) { prescriptions, hasUnreadInvoices, latestInvoice ->
            val invoiceInfo = OrderUseCaseData.InvoiceInfo(
                hasInvoice = latestInvoice != null,
                invoiceSentOn = latestInvoice?.timestamp,
                medicationName = latestInvoice?.medicationRequest?.medication?.name()
            )

            OrderUseCaseData.Order(
                orderId = orderId,
                prescriptions = prescriptions,
                sentOn = invoiceInfo.invoiceSentOn?.let { maxOf(it, latestRepliedTimestamp) } ?: latestRepliedTimestamp,
                pharmacy = OrderUseCaseData.Pharmacy(id = communication.recipient, name = pharmacyName),
                hasUnreadMessages = hasUnreadCommunications || hasUnreadInvoices,
                latestCommunicationMessage = latestCommunicationMessage,
                invoiceInfo = invoiceInfo,
                supplyOption = supplyOption
            )
        }
    }

    private fun observeReplyOrder(
        communication: CommunicationErpModel,
        pharmacyName: String,
        all: ProfileCommunications
    ): Flow<OrderUseCaseData.Order> {
        val taskIds = listOf(communication.taskId)
        val telematikId = communication.senderTelematikId
        // Replies without a dispense request of their own, e.g. from a pharmacy the task was never sent to
        val replies = if (communication.orderId.isNotEmpty()) {
            all.replies.filter { it.orderId == communication.orderId }
        } else {
            all.replies.filter { it.taskId == communication.taskId }
        }

        val hasUnreadReplies = replies.any {
            it.taskId == communication.taskId && it.senderTelematikId == telematikId && !it.consumed
        }
        val latestCommunicationMessage = buildLastMessage(
            communications = replies,
            pharmacyName = pharmacyName,
            latestOf = { list -> list.maxByOrNull { it.timeStamp ?: Instant.DISTANT_PAST } }
        )
        val latestRepliedTimestamp = latestRepliedTimestamp(replies, communication)
        val supplyOption = supplyOptionOf(all.dispenseRequests.firstOrNull { it.taskId == communication.taskId })

        return combine(
            observePrescriptions(taskIds),
            invoiceRepository.hasUnreadInvoiceMessagesOrFalse(taskIds),
            observeLatestInvoice(taskIds)
        ) { prescriptions, hasUnreadInvoices, latestInvoice ->
            val invoiceInfo = OrderUseCaseData.InvoiceInfo(
                hasInvoice = latestInvoice != null,
                invoiceSentOn = latestInvoice?.timestamp
            )

            OrderUseCaseData.Order(
                orderId = communication.orderId,
                prescriptions = prescriptions,
                sentOn = invoiceInfo.invoiceSentOn?.let { maxOf(it, latestRepliedTimestamp) } ?: latestRepliedTimestamp,
                pharmacy = OrderUseCaseData.Pharmacy(
                    id = communication.senderTelematikId,
                    name = pharmacyName.ifBlank { DEFAULT_PHARMACY_NAME }
                ),
                hasUnreadMessages = hasUnreadReplies || hasUnreadInvoices,
                latestCommunicationMessage = latestCommunicationMessage,
                invoiceInfo = invoiceInfo,
                supplyOption = supplyOption
            )
        }
    }

    private fun supplyOptionOf(dispenseRequest: CommunicationErpModel?): CommunicationSupplyOptionTypeErpModel =
        when (val payload = dispenseRequest?.payload) {
            is DispenseRequestCommunicationPayloadV1ErpModel -> payload.supplyOptionsType
            is DispenseRequestReservationPayloadErpModel -> payload.supplyOptionsType
            is DispenseRequestDeliveryPayloadErpModel -> payload.supplyOptionsType
            is DispenseRequestShipmentPayloadErpModel -> payload.supplyOptionsType
            else -> CommunicationSupplyOptionTypeErpModel.UNKNOWN
        }

    private fun groupCommunications(all: ProfileCommunications): List<CommunicationErpModel> {
        val dispReqCommunications = all.dispenseRequests
        // Replies are shown within their dispense order. Replies of an order without a dispense request
        // (e.g. from another pharmacy than the one the task was sent to) are shown as their own order.
        val dispReqOrderIds = dispReqCommunications.map { it.orderId }.filter { it.isNotEmpty() }.toSet()
        val dispReqTaskIds = dispReqCommunications.map { it.taskId }.toSet()
        val filteredRepliedCommunications = all.replies.filter {
            if (it.orderId.isNotEmpty()) it.orderId !in dispReqOrderIds else it.taskId !in dispReqTaskIds
        }

        val groupedReplies = filteredRepliedCommunications.groupBy {
            listOf(it.taskId, it.recipient, it.payload)
        }.values.map { group ->
            group.maxByOrNull { it.timeStamp ?: Instant.DISTANT_PAST } ?: group.first()
        }.sortedByDescending { it.timeStamp }
            .distinctBy { it.orderId.ifEmpty { it.taskId } }

        val groupedDispenses = dispReqCommunications
            .groupBy {
                listOf(it.taskId, it.orderId, it.recipient, it.payload)
            }
            .values
            .map { group ->
                group.maxByOrNull { it.timeStamp ?: Instant.DISTANT_PAST } ?: group.first()
            }
            .sortedByDescending { it.timeStamp }
            .distinctBy { it.orderId }

        return (groupedDispenses + groupedReplies)
            .sortedByDescending { it.timeStamp }
    }

    private fun combineCommunicationList(
        flows: List<Flow<List<CommunicationErpModel>>>
    ): Flow<List<CommunicationErpModel>> =
        if (flows.isEmpty()) {
            flowOf(emptyList())
        } else {
            combine(flows) { values ->
                values.flatMap { it }
            }
        }

    private fun observePrescriptions(
        taskIds: List<String>
    ): Flow<List<TaskErpModel?>> =
        if (taskIds.isEmpty()) {
            flowOf(emptyList())
        } else {
            combine(taskIds.map(::observeTaskById)) { prescriptions ->
                prescriptions.toList()
            }.distinctUntilChanged()
        }

    private fun observeTaskById(
        taskId: String
    ): Flow<TaskErpModel?> =
        combine(
            communicationRepository.loadSyncedByTaskId(taskId),
            communicationRepository.loadScannedByTaskId(taskId)
        ) { synced, scanned ->
            synced ?: scanned
        }.distinctUntilChanged()

    private fun observeLatestInvoice(
        taskIds: List<String>
    ): Flow<PKVInvoiceErpModel?> =
        if (taskIds.isEmpty()) {
            flowOf(null)
        } else {
            combine(taskIds.map(invoiceRepository::invoiceByTaskId)) { invoices ->
                invoices.filterNotNull().maxByOrNull { it.timestamp }
            }.distinctUntilChanged()
        }

    private fun InvoiceRepository.hasUnreadInvoiceMessagesOrFalse(taskIds: List<String>): Flow<Boolean> =
        if (taskIds.isEmpty()) flowOf(false) else hasUnreadInvoiceMessages(taskIds).distinctUntilChanged()

    private fun latestRepliedTimestamp(
        replies: List<CommunicationErpModel>,
        requestCommunication: CommunicationErpModel
    ): Instant =
        replies.maxByOrNull { it.timeStamp ?: Instant.DISTANT_PAST }
            ?.timeStamp
            ?.coerceAtLeast(requestCommunication.timeStamp ?: Instant.DISTANT_PAST)
            ?: (requestCommunication.timeStamp ?: Instant.DISTANT_PAST)

    private fun buildLastMessage(
        communications: List<CommunicationErpModel>,
        pharmacyName: String,
        latestOf: (List<CommunicationErpModel>) -> CommunicationErpModel?
    ): LastMessage? {
        val combinedCommunication = communications.groupByPayloadForPreview()
        val lastCommunication = latestOf(combinedCommunication) ?: return null
        val reservationPayload = combinedCommunication
            .filter {
                it.profile == CommunicationErpModel.CommunicationProfile.ErxCommunicationReply &&
                    it.payload is CommunicationReplyReservationStatusPayloadErpModel
            }
            .maxByOrNull { it.timeStamp ?: Instant.DISTANT_PAST }
            ?.payload as? CommunicationReplyReservationStatusPayloadErpModel
        val deliveryPayload = combinedCommunication
            .filter {
                it.profile == CommunicationErpModel.CommunicationProfile.ErxCommunicationReply &&
                    it.payload is CommunicationReplyDeliveryStatusPayloadErpModel
            }
            .maxByOrNull { it.timeStamp ?: Instant.DISTANT_PAST }
            ?.payload as? CommunicationReplyDeliveryStatusPayloadErpModel

        return lastCommunication.generatePreviewMessage(pharmacyName)?.let { lastMessageDetails ->
            LastMessage(
                lastMessageDetails = lastMessageDetails,
                profile = lastCommunication.profile,
                payload = lastCommunication.payload,
                latestReservationPayload = reservationPayload,
                latestDeliveryPayload = deliveryPayload
            )
        }
    }
}

/**
 * The latest communication of an order, as shown in the order list. Like the detail screen, every reply counts as
 * newer than the dispense request it answers, even when a reply carries an earlier timestamp (e.g. a pharmacy clock
 * running behind).
 */
internal fun List<CommunicationErpModel>.latestOfOrder(): CommunicationErpModel? {
    val (dispenseRequests, replies) = partition {
        it.profile == CommunicationErpModel.CommunicationProfile.ErxCommunicationDispReq
    }
    return replies.maxByOrNull { it.timeStamp ?: Instant.DISTANT_PAST }
        ?: dispenseRequests.maxByOrNull { it.timeStamp ?: Instant.DISTANT_PAST }
}
