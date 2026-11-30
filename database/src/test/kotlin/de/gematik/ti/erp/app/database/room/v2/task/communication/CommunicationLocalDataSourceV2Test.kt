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

package de.gematik.ti.erp.app.database.room.v2.task.communication

import de.gematik.ti.erp.app.communication.model.CommunicationErpModel
import de.gematik.ti.erp.app.communication.model.CommunicationProfileV1
import de.gematik.ti.erp.app.communication.model.payload.CommunicationPayloadErpModel
import de.gematik.ti.erp.app.communication.model.payload.CommunicationReplyTextPayloadErpModel
import de.gematik.ti.erp.app.communication.model.payload.CommunicationSupplyOptionTypeErpModel
import de.gematik.ti.erp.app.communication.model.payload.DispenseRequestCommunicationPayloadV1ErpModel
import de.gematik.ti.erp.app.database.api.CommunicationLocalDataSource
import de.gematik.ti.erp.app.database.room.v2.task.prescription.ErpTaskEntity
import de.gematik.ti.erp.app.fhir.FhirCommunicationBundleErpModel
import de.gematik.ti.erp.app.fhir.communication.model.FhirDispenseCommunicationEntryErpModel
import de.gematik.ti.erp.app.fhir.communication.model.FhirReplyCommunicationEntryErpModel
import de.gematik.ti.erp.app.fhir.communication.model.support.CommunicationParticipantErpModel
import de.gematik.ti.erp.app.fhir.temporal.FhirTemporal
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours

@OptIn(ExperimentalCoroutinesApi::class)
class CommunicationLocalDataSourceV2Test {

    private class CommunicationStore {
        val communications = LinkedHashMap<String, ErpCommunicationEntity>()
        private val _flow = MutableStateFlow<List<ErpCommunicationEntity>>(emptyList())
        val flow: Flow<List<ErpCommunicationEntity>> get() = _flow

        fun put(entity: ErpCommunicationEntity) {
            communications[entity.communicationId] = entity
            _flow.value = communications.values.toList()
        }

        fun putAll(entities: List<ErpCommunicationEntity>) {
            entities.forEach { communications[it.communicationId] = it }
            _flow.value = communications.values.toList()
        }

        fun remove(taskId: String) {
            communications.remove(taskId)
            _flow.value = communications.values.toList()
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Shared in-memory store (holds all entity maps + reactive task flow)
    // ─────────────────────────────────────────────────────────────────────────

    private class FakeCommunicationDao(private val store: CommunicationStore) : CommunicationDao {
        var updateConsumedByIdsCalls = 0

        override suspend fun upsertAll(items: List<ErpCommunicationEntity>) = store.putAll(items)
        override suspend fun getByTaskId(taskId: String): List<ErpCommunicationEntity> =
            store.communications.values.filter { it.taskId == taskId }

        override suspend fun getById(id: String): ErpCommunicationEntity? = store.communications[id]

        override suspend fun deleteByProfileId(profileId: String) {
            store.communications.values.filter { it.profileId == profileId }.forEach {
                store.remove(it.communicationId)
            }
        }

        override suspend fun getOrderIdByTaskIdAndTelematikId(taskId: String, telematikId: String): String? {
            return store.communications.values
                .filter { it.taskId == taskId && it.telematikId == telematikId && it.orderId.isNotEmpty() }
                .maxByOrNull { it.timeStamp }
                ?.orderId
        }

        override suspend fun getOrderIdByTaskIdAndRecipient(
            taskId: String,
            recipient: String,
            profile: CommunicationProfileV1
        ): String? {
            return store.communications.values
                .filter { it.taskId == taskId && it.recipient == recipient && it.profile == profile && it.orderId.isNotEmpty() }
                .maxByOrNull { it.timeStamp }
                ?.orderId
        }

        override suspend fun getTaskIdByOrderId(orderId: String): String? =
            store.communications.values.firstOrNull { it.orderId == orderId && it.taskId.isNotEmpty() }?.taskId

        override fun observeByOrderAndProfile(orderId: String, profile: CommunicationProfileV1): Flow<List<ErpCommunicationEntity>> =
            store.flow.map { list -> list.filter { it.orderId == orderId && it.profile == profile } }

        override fun observeByTaskIdAndProfile(taskId: String, profile: CommunicationProfileV1): Flow<List<ErpCommunicationEntity>> =
            store.flow.map { list -> list.filter { it.taskId == taskId && it.profile == profile } }

        override fun observeByInsuranceAndProfileSorted(insuranceId: String, profile: CommunicationProfileV1): Flow<List<ErpCommunicationEntity>> =
            store.flow.map { list ->
                list.filter { it.insuranceId == insuranceId && it.profile == profile }
                    .sortedByDescending { it.timeStamp }
            }

        override fun observeRepliesForTaskIds(taskIds: List<String>, profile: CommunicationProfileV1): Flow<List<ErpCommunicationEntity>> =
            store.flow.map { list ->
                list.filter { it.taskId in taskIds && it.profile == profile }
                    .sortedByDescending { it.timeStamp }
            }

        override fun observeRepliesForTaskIdsFromSender(
            taskIds: List<String>,
            sender: String,
            profile: CommunicationProfileV1
        ): Flow<List<ErpCommunicationEntity>> =
            store.flow.map { list ->
                list.filter { it.taskId in taskIds && it.profile == profile && it.telematikId == sender }
                    .sortedByDescending { it.timeStamp }
            }

        override fun observeRepliesForOrderIdFromSender(
            orderId: String,
            profile: CommunicationProfileV1
        ): Flow<List<ErpCommunicationEntity>> =
            store.flow.map { list ->
                list.filter { it.orderId == orderId && it.profile == profile }
                    .sortedByDescending { it.timeStamp }
            }

        override fun observeUnreadCountByOrderAndTaskIds(taskIds: List<String>, orderId: String): Flow<Long> =
            store.flow.map { list ->
                list.count { it.taskId in taskIds && it.orderId == orderId && !it.consumed }.toLong()
            }

        override fun observeUnreadCountByInsurance(insuranceId: String): Flow<Long> =
            store.flow.map { list ->
                list.count { !it.consumed && it.insuranceId == insuranceId }.toLong()
            }

        override fun observeAll(): Flow<List<ErpCommunicationEntity>> = store.flow

        override fun observeUnread(): Flow<List<ErpCommunicationEntity>> =
            store.flow.map { list -> list.filter { !it.consumed } }

        override fun observeDistinctTaskIdsByOrder(orderId: String): Flow<List<String>> =
            store.flow.map { list -> list.filter { it.orderId == orderId }.map { it.taskId }.distinct() }

        override fun observeParentProfileIdByOrder(orderId: String): Flow<String?> =
            // no-op on test, works on task
            flowOf("profile-1")

        override fun observeParentProfileIdByTaskId(taskId: String): Flow<String?> =
            // no-op on test, works on task
            flowOf("profile-1")

        override suspend fun updateConsumedForGroup(
            orderId: String,
            taskId: String,
            payload: CommunicationPayloadErpModel?,
            sender: String,
            recipient: String,
            consumed: Boolean
        ): Int {
            val targets = store.communications.values.filter {
                it.orderId == orderId && it.taskId == taskId && it.payload == payload && it.telematikId == sender && it.recipient == recipient
            }
            targets.forEach {
                store.put(it.copy(consumed = consumed))
            }
            return targets.size
        }

        override suspend fun updateConsumedById(communicationId: String, consumed: Boolean): Int {
            val existing = store.communications[communicationId] ?: return 0
            store.put(existing.copy(consumed = consumed))
            return 1
        }

        override suspend fun getGroupMembersToUpdate(
            taskId: String,
            orderId: String,
            telematikId: String,
            recipient: String,
            consumed: Boolean
        ): List<ErpCommunicationEntity> = store.communications.values.toList().filter {
            it.taskId == taskId && it.orderId == orderId && it.telematikId == telematikId &&
                it.recipient == recipient && it.consumed != consumed
        }

        override suspend fun updateConsumedByIds(communicationIds: List<String>, consumed: Boolean): Int {
            updateConsumedByIdsCalls++
            val targets = communicationIds.mapNotNull { store.communications[it] }
            targets.forEach { store.put(it.copy(consumed = consumed)) }
            return targets.size
        }

        override suspend fun markOrderAsRead(
            orderId: String,
            dispReqProfile: CommunicationProfileV1,
            replyProfile: CommunicationProfileV1
        ): Int {
            val targets = store.communications.values.toList().filter {
                !it.consumed && (it.profile == dispReqProfile || it.profile == replyProfile) && it.orderId == orderId
            }
            targets.forEach { store.put(it.copy(consumed = true)) }
            return targets.size
        }

        override suspend fun updatePharmacyName(communicationId: String, pharmacyName: String): Int {
            val existing = store.communications[communicationId] ?: return 0
            store.put(existing.copy(pharmacyName = pharmacyName))
            return 1
        }

        override fun observeMaxTimestampByInsurance(insuranceId: String): Flow<Instant?> =
            store.flow.map { list ->
                list.filter { it.insuranceId == insuranceId }.map { it.timeStamp }.maxOrNull()
            }

        override suspend fun getInsuranceIdByTaskId(taskId: String): String =
            store.flow.map { list ->
                list.find { it.taskId == taskId }?.insuranceId
            }.first() ?: "insurance-1"

        override suspend fun getTaskByTaskId(taskId: String): ErpTaskEntity {
            return ErpTaskEntity(
                taskId = taskId,
                taskType = "Prescription",
                parentProfileId = "profile-1",
                accessCode = "123",
                name = "Task Name",
                redeemedOn = null,
                isEuRedeemable = false,
                isEuRedeemableByPatientAuthorization = false,
                lastModified = null,
                lastMedicationDispense = null,
                expiresOn = null,
                acceptUntil = null,
                authoredOn = null,
                status = de.gematik.ti.erp.app.task.model.TaskStatusEnum.Other,
                isIncomplete = false,
                pvsIdentifier = "",
                failureToReport = "",
                organizationId = null,
                practitionerId = null,
                patientId = null,
                insuranceInformationId = "insurance-1",
                medicationId = null,
                medicationRequestId = null,
                accidentInfoId = null,
                deviceRequestId = null,
                multiplePrescriptionId = null,
                scannedOn = null,
                index = 0
            )
        }

        override fun observeUnreadRepliesCount(taskIds: List<String>, profile: CommunicationProfileV1): Flow<Long> =
            store.flow.map { list ->
                list.count { it.taskId in taskIds && it.profile == profile && !it.consumed }.toLong()
            }

        override fun observeUnreadRepliesCountFromSender(taskIds: List<String>, sender: String, profile: CommunicationProfileV1): Flow<Long> =
            store.flow.map { list ->
                list.count { it.taskId in taskIds && it.profile == profile && it.telematikId == sender && !it.consumed }.toLong()
            }
    }

    private fun buildSut(): Pair<CommunicationLocalDataSource, CommunicationStore> {
        val store = CommunicationStore()
        val sut = CommunicationLocalDataSourceV2(
            dao = FakeCommunicationDao(store)
        )
        return sut to store
    }

    private fun entity(
        id: String,
        orderId: String = "order-1",
        taskId: String = "task-1",
        profileId: String = "profile-1",
        telematikId: String = "pharmacy-1",
        kvnr: String = "kvnr-1",
        consumed: Boolean = false,
        payload: CommunicationPayloadErpModel? = null,
        profile: CommunicationProfileV1 = CommunicationProfileV1.ErxCommunicationDispReq,
        recipient: String = "",
        insuranceId: String? = "profile-1",
        timeStamp: Instant = Clock.System.now()
    ) = ErpCommunicationEntity(
        communicationId = id,
        orderId = orderId,
        taskId = taskId,
        profileId = profileId,
        telematikId = telematikId,
        kvnr = kvnr,
        consumed = consumed,
        payload = payload,
        profile = profile,
        recipient = recipient,
        insuranceId = insuranceId,
        timeStamp = timeStamp
    )

    @Test
    fun loadDispReqCommunications_filtersByOrderAndProfile() = runTest {
        val (sut, store) = buildSut()
        store.putAll(
            listOf(
                entity("1", orderId = "O1", profile = CommunicationProfileV1.ErxCommunicationDispReq),
                entity("2", orderId = "O1", profile = CommunicationProfileV1.ErxCommunicationReply),
                entity("3", orderId = "O2", profile = CommunicationProfileV1.ErxCommunicationDispReq)
            )
        )

        val result = sut.loadDispReqCommunications("O1").first()
        assertEquals(1, result.size)
        assertEquals("1", result[0].communicationId)
    }

    @Test
    fun unreadMessagesCount_calculatesCorrectly() = runTest {
        val (sut, store) = buildSut()
        store.putAll(
            listOf(
                // Order 1: 2 unread dispReq -> 1 count
                entity("1", orderId = "O1", profile = CommunicationProfileV1.ErxCommunicationDispReq, consumed = false),
                entity("2", orderId = "O1", profile = CommunicationProfileV1.ErxCommunicationDispReq, consumed = false),
                // Order 2: 1 read dispReq -> 0 count
                entity("3", orderId = "O2", profile = CommunicationProfileV1.ErxCommunicationDispReq, consumed = true),
                // Replies: unique (taskId, payload) -> 2 unique unconsumed
                entity(
                    "4",
                    taskId = "T1",
                    payload = CommunicationReplyTextPayloadErpModel(transactionID = "t1", text = "P1"),
                    profile = CommunicationProfileV1.ErxCommunicationReply,
                    consumed = false
                ),
                entity(
                    "5",
                    taskId = "T1",
                    payload = CommunicationReplyTextPayloadErpModel(transactionID = "t1", text = "P1"),
                    profile = CommunicationProfileV1.ErxCommunicationReply,
                    consumed = false
                ), // Duplicate (T1, P1)
                entity(
                    "6",
                    taskId = "T2",
                    payload = CommunicationReplyTextPayloadErpModel(transactionID = "t2", text = "P2"),
                    profile = CommunicationProfileV1.ErxCommunicationReply,
                    consumed = false
                )
            )
        )

        val count = sut.unreadMessagesCount().first()
        assertEquals(3, count) // 1 (Order O1) + 2 (Replies: (T1, P1) and (T2, P2))
    }

    @Test
    fun setCommunicationStatus_updatesGroup() = runTest {
        val (sut, store) = buildSut()
        val p1 = CommunicationReplyTextPayloadErpModel(transactionID = "t1", text = "P1")
        val e1 = entity("1", orderId = "O1", taskId = "T1", payload = p1, telematikId = "S1", consumed = false)
        val e2 = entity("2", orderId = "O1", taskId = "T1", payload = p1, telematikId = "S1", consumed = false)
        val e3 = entity("3", orderId = "O1", taskId = "T2", payload = p1, telematikId = "S1", consumed = false)
        store.putAll(listOf(e1, e2, e3))

        sut.setCommunicationStatus("1", true)

        assertTrue(store.communications["1"]!!.consumed)
        assertTrue(store.communications["2"]!!.consumed)
        assertFalse(store.communications["3"]!!.consumed) // Different taskId
    }

    @Test
    fun setCommunicationStatus_writesOnlyTheDuplicatesStillToChangeInOneStatement() = runTest {
        val store = CommunicationStore()
        val dao = FakeCommunicationDao(store)
        val sut = CommunicationLocalDataSourceV2(dao = dao)
        val p1 = CommunicationReplyTextPayloadErpModel(transactionID = "t1", text = "P1")
        val p2 = CommunicationReplyTextPayloadErpModel(transactionID = "t2", text = "P2")
        store.putAll(
            listOf(
                entity("1", orderId = "O1", taskId = "T1", payload = p1, telematikId = "S1", consumed = false),
                entity("2", orderId = "O1", taskId = "T1", payload = p1, telematikId = "S1", consumed = true),
                entity("3", orderId = "O1", taskId = "T1", payload = p1, telematikId = "S1", consumed = false),
                entity("4", orderId = "O1", taskId = "T1", payload = p2, telematikId = "S1", consumed = false)
            )
        )

        sut.setCommunicationStatus("1", true)

        assertEquals(1, dao.updateConsumedByIdsCalls)
        assertTrue(store.communications["1"]!!.consumed)
        assertTrue(store.communications["3"]!!.consumed)
        assertFalse(store.communications["4"]!!.consumed) // Different payload
    }

    @Test
    fun setCommunicationStatus_doesNotWriteWhenTheGroupAlreadyHasTheState() = runTest {
        val store = CommunicationStore()
        val dao = FakeCommunicationDao(store)
        val sut = CommunicationLocalDataSourceV2(dao = dao)
        val p1 = CommunicationReplyTextPayloadErpModel(transactionID = "t1", text = "P1")
        store.putAll(
            listOf(
                entity("1", orderId = "O1", taskId = "T1", payload = p1, telematikId = "S1", consumed = true),
                entity("2", orderId = "O1", taskId = "T1", payload = p1, telematikId = "S1", consumed = true)
            )
        )

        sut.setCommunicationStatus("1", true)

        assertEquals(0, dao.updateConsumedByIdsCalls)
    }

    @Test
    fun markOrderAsRead_marksTheDispenseRequestsAndTheRepliesOfTheOrder() = runTest {
        val (sut, store) = buildSut()
        val dispReq = CommunicationProfileV1.ErxCommunicationDispReq
        val reply = CommunicationProfileV1.ErxCommunicationReply
        store.putAll(
            listOf(
                entity("dispReq-O1", orderId = "O1", taskId = "T1", profile = dispReq),
                entity("reply-O1", orderId = "O1", taskId = "T1", profile = reply),
                // The same task redeemed again at the same pharmacy is a separate order and stays unread
                entity("dispReq-O1b", orderId = "O1b", taskId = "T1", profile = dispReq),
                entity("reply-O1b", orderId = "O1b", taskId = "T1", profile = reply),
                // Replies without an order id are consumed by id, not with the order
                entity("reply-no-order", orderId = "", taskId = "T1", profile = reply),
                entity("dispReq-O2", orderId = "O2", taskId = "T2", profile = dispReq),
                entity("reply-O2", orderId = "O2", taskId = "T2", profile = reply)
            )
        )

        sut.markOrderAsRead("O1")

        assertTrue(store.communications["dispReq-O1"]!!.consumed)
        assertTrue(store.communications["reply-O1"]!!.consumed)
        assertFalse(store.communications["reply-no-order"]!!.consumed)
        assertFalse(store.communications["dispReq-O1b"]!!.consumed)
        assertFalse(store.communications["reply-O1b"]!!.consumed)
        assertFalse(store.communications["dispReq-O2"]!!.consumed)
        assertFalse(store.communications["reply-O2"]!!.consumed)
    }

    @Test
    fun latestCommunicationTimestamp_returnsMax() = runTest {
        val (sut, store) = buildSut()
        val now = Clock.System.now()
        val t1 = now.minus(Duration.parse("1h"))
        val t2 = now

        store.putAll(
            listOf(
                entity("1", insuranceId = "profile-1", timeStamp = t1),
                entity("2", insuranceId = "profile-1", timeStamp = t2),
                entity("3", insuranceId = "profile-2", timeStamp = now.plus(Duration.parse("1h")))
            )
        )

        val result = sut.latestCommunicationTimestamp("profile-1").first()
        assertEquals(t2, result)
    }

    @Test
    fun saveCommunications_savesAllMappedMessages() = runTest {
        val (sut, store) = buildSut()
        val bundle = de.gematik.ti.erp.app.fhir.FhirCommunicationBundleErpModel(
            total = 1,
            messages = listOf(
                de.gematik.ti.erp.app.fhir.communication.model.FhirDispenseCommunicationEntryErpModel(
                    id = "msg-123",
                    profile = "dispense-profile",
                    taskId = "task-abc",
                    sender = de.gematik.ti.erp.app.fhir.communication.model.support.CommunicationParticipantErpModel("patient-456"),
                    recipient = de.gematik.ti.erp.app.fhir.communication.model.support.CommunicationParticipantErpModel("pharmacy-123"),
                    sent = null,
                    payload = """{"version":1,"supplyOptionsType":"onPremise","name":"Test","address":["Street"],"phone":"123"}"""
                )
            )
        )

        val savedCount = sut.saveCommunications(bundle)
        assertEquals(1, savedCount)
        val saved = store.communications["msg-123"]
        assertNotNull(saved)
        assertEquals("task-abc", saved.taskId)
        assertEquals(
            DispenseRequestCommunicationPayloadV1ErpModel(
                version = 1,
                supplyOptionsType = CommunicationSupplyOptionTypeErpModel.ON_PREMISE,
                name = "Test",
                address = listOf("Street"),
                phone = "123"
            ),
            saved.payload
        )
        assertEquals("pharmacy-123", saved.telematikId)
        assertEquals("patient-456", saved.kvnr)
    }

    @Test
    fun saveCommunications_reply_storesPharmacyAsTelematikIdAndPatientAsKvnr() = runTest {
        val (sut, store) = buildSut()

        sut.saveCommunications(replyBundle(taskId = "task-1", sender = "pharmacy-1"))

        val saved = store.communications["reply-1"]
        assertNotNull(saved)
        assertEquals("pharmacy-1", saved.telematikId)
        assertEquals("patient-1", saved.kvnr)
    }

    @Test
    fun saveCommunications_erpModelDispenseRequest_storesPharmacyAsTelematikIdAndPatientAsKvnr_andReadsSenderBack() = runTest {
        val (sut, store) = buildSut()
        val dispenseRequest = CommunicationErpModel(
            communicationId = "dispreq-1",
            orderId = "order-1",
            taskId = "task-1",
            senderTelematikId = "patient-1",
            consumed = false,
            profile = CommunicationErpModel.CommunicationProfile.ErxCommunicationDispReq,
            recipient = "pharmacy-1",
            profileId = "profile-1",
            timeStamp = Clock.System.now()
        )

        sut.saveCommunications(listOf(dispenseRequest))

        val saved = store.communications["dispreq-1"]
        assertNotNull(saved)
        assertEquals("pharmacy-1", saved.telematikId)
        assertEquals("patient-1", saved.kvnr)
        assertEquals("patient-1", sut.loadDispReqCommunications("order-1").first().single().senderTelematikId)
    }

    @Test
    fun saveCommunications_erpModelReply_storesPharmacyAsTelematikIdAndPatientAsKvnr_andReadsSenderBack() = runTest {
        val (sut, store) = buildSut()
        val reply = CommunicationErpModel(
            communicationId = "reply-1",
            orderId = "order-1",
            taskId = "task-1",
            senderTelematikId = "pharmacy-1",
            consumed = false,
            profile = CommunicationErpModel.CommunicationProfile.ErxCommunicationReply,
            recipient = "patient-1",
            profileId = "profile-1",
            timeStamp = Clock.System.now()
        )

        sut.saveCommunications(listOf(reply))

        val saved = store.communications["reply-1"]
        assertNotNull(saved)
        assertEquals("pharmacy-1", saved.telematikId)
        assertEquals("patient-1", saved.kvnr)
        assertEquals("pharmacy-1", sut.loadRepliedCommunications("order-1").first().single().senderTelematikId)
    }

    @Test
    fun saveLocalCommunication_storesPharmacyAsTelematikIdAndRecipient() = runTest {
        val (sut, store) = buildSut()

        sut.saveLocalCommunication(taskId = "task-1", pharmacyId = "pharmacy-1", transactionId = "transaction-1")

        val saved = store.communications["transaction-1"]
        assertNotNull(saved)
        assertEquals("pharmacy-1", saved.telematikId)
        assertEquals("pharmacy-1", saved.recipient)
    }

    @Test
    fun saveCommunications_replyWithNoResolvableOrderId_fallsBackToTaskIdAndTelematikIdAsOrderId() = runTest {
        // Real-world scenario: the dispense-request was created and redeemed on a different device and
        // is not known locally (e.g. already removed server-side), and the reply itself carries no
        // OrderID identifier either. Without a fallback, this reply would be persisted with a blank
        // orderId, making the resulting order permanently un-openable (order lookups key on orderId).
        val (sut, store) = buildSut()
        val bundle = de.gematik.ti.erp.app.fhir.FhirCommunicationBundleErpModel(
            total = 1,
            messages = listOf(
                de.gematik.ti.erp.app.fhir.communication.model.FhirReplyCommunicationEntryErpModel(
                    id = "reply-1",
                    profile = "reply-profile",
                    taskId = "task-orphan",
                    sender = de.gematik.ti.erp.app.fhir.communication.model.support.CommunicationParticipantErpModel("pharmacy-999"),
                    recipient = de.gematik.ti.erp.app.fhir.communication.model.support.CommunicationParticipantErpModel("patient-999"),
                    orderId = null,
                    sent = null,
                    received = null,
                    payload = """
                        {"type":"de.gematik.ti.erp.app.communication.model.payload.CommunicationReplyTextPayloadErpModel",
                        "version":3,"communicationType":"text","transactionID":"","text":"Ready for pickup"}
                    """.trimIndent()
                )
            )
        )

        val savedCount = sut.saveCommunications(bundle)
        assertEquals(1, savedCount)
        val saved = store.communications["reply-1"]
        assertNotNull(saved)
        assertEquals("task-orphan:pharmacy-999", saved.orderId)
    }

    @Test
    fun saveCommunications_replyWithoutOrderId_isLinkedToOrderOfSamePharmacy_whenTaskWasSentToSeveralPharmacies() = runTest {
        // Task sent to pharmacy A (rejected), then to pharmacy B. The reply of B must end up in the order of B.
        val (sut, store) = buildSut()
        val now = Clock.System.now()
        store.putAll(
            listOf(
                entity("dispreq-a", orderId = "order-a", taskId = "task-1", recipient = "pharmacy-a", timeStamp = now - 2.hours),
                entity("dispreq-b", orderId = "order-b", taskId = "task-1", recipient = "pharmacy-b", timeStamp = now - 1.hours)
            )
        )

        sut.saveCommunications(replyBundle(taskId = "task-1", sender = "pharmacy-b"))

        assertEquals("order-b", store.communications["reply-1"]?.orderId)
    }

    @Test
    fun saveCommunications_replyWithoutOrderId_isNotLinkedToOrderOfOtherPharmacy() = runTest {
        val (sut, store) = buildSut()
        store.put(entity("dispreq-a", orderId = "order-a", taskId = "task-1", recipient = "pharmacy-a"))

        sut.saveCommunications(replyBundle(taskId = "task-1", sender = "pharmacy-b"))

        assertEquals("task-1:pharmacy-b", store.communications["reply-1"]?.orderId)
    }

    @Test
    fun saveCommunications_replyWithoutOrderId_isLinkedToDispenseRequestOfSamePharmacyInSameBundle() = runTest {
        val (sut, store) = buildSut()
        val now = Clock.System.now()
        val dispenseRequests = listOf("a", "b").mapIndexed { index, pharmacy ->
            FhirDispenseCommunicationEntryErpModel(
                id = "dispreq-$pharmacy",
                profile = "dispense-profile",
                taskId = "task-1",
                sender = CommunicationParticipantErpModel("patient-1"),
                recipient = CommunicationParticipantErpModel("pharmacy-$pharmacy"),
                sent = FhirTemporal.Instant(now - (2 - index).hours),
                orderId = "order-$pharmacy",
                payload = """{"version":3,"communicationType":"order","transactionID":"order-$pharmacy","supplyOptionsType":"onPremise","phone":"123"}"""
            )
        }
        val reply = replyBundle(taskId = "task-1", sender = "pharmacy-b").messages
        val bundle = FhirCommunicationBundleErpModel(total = 3, messages = dispenseRequests + reply)

        sut.saveCommunications(bundle)

        assertEquals("order-b", store.communications["reply-1"]?.orderId)
    }

    @Test
    fun saveCommunications_replyWithOrderId_keepsItsOrderId() = runTest {
        val (sut, store) = buildSut()
        store.put(entity("dispreq-a", orderId = "order-a", taskId = "task-1", recipient = "pharmacy-a"))

        sut.saveCommunications(replyBundle(taskId = "task-1", sender = "pharmacy-b", orderId = "order-b"))

        assertEquals("order-b", store.communications["reply-1"]?.orderId)
    }

    @Test
    fun saveCommunications_replyWithoutOrderId_ignoresTransactionId() = runTest {
        // The transactionID is not used for grouping, even if it equals the orderId of another order of the task
        val (sut, store) = buildSut()
        store.putAll(
            listOf(
                entity("dispreq-a", orderId = "order-a", taskId = "task-1", recipient = "pharmacy-a"),
                entity("dispreq-b", orderId = "order-b", taskId = "task-1", recipient = "pharmacy-b")
            )
        )

        sut.saveCommunications(replyBundle(taskId = "task-1", sender = "pharmacy-b", transactionId = "order-a"))

        assertEquals("order-b", store.communications["reply-1"]?.orderId)
    }

    @Test
    fun saveCommunications_replyWithoutOrderIdAndNoOrderOfPharmacy_fallsBackToSyntheticOrderId() = runTest {
        val (sut, store) = buildSut()

        sut.saveCommunications(replyBundle(taskId = "task-1", sender = "pharmacy-1"))

        assertEquals("task-1:pharmacy-1", store.communications["reply-1"]?.orderId)
    }

    private fun replyBundle(
        taskId: String?,
        sender: String,
        orderId: String? = null,
        transactionId: String = "tx-1"
    ) = FhirCommunicationBundleErpModel(
        total = 1,
        messages = listOf(
            FhirReplyCommunicationEntryErpModel(
                id = "reply-1",
                profile = "reply-profile",
                taskId = taskId,
                sender = CommunicationParticipantErpModel(sender),
                recipient = CommunicationParticipantErpModel("patient-1"),
                orderId = orderId,
                sent = null,
                received = null,
                payload = """{"version":3,"communicationType":"text","transactionID":"$transactionId","text":"Ready for pickup"}"""
            )
        )
    )
}
