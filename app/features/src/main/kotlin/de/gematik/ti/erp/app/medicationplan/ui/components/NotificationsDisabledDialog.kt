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

package de.gematik.ti.erp.app.medicationplan.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import de.gematik.ti.erp.app.core.R
import de.gematik.ti.erp.app.preview.PreviewTheme
import de.gematik.ti.erp.app.utils.compose.ComposableEvent
import de.gematik.ti.erp.app.utils.compose.ErezeptAlertDialog
import de.gematik.ti.erp.app.utils.compose.LightDarkPreview
import de.gematik.ti.erp.app.utils.extensions.DialogScaffold

@Composable
internal fun NotificationsDisabledDialog(
    event: ComposableEvent<Unit>,
    dialogScaffold: DialogScaffold,
    onOpenSettings: () -> Unit
) {
    event.listen {
        dialogScaffold.show { dialog ->
            NotificationsDisabledDialog(
                onOpenSettings = {
                    dialog.dismiss()
                    onOpenSettings()
                },
                onDismiss = { dialog.dismiss() }
            )
        }
    }
}

@Composable
internal fun NotificationsDisabledDialog(
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    ErezeptAlertDialog(
        title = stringResource(R.string.medication_plan_notifications_disabled_alert_title),
        bodyText = stringResource(R.string.medication_plan_notifications_disabled_alert_message),
        confirmText = stringResource(R.string.medication_plan_notifications_disabled_alert_open_settings),
        dismissText = stringResource(R.string.medication_plan_notifications_disabled_alert_cancel),
        onConfirmRequest = onOpenSettings,
        onDismissRequest = onDismiss
    )
}

@LightDarkPreview
@Composable
internal fun NotificationsDisabledDialogPreview() {
    PreviewTheme {
        NotificationsDisabledDialog(
            onOpenSettings = {},
            onDismiss = {}
        )
    }
}
