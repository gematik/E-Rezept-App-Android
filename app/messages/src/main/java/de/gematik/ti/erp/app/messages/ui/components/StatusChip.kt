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

import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.runtime.Composable
import de.gematik.ti.erp.app.preview.LightDarkPreview
import de.gematik.ti.erp.app.theme.AppTheme

@Composable
fun OrderedStatusChip(content: String) =
    InfoChip(content = content, backgroundColor = AppTheme.colors.primary100, contentColor = AppTheme.colors.primary900)

@Composable
fun WaitingStatusChip(content: String) =
    InfoChip(content = content, backgroundColor = AppTheme.colors.green100, contentColor = AppTheme.colors.green900)

@Composable
fun ReadyTomorrowStatusChip(content: String) =
    InfoChip(content = content, backgroundColor = AppTheme.colors.green100, contentColor = AppTheme.colors.green900)

@Composable
fun ReadyForPickupStatusChip(content: String) =
    InfoChip(content = content, backgroundColor = AppTheme.colors.green100, contentColor = AppTheme.colors.green900)

@Composable
fun NotAvailableStatusChip(content: String) =
    InfoChip(content = content, backgroundColor = AppTheme.colors.red100, contentColor = AppTheme.colors.red900)

@Composable
fun PickedUpStatusChip(content: String) =
    InfoChip(
        content = content,
        backgroundColor = AppTheme.colors.neutral100,
        contentColor = AppTheme.colors.neutral900,
        leadingIcon = Icons.Rounded.Check
    )

@LightDarkPreview
@Composable
fun MessageStatusChipsPreview() {
    AppTheme {
        Column {
            OrderedStatusChip(content = "Bestellt • Abholung • 1 Rezept")
            WaitingStatusChip(content = "Wird verpackt • Abholung • 1 Rezept")
            ReadyTomorrowStatusChip(content = "Morgen abholbereit • Abholung • 1 Rezept")
            ReadyForPickupStatusChip(content = "Abholbereit • Abholung • 1 Rezept")
            NotAvailableStatusChip(content = "Nicht verfügbar • Abholung • 1 Rezept")
            PickedUpStatusChip(content = "Abgeholt • Abholung • 1 Rezept")
        }
    }
}
