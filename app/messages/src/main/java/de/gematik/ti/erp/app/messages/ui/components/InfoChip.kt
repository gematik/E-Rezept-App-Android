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

package de.gematik.ti.erp.app.messages.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import de.gematik.ti.erp.app.theme.AppTheme
import de.gematik.ti.erp.app.theme.PaddingDefaults
import de.gematik.ti.erp.app.theme.SizeDefaults
import de.gematik.ti.erp.app.utils.SpacerTiny
import kotlin.math.ceil

@Composable
fun InfoChip(
    content: String,
    modifier: Modifier = Modifier,
    backgroundColor: Color = AppTheme.colors.primary100,
    contentColor: Color = AppTheme.colors.primary900,
    leadingIcon: ImageVector? = null,
    maxLines: Int = 3,
    shape: Shape = CircleShape
) {
    Box(
        modifier
            .padding(bottom = PaddingDefaults.Tiny)
            .clip(shape)
            .background(backgroundColor)
            .padding(horizontal = PaddingDefaults.Small, vertical = PaddingDefaults.Tiny),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            leadingIcon?.let {
                Icon(
                    imageVector = it,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(SizeDefaults.double)
                )
                SpacerTiny()
            }
            val style = AppTheme.typography.caption1l
            val textMeasurer = rememberTextMeasurer()
            Text(
                modifier = if (maxLines > 1) Modifier.wrapToLongestLine(textMeasurer, content, style, maxLines) else Modifier,
                text = content,
                style = style,
                overflow = TextOverflow.Ellipsis,
                maxLines = maxLines,
                color = contentColor
            )
        }
    }
    SpacerTiny()
}

/**
 * Wrapped text takes the full available width, which leaves an empty area after the shorter lines.
 * The text is measured first and then only gets the width of its longest line.
 */
private fun Modifier.wrapToLongestLine(
    textMeasurer: TextMeasurer,
    text: String,
    style: TextStyle,
    maxLines: Int
): Modifier = layout { measurable, constraints ->
    val textLayout = textMeasurer.measure(
        text = text,
        style = style,
        overflow = TextOverflow.Ellipsis,
        maxLines = maxLines,
        constraints = Constraints(maxWidth = constraints.maxWidth)
    )
    val longestLine = (0 until textLayout.lineCount).maxOf { textLayout.getLineRight(it) - textLayout.getLineLeft(it) }
    val width = ceil(longestLine).toInt().coerceIn(constraints.minWidth, constraints.maxWidth)
    val placeable = measurable.measure(constraints.copy(maxWidth = width))
    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
}
