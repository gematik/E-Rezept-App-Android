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

package de.gematik.ti.erp.app.messages.ui.screens

import de.gematik.ti.erp.app.messages.ui.preview.CommResV3MessageListParameterProvider
import de.gematik.ti.erp.app.screenshot.BaseAccessibilityTest
import de.gematik.ti.erp.app.screenshot.BaseScreenshotTest
import de.gematik.ti.erp.app.screenshot.ScreenshotConfig
import org.junit.Test

class CommResV3MessageListScreenTest(config: ScreenshotConfig) : BaseScreenshotTest(config) {

    @Test
    fun screenShotTest() {
        val parameters = CommResV3MessageListParameterProvider().values.toList()
        parameters.forEachIndexed { index, orderData ->
            paparazzi.snapshot("default_$index") {
                CommResV3MessageListScreenPreview(orderData)
            }
            paparazzi.snapshot("selection_$index") {
                CommResV3MessageListSelectionPreview(orderData)
            }
        }
    }
}

class CommResV3MessageListScreenAccessibilityTest(config: ScreenshotConfig) : BaseAccessibilityTest(config) {

    @Test
    fun screenShotTest() {
        val parameters = CommResV3MessageListParameterProvider().values.toList()
        parameters.forEachIndexed { index, orderData ->
            paparazzi.accessibilitySnapshot("default_$index") {
                CommResV3MessageListScreenPreview(orderData)
            }
            paparazzi.accessibilitySnapshot("selection_$index") {
                CommResV3MessageListSelectionPreview(orderData)
            }
        }
    }
}
