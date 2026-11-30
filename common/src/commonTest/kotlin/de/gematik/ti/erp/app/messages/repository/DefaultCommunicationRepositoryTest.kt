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

package de.gematik.ti.erp.app.messages.repository

import de.gematik.ti.erp.app.DispatchProvider
import de.gematik.ti.erp.app.api.FhirPagination
import de.gematik.ti.erp.app.database.api.CommunicationLocalDataSource
import de.gematik.ti.erp.app.database.api.task.TaskLocalDataSource
import de.gematik.ti.erp.app.fhir.FhirCommunicationBundleErpModel
import de.gematik.ti.erp.app.fhir.communication.model.FhirCommunicationEntryErpModel
import de.gematik.ti.erp.app.fhir.communication.model.FhirReplyCommunicationEntryErpModel
import de.gematik.ti.erp.app.fhir.communication.model.support.CommunicationParticipantErpModel
import de.gematik.ti.erp.app.fhir.communication.parser.CommunicationParser
import de.gematik.ti.erp.app.fhir.pharmacy.parser.PharmacyBundleParser
import de.gematik.ti.erp.app.fhir.temporal.FhirTemporal
import de.gematik.ti.erp.app.pharmacy.repository.datasource.remote.PharmacyRemoteDataSource
import de.gematik.ti.erp.app.prescription.remote.PrescriptionRemoteDataSource
import de.gematik.ti.erp.app.profiles.repository.ProfileRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Instant
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Before
import org.junit.Test
import kotlin.test.assertTrue

/**
 * Paging of [DefaultCommunicationRepository.downloadCommunications]: the first page is requested with the `sent`
 * timestamp, every further page by its `next` link.
 */
class DefaultCommunicationRepositoryTest {

    private val dispatcher = StandardTestDispatcher()
    private val dispatchers = object : DispatchProvider {
        override val io: CoroutineDispatcher = dispatcher
    }

    private val remoteDataSource: PrescriptionRemoteDataSource = mockk()
    private val pharmacyRemoteDataSource: PharmacyRemoteDataSource = mockk()
    private val taskLocalDataSource: TaskLocalDataSource = mockk()
    private val communicationLocalDataSource: CommunicationLocalDataSource = mockk()
    private val communicationParser: CommunicationParser = mockk()

    private lateinit var repository: DefaultCommunicationRepository

    private val firstPage: JsonElement = JsonPrimitive("first-page")
    private val secondPage: JsonElement = JsonPrimitive("second-page")

    @Before
    fun setUp() {
        repository = DefaultCommunicationRepository(
            taskRemoteDataSource = remoteDataSource,
            pharmacyRemoteDataSource = pharmacyRemoteDataSource,
            taskLocalDataSource = taskLocalDataSource,
            communicationLocalDataSource = communicationLocalDataSource,
            communicationParser = communicationParser,
            pharmacyBundleParser = mockk<PharmacyBundleParser>(),
            profiles = mockk<ProfileRepository>(),
            paginator = FhirPagination(),
            dispatchers = dispatchers
        )

        every { communicationLocalDataSource.latestCommunicationTimestamp(PROFILE_ID) } returns flowOf(LAST_SYNC)
        coEvery { communicationLocalDataSource.saveCommunications(any<FhirCommunicationBundleErpModel>()) } answers {
            firstArg<FhirCommunicationBundleErpModel>().messages.size
        }
        coEvery { taskLocalDataSource.updateDigaCommunicationSent(any(), any()) } just runs
        coEvery { pharmacyRemoteDataSource.searchPharmacyByTelematikId(any(), any()) } returns Result.failure(IllegalStateException())

        coEvery { remoteDataSource.fetchCommunications(PROFILE_ID, any(), any()) } returns Result.success(firstPage)
        coEvery { remoteDataSource.fetchCommunicationsByUrl(PROFILE_ID, NEXT_PAGE_URL) } returns Result.success(secondPage)
    }

    @Test
    fun `51 communications are downloaded on two pages by following the next link`() = runTest(dispatcher) {
        every { communicationParser.extract(firstPage) } returns bundle(replies(from = 1, to = 50), nextPageUrl = NEXT_PAGE_URL)
        every { communicationParser.extract(secondPage) } returns bundle(replies(from = 51, to = 51), nextPageUrl = null)

        val result = repository.downloadCommunications(PROFILE_ID)

        assertTrue(result.isSuccess)
        coVerify(exactly = 1) {
            remoteDataSource.fetchCommunications(profileId = PROFILE_ID, count = 50, lastKnownUpdate = "gt2026-10-12T10:00:00Z")
        }
        coVerify(exactly = 1) { remoteDataSource.fetchCommunicationsByUrl(PROFILE_ID, NEXT_PAGE_URL) }
        coVerify(exactly = 1) { communicationLocalDataSource.saveCommunications(match<FhirCommunicationBundleErpModel> { it.messages.size == 50 }) }
        coVerify(exactly = 1) { communicationLocalDataSource.saveCommunications(match<FhirCommunicationBundleErpModel> { it.messages.size == 1 }) }
    }

    @Test
    fun `a single page without next link is the last page`() = runTest(dispatcher) {
        every { communicationParser.extract(firstPage) } returns bundle(replies(from = 1, to = 50), nextPageUrl = null)

        val result = repository.downloadCommunications(PROFILE_ID)

        assertTrue(result.isSuccess)
        coVerify(exactly = 0) { remoteDataSource.fetchCommunicationsByUrl(any(), any()) }
        coVerify(exactly = 1) { communicationLocalDataSource.saveCommunications(any<FhirCommunicationBundleErpModel>()) }
    }

    // Paging used to stop as soon as fewer communications than the page size were saved, e.g. on DiGA messages
    @Test
    fun `paging continues when a page has nothing to save`() = runTest(dispatcher) {
        every { communicationParser.extract(firstPage) } returns bundle(
            replies(from = 1, to = 50).map { it.copy(isDiga = true) },
            nextPageUrl = NEXT_PAGE_URL
        )
        every { communicationParser.extract(secondPage) } returns bundle(replies(from = 51, to = 51), nextPageUrl = null)

        val result = repository.downloadCommunications(PROFILE_ID)

        assertTrue(result.isSuccess)
        coVerify(exactly = 1) { remoteDataSource.fetchCommunicationsByUrl(PROFILE_ID, NEXT_PAGE_URL) }
        coVerify(exactly = 1) { communicationLocalDataSource.saveCommunications(match<FhirCommunicationBundleErpModel> { it.messages.size == 1 }) }
    }

    @Test
    fun `a failing next page fails the download`() = runTest(dispatcher) {
        every { communicationParser.extract(firstPage) } returns bundle(replies(from = 1, to = 50), nextPageUrl = NEXT_PAGE_URL)
        coEvery { remoteDataSource.fetchCommunicationsByUrl(PROFILE_ID, NEXT_PAGE_URL) } returns Result.failure(IllegalStateException())

        val result = repository.downloadCommunications(PROFILE_ID)

        assertTrue(result.isFailure)
        coVerify(exactly = 1) { communicationLocalDataSource.saveCommunications(any<FhirCommunicationBundleErpModel>()) }
    }

    private fun bundle(messages: List<FhirCommunicationEntryErpModel>, nextPageUrl: String?) =
        FhirCommunicationBundleErpModel(total = messages.size, messages = messages, nextPageUrl = nextPageUrl)

    private fun replies(from: Int, to: Int) = (from..to).map { index ->
        FhirReplyCommunicationEntryErpModel(
            id = "reply-$index",
            profile = "https://gematik.de/fhir/erp/StructureDefinition/GEM_ERP_PR_Communication_Reply",
            taskId = "task-$index",
            sender = CommunicationParticipantErpModel("3-01.2.2023001.16.101"),
            recipient = CommunicationParticipantErpModel("X110000000"),
            orderId = "order-$index",
            sent = FhirTemporal.Instant(LAST_SYNC.plus(kotlin.time.Duration.parse("${index}s"))),
            received = null
        )
    }

    private companion object {
        const val PROFILE_ID = "profile-1"
        const val NEXT_PAGE_URL = "https://erp-test.zentral.erp.splitdns.ti-dienste.de/Communication?_sort=sent&_count=50&__offset=50"
        val LAST_SYNC: Instant = Instant.parse("2026-10-12T10:00:00Z")
    }
}
