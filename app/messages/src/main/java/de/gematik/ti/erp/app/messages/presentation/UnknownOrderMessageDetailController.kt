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

package de.gematik.ti.erp.app.messages.presentation

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.gematik.ti.erp.app.base.ContextExtensions.getCurrentLocale
import de.gematik.ti.erp.app.messages.domain.model.OrderUseCaseData
import de.gematik.ti.erp.app.messages.domain.usecase.GetDispenseMessagesByTaskIdUseCase
import de.gematik.ti.erp.app.messages.domain.usecase.GetProfileByTaskIdUseCase
import de.gematik.ti.erp.app.messages.domain.usecase.GetReplyMessagesByTaskIdUseCase
import de.gematik.ti.erp.app.messages.domain.usecase.UpdateCommunicationConsumedStatusUseCase
import de.gematik.ti.erp.app.messages.domain.usecase.UpdateCommunicationConsumedStatusUseCase.Companion.CommunicationIdentifier
import de.gematik.ti.erp.app.messages.domain.usecase.UpdateInvoicesByTaskIdUseCase
import de.gematik.ti.erp.app.messages.mapper.toMessage
import de.gematik.ti.erp.app.pharmacy.model.PharmacyDetailsErpModel
import de.gematik.ti.erp.app.pharmacy.usecase.GetPharmacyByTelematikIdUseCase
import de.gematik.ti.erp.app.pharmacy.usecase.UpdatePharmacyDataUseCase
import de.gematik.ti.erp.app.profile.model.ProfileErpModel
import de.gematik.ti.erp.app.translation.domain.model.TranslationState
import de.gematik.ti.erp.app.translation.usecase.DownloadLanguageModelUseCase
import de.gematik.ti.erp.app.translation.usecase.GetTranslationConsentUseCase
import de.gematik.ti.erp.app.translation.usecase.IsTargetLanguageSetUseCase
import de.gematik.ti.erp.app.translation.usecase.ToggleTranslationConsentUseCase
import de.gematik.ti.erp.app.translation.usecase.TranslateTextUseCase
import de.gematik.ti.erp.app.utils.uistate.UiState
import de.gematik.ti.erp.app.utils.uistate.UiState.Companion.extract
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.kodein.di.compose.rememberInstance

@Stable
class UnknownOrderMessageDetailController(
    private val application: Application,
    private val taskId: String,
    private val getReplyMessagesByTaskIdUseCase: GetReplyMessagesByTaskIdUseCase,
    private val getDispenseMessagesByTaskIdUseCase: GetDispenseMessagesByTaskIdUseCase,
    private val updateCommunicationConsumedStatusUseCase: UpdateCommunicationConsumedStatusUseCase,
    private val updateInvoicesByTaskIdUseCase: UpdateInvoicesByTaskIdUseCase,
    private val getPharmacyByTelematikIdUseCase: GetPharmacyByTelematikIdUseCase,
    private val getProfileByTaskIdUseCase: GetProfileByTaskIdUseCase,
    private val getTranslationConsentUseCase: GetTranslationConsentUseCase,
    private val isTargetLanguageSetUseCase: IsTargetLanguageSetUseCase,
    private val toggleTranslationConsentUseCase: ToggleTranslationConsentUseCase,
    private val downloadedLanguagesUseCase: DownloadLanguageModelUseCase,
    private val updatePharmacyDataUseCase: UpdatePharmacyDataUseCase,
    private val translateTextUseCase: TranslateTextUseCase
) : AndroidViewModel(application) {
    private val selectedAppLanguage = application.resources.configuration.locales[0].language
    private val isTargetLanguageSet: Flow<Boolean> by lazy { isTargetLanguageSetUseCase.invoke() }
    private val isTranslationEnabled: Flow<Boolean> by lazy { getTranslationConsentUseCase.invoke() }
    private val _messages = MutableStateFlow<UiState<List<OrderUseCaseData.Message>>>(UiState.Loading())
    private val _order = MutableStateFlow<UiState<OrderUseCaseData.OrderDetail>>(UiState.Loading())
    private val _pharmacy = MutableStateFlow<UiState<PharmacyDetailsErpModel>>(UiState.Loading())
    private val _profile = MutableStateFlow<ProfileErpModel?>(null)
    private val _translationInProgress = MutableStateFlow<Map<String, Boolean>>(mapOf())

    val messages = _messages.asStateFlow()
    val order = _order.asStateFlow()
    val pharmacy = _pharmacy.asStateFlow()
    val profile = _profile.asStateFlow()
    val translationInProgress = _translationInProgress.asStateFlow()

    private val isAppGerman: Boolean = selectedAppLanguage.equals("de", ignoreCase = true)

    val showTranslationFeature: StateFlow<Boolean> = flowOf(!isAppGerman).stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = false
    )

    val isTranslationsAllowed: StateFlow<Boolean> =
        combine(isTargetLanguageSet, isTranslationEnabled) { targetSet, translationEnabled ->
            targetSet && translationEnabled
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(50),
            initialValue = false
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val hasReplyMessages: StateFlow<Boolean> =
        messages
            .mapLatest { it.data?.count()?.let { count -> count > 0 } ?: false }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = false
            )

    fun init() {
        loadDispenseMessages()
        loadReplyMessages()
        loadProfile()
    }

    fun toggleTranslationConsentUseCase() {
        viewModelScope.launch {
            val currentState = isTranslationEnabled.firstOrNull()
            currentState?.let {
                val expectedState = !it
                toggleTranslationConsentUseCase.invoke(expectedState)
                // silent download of the current locale language model
                if (expectedState) downloadedLanguagesUseCase.invoke(application.getCurrentLocale())
            }
        }
    }

    fun translateText(
        id: String,
        text: String,
        onSuccess: (String) -> Unit
    ) {
        viewModelScope.launch {
            translateTextUseCase.invoke(text = text)
                .collectLatest { state ->
                    when (state) {
                        TranslationState.Loading -> startTranslationFor(id)
                        is TranslationState.Error -> endTranslationFor()
                        is TranslationState.Success -> {
                            endTranslationFor()
                            state.translation.let(onSuccess)
                        }
                    }
                }
        }
    }

    fun consumeAllMessages(onMessagesConsumed: () -> Unit = {}) {
        viewModelScope.launch {
            // Must finish even when the screen is left right away, otherwise messages stay unread
            withContext(NonCancellable) {
                // Marks the replied messages as read
                val messages = _messages.extract()

                messages?.forEach { message ->
                    updateCommunicationConsumedStatusUseCase(CommunicationIdentifier.Communication(message.communicationId))
                }

                // Marks the dispense request and invoice messages as read
                _order.value.data?.let { orderDetail ->
                    updateCommunicationConsumedStatusUseCase(CommunicationIdentifier.Order(orderDetail.orderId))
                    updateInvoicesByTaskIdUseCase(orderDetail.orderId)
                }
            }

            onMessagesConsumed()
        }
    }

    private fun startTranslationFor(id: String) {
        val allIds = _translationInProgress.value.keys + id
        _translationInProgress.value = allIds.associateWith { it == id }
    }

    private fun endTranslationFor() {
        _translationInProgress.value = _translationInProgress.value.mapValues { false }
    }

    private fun loadDispenseMessages() {
        viewModelScope.launch {
            val result = runCatching {
                getDispenseMessagesByTaskIdUseCase(taskId)
            }
            result.fold(onSuccess = { orderList ->
                val order = orderList.firstOrNull() ?: run {
                    _order.value = UiState.Empty()
                    return@fold
                }

                _order.value = UiState.Data(order)
                getPharmacy(order.pharmacy.id)
            }, onFailure = {
                    _order.value = UiState.Error(it)
                    _pharmacy.value = UiState.Error(it)
                })
        }
    }

    private fun loadReplyMessages() {
        viewModelScope.launch {
            val result = runCatching {
                getReplyMessagesByTaskIdUseCase(taskId)
            }
            result.fold(
                onSuccess = { messages ->
                    val messageList = messages.firstOrNull()
                    if (messageList.isNullOrEmpty()) {
                        _messages.value = UiState.Empty()
                    } else {
                        val newMessageList = messageList.map { it.toMessage(taskIds = listOf(taskId), isTaskIdCountMatching = false) }
                        _messages.value = UiState.Data(newMessageList)
                    }
                },
                onFailure = {
                    _messages.value = UiState.Error(it)
                }
            )
        }
    }

    private fun getPharmacy(telematikId: String) {
        viewModelScope.launch {
            getPharmacyByTelematikIdUseCase(telematikId).fold(onSuccess = { pharmacy ->
                if (pharmacy != null) {
                    _pharmacy.value = UiState.Data(pharmacy)
                    updatePharmacyDataUseCase(pharmacy)
                } else {
                    _pharmacy.value = UiState.Empty()
                }
            }, onFailure = {
                    _pharmacy.value = UiState.Error(it)
                })
        }
    }

    private fun loadProfile() {
        viewModelScope.launch {
            getProfileByTaskIdUseCase(taskId).collect { profile ->
                _profile.value = profile
            }
        }
    }
}

@Composable
fun rememberUnknownOrderMessageDetailController(
    taskId: String
): UnknownOrderMessageDetailController {
    val getDispenseMessagesByTaskIdUseCase by rememberInstance<GetDispenseMessagesByTaskIdUseCase>()
    val getReplyMessageByTaskIdUseCase by rememberInstance<GetReplyMessagesByTaskIdUseCase>()
    val updateCommunicationConsumedStatusUseCase: UpdateCommunicationConsumedStatusUseCase by rememberInstance()
    val updateInvoicesByTaskIdUseCase by rememberInstance<UpdateInvoicesByTaskIdUseCase>()
    val getPharmacyByTelematikIdUseCase by rememberInstance<GetPharmacyByTelematikIdUseCase>()
    val getProfileByTaskIdUseCase by rememberInstance<GetProfileByTaskIdUseCase>()
    val getTranslationConsentUseCase by rememberInstance<GetTranslationConsentUseCase>()
    val isTargetLanguageSetUseCase by rememberInstance<IsTargetLanguageSetUseCase>()
    val translateTextUseCase by rememberInstance<TranslateTextUseCase>()
    val toggleTranslationConsentUseCase by rememberInstance<ToggleTranslationConsentUseCase>()
    val downloadedLanguagesUseCase by rememberInstance<DownloadLanguageModelUseCase>()
    val updatePharmacyDataUseCase by rememberInstance<UpdatePharmacyDataUseCase>()
    val application = LocalContext.current.applicationContext as Application

    return remember(taskId) {
        UnknownOrderMessageDetailController(
            taskId = taskId,
            getDispenseMessagesByTaskIdUseCase = getDispenseMessagesByTaskIdUseCase,
            getReplyMessagesByTaskIdUseCase = getReplyMessageByTaskIdUseCase,
            updateCommunicationConsumedStatusUseCase = updateCommunicationConsumedStatusUseCase,
            updateInvoicesByTaskIdUseCase = updateInvoicesByTaskIdUseCase,
            getPharmacyByTelematikIdUseCase = getPharmacyByTelematikIdUseCase,
            getProfileByTaskIdUseCase = getProfileByTaskIdUseCase,
            translateTextUseCase = translateTextUseCase,
            isTargetLanguageSetUseCase = isTargetLanguageSetUseCase,
            getTranslationConsentUseCase = getTranslationConsentUseCase,
            toggleTranslationConsentUseCase = toggleTranslationConsentUseCase,
            downloadedLanguagesUseCase = downloadedLanguagesUseCase,
            updatePharmacyDataUseCase = updatePharmacyDataUseCase,
            application = application
        )
    }
}
