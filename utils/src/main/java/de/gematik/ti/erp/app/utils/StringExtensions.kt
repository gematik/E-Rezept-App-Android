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

package de.gematik.ti.erp.app.utils

import de.gematik.ti.erp.app.fhir.constant.SafeJson
import kotlinx.serialization.json.JsonElement

fun String?.isNotNullOrEmpty() = !isNullOrEmpty() && this != ""

fun String.formatJson(): String {
    return try {
        val jsonElement: JsonElement = SafeJson.value.parseToJsonElement(this)
        SafeJson.value.encodeToString(JsonElement.serializer(), jsonElement)
    } catch (e: Exception) {
        // its not a json and we show it as it is
        this
    }
}

/**
 * Formats a phone number to the backend format `^00[0-9]+$`: a leading "+" becomes "00",
 * all other non-digit characters (whitespace, separators) are removed.
 */
fun String.formatPhoneForBackend(): String {
    val clean = filterNot { it.isWhitespace() }
    val digits = clean.filter { it.isDigit() }
    return if (clean.startsWith("+") && digits.isNotEmpty()) "00$digits" else digits
}
