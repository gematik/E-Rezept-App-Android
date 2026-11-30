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

package de.gematik.ti.erp.app.debugsettings.ssotoken

import de.gematik.ti.erp.app.idp.repository.IdpRepository
import de.gematik.ti.erp.app.mocks.profile.api.API_MOCK_PROFILE
import de.gematik.ti.erp.app.profiles.repository.ProfileRepository
import de.gematik.ti.erp.app.userauthentication.model.SingleSignOnTokenErpModel
import de.gematik.ti.erp.app.userauthentication.model.UserAuthenticationErpModel
import de.gematik.ti.erp.app.utils.uistate.UiState.Companion.isDataState
import de.gematik.ti.erp.app.utils.uistate.UiState.Companion.isEmptyState
import de.gematik.ti.erp.app.utils.uistate.UiState.Companion.isErrorState
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.Instant
import org.junit.After
import org.junit.Before
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

@OptIn(ExperimentalCoroutinesApi::class)
class DebugSsoTokenViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val profileRepository = mockk<ProfileRepository>()
    private val idpRepository = mockk<IdpRepository>()

    private val validOn = Instant.parse("2026-10-16T08:00:00Z")
    private val expiresOn = Instant.parse("2026-10-17T08:00:00Z")

    @Before
    fun setup() {
        Dispatchers.setMain(dispatcher)
        every { profileRepository.activeProfile() } returns flowOf(API_MOCK_PROFILE)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun authentication(token: SingleSignOnTokenErpModel?) =
        mockk<UserAuthenticationErpModel> { every { singleSignOnTokenErpModel } returns token }

    @Test
    fun `shows the token of the active profile`() = runTest(dispatcher) {
        every { idpRepository.getUserAuthentication(API_MOCK_PROFILE.id) } returns
            flowOf(authentication(SingleSignOnTokenErpModel("a.b.c.d.e", expiresOn = expiresOn, validOn = validOn)))

        val viewModel = DebugSsoTokenViewModel(profileRepository, idpRepository)
        advanceUntilIdle()

        val state = viewModel.state.value
        assertTrue(state.isDataState)
        assertEquals("a.b.c.d.e", state.data?.token)
        assertEquals(API_MOCK_PROFILE.name, state.data?.profileName)
        assertEquals(expiresOn, state.data?.expiresOn)
    }

    @Test
    fun `is empty when the profile has no token`() = runTest(dispatcher) {
        every { idpRepository.getUserAuthentication(API_MOCK_PROFILE.id) } returns flowOf(authentication(null))

        val viewModel = DebugSsoTokenViewModel(profileRepository, idpRepository)
        advanceUntilIdle()

        assertTrue(viewModel.state.value.isEmptyState)
    }

    @Test
    fun `reports an error when reading fails`() = runTest(dispatcher) {
        every { idpRepository.getUserAuthentication(API_MOCK_PROFILE.id) } returns flow { error("db failure") }

        val viewModel = DebugSsoTokenViewModel(profileRepository, idpRepository)
        advanceUntilIdle()

        assertTrue(viewModel.state.value.isErrorState)
    }

    @Test
    fun `the token never shows up in toString`() {
        val shown = DebugSsoToken("name", "secret-token-value", validOn, expiresOn).toString()

        assertFalse(shown.contains("secret-token-value"))
        assertTrue(shown.contains("name"))
    }

    @Test
    fun `validity text counts down and says when it is over`() {
        val token = DebugSsoToken("name", "t", validOn, expiresOn)

        assertTrue(validityText(token, expiresOn - 5.hours - 30.minutes).endsWith("(in 5 h 30 min)"))
        assertTrue(validityText(token, expiresOn - 20.minutes).endsWith("(in 20 min)"))
        assertTrue(validityText(token, expiresOn + 1.minutes).startsWith("Expired at"))
    }
}
