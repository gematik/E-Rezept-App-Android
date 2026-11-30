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

package de.gematik.ti.erp.app.base

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.nfc.NfcAdapter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import de.gematik.ti.erp.app.MainActivity
import de.gematik.ti.erp.app.core.LocalActivity
import io.github.aakira.napier.Napier
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Observes [Lifecycle.Event.ON_RESUME] and [NfcAdapter.ACTION_ADAPTER_STATE_CHANGED] broadcasts,
 * calling [onNfcEnabled] whenever NFC becomes enabled and optionally [onNfcDisabled] when NFC is disabled.
 *
 * This covers:
 * 1. The user going to system NFC settings, enabling NFC, and returning to the app.
 * 2. Toggling NFC via Quick Settings tiles (which may not pause/resume the activity).
 * 3. Race conditions where the adapter state is asynchronously updated slightly after [Lifecycle.Event.ON_RESUME].
 *
 * [rememberUpdatedState] ensures the latest callbacks are always used, avoiding
 * the stale-closure issue that affects plain [DisposableEffect] lambdas.
 */
@Composable
fun NfcEnabledEffect(
    onNfcDisabled: (() -> Unit)? = null,
    onNfcEnabled: () -> Unit
) {
    if (LocalInspectionMode.current) return
    val activity = LocalActivity.current as? MainActivity ?: return
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnNfcEnabled by rememberUpdatedState(onNfcEnabled)
    val currentOnNfcDisabled by rememberUpdatedState(onNfcDisabled)

    DisposableEffect(lifecycleOwner, activity) {
        val checkNfcState = {
            val nfcAdapter = NfcAdapter.getDefaultAdapter(activity)
            if (nfcAdapter?.isEnabled == true) {
                currentOnNfcEnabled()
            } else if (nfcAdapter != null) {
                currentOnNfcDisabled?.invoke()
            }
        }

        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                checkNfcState()
                activity.lifecycleScope.launch {
                    delay(NFC_CHECK_SHORT_DELAY_MS)
                    checkNfcState()
                    delay(NFC_CHECK_LONG_DELAY_MS)
                    checkNfcState()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action == NfcAdapter.ACTION_ADAPTER_STATE_CHANGED) {
                    when (intent.getIntExtra(NfcAdapter.EXTRA_ADAPTER_STATE, NfcAdapter.STATE_OFF)) {
                        NfcAdapter.STATE_ON -> currentOnNfcEnabled()
                        NfcAdapter.STATE_OFF -> currentOnNfcDisabled?.invoke()
                    }
                }
            }
        }
        ContextCompat.registerReceiver(
            activity,
            receiver,
            IntentFilter(NfcAdapter.ACTION_ADAPTER_STATE_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            try {
                activity.unregisterReceiver(receiver)
            } catch (e: IllegalArgumentException) {
                Napier.e("NfcEnabledEffect receiver not registered or already unregistered", e)
            }
        }
    }
}

private const val NFC_CHECK_SHORT_DELAY_MS = 300L
private const val NFC_CHECK_LONG_DELAY_MS = 500L
