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

package de.gematik.ti.erp.app.invoice.usecase

import de.gematik.ti.erp.app.api.ApiCallException
import de.gematik.ti.erp.app.api.HttpErrorState
import de.gematik.ti.erp.app.api.httpErrorState
import de.gematik.ti.erp.app.invoice.model.InvoiceResult
import de.gematik.ti.erp.app.invoice.model.InvoiceResult.InvoiceError
import de.gematik.ti.erp.app.invoice.repository.InvoiceRepository
import de.gematik.ti.erp.app.profile.repository.ProfileIdentifier
import de.gematik.ti.erp.app.profiles.repository.ProfileRepository
import io.github.aakira.napier.Napier
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection

class DeleteInvoiceUseCase(
    private val profileRepository: ProfileRepository,
    private val invoiceRepository: InvoiceRepository,
    private val dispatchers: CoroutineDispatcher = Dispatchers.IO,
    private val syncLock: Mutex = InvoiceSyncLock.mutex
) {
    suspend operator fun invoke(
        taskId: String,
        profileId: ProfileIdentifier
    ): Result<InvoiceResult> =
        withContext(dispatchers) {
            val isSsoTokenValid = profileRepository.isSsoTokenValid(profileId).first()
            if (!isSsoTokenValid) {
                return@withContext Result.failure(InvoiceResult.UserNotLoggedInError(profileId))
            }
            syncLock.withLock {
                try {
                    invoiceRepository.deleteRemoteInvoiceById(taskId = taskId, profileId = profileId).fold(
                        onSuccess = {
                            invoiceRepository.deleteLocalInvoiceById(taskId = taskId)
                            Result.success(InvoiceResult.InvoiceSuccess.SuccessOnDeletion)
                        },
                        onFailure = { error ->
                            if (error.isAlreadyDeletedOnServer()) {
                                invoiceRepository.deleteLocalInvoiceById(taskId = taskId)
                                Result.success(InvoiceResult.InvoiceSuccess.SuccessOnDeletion)
                            } else {
                                Result.failure(error.toInvoiceError())
                            }
                        }
                    )
                } catch (e: Exception) {
                    Napier.e { "ErrorOnDeletion: ${e.message}" }
                    Result.failure(InvoiceError(HttpErrorState.ErrorWithCause(e.message ?: "Unknown error on invoice delete")))
                }
            }
        }

    private fun Throwable.isAlreadyDeletedOnServer(): Boolean =
        (this as? ApiCallException)?.response?.code() in setOf(HttpURLConnection.HTTP_NOT_FOUND, HttpURLConnection.HTTP_GONE)

    private fun Throwable.toInvoiceError(): InvoiceError =
        when (this) {
            is InvoiceError -> this
            is ApiCallException -> InvoiceError(response.httpErrorState())
            else -> InvoiceError(HttpErrorState.Unknown)
        }
}
