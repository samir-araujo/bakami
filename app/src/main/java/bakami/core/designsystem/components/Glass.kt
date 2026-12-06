package bakami.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/**
 * The translucent "liquid glass" look of controls floating over content. It tints rather than blurs what's
 * behind it.
 */
fun Modifier.glass(shape: Shape): Modifier = composed {
    clip(shape)
        .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.65f))
        .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f), shape)
}
