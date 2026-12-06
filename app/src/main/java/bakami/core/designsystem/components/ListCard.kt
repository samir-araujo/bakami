package bakami.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp

/**
 * A row of an outlined card holding a list, with a hairline between rows. Each row draws its own part of the card,
 * so the rows can stay separate items of a lazy list.
 */
fun Modifier.listCardRow(isLast: Boolean): Modifier = composed {
    val lineColor = MaterialTheme.colorScheme.outlineVariant
    background(MaterialTheme.colorScheme.surfaceContainer)
        .drawBehind {
            val stroke = 1.dp.toPx()
            val inset = stroke / 2
            val left = inset
            val right = size.width - inset
            val bottom = size.height - inset
            // The top line is the card's edge on the first row and the divider on the others
            drawLine(lineColor, Offset(0f, inset), Offset(size.width, inset), stroke)
            drawLine(lineColor, Offset(left, 0f), Offset(left, size.height), stroke)
            drawLine(lineColor, Offset(right, 0f), Offset(right, size.height), stroke)
            if (isLast) drawLine(lineColor, Offset(0f, bottom), Offset(size.width, bottom), stroke)
        }
}
