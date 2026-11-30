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

package de.gematik.ti.erp.app.messages.mapper

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import de.gematik.ti.erp.app.communication.model.payload.CommunicationDeliveryStatusErpModel
import de.gematik.ti.erp.app.communication.model.payload.CommunicationReplyDeliveryStatusPayloadErpModel
import de.gematik.ti.erp.app.core.R

@Composable
internal fun CommunicationDeliveryStatusErpModel.getDeliveryStatusText(): String =
    when (this) {
        CommunicationDeliveryStatusErpModel.PreparedWaiting -> stringResource(R.string.message_card_delivery_status_preparing)
        CommunicationDeliveryStatusErpModel.InTransport -> stringResource(R.string.message_card_delivery_status_in_transport)
        CommunicationDeliveryStatusErpModel.Delivered -> stringResource(R.string.message_card_delivery_status_delivered)
        CommunicationDeliveryStatusErpModel.Incident -> stringResource(R.string.message_card_delivery_status_incident)
        CommunicationDeliveryStatusErpModel.Unknown -> stringResource(R.string.message_card_delivery_status_unknown)
    }

@Composable
internal fun CommunicationDeliveryStatusErpModel.getDeliveryDescriptionText(payload: CommunicationReplyDeliveryStatusPayloadErpModel): String? =
    when (this) {
        CommunicationDeliveryStatusErpModel.InTransport, CommunicationDeliveryStatusErpModel.Incident -> if (payload.inTransportPosition != null) {
            stringResource(R.string.message_card_delivery_status_in_transport_content)
        } else if (this == CommunicationDeliveryStatusErpModel.Incident) {
            stringResource(R.string.message_card_delivery_status_incident_content)
        } else null

        // The pharmacy text is shown as hint, so the default text is only a fallback to avoid showing the same message twice
        CommunicationDeliveryStatusErpModel.Delivered -> if (payload.text.isNullOrBlank()) {
            stringResource(R.string.message_card_completed_delivery_content)
        } else null
        else -> null
    }
