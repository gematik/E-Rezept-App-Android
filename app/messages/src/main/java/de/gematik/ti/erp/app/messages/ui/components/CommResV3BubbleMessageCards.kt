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

package de.gematik.ti.erp.app.messages.ui.components

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import de.gematik.ti.erp.app.core.R
import de.gematik.ti.erp.app.datetime.annotatedStringResource

// Messages
// CommResV3 design: https://www.figma.com/design/Xg4X8ULc7fwxzkxaCnxW0I/%F0%9F%A4%96-eRezept-Android?node-id=41291-17442&m=dev
@Composable
internal fun ReceivedMessageCard(
    time: String,
    sender: String,
    message: String,
    messageActionContent: (@Composable ColumnScope.() -> Unit)? = null
) {
    CommResV3ReceivedMessageBubbleCard(
        title = annotatedStringResource(R.string.message_card_received_title, sender, time).text,
        message = message,
        messageActionContent = messageActionContent,
        affectedPrescriptionsContent = null
    )
}

@Composable
internal fun SentMessageCard(
    time: String,
    message: String
) {
    CommResV3SentMessageBubbleCard(
        message = message,
        time = time
    )
}
