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

package de.gematik.ti.erp.app.card.model.exchange

import org.bouncycastle.crypto.digests.SHA1Digest

private const val CHECKSUMLENGTH = 20
private const val AES128LENGTH = 16
private const val OFFSETLENGTH = 4
private const val ENCLASTBYTE = 1
private const val MACLASTBYTE = 2
private const val PASSWORDLASTBYTE = 3

/**
 * This class provides functionality to derive AES-128 keys.
 *
 * Uses the key derivation function KDF(K, c) = SHA-1(K || c) truncated to 128 bits as specified
 * for AES-128 in BSI TR-03110 (Part 3, Key Derivation Function) and used by PACE on the eGK.
 * SHA-1 is mandated by the specification and the card; it derives keys from a high-entropy
 * shared secret and is not used for password hashing, so it cannot be replaced.
 */
object KeyDerivationFunction {
    /**
     * derive AES-128 key
     *
     * @param sharedSecretK byte array with shared secret value.
     * @param mode key derivation for ENC, MAC or derivation from password
     * @return byte array with AES-128 key
     */
    fun getAES128Key(sharedSecretK: ByteArray, mode: Mode): ByteArray {
        val checksum = ByteArray(CHECKSUMLENGTH)
        val data = replaceLastKeyByte(sharedSecretK, mode)
        SHA1Digest().apply {
            update(data, 0, data.size)
            doFinal(checksum, 0)
        }
        return checksum.copyOf(AES128LENGTH)
    }

    private fun replaceLastKeyByte(key: ByteArray, mode: Mode): ByteArray =
        ByteArray(key.size + OFFSETLENGTH).apply {
            key.copyInto(this)
            this[this.size - 1] = when (mode) {
                Mode.ENC -> ENCLASTBYTE.toByte()
                Mode.MAC -> MACLASTBYTE.toByte()
                Mode.PASSWORD -> PASSWORDLASTBYTE.toByte()
            }
        }

    enum class Mode {
        ENC, // key for encryption/decryption
        MAC, // key for MAC
        PASSWORD // encryption keys from a password
    }
}
