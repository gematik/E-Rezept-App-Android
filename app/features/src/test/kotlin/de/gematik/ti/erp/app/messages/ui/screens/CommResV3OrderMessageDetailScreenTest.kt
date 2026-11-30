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

import de.gematik.ti.erp.app.messages.ui.preview.MessageOrderDetailPreviewParameterProvider
import de.gematik.ti.erp.app.screenshot.BaseAccessibilityTest
import de.gematik.ti.erp.app.screenshot.BaseScreenshotTest
import de.gematik.ti.erp.app.screenshot.ScreenshotConfig
import org.junit.Test

class CommResV3OrderMessageDetailScreenTest(config: ScreenshotConfig) : BaseScreenshotTest(config) {

    @Test
    fun screenShotTest() {
        val testParameters = MessageOrderDetailPreviewParameterProvider().values.toList()
        testParameters.forEachIndexed { index, message ->
            paparazzi.snapshot("parameter_$index") {
                CommResV3OrderMessageDetailScreenPreview(message)
            }
        }
    }

    // Both text-only replies and pickup-code hints show a translate chip.
    @Test
    fun translatableRepliesScreenShotTest() {
        paparazzi.snapshot("translatable_replies") {
            CommResV3TranslatableRepliesPreview()
        }
    }

    // Oldest card on top: the dispense request first, the newest card at the bottom with the unread divider above the unread reply
    @Test
    fun fullTimelineScreenShotTest() {
        paparazzi.snapshot("full_timeline") {
            CommResV3FullTimelinePreview()
        }
    }
}

class CommResV3OrderMessageDetailScreenAccessibilityTest(config: ScreenshotConfig) : BaseAccessibilityTest(config) {

    @Test
    fun screenShotTest() {
        paparazzi.accessibilitySnapshot("full_timeline") {
            CommResV3FullTimelinePreview()
        }
    }

    @Test
    fun translatableRepliesScreenShotTest() {
        paparazzi.accessibilitySnapshot("translatable_replies") {
            CommResV3TranslatableRepliesPreview()
        }
    }
}
