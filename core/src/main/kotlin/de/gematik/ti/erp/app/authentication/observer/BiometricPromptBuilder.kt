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

package de.gematik.ti.erp.app.authentication.observer

import android.os.Build
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import de.gematik.ti.erp.app.authentication.model.BiometricMethod
import io.github.aakira.napier.Napier

open class BiometricPromptBuilder(val activity: AppCompatActivity) {
    private val executor = ContextCompat.getMainExecutor(activity)

    private fun authenticationCallback(
        onSuccess: () -> Unit,
        onFailure: (() -> Unit)? = null,
        onError: ((String, Int) -> Unit)? = null
    ): BiometricPrompt.AuthenticationCallback = object : BiometricPrompt.AuthenticationCallback() {
        override fun onAuthenticationFailed() {
            super.onAuthenticationFailed()
            Napier.i(
                tag = "BiometricPrompt",
                message = "authentication failed"
            )
            onFailure?.invoke()
        }

        override fun onAuthenticationError(errorCode: Int, systemMessage: CharSequence) {
            super.onAuthenticationError(errorCode, systemMessage)
            Napier.i(
                tag = "BiometricPrompt",
                message = "authentication error $systemMessage"
            )
            onError?.invoke(systemMessage.toString(), errorCode)
        }

        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
            super.onAuthenticationSucceeded(result)
            Napier.i(
                tag = "BiometricPrompt",
                message = "authentication success $result"
            )
            onSuccess()
        }
    }

    fun buildPromptInfoDynamically(
        title: String,
        description: String = "",
        negativeButton: String = "Cancel",
        method: BiometricMethod
    ): BiometricPrompt.PromptInfo {
        val authenticators = allowedAuthenticators(method, Build.VERSION.SDK_INT)

        Napier.i(
            tag = "Biometric",
            message = "Building prompt info with authenticators: $authenticators"
        )

        return try {
            val builder = BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setDescription(description)
                .setAllowedAuthenticators(authenticators)
                .setConfirmationRequired(false)

            // Only set a cancel button if device credential is not allowed
            if ((authenticators and BiometricManager.Authenticators.DEVICE_CREDENTIAL) == 0) {
                builder.setNegativeButtonText(negativeButton)
            }

            builder.build()
        } catch (e: IllegalArgumentException) {
            // The library rejects authenticator combinations that a device or API level does not support.
            // This runs during composition, so never let it crash the app.
            Napier.e(tag = "Biometric", message = "Unsupported prompt configuration, using fallback", throwable = e)
            buildPromptInfoWithAllAuthenticatorsAvailable(title, description)
        }
    }

    fun buildPromptInfoWithAllAuthenticatorsAvailable(
        title: String,
        description: String = ""
    ): BiometricPrompt.PromptInfo = BiometricPrompt.PromptInfo.Builder()
        .setTitle(title)
        .setDescription(description)
        .setAllowedAuthenticators(
            BiometricManager.Authenticators.BIOMETRIC_STRONG
                or BiometricManager.Authenticators.BIOMETRIC_WEAK
                or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        )
        .setConfirmationRequired(false)
        .build()

    fun buildBiometricPrompt(
        onSuccess: () -> Unit,
        onFailure: (() -> Unit)? = null,
        onError: ((String, Int) -> Unit)? = null
    ): BiometricPrompt =
        BiometricPrompt(activity, executor, authenticationCallback(onSuccess, onFailure, onError))
}

/**
 * Authenticators accepted by [BiometricPrompt.PromptInfo.Builder.build] for the given [sdkInt]:
 * - `DEVICE_CREDENTIAL` alone is only supported on API 30+
 * - `BIOMETRIC_STRONG or DEVICE_CREDENTIAL` is not supported on API 28 and 29
 *
 * On those API levels a weak biometric is allowed in addition to the device credential, as the library does.
 */
internal fun allowedAuthenticators(method: BiometricMethod, sdkInt: Int): Int {
    val strongOrCredential = BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL
    val weakOrCredential = BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
    val credentialOnly = BiometricManager.Authenticators.DEVICE_CREDENTIAL

    return when (method) {
        BiometricMethod.StrongBiometric ->
            if (sdkInt == Build.VERSION_CODES.P || sdkInt == Build.VERSION_CODES.Q) weakOrCredential else strongOrCredential

        BiometricMethod.WeakBiometric,
        BiometricMethod.DeviceCredential,
        BiometricMethod.None ->
            if (sdkInt < Build.VERSION_CODES.R) weakOrCredential else credentialOnly
    }
}
