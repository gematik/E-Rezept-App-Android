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

import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import de.gematik.ti.erp.app.authentication.model.BiometricMethod
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AllowedAuthenticatorsTest {

    // androidx.biometric 1.1.0 AuthenticatorUtils.isSupportedCombination, mirrored here without Robolectric
    private fun isSupported(authenticators: Int, sdk: Int) = when (authenticators) {
        BIOMETRIC_STRONG, BIOMETRIC_WEAK, BIOMETRIC_WEAK or DEVICE_CREDENTIAL -> true
        DEVICE_CREDENTIAL -> sdk >= 30
        BIOMETRIC_STRONG or DEVICE_CREDENTIAL -> sdk < 28 || sdk > 29
        else -> false
    }

    @Test
    fun `every method yields a combination the library accepts on every api level`() {
        for (sdk in 23..36) {
            for (method in BiometricMethod.entries) {
                val authenticators = allowedAuthenticators(method, sdk)
                assertTrue(isSupported(authenticators, sdk), "unsupported for $method on API $sdk")
                assertTrue(authenticators and DEVICE_CREDENTIAL != 0, "$method on API $sdk must allow device credential")
            }
        }
    }

    @Test
    fun `strong biometric uses weak or credential on api 28 and 29`() {
        for (sdk in listOf(28, 29)) {
            assertEquals(BIOMETRIC_WEAK or DEVICE_CREDENTIAL, allowedAuthenticators(BiometricMethod.StrongBiometric, sdk))
        }
    }

    @Test
    fun `strong biometric keeps strong or credential on other api levels`() {
        for (sdk in listOf(27, 30, 34)) {
            assertEquals(BIOMETRIC_STRONG or DEVICE_CREDENTIAL, allowedAuthenticators(BiometricMethod.StrongBiometric, sdk))
        }
    }

    @Test
    fun `credential only methods use weak or credential below api 30`() {
        val methods = listOf(BiometricMethod.WeakBiometric, BiometricMethod.DeviceCredential, BiometricMethod.None)
        for (method in methods) {
            for (sdk in listOf(26, 28, 29)) {
                assertEquals(BIOMETRIC_WEAK or DEVICE_CREDENTIAL, allowedAuthenticators(method, sdk))
            }
        }
    }

    @Test
    fun `credential only methods use device credential from api 30`() {
        val methods = listOf(BiometricMethod.WeakBiometric, BiometricMethod.DeviceCredential, BiometricMethod.None)
        for (method in methods) {
            for (sdk in listOf(30, 34)) {
                assertEquals(DEVICE_CREDENTIAL, allowedAuthenticators(method, sdk))
            }
        }
    }
}
