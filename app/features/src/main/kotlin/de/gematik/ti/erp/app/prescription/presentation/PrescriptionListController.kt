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

@file:Suppress("UnusedPrivateMember")

package de.gematik.ti.erp.app.prescription.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.gematik.ti.erp.app.analytics.model.TrackedEvent.ArchivePrescriptionCount
import de.gematik.ti.erp.app.analytics.model.TrackedEvent.ScannedPrescriptionCount
import de.gematik.ti.erp.app.analytics.model.TrackedEvent.SyncedPrescriptionCount
import de.gematik.ti.erp.app.analytics.tracker.Tracker
import de.gematik.ti.erp.app.base.presentation.RefreshResourcesController
import de.gematik.ti.erp.app.base.presentation.RefreshResourcesDependencies
import de.gematik.ti.erp.app.base.presentation.rememberRefreshResourcesDependencies
import de.gematik.ti.erp.app.base.model.DownloadResourcesState
import de.gematik.ti.erp.app.consent.usecase.GetConsentUseCase
import de.gematik.ti.erp.app.consent.usecase.ShowGrantConsentDrawerUseCase
import de.gematik.ti.erp.app.core.complexAutoSaver
import de.gematik.ti.erp.app.fhir.consent.model.ConsentCategory
import de.gematik.ti.erp.app.mainscreen.model.MultiProfileAppBarWrapper
import de.gematik.ti.erp.app.mainscreen.model.ProfileLifecycleState
import de.gematik.ti.erp.app.prescription.usecase.ArchiveExpiredDigasUseCase
import de.gematik.ti.erp.app.prescription.usecase.GetActivePrescriptionsUseCase
import de.gematik.ti.erp.app.prescription.usecase.GetArchivedDigasUseCase
import de.gematik.ti.erp.app.prescription.usecase.GetArchivedPrescriptionsUseCase
import de.gematik.ti.erp.app.prescription.usecase.GetDownloadResourcesSnapshotStateUseCase
import de.gematik.ti.erp.app.profile.repository.ProfileIdentifier
import de.gematik.ti.erp.app.profiles.usecase.GetActiveProfileUseCase
import de.gematik.ti.erp.app.profiles.usecase.SwitchActiveProfileUseCase
import de.gematik.ti.erp.app.redeem.usecase.HasRedeemableTasksUseCase
import de.gematik.ti.erp.app.settings.usecase.GetShowWelcomeDrawerUseCase
import de.gematik.ti.erp.app.task.model.TaskErpModel
import de.gematik.ti.erp.app.utils.compose.ComposableEvent
import de.gematik.ti.erp.app.utils.uistate.UiState
import de.gematik.ti.erp.app.utils.uistate.UiState.Companion.isDataState
import de.gematik.ti.erp.app.utils.uistate.UiState.Companion.isNotDataState
import io.github.aakira.napier.Napier
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.SharingStarted.Companion.Eagerly
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.kodein.di.compose.rememberInstance

@Suppress("ConstructorParameterNaming", "LongParameterList")
@Stable
class PrescriptionListController(
    snapshotStateUseCase: GetDownloadResourcesSnapshotStateUseCase,
    refreshDependencies: RefreshResourcesDependencies,
    private val tracker: Tracker,
    private val activePrescriptionsUseCase: GetActivePrescriptionsUseCase,
    private val archivedPrescriptionsUseCase: GetArchivedPrescriptionsUseCase,
    private val getArchivedDigasUseCase: GetArchivedDigasUseCase,
    private val getShowWelcomeDrawerUseCase: GetShowWelcomeDrawerUseCase,
    private val showGrantConsentDrawerUseCase: ShowGrantConsentDrawerUseCase,
    private val getConsentUseCase: GetConsentUseCase,
    private val switchActiveProfileUseCase: SwitchActiveProfileUseCase,
    private val hasRedeemableTasksUseCase: HasRedeemableTasksUseCase,
    private val archiveExpiredDigasUseCase: ArchiveExpiredDigasUseCase,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    // events
    val onUserNotAuthenticatedErrorEvent: ComposableEvent<Unit> = ComposableEvent()
) : RefreshResourcesController(refreshDependencies) {
    private val getProfilesUseCase = refreshDependencies.getProfilesUseCase
    private val networkStatusTracker = refreshDependencies.networkStatusTracker

    private val _isProfileRefreshing: MutableStateFlow<Boolean> = MutableStateFlow(false)

    // the login of the profile is shown in the top bar, not as pull to refresh
    override fun onProfileRefreshing(isRefreshing: Boolean) {
        Napier.i(tag = "Profile") { "profile refresh state $isRefreshing" }
        _isProfileRefreshing.value = isRefreshing
    }

    override fun onDownloadStarted() {
        _isProfileRefreshing.value = false
    }

    override fun onRefreshed() {
        controllerScope.launch {
            archiveExpiredDigasUseCase(activePrescriptions.value.data ?: emptyList())
        }
    }

    fun disablePrescriptionRefresh() {
        refreshEvent.trigger(false)
    }

    /** Downloads everything if the user is logged in, e.g. when the screen is opened; never starts the login. */
    fun refreshDownload() {
        controllerScope.launch { refreshIfLoggedIn() }
    }

    fun switchActiveProfile(id: ProfileIdentifier) {
        controllerScope.launch {
            switchActiveProfileUseCase.invoke(id)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val archivedPrescriptions: StateFlow<UiState<List<TaskErpModel>>> by lazy {
        activeProfile
            .map { it.data?.id }
            .distinctUntilChanged()
            .flatMapLatest { selectedProfileId ->
                selectedProfileId ?.let {
                    archivedPrescriptionsUseCase.invoke(selectedProfileId).map { erpModels ->
                        when {
                            erpModels.isEmpty() -> UiState.Empty()
                            else -> UiState.Data(erpModels)
                        }
                    }
                } ?: emptyFlow()
            }.stateIn(
                scope = controllerScope,
                initialValue = UiState.Loading(),
                started = SharingStarted.WhileSubscribed()
            )
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val archivedDigas: StateFlow<UiState<List<TaskErpModel>>> by lazy {
        activeProfile
            .map { it.data?.id }
            .distinctUntilChanged()
            .flatMapLatest { selectedProfileId ->
                selectedProfileId ?.let {
                    getArchivedDigasUseCase.invoke(selectedProfileId).map {
                        when {
                            it.isEmpty() -> UiState.Empty()
                            else -> UiState.Data(it)
                        }
                    }
                } ?: emptyFlow()
            }.stateIn(
                scope = controllerScope,
                initialValue = UiState.Loading(),
                started = SharingStarted.WhileSubscribed()
            )
    }

    private val isArchiveDataEmpty by lazy {
        combine(archivedDigas, archivedPrescriptions) { digas, prescriptions ->
            digas.data?.isEmpty() == true || prescriptions.data?.isEmpty() == true
        }
    }

    private val isArchiveNotLoaded by lazy {
        combine(archivedDigas, archivedPrescriptions) { digas, prescriptions ->
            prescriptions.isNotDataState && digas.isNotDataState
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val activePrescriptions: StateFlow<UiState<List<TaskErpModel>>> by lazy {
        activeProfile
            .map { it.data?.id }
            .distinctUntilChanged()
            .flatMapLatest { selectedProfileId ->
                selectedProfileId ?.let {
                    activePrescriptionsUseCase(selectedProfileId).map { erpModels ->
                        UiState.Data(erpModels)
                    }.distinctUntilChanged()
                } ?: emptyFlow()
            }.stateIn(
                scope = controllerScope,
                initialValue = UiState.Loading(),
                started = SharingStarted.WhileSubscribed()
            )
    }

    val isArchiveEmpty: StateFlow<Boolean> by lazy {
        combine(isArchiveDataEmpty, isArchiveNotLoaded) { isEmpty, isNotLoaded ->
            isEmpty || isNotLoaded
        }.stateIn(
            scope = controllerScope,
            initialValue = true,
            started = SharingStarted.WhileSubscribed()
        )
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val hasRedeemableTasks by lazy {
        getActiveProfileUseCase().flatMapLatest { profile ->
            hasRedeemableTasksUseCase(profile.id)
        }.stateIn(
            scope = controllerScope,
            initialValue = false,
            started = SharingStarted.WhileSubscribed()
        )
    }

    val shouldShowWelcomeDrawer by lazy { getShowWelcomeDrawerUseCase().stateIn(controllerScope, Eagerly, false) }

    @OptIn(ExperimentalCoroutinesApi::class)
    val shouldShowGrantConsentDrawer by lazy {
        getActiveProfileUseCase().flatMapLatest { profile ->
            if (!profile.isPkvOrBund()) {
                flowOf(false)
            } else {
                getConsentUseCase(profile.id, ConsentCategory.PKVCONSENT.code).map { result ->
                    result.getOrNull()?.let { consent ->
                        !consent.isActive() || consent.consent.isEmpty()
                    } ?: false
                }.flatMapLatest { isNotGranted ->
                    showGrantConsentDrawerUseCase(isNotGranted)
                }
            }
        }.stateIn(controllerScope, SharingStarted.Eagerly, false)
    }

    val resourcesDownloadedState: SharedFlow<DownloadResourcesState> = snapshotStateUseCase()

    val multiProfileData by lazy {

        getActiveProfileUseCase().map { it.isSSOTokenValid() }.stateIn(controllerScope, Eagerly, MultiProfileAppBarWrapper.DEFAULT_EMPTY_PROFILE)

        MultiProfileAppBarWrapper(
            existingProfiles = getProfilesUseCase().stateIn(
                controllerScope,
                Eagerly,
                listOf(MultiProfileAppBarWrapper.DEFAULT_EMPTY_PROFILE)
            ),
            activeProfile = getActiveProfileUseCase().stateIn(controllerScope, Eagerly, MultiProfileAppBarWrapper.DEFAULT_EMPTY_PROFILE),
            profileLifecycleState = ProfileLifecycleState(
                networkStatus = networkStatusTracker.networkStatus.stateIn(controllerScope, Eagerly, false),
                isProfileRefreshing = _isProfileRefreshing.asStateFlow(),
                isTokenValid = getActiveProfileUseCase().map { it.isSSOTokenValid() }.stateIn(controllerScope, Eagerly, false),
                isRegistered = getActiveProfileUseCase().map { it.lastAuthenticated != null }.stateIn(controllerScope, Eagerly, false)
            )
        )
    }

    // Called while the screen is disposed: the archive is counted off the main thread and without starting the
    // archive state of the screen
    fun trackPrescriptionCounts() {
        controllerScope.launch(dispatcher) {
            with(tracker) {
                activePrescriptions.syncedCount()?.let { trackMetric(SyncedPrescriptionCount(it)) }
                activePrescriptions.scannedCount()?.let { trackMetric(ScannedPrescriptionCount(it)) }
                archivedPrescriptionCount()?.let { trackMetric(ArchivePrescriptionCount(it)) }
            }
        }
    }

    private suspend fun archivedPrescriptionCount(): Int? {
        val profileId = activeProfile.first { it.isDataState }.data?.id ?: return null
        return archivedPrescriptionsUseCase(profileId).first().takeIf { it.isNotEmpty() }?.size
    }

    companion object {

        private suspend fun StateFlow<UiState<List<TaskErpModel>>>.syncedCount(): Int? = countByType<TaskErpModel.Synced.Prescription>()

        private suspend fun StateFlow<UiState<List<TaskErpModel>>>.scannedCount(): Int? = countByType<TaskErpModel.Scanned>()

        private suspend inline fun <reified T : TaskErpModel> StateFlow<UiState<List<TaskErpModel>>>.countByType(): Int? {
            return first { it.isDataState }.data?.filterIsInstance<T>()?.takeIf { it.isNotEmpty() }?.count()
        }
    }
}

@Composable
fun rememberPrescriptionListController(): PrescriptionListController {
    val activePrescriptionsUseCase by rememberInstance<GetActivePrescriptionsUseCase>()
    val archivedPrescriptionsUseCase by rememberInstance<GetArchivedPrescriptionsUseCase>()
    val getActiveProfileUseCase by rememberInstance<GetActiveProfileUseCase>()
    val switchActiveProfileUseCase by rememberInstance<SwitchActiveProfileUseCase>()
    val getShowWelcomeDrawerUseCase by rememberInstance<GetShowWelcomeDrawerUseCase>()
    val showGrantConsentDrawerUseCase by rememberInstance<ShowGrantConsentDrawerUseCase>()
    val getConsentUseCase by rememberInstance<GetConsentUseCase>()
    val getDownloadResourcesSnapshotStateUseCase by rememberInstance<GetDownloadResourcesSnapshotStateUseCase>()
    val tracker by rememberInstance<Tracker>()
    val hasRedeemableTasksUseCase by rememberInstance<HasRedeemableTasksUseCase>()
    val getArchivedDigasUseCase by rememberInstance<GetArchivedDigasUseCase>()
    val archiveExpiredDigasUseCase by rememberInstance<ArchiveExpiredDigasUseCase>()
    val refreshDependencies = rememberRefreshResourcesDependencies()
    val activeProfile by getActiveProfileUseCase().collectAsStateWithLifecycle(null)

    return rememberSaveable(activeProfile?.id, saver = complexAutoSaver()) {
        PrescriptionListController(
            refreshDependencies = refreshDependencies,
            activePrescriptionsUseCase = activePrescriptionsUseCase,
            archivedPrescriptionsUseCase = archivedPrescriptionsUseCase,
            showGrantConsentDrawerUseCase = showGrantConsentDrawerUseCase,
            getShowWelcomeDrawerUseCase = getShowWelcomeDrawerUseCase,
            getConsentUseCase = getConsentUseCase,
            switchActiveProfileUseCase = switchActiveProfileUseCase,
            snapshotStateUseCase = getDownloadResourcesSnapshotStateUseCase,
            tracker = tracker,
            hasRedeemableTasksUseCase = hasRedeemableTasksUseCase,
            getArchivedDigasUseCase = getArchivedDigasUseCase,
            archiveExpiredDigasUseCase = archiveExpiredDigasUseCase
        )
    }
}
