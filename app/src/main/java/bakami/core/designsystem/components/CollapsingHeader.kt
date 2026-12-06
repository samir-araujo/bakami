package bakami.core.designsystem.components

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import kotlin.math.roundToInt

/**
 * Puts [header] above [content] and scrolls it away as the content scrolls up. The header only comes back once the
 * content is scrolled back to its top. While [collapsible] is false the header stays in place, for content with
 * nothing to scroll.
 */
@Composable
fun CollapsingHeader(
    header: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    collapsible: Boolean = true,
    content: @Composable () -> Unit,
) {
    val offsetState = rememberSaveable { mutableFloatStateOf(0f) }
    val connection = remember { CollapsingHeaderConnection(offsetState) }
    SideEffect { connection.collapsible = collapsible }
    LaunchedEffect(collapsible) {
        if (!collapsible) offsetState.floatValue = 0f
    }
    val decay = rememberSplineBasedDecay<Float>()
    // Dragging the header itself moves it too, as it doesn't scroll on its own
    val draggableHeader = @Composable {
        Box(
            Modifier.draggable(
                orientation = Orientation.Vertical,
                state = rememberDraggableState { delta -> connection.consume(delta) },
                onDragStopped = { velocity ->
                    var previous = 0f
                    AnimationState(initialValue = 0f, initialVelocity = velocity).animateDecay(decay) {
                        val delta = value - previous
                        previous = value
                        if (connection.consume(delta).y != delta) cancelAnimation()
                    }
                },
            ),
        ) {
            header()
        }
    }
    Layout(
        contents = listOf(draggableHeader, content),
        modifier = modifier
            .clipToBounds()
            .nestedScroll(connection),
    ) { (headerMeasurables, contentMeasurables), constraints ->
        val headerPlaceables = headerMeasurables.map {
            it.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
        }
        val headerHeight = headerPlaceables.maxOfOrNull { it.height } ?: 0
        connection.headerHeight = headerHeight
        val offset = offsetState.floatValue.coerceIn(-headerHeight.toFloat(), 0f).roundToInt()

        val contentHeight = (constraints.maxHeight - headerHeight - offset).coerceAtLeast(0)
        val contentConstraints = constraints.copy(minHeight = contentHeight, maxHeight = contentHeight)
        val contentPlaceables = contentMeasurables.map { it.measure(contentConstraints) }

        layout(constraints.maxWidth, constraints.maxHeight) {
            headerPlaceables.forEach { it.place(0, offset) }
            contentPlaceables.forEach { it.place(0, headerHeight + offset) }
        }
    }
}

private class CollapsingHeaderConnection(
    private val offsetState: MutableFloatState,
) : NestedScrollConnection {

    var headerHeight = 0
    var collapsible = true

    fun consume(delta: Float): Offset {
        if (!collapsible) return Offset.Zero
        val current = offsetState.floatValue.coerceIn(-headerHeight.toFloat(), 0f)
        val new = (current + delta).coerceIn(-headerHeight.toFloat(), 0f)
        offsetState.floatValue = new
        return Offset(0f, new - current)
    }

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        return if (available.y < 0f) consume(available.y) else Offset.Zero
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        return if (available.y > 0f) consume(available.y) else Offset.Zero
    }
}
