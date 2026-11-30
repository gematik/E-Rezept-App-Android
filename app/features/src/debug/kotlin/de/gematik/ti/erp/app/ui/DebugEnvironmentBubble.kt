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

package de.gematik.ti.erp.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import de.gematik.ti.erp.app.debugsettings.data.Environment
import de.gematik.ti.erp.app.di.EndpointHelper
import de.gematik.ti.erp.app.theme.AppTheme
import de.gematik.ti.erp.app.theme.PaddingDefaults
import de.gematik.ti.erp.app.theme.SizeDefaults
import org.kodein.di.compose.rememberInstance

/**
 * Small badge that shows which backend environment the debug build talks to.
 * It does not handle any pointer input, so touches go through to the content below.
 * Only exists in the debug source set; the release variant provides an empty implementation.
 */
@Composable
fun DebugEnvironmentBubble(modifier: Modifier = Modifier) {
    val endpointHelper by rememberInstance<EndpointHelper>()
    val environment = remember(endpointHelper) { endpointHelper.getCurrentEnvironment() }
    EnvironmentBubble(
        label = environment.name,
        color = environment.bubbleColor(),
        modifier = modifier
            .windowInsetsPadding(
                WindowInsets.systemBars.union(WindowInsets.displayCutout)
                    .only(WindowInsetsSides.Top)
            )
    )
}

@Composable
internal fun EnvironmentBubble(
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Text(
        text = label,
        color = AppTheme.colors.neutral000,
        style = AppTheme.typography.caption1,
        fontWeight = FontWeight.Bold,
        modifier = modifier
            .padding(top = PaddingDefaults.Tiny)
            .background(color, RoundedCornerShape(SizeDefaults.double))
            .padding(horizontal = PaddingDefaults.Small, vertical = SizeDefaults.eighth)
    )
}

@Composable
internal fun Environment.bubbleColor(): Color = when (this) {
    Environment.PU -> AppTheme.colors.red700
    Environment.RU -> AppTheme.colors.yellow800
    Environment.RUDEV -> AppTheme.colors.green700
    Environment.TU -> AppTheme.colors.primary700
    Environment.TR -> AppTheme.colors.neutral700
}
