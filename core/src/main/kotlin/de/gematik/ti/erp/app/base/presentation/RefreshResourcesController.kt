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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import de.gematik.ti.erp.app.Requirement
import de.gematik.ti.erp.app.authentication.presentation.BiometricAuthenticator
import de.gematik.ti.erp.app.authentication.presentation.ChooseAuthenticationController
import de.gematik.ti.erp.app.authentication.usecase.ChooseAuthenticationDataUseCase
import de.gematik.ti.erp.app.base.NetworkStatusTracker
import de.gematik.ti.erp.app.base.usecase.DownloadAllResourcesUseCase
import de.gematik.ti.erp.app.core.LocalBiometricAuthenticator
import de.gematik.ti.erp.app.profiles.usecase.GetActiveProfileUseCase
import de.gematik.ti.erp.app.profiles.usecase.GetProfileByIdUseCase
import de.gematik.ti.erp.app.profiles.usecase.GetProfilesUseCase
import de.gematik.ti.erp.app.utils.compose.ComposableEvent
import io.github.aakira.napier.Napier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.kodein.di.compose.rememberInstance

/**
 * Base of the controllers of screens with pull to refresh: for the active profile everything (tasks, communications,
 * invoices) is downloaded if the user is logged in, otherwise the login is started first.
 * After every successful download [onRefreshed] lets the screen reload or update its data.
 *
 * * [refreshEvent], `true` while downloading, `false` when done or when the login is started instead.
 * * [loginStartedEvent], `true` when the login was started, `false` when it already finished (biometrics), so the
 *   screen knows whether to download when the user comes back from the login screens.
 */
abstract class RefreshResourcesController(
    dependencies: RefreshResourcesDependencies
) : ChooseAuthenticationController(
    getProfileByIdUseCase = dependencies.getProfileByIdUseCase,
    getActiveProfileUseCase = dependencies.getActiveProfileUseCase,
    getProfilesUseCase = dependencies.getProfilesUseCase,
    chooseAuthenticationDataUseCase = dependencies.chooseAuthenticationDataUseCase,
    biometricAuthenticator = dependencies.biometricAuthenticator,
    networkStatusTracker = dependencies.networkStatusTracker
) {
    protected val getActiveProfileUseCase = dependencies.getActiveProfileUseCase
    private val downloadAllResourcesUseCase = dependencies.downloadAllResourcesUseCase

    val refreshEvent: ComposableEvent<Boolean> = ComposableEvent()
    val loginStartedEvent: ComposableEvent<Boolean> = ComposableEvent()

    private var downloadJob: Job? = null

    init {
        // The listeners call open functions of the subclass. The scope runs on Dispatchers.Main.immediate, so they
        // would run right away inside this constructor, before the subclass is initialized (e.g. the profile refresh
        // event is triggered while the parent is constructed). Dispatchers.Main always runs them after construction.
        controllerScope.launch(Dispatchers.Main) {
            biometricAuthenticationSuccessEvent.listen(this) {
                loginStartedEvent.trigger(false)
                download()
            }
            isProfileRefreshingEvent.listen(this) { isRefreshing ->
                onProfileRefreshing(isRefreshing)
            }
        }
    }

    /** Reloads or updates the data of the screen after the resources were downloaded. */
    protected abstract fun onRefreshed()

    /** The login of the profile is in progress (e.g. biometrics); by default shown as refreshing. */
    protected open fun onProfileRefreshing(isRefreshing: Boolean) {
        refreshEvent.trigger(isRefreshing)
    }

    /** Called when a download starts, before [refreshEvent] is set. */
    protected open fun onDownloadStarted() = Unit

    /** Downloads everything if the active profile is logged in, otherwise starts the login. */
    @Requirement(
        "A_24857#1",
        sourceSpecification = "gemSpec_eRp_FdV",
        rationale = "Refreshing the prescription list happens only if the user is authenticated. " +
            "If the user is not authenticated, the user is prompted to authenticate."
    )
    fun refresh() {
        controllerScope.launch {
            val profile = getActiveProfileUseCase().first()
            if (profile.isSSOTokenValid()) {
                download()
            } else {
                refreshEvent.trigger(false)
                loginStartedEvent.trigger(true)
                chooseAuthenticationMethod(profile)
            }
        }
    }

    /**
     * Downloads everything if the active profile is logged in, never starts the login. Used when a screen is opened
     * or the user is back from the login.
     * @return true if the user is logged in and the download was started
     */
    suspend fun refreshIfLoggedIn(): Boolean =
        getActiveProfileUseCase().first().isSSOTokenValid().also { isLoggedIn ->
            if (isLoggedIn) download()
        }

    private fun download() {
        if (downloadJob?.isActive == true) return
        downloadJob = controllerScope.launch {
            onDownloadStarted()
            refreshEvent.trigger(true)
            val profile = getActiveProfileUseCase().first()
            downloadAllResourcesUseCase(profile.id)
                .onSuccess { onRefreshed() }
                .onFailure { Napier.e(it) { "Downloading the resources of the active profile failed" } }
            refreshEvent.trigger(false)
        }
    }
}

/** The dependencies of [RefreshResourcesController], passed as one so the screen controllers stay short. */
class RefreshResourcesDependencies(
    val getProfileByIdUseCase: GetProfileByIdUseCase,
    val getProfilesUseCase: GetProfilesUseCase,
    val getActiveProfileUseCase: GetActiveProfileUseCase,
    val chooseAuthenticationDataUseCase: ChooseAuthenticationDataUseCase,
    val networkStatusTracker: NetworkStatusTracker,
    val biometricAuthenticator: BiometricAuthenticator,
    val downloadAllResourcesUseCase: DownloadAllResourcesUseCase
)

@Composable
fun rememberRefreshResourcesDependencies(): RefreshResourcesDependencies {
    val getProfileByIdUseCase by rememberInstance<GetProfileByIdUseCase>()
    val getProfilesUseCase by rememberInstance<GetProfilesUseCase>()
    val getActiveProfileUseCase by rememberInstance<GetActiveProfileUseCase>()
    val chooseAuthenticationDataUseCase by rememberInstance<ChooseAuthenticationDataUseCase>()
    val networkStatusTracker by rememberInstance<NetworkStatusTracker>()
    val downloadAllResourcesUseCase by rememberInstance<DownloadAllResourcesUseCase>()
    val biometricAuthenticator = LocalBiometricAuthenticator.current
    return remember(biometricAuthenticator) {
        RefreshResourcesDependencies(
            getProfileByIdUseCase = getProfileByIdUseCase,
            getProfilesUseCase = getProfilesUseCase,
            getActiveProfileUseCase = getActiveProfileUseCase,
            chooseAuthenticationDataUseCase = chooseAuthenticationDataUseCase,
            networkStatusTracker = networkStatusTracker,
            biometricAuthenticator = biometricAuthenticator,
            downloadAllResourcesUseCase = downloadAllResourcesUseCase
        )
    }
}
