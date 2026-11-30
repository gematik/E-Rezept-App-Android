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

package de.gematik.ti.erp.app.pharmacy.usecase

import de.gematik.ti.erp.app.pharmacy.model.PharmacyErpModel
import de.gematik.ti.erp.app.pharmacy.repository.PharmacyRepository
import io.mockk.MockKAnnotations
import io.mockk.coEvery
import io.mockk.mockk
import junit.framework.TestCase.assertEquals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.Instant
import org.junit.After
import org.junit.Before
import org.junit.Test

class GetPharmaciesUseCaseTest {

    private val repository: PharmacyRepository = mockk()
    private val dispatcher = StandardTestDispatcher()
    private val testScope = TestScope(dispatcher)

    private val fav1 = PharmacyErpModel(
        Instant.parse("2024-08-01T00:00:00Z"),
        isFavorite = true,
        isOftenUsed = false,
        usageCount = 1,
        telematikId = "Fav 1",
        name = "Fav 1",
        address = null,
        contact = null
    )

    private val fav2 = PharmacyErpModel(
        Instant.parse("2024-08-02T00:00:00Z"),
        isFavorite = true,
        isOftenUsed = false,
        usageCount = 1,
        telematikId = "Fav 2",
        name = "Fav 2",
        address = null,
        contact = null
    )

    private val fav3 = PharmacyErpModel(
        Instant.parse("2024-08-03T00:00:00Z"),
        isFavorite = true,
        isOftenUsed = false,
        usageCount = 1,
        telematikId = "Fav 3",
        name = "Fav 3",
        address = null,
        contact = null
    )

    private val fav4 = PharmacyErpModel(
        Instant.parse("2024-08-04T00:00:00Z"),
        isFavorite = true,
        isOftenUsed = false,
        usageCount = 1,
        telematikId = "Fav 4",
        name = "Fav 4",
        address = null,
        contact = null
    )

    private val fav5 = PharmacyErpModel(
        Instant.parse("2024-08-05T00:00:00Z"),
        isFavorite = true,
        isOftenUsed = false,
        usageCount = 1,
        telematikId = "Fav 5",
        name = "Fav 5",
        address = null,
        contact = null
    )

    private val fav6 = PharmacyErpModel(
        Instant.parse("2024-08-06T00:00:00Z"),
        isFavorite = true,
        isOftenUsed = false,
        usageCount = 1,
        telematikId = "Fav 6",
        name = "Fav 6",
        address = null,
        contact = null
    )

    private val fav7 = PharmacyErpModel(
        Instant.parse("2024-08-07T00:00:00Z"),
        isFavorite = true,
        isOftenUsed = false,
        usageCount = 1,
        telematikId = "Fav 7",
        name = "Fav 7",
        address = null,
        contact = null
    )

    private val favAlsoOften = PharmacyErpModel(
        Instant.parse("2024-08-08T00:00:00Z"),
        isFavorite = true,
        isOftenUsed = true,
        usageCount = 1,
        telematikId = "Fav Also Often",
        name = "Fav Also Often",
        address = null,
        contact = null
    )

    private val often1 = PharmacyErpModel(
        Instant.parse("2024-08-01T00:00:00Z"),
        isFavorite = false,
        isOftenUsed = true,
        usageCount = 1,
        telematikId = "Often 1",
        name = "Often 1",
        address = null,
        contact = null
    )

    private val often2 = PharmacyErpModel(
        Instant.parse("2024-08-02T00:00:00Z"),
        isFavorite = false,
        isOftenUsed = true,
        usageCount = 1,
        telematikId = "Often 2",
        name = "Often 2",
        address = null,
        contact = null
    )

    private val often3 = PharmacyErpModel(
        Instant.parse("2024-08-03T00:00:00Z"),
        isFavorite = false,
        isOftenUsed = true,
        usageCount = 1,
        telematikId = "Often 3",
        name = "Often 3",
        address = null,
        contact = null
    )

    private val often4 = PharmacyErpModel(
        Instant.parse("2024-08-04T00:00:00Z"),
        isFavorite = false,
        isOftenUsed = true,
        usageCount = 1,
        telematikId = "Often 4",
        name = "Often 4",
        address = null,
        contact = null
    )

    private lateinit var useCase: GetPharmaciesUseCase

    @OptIn(ExperimentalCoroutinesApi::class)
    @Before
    fun setUp() {
        MockKAnnotations.init(this)
        Dispatchers.setMain(dispatcher)
        useCase = GetPharmaciesUseCase(repository, dispatcher)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `when no favourites show the often used ones in descending order`() {
        coEvery { repository.loadPharmacies() } returns flowOf(
            listOf(
                often1,
                often2,
                often3,
                often4
            )
        )

        testScope.runTest {
            advanceUntilIdle()
            val results = useCase.invoke().first()
            assert(results.size == 4)
            assertEquals(
                listOf(
                    often4,
                    often3,
                    often2,
                    often1
                ),
                results
            )
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `when no often used ones or no favourites, show nothing`() {
        coEvery { repository.loadPharmacies() } returns flowOf(emptyList())
        testScope.runTest {
            advanceUntilIdle()
            val results = useCase.invoke().first().map { it.name }
            assert(results.isEmpty())
            assertEquals(
                emptyList<String>(),
                results
            )
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `favourites are followed by often used ones until five entries are reached`() {
        coEvery { repository.loadPharmacies() } returns flowOf(
            listOf(fav1, favAlsoOften, often1, often2, often3, often4)
        )

        testScope.runTest {
            advanceUntilIdle()
            val results = useCase.invoke().first().map { it.name }
            assertEquals(listOf("Fav Also Often", "Fav 1", "Often 4", "Often 3", "Often 2"), results)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `exactly five favourites show no often used ones`() {
        coEvery { repository.loadPharmacies() } returns flowOf(
            listOf(fav1, fav2, fav3, fav4, fav5, often1)
        )

        testScope.runTest {
            advanceUntilIdle()
            val results = useCase.invoke().first().map { it.name }
            assertEquals(listOf("Fav 5", "Fav 4", "Fav 3", "Fav 2", "Fav 1"), results)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `more than five favourites are all shown without often used ones`() {
        coEvery { repository.loadPharmacies() } returns flowOf(
            listOf(fav1, fav2, fav3, fav4, fav5, fav6, fav7, often1)
        )

        testScope.runTest {
            advanceUntilIdle()
            val results = useCase.invoke().first().map { it.name }
            assertEquals(listOf("Fav 7", "Fav 6", "Fav 5", "Fav 4", "Fav 3", "Fav 2", "Fav 1"), results)
        }
    }
}
