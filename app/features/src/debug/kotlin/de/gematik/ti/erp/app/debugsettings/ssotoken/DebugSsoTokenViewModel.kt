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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.gematik.ti.erp.app.idp.repository.IdpRepository
import de.gematik.ti.erp.app.profiles.repository.ProfileRepository
import de.gematik.ti.erp.app.utils.uistate.UiState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.datetime.Instant
import org.kodein.di.compose.rememberInstance

/**
 * The SSO token of the active profile, for the debug menu only (this class lives in the debug source set, so it is
 * not part of a release build). The token logs in as the user: its [toString] never contains it.
 */
data class DebugSsoToken(
    val profileName: String,
    val token: String,
    val validOn: Instant,
    val expiresOn: Instant
) {
    override fun toString() = "DebugSsoToken(profileName=$profileName, validOn=$validOn, expiresOn=$expiresOn)"
}

class DebugSsoTokenViewModel(
    private val profileRepository: ProfileRepository,
    private val idpRepository: IdpRepository
) : ViewModel() {
    private val _state = MutableStateFlow<UiState<DebugSsoToken>>(UiState.Loading())
    val state: StateFlow<UiState<DebugSsoToken>> = _state.asStateFlow()

    init {
        observeToken()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeToken() {
        viewModelScope.launch {
            profileRepository.activeProfile()
                .flatMapLatest { profile ->
                    idpRepository.getUserAuthentication(profile.id).map { authentication ->
                        authentication.singleSignOnTokenErpModel?.let {
                            DebugSsoToken(
                                profileName = profile.name,
                                token = it.token,
                                validOn = it.validOn,
                                expiresOn = it.expiresOn
                            )
                        }
                    }
                }
                .catch { _state.value = UiState.Error(it) }
                .collect { token -> _state.value = if (token == null) UiState.Empty() else UiState.Data(token) }
        }
    }
}

@Composable
fun debugSsoTokenViewModel(): DebugSsoTokenViewModel {
    val profileRepository by rememberInstance<ProfileRepository>()
    val idpRepository by rememberInstance<IdpRepository>()
    return remember { DebugSsoTokenViewModel(profileRepository, idpRepository) }
}
