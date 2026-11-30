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

package de.gematik.ti.erp.app.pkv.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.gematik.ti.erp.app.core.R
import de.gematik.ti.erp.app.screenshot.BaseComponentScreenshotTest
import de.gematik.ti.erp.app.screenshot.ScreenshotConfig
import org.junit.Test

class InvoiceErrorStringsScreenshotTest(
    config: ScreenshotConfig
) : BaseComponentScreenshotTest(config) {

    @Test
    fun testInvoiceErrorStrings() {
        paparazzi.snapshot("invoice_error_strings") {
            Surface(modifier = Modifier.fillMaxSize()) {
                InvoiceErrorStrings()
            }
        }
    }
}

@Composable
fun InvoiceErrorStrings() {
    Column(modifier = Modifier.padding(16.dp)) {
        Text(text = "400: " + stringResource(R.string.invoice_error_400), modifier = Modifier.padding(bottom = 8.dp))
        Text(text = "401: " + stringResource(R.string.invoice_error_401), modifier = Modifier.padding(bottom = 8.dp))
        Text(text = "403: " + stringResource(R.string.invoice_error_403), modifier = Modifier.padding(bottom = 8.dp))
        Text(text = "404: " + stringResource(R.string.invoice_error_404), modifier = Modifier.padding(bottom = 8.dp))
        Text(text = "405: " + stringResource(R.string.invoice_error_405), modifier = Modifier.padding(bottom = 8.dp))
        Text(text = "408: " + stringResource(R.string.invoice_error_408), modifier = Modifier.padding(bottom = 8.dp))
        Text(text = "409: " + stringResource(R.string.invoice_error_409), modifier = Modifier.padding(bottom = 8.dp))
        Text(text = "410: " + stringResource(R.string.invoice_error_410), modifier = Modifier.padding(bottom = 8.dp))
        Text(text = "429: " + stringResource(R.string.invoice_error_429), modifier = Modifier.padding(bottom = 8.dp))
    }
}
