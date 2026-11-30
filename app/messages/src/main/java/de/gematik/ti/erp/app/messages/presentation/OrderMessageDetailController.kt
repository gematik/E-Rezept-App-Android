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

import de.gematik.ti.erp.app.base.presentation.RefreshResourcesController
import de.gematik.ti.erp.app.base.presentation.RefreshResourcesDependencies
import de.gematik.ti.erp.app.base.presentation.rememberRefreshResourcesDependencies
import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewModelScope
import de.gematik.ti.erp.app.base.ContextExtensions.getCurrentLocale
import de.gematik.ti.erp.app.communication.model.CommunicationErpModel
import de.gematik.ti.erp.app.messages.domain.model.OrderUseCaseData
import de.gematik.ti.erp.app.messages.domain.usecase.GetMessageUsingOrderIdUseCase
import de.gematik.ti.erp.app.messages.domain.usecase.GetProfileByOrderIdUseCase
import de.gematik.ti.erp.app.messages.domain.usecase.GetRepliedMessagesUseCase
import de.gematik.ti.erp.app.messages.domain.usecase.GetSentReplyMessagesByOrderIdUseCase
import de.gematik.ti.erp.app.messages.domain.usecase.SendReplyMessageToPharmacyUseCase
import de.gematik.ti.erp.app.messages.domain.usecase.UpdateCommunicationConsumedStatusUseCase
import de.gematik.ti.erp.app.messages.domain.usecase.UpdateCommunicationConsumedStatusUseCase.Companion.CommunicationIdentifier
import de.gematik.ti.erp.app.messages.domain.usecase.UpdateInvoicesByOrderIdAndTaskIdUseCase
import de.gematik.ti.erp.app.messages.mapper.toMessageList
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
import de.gematik.ti.erp.app.utils.uistate.UiState.Companion.isDataState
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
class OrderMessageDetailController(
    private val application: Application,
    private val orderId: String,
    private val getRepliedMessagesUseCase: GetRepliedMessagesUseCase,
    private val getMessageUsingOrderIdUseCase: GetMessageUsingOrderIdUseCase,
    private val getSentReplyMessagesByOrderIdUseCase: GetSentReplyMessagesByOrderIdUseCase,
    private val updateCommunicationConsumedStatusUseCase: UpdateCommunicationConsumedStatusUseCase,
    private val updateInvoicesByOrderIdAndTaskIdUseCase: UpdateInvoicesByOrderIdAndTaskIdUseCase,
    private val getPharmacyByTelematikIdUseCase: GetPharmacyByTelematikIdUseCase,
    private val getProfileByOrderIdUseCase: GetProfileByOrderIdUseCase,
    private val sendReplyMessageToPharmacyUseCase: SendReplyMessageToPharmacyUseCase,
    private val getTranslationConsentUseCase: GetTranslationConsentUseCase,
    private val isTargetLanguageSetUseCase: IsTargetLanguageSetUseCase,
    private val toggleTranslationConsentUseCase: ToggleTranslationConsentUseCase,
    private val downloadedLanguagesUseCase: DownloadLanguageModelUseCase,
    private val translateTextUseCase: TranslateTextUseCase,
    private val updatePharmacyDataUseCase: UpdatePharmacyDataUseCase,
    refreshDependencies: RefreshResourcesDependencies
) : RefreshResourcesController(refreshDependencies) {
    private val selectedAppLanguage = application.resources.configuration.locales[0].language
    private val isTargetLanguageSet: Flow<Boolean> by lazy { isTargetLanguageSetUseCase.invoke() }
    private val isTranslationEnabled: Flow<Boolean> by lazy { getTranslationConsentUseCase.invoke() }
    private val _messages = MutableStateFlow<UiState<List<OrderUseCaseData.Message>>>(UiState.Loading())
    private val _order = MutableStateFlow<UiState<OrderUseCaseData.OrderDetail>>(UiState.Loading())
    private val _pharmacy = MutableStateFlow<UiState<PharmacyDetailsErpModel>>(UiState.Loading())
    private val _profile = MutableStateFlow<ProfileErpModel?>(null)
    private val _translationInProgress = MutableStateFlow<Map<String, Boolean>>(mapOf())
    private val _draftReplyMessage = MutableStateFlow("")
    private val _sentReplyMessages = MutableStateFlow<List<CommunicationErpModel>>(emptyList())
    private val _isSendingReply = MutableStateFlow(false)

    val messages = _messages.asStateFlow()
    val order = _order.asStateFlow()
    val pharmacy = _pharmacy.asStateFlow()
    val profile = _profile.asStateFlow()
    val translationInProgress = _translationInProgress.asStateFlow()
    val draftReplyMessage = _draftReplyMessage.asStateFlow()
    val sentReplyMessages = _sentReplyMessages.asStateFlow()
    val isSendingReply = _isSendingReply.asStateFlow()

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
        loadOrdersAndInvoiceMessage()
        loadReplyMessages()
        loadSentReplyMessages()
        loadProfile()
    }

    fun updateReplyMessage(message: String) {
        _draftReplyMessage.value = message
    }

    fun sendReplyMessage(
        onSuccess: () -> Unit = {},
        onError: (Throwable) -> Unit = {}
    ) {
        if (_isSendingReply.value) return

        val orderDetail = _order.value.data
        val profileData = _profile.value
        val message = _draftReplyMessage.value.trim()

        if (orderDetail == null || profileData == null || message.isBlank()) return

        viewModelScope.launch {
            _isSendingReply.value = true
            sendReplyMessageToPharmacyUseCase(
                profileId = profileData.id,
                order = orderDetail,
                message = message
            ).fold(
                onSuccess = {
                    _draftReplyMessage.value = ""
                    onSuccess()
                },
                onFailure = onError
            )
            _isSendingReply.value = false
        }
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
            // Marks the dispense request, the replied messages and the invoice messages as read. Must finish even
            // when the screen is left right away, otherwise the order stays unread.
            _order.value.data?.let { orderDetail ->
                withContext(NonCancellable) {
                    updateCommunicationConsumedStatusUseCase(CommunicationIdentifier.Order(orderDetail.orderId))
                    updateInvoicesByOrderIdAndTaskIdUseCase(orderDetail.orderId)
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

    override fun onRefreshed() = reloadOrderAndMessages()

    /**
     * Reloads the order and its messages after new communications were downloaded (pull to refresh).
     * New messages are shown as unread and marked as read right away, like when opening the screen.
     */
    fun reloadOrderAndMessages() {
        viewModelScope.launch {
            fetchOrder()
            // the order may be unchanged while new replies arrived, so the replies are loaded again explicitly
            _order.value.data?.let { fetchReplyMessages(it) }
            consumeAllMessages()
        }
    }

    private fun loadOrdersAndInvoiceMessage() {
        viewModelScope.launch { fetchOrder() }
    }

    private suspend fun fetchOrder() {
        val result = runCatching {
            getMessageUsingOrderIdUseCase(orderId)
        }
        result.fold(
            onSuccess = { orderList ->
                val order = orderList.firstOrNull() ?: run {
                    _order.value = UiState.Empty()
                    return@fold
                }

                _order.value = UiState.Data(order)
                getPharmacy(order.pharmacy.id)
            },
            onFailure = {
                _order.value = UiState.Error(it)
                _pharmacy.value = UiState.Error(it)
            }
        )
    }

    private fun loadReplyMessages() {
        viewModelScope.launch {
            _order.collect { state ->
                if (!state.isDataState) return@collect
                state.data?.let { fetchReplyMessages(it) }
            }
        }
    }

    private suspend fun fetchReplyMessages(order: OrderUseCaseData.OrderDetail) {
        val result = runCatching {
            getRepliedMessagesUseCase(orderId, order.pharmacy.id).firstOrNull()
        }
        result.fold(
            onSuccess = { messages ->
                val messageList = messages.orEmpty()
                _messages.value = if (messageList.isEmpty()) {
                    UiState.Empty()
                } else {
                    UiState.Data(messageList.toMessageList(order))
                }
            },
            onFailure = {
                _messages.value = UiState.Error(it)
            }
        )
    }

    private fun loadSentReplyMessages() {
        viewModelScope.launch {
            getSentReplyMessagesByOrderIdUseCase(orderId).collect { communications ->
                _sentReplyMessages.value = communications
            }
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
            getProfileByOrderIdUseCase(orderId).collect { profile ->
                _profile.value = profile
            }
        }
    }
}

@Composable
fun rememberOrderMessageDetailController(
    orderId: String
): OrderMessageDetailController {
    val getRepliedMessagesUseCase: GetRepliedMessagesUseCase by rememberInstance()
    val getMessageUsingOrderIdUseCase: GetMessageUsingOrderIdUseCase by rememberInstance()
    val getSentReplyMessagesByOrderIdUseCase: GetSentReplyMessagesByOrderIdUseCase by rememberInstance()
    val updateCommunicationConsumedStatusUseCase: UpdateCommunicationConsumedStatusUseCase by rememberInstance()
    val updateInvoicesByOrderIdAndTaskIdUseCase: UpdateInvoicesByOrderIdAndTaskIdUseCase by rememberInstance()
    val getPharmacyByTelematikIdUseCase by rememberInstance<GetPharmacyByTelematikIdUseCase>()
    val getProfileByOrderIdUseCase by rememberInstance<GetProfileByOrderIdUseCase>()
    val sendReplyMessageToPharmacyUseCase by rememberInstance<SendReplyMessageToPharmacyUseCase>()
    val getTranslationConsentUseCase by rememberInstance<GetTranslationConsentUseCase>()
    val isTargetLanguageSetUseCase by rememberInstance<IsTargetLanguageSetUseCase>()
    val translateTextUseCase by rememberInstance<TranslateTextUseCase>()
    val toggleTranslationConsentUseCase by rememberInstance<ToggleTranslationConsentUseCase>()
    val downloadedLanguagesUseCase by rememberInstance<DownloadLanguageModelUseCase>()
    val updatePharmacyDataUseCase by rememberInstance<UpdatePharmacyDataUseCase>()
    val application = LocalContext.current.applicationContext as Application
    val refreshDependencies = rememberRefreshResourcesDependencies()

    val controller = remember(orderId, refreshDependencies) {
        OrderMessageDetailController(
            orderId = orderId,
            getRepliedMessagesUseCase = getRepliedMessagesUseCase,
            getMessageUsingOrderIdUseCase = getMessageUsingOrderIdUseCase,
            getSentReplyMessagesByOrderIdUseCase = getSentReplyMessagesByOrderIdUseCase,
            updateCommunicationConsumedStatusUseCase = updateCommunicationConsumedStatusUseCase,
            updateInvoicesByOrderIdAndTaskIdUseCase = updateInvoicesByOrderIdAndTaskIdUseCase,
            getPharmacyByTelematikIdUseCase = getPharmacyByTelematikIdUseCase,
            getProfileByOrderIdUseCase = getProfileByOrderIdUseCase,
            sendReplyMessageToPharmacyUseCase = sendReplyMessageToPharmacyUseCase,
            translateTextUseCase = translateTextUseCase,
            isTargetLanguageSetUseCase = isTargetLanguageSetUseCase,
            getTranslationConsentUseCase = getTranslationConsentUseCase,
            toggleTranslationConsentUseCase = toggleTranslationConsentUseCase,
            downloadedLanguagesUseCase = downloadedLanguagesUseCase,
            updatePharmacyDataUseCase = updatePharmacyDataUseCase,
            application = application,
            refreshDependencies = refreshDependencies
        )
    }
    controller.CancelScopeOnDispose()
    return controller
}
