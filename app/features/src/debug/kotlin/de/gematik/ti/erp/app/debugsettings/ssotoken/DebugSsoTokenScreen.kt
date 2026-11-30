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

package de.gematik.ti.erp.app.debugsettings.ssotoken

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.ButtonDefaults
import androidx.compose.material.OutlinedButton
import androidx.compose.material.OutlinedTextField
import androidx.compose.material.Text
import androidx.compose.material.TextFieldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.gematik.ti.erp.app.core.R
import de.gematik.ti.erp.app.preview.LightDarkPreview
import de.gematik.ti.erp.app.theme.AppTheme
import de.gematik.ti.erp.app.theme.PaddingDefaults
import de.gematik.ti.erp.app.theme.SizeDefaults
import de.gematik.ti.erp.app.ui.DebugActionButton
import de.gematik.ti.erp.app.ui.DebugCard
import de.gematik.ti.erp.app.utils.compose.AnimatedElevationScaffold
import de.gematik.ti.erp.app.utils.compose.NavigationBarMode
import de.gematik.ti.erp.app.utils.compose.preview.PreviewAppTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds

private const val TOKEN_REFRESH_SECONDS = 30
private const val SECONDS_PER_HOUR = 3600
private const val SECONDS_PER_MINUTE = 60
private val dateFormatter = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)

/**
 * Debug menu: shows the SSO token of the active profile, read only, with a button to copy it, e.g. into the Patient
 * view of the pharmacy-inbox tool. The token logs in as the user: it is hidden until it is revealed, and copied
 * with the "sensitive" flag so the system does not show it in the clipboard preview.
 */
@Composable
fun DebugSsoTokenScreen(
    viewModel: DebugSsoTokenViewModel = debugSsoTokenViewModel(),
    onBack: () -> Unit
) {
    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }
    val state by viewModel.state.collectAsStateWithLifecycle()

    AnimatedElevationScaffold(
        navigationMode = NavigationBarMode.Back,
        listState = listState,
        topBarTitle = "SSO token",
        backLabel = stringResource(R.string.back),
        closeLabel = stringResource(R.string.cancel),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        onBack = onBack
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.padding(innerPadding),
            contentPadding = PaddingValues(PaddingDefaults.Medium),
            verticalArrangement = Arrangement.spacedBy(PaddingDefaults.Medium)
        ) {
            item {
                DebugCard(title = "SSO token of the active profile") {
                    when {
                        state.isLoading -> DebugText("Loading …")
                        state.error != null -> DebugText("Could not read the token: ${state.error?.message}")
                        state.data == null -> DebugText("No SSO token for the active profile. Log in with the health card first.")
                        else -> SsoTokenContent(state.data as DebugSsoToken, snackbarHostState)
                    }
                }
            }
        }
    }
}

@Composable
private fun SsoTokenContent(token: DebugSsoToken, snackbarHostState: SnackbarHostState) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var revealed by remember { mutableStateOf(false) }
    val now by produceState(Clock.System.now()) {
        while (true) {
            delay(TOKEN_REFRESH_SECONDS.seconds)
            value = Clock.System.now()
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(PaddingDefaults.Small)) {
        DebugText("Profile: ${token.profileName}")
        DebugText(validityText(token, now))
        OutlinedTextField(
            value = token.token,
            onValueChange = {},
            readOnly = true,
            label = { Text("SSO token (read only)") },
            visualTransformation = if (revealed) VisualTransformation.None else PasswordVisualTransformation(),
            maxLines = 6,
            colors = TextFieldDefaults.outlinedTextFieldColors(
                textColor = AppTheme.colors.neutral900,
                focusedBorderColor = AppTheme.colors.primary600,
                unfocusedBorderColor = AppTheme.colors.neutral400,
                focusedLabelColor = AppTheme.colors.primary600,
                unfocusedLabelColor = AppTheme.colors.neutral600,
                cursorColor = AppTheme.colors.primary600
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = PaddingDefaults.Small)
        )
        DebugActionButton(
            text = "Copy",
            onClick = {
                context.copySensitive(label = "SSO token", text = token.token)
                scope.launch { snackbarHostState.showSnackbar("SSO token copied") }
            }
        )
        OutlinedButton(
            onClick = { revealed = !revealed },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = SizeDefaults.sixfold),
            shape = RoundedCornerShape(SizeDefaults.oneHalf),
            border = BorderStroke(SizeDefaults.eighth, SolidColor(AppTheme.colors.primary600)),
            colors = ButtonDefaults.textButtonColors(contentColor = AppTheme.colors.primary600)
        ) { Text(if (revealed) "Hide" else "Show", style = AppTheme.typography.body2) }
        DebugText("It logs in as this user, so treat it like a password.", AppTheme.colors.neutral600)
    }
}

@Composable
private fun DebugText(text: String, color: Color = AppTheme.colors.neutral900) {
    Text(text, style = AppTheme.typography.body2, color = color)
}

@LightDarkPreview
@Composable
private fun SsoTokenContentPreview() {
    PreviewAppTheme {
        DebugCard(title = "SSO token of the active profile") {
            SsoTokenContent(
                token = DebugSsoToken(
                    profileName = "Test profile",
                    token = "aaa.bbb.ccc.ddd.eee",
                    validOn = Clock.System.now(),
                    expiresOn = Clock.System.now() + 1.hours
                ),
                snackbarHostState = remember { SnackbarHostState() }
            )
        }
    }
}

internal fun validityText(token: DebugSsoToken, now: Instant): String {
    val expires = dateFormatter.format(token.expiresOn.toJavaInstantAtSystemZone())
    return if (now > token.expiresOn) {
        "Expired at $expires"
    } else {
        "Valid until $expires (in ${(token.expiresOn - now).asRemaining()})"
    }
}

internal fun Duration.asRemaining(): String {
    val total = inWholeSeconds.coerceAtLeast(0)
    val hours = total / SECONDS_PER_HOUR
    val minutes = total % SECONDS_PER_HOUR / SECONDS_PER_MINUTE
    return if (hours > 0) "$hours h $minutes min" else "$minutes min"
}

private fun Instant.toJavaInstantAtSystemZone() = java.time.Instant.ofEpochSecond(epochSeconds).atZone(ZoneId.systemDefault())

private fun Context.copySensitive(label: String, text: String) {
    val clipboard = getSystemService(ClipboardManager::class.java)
    val clip = ClipData.newPlainText(label, text)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        clip.description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
    }
    clipboard.setPrimaryClip(clip)
}
