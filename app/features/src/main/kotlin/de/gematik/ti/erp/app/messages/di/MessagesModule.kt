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

package de.gematik.ti.erp.app.messages.di

import de.gematik.ti.erp.app.database.datastore.messages.archivedMessagesLocalDataSource
import de.gematik.ti.erp.app.fhir.communication.parser.CommunicationParser
import de.gematik.ti.erp.app.messages.domain.model.InternalMessageResources
import de.gematik.ti.erp.app.messages.domain.model.MessagesStringProvider
import de.gematik.ti.erp.app.messages.domain.repository.ChangeLogLocalDataSource
import de.gematik.ti.erp.app.messages.domain.usecase.ArchiveMessageKeysUseCase
import de.gematik.ti.erp.app.messages.domain.usecase.GetArchivedMessageKeysUseCase
import de.gematik.ti.erp.app.messages.domain.usecase.GetCombinedMessagesAsInAppMessageUseCase
import de.gematik.ti.erp.app.messages.domain.usecase.GetDispenseMessagesByTaskIdUseCase
import de.gematik.ti.erp.app.messages.domain.usecase.GetEuOrderMessagesUseCase
import de.gematik.ti.erp.app.messages.domain.usecase.GetEuOrderTasksUseCase
import de.gematik.ti.erp.app.messages.domain.usecase.GetExternalInAppMessagesUseCase
import de.gematik.ti.erp.app.messages.domain.usecase.GetHideCompletedUseCase
import de.gematik.ti.erp.app.messages.domain.usecase.GetInternalMessagesUseCase
import de.gematik.ti.erp.app.messages.domain.usecase.GetLatestEuOrderMessageAsInAppMessageUseCase
import de.gematik.ti.erp.app.messages.domain.usecase.GetMessageUsingOrderIdUseCase
import de.gematik.ti.erp.app.messages.domain.usecase.GetMessagesUseCase
import de.gematik.ti.erp.app.messages.domain.usecase.GetProfileByOrderIdUseCase
import de.gematik.ti.erp.app.messages.domain.usecase.GetProfileByTaskIdUseCase
import de.gematik.ti.erp.app.messages.domain.usecase.GetRepliedMessagesUseCase
import de.gematik.ti.erp.app.messages.domain.usecase.GetReplyMessagesByTaskIdUseCase
import de.gematik.ti.erp.app.messages.domain.usecase.GetSentReplyMessagesByOrderIdUseCase
import de.gematik.ti.erp.app.messages.domain.usecase.GetUnreadMessagesCountUseCase
import de.gematik.ti.erp.app.messages.domain.usecase.MarkAllUnreadMessagesAsReadUseCase
import de.gematik.ti.erp.app.messages.domain.usecase.MarkEuEventsReadUseCase
import de.gematik.ti.erp.app.messages.domain.usecase.SaveLocalCommunicationUseCase
import de.gematik.ti.erp.app.messages.domain.usecase.SendReplyMessageToPharmacyUseCase
import de.gematik.ti.erp.app.messages.domain.usecase.SetCompletedMessageStateUseCase
import de.gematik.ti.erp.app.messages.domain.usecase.SetHideCompletedUseCase
import de.gematik.ti.erp.app.messages.domain.usecase.SetInternalMessageAsReadUseCase
import de.gematik.ti.erp.app.messages.domain.usecase.UpdateCommunicationConsumedStatusUseCase
import de.gematik.ti.erp.app.messages.domain.usecase.UpdateInternalMessagesUseCase
import de.gematik.ti.erp.app.messages.domain.usecase.UpdateInvoicesByOrderIdAndTaskIdUseCase
import de.gematik.ti.erp.app.messages.domain.usecase.UpdateInvoicesByTaskIdUseCase
import de.gematik.ti.erp.app.messages.mapper.EuOrderToMessagesMapper
import de.gematik.ti.erp.app.messages.mapper.OrderToInAppMessageMapper
import de.gematik.ti.erp.app.messages.presentation.AndroidMessagesStringProvider
import de.gematik.ti.erp.app.messages.repository.ArchivedMessagesRepository
import de.gematik.ti.erp.app.messages.repository.CommunicationRepository
import de.gematik.ti.erp.app.messages.repository.DefaultArchivedMessagesRepository
import de.gematik.ti.erp.app.messages.repository.DefaultCommunicationRepository
import de.gematik.ti.erp.app.messages.repository.DefaultInternalMessagesRepository
import de.gematik.ti.erp.app.messages.repository.InternalMessagesLocalDataSource
import de.gematik.ti.erp.app.messages.repository.InternalMessagesRepository
import org.kodein.di.DI
import org.kodein.di.bindProvider
import org.kodein.di.bindSingleton
import org.kodein.di.instance

val messagesModule = DI.Module("messagesModule") {
    bindProvider { GetRepliedMessagesUseCase(instance(), instance()) }
    bindProvider { GetMessagesUseCase(instance(), instance(), instance(), instance()) }
    bindProvider { GetMessageUsingOrderIdUseCase(instance(), instance(), instance()) }
    bindProvider { GetProfileByOrderIdUseCase(instance()) }
    bindProvider { GetSentReplyMessagesByOrderIdUseCase(instance()) }
    bindProvider { GetUnreadMessagesCountUseCase(instance(), instance(), instance(), instance()) }
    bindProvider { MarkAllUnreadMessagesAsReadUseCase(instance(), instance(), instance()) }
    bindProvider { SaveLocalCommunicationUseCase(instance()) }
    bindProvider { SendReplyMessageToPharmacyUseCase(instance(), instance(), instance(), instance()) }
    bindProvider { UpdateCommunicationConsumedStatusUseCase(instance()) }
    bindProvider { UpdateInvoicesByOrderIdAndTaskIdUseCase(instance(), instance()) }
    bindProvider { UpdateInternalMessagesUseCase(instance(), instance(), instance()) }
    bindProvider { InternalMessageResources(instance()) }
    bindProvider { ChangeLogLocalDataSource(instance()) }
    bindProvider { GetInternalMessagesUseCase(instance(), instance()) }
    bindProvider<MessagesStringProvider> { AndroidMessagesStringProvider(instance()) }
    bindProvider { OrderToInAppMessageMapper(instance()) }
    bindProvider { GetExternalInAppMessagesUseCase(instance(), instance()) }
    bindProvider { GetCombinedMessagesAsInAppMessageUseCase(instance(), instance(), instance()) }
    bindProvider { GetArchivedMessageKeysUseCase(instance()) }
    bindProvider { ArchiveMessageKeysUseCase(instance()) }
    bindProvider { SetCompletedMessageStateUseCase(instance()) }
    bindProvider { GetHideCompletedUseCase(instance()) }
    bindProvider { SetHideCompletedUseCase(instance()) }
    bindProvider { SetInternalMessageAsReadUseCase(instance()) }
    bindProvider { CommunicationParser() }
    bindProvider { EuOrderToMessagesMapper(instance(), instance()) }
    bindProvider { GetEuOrderMessagesUseCase(instance(), instance(), instance()) }
    bindProvider { GetLatestEuOrderMessageAsInAppMessageUseCase(instance(), instance(), instance(), instance()) }
    bindProvider { GetEuOrderTasksUseCase(instance(), instance()) }
    bindProvider { MarkEuEventsReadUseCase(instance()) }
    bindProvider { UpdateInvoicesByTaskIdUseCase(instance(), instance()) }
    bindProvider { GetReplyMessagesByTaskIdUseCase(instance(), instance()) }
    bindProvider { GetDispenseMessagesByTaskIdUseCase(instance(), instance(), instance()) }
    bindProvider { GetProfileByTaskIdUseCase(instance()) }
}

val messageRepositoryModule = DI.Module("messageRepositoryModule", allowSilentOverride = true) {
    bindProvider<CommunicationRepository> {
        DefaultCommunicationRepository(
            instance(),
            instance(),
            instance(),
            instance(),
            instance(),
            instance(),
            instance(),
            instance(),
            instance()
        )
    }
    bindProvider<InternalMessagesLocalDataSource> { InternalMessagesLocalDataSource(instance()) }
    bindProvider<InternalMessagesRepository> { DefaultInternalMessagesRepository(instance()) }
    bindSingleton { archivedMessagesLocalDataSource(instance()) }
    bindSingleton<ArchivedMessagesRepository> { DefaultArchivedMessagesRepository(instance()) }
}
