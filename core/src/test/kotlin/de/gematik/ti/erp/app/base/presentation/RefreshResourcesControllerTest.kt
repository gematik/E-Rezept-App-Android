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

package de.gematik.ti.erp.app.base.presentation

import de.gematik.ti.erp.app.authentication.presentation.BiometricAuthenticator
import de.gematik.ti.erp.app.authentication.usecase.ChooseAuthenticationDataUseCase
import de.gematik.ti.erp.app.base.NetworkStatusTracker
import de.gematik.ti.erp.app.base.usecase.DownloadAllResourcesUseCase
import de.gematik.ti.erp.app.profile.model.ProfileErpModel
import de.gematik.ti.erp.app.profiles.usecase.GetActiveProfileUseCase
import de.gematik.ti.erp.app.profiles.usecase.GetProfileByIdUseCase
import de.gematik.ti.erp.app.profiles.usecase.GetProfilesUseCase
import de.gematik.ti.erp.app.userauthentication.model.UserAuthenticationErpModel
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class RefreshResourcesControllerTest {

    private val dispatcher = StandardTestDispatcher()

    private val getActiveProfileUseCase: GetActiveProfileUseCase = mockk()
    private val chooseAuthenticationDataUseCase: ChooseAuthenticationDataUseCase = mockk()
    private val downloadAllResourcesUseCase: DownloadAllResourcesUseCase = mockk()
    private val getProfileByIdUseCase: GetProfileByIdUseCase = mockk(relaxed = true)
    private val getProfilesUseCase: GetProfilesUseCase = mockk(relaxed = true)
    private val networkStatusTracker: NetworkStatusTracker = mockk()
    private val biometricAuthenticator: BiometricAuthenticator = mockk(relaxed = true)

    private lateinit var controller: TestRefreshController

    /** A screen controller that only counts how often it was asked to reload. */
    private class TestRefreshController(dependencies: RefreshResourcesDependencies) : RefreshResourcesController(dependencies) {
        var refreshedCount = 0
        override fun onRefreshed() {
            refreshedCount++
        }
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        every { networkStatusTracker.networkStatus } returns flowOf(true)
        every { getProfileByIdUseCase.invoke(any()) } returns emptyFlow()
        every { getProfilesUseCase.invoke() } returns emptyFlow()
        coEvery { downloadAllResourcesUseCase.invoke(PROFILE_ID) } returns Result.success(0)
        activeProfile(isLoggedIn = false)

        controller = TestRefreshController(
            RefreshResourcesDependencies(
                getProfileByIdUseCase = getProfileByIdUseCase,
                getProfilesUseCase = getProfilesUseCase,
                getActiveProfileUseCase = getActiveProfileUseCase,
                chooseAuthenticationDataUseCase = chooseAuthenticationDataUseCase,
                networkStatusTracker = networkStatusTracker,
                biometricAuthenticator = biometricAuthenticator,
                downloadAllResourcesUseCase = downloadAllResourcesUseCase
            )
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `refresh downloads everything when the active profile is logged in`() = runTest(dispatcher) {
        activeProfile(isLoggedIn = true)

        controller.refresh()
        advanceUntilIdle()

        coVerify(exactly = 1) { downloadAllResourcesUseCase.invoke(PROFILE_ID) }
        assertEquals(1, controller.refreshedCount)
        assertEquals(false, controller.refreshEvent.payload)
        assertNull(controller.loginStartedEvent.payload)
    }

    @Test
    fun `refresh starts the login instead of downloading when the active profile is not logged in`() = runTest(dispatcher) {
        activeProfile(isLoggedIn = false)
        coEvery { chooseAuthenticationDataUseCase.invoke(PROFILE_ID) } returns flowOf(
            UserAuthenticationErpModel.HealthCard(
                singleSignOnTokenErpModel = null,
                cardAccessNumber = CAN,
                healthCardCertificate = ByteArray(0)
            )
        )

        controller.refresh()
        advanceUntilIdle()

        coVerify(exactly = 0) { downloadAllResourcesUseCase.invoke(any()) }
        assertEquals(0, controller.refreshedCount)
        assertEquals(true, controller.loginStartedEvent.payload)
        assertEquals(false, controller.refreshEvent.payload)
        assertEquals(CAN, controller.chooseAuthenticationNavigationEvents.showCardWallWithFilledCanEvent.payload?.can)
    }

    @Test
    fun `refreshIfLoggedIn downloads only when the user is logged in`() = runTest(dispatcher) {
        activeProfile(isLoggedIn = false)
        assertFalse(controller.refreshIfLoggedIn())
        advanceUntilIdle()
        coVerify(exactly = 0) { downloadAllResourcesUseCase.invoke(any()) }

        activeProfile(isLoggedIn = true)
        assertTrue(controller.refreshIfLoggedIn())
        advanceUntilIdle()
        coVerify(exactly = 1) { downloadAllResourcesUseCase.invoke(PROFILE_ID) }
        assertEquals(1, controller.refreshedCount)
    }

    @Test
    fun `a failing download ends the refresh without reloading the screen`() = runTest(dispatcher) {
        activeProfile(isLoggedIn = true)
        coEvery { downloadAllResourcesUseCase.invoke(PROFILE_ID) } returns Result.failure(IllegalStateException())

        controller.refresh()
        advanceUntilIdle()

        assertEquals(0, controller.refreshedCount)
        assertEquals(false, controller.refreshEvent.payload)
    }

    private fun activeProfile(isLoggedIn: Boolean) {
        val profile = mockk<ProfileErpModel>(relaxed = true) {
            every { id } returns PROFILE_ID
            every { isSSOTokenValid(any()) } returns isLoggedIn
        }
        every { getActiveProfileUseCase.invoke() } returns flowOf(profile)
    }

    private companion object {
        const val PROFILE_ID = "profile-1"
        const val CAN = "123123"
    }
}
