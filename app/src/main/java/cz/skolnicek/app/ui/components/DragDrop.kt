package cz.skolnicek.app.ui.components

import cz.skolnicek.app.R

import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp

enum class DragKind { LESSON, EXAM, SLOT }

data class DragItem(val kind: DragKind, val key: String, val label: String)

/**
 * Stav přetahování. Cíle se registrují v souřadnicích kořene okna, takže
 * funguje napříč posouvaným seznamem i kalendářem.
 */
class DragDropState {

    var current by mutableStateOf<DragItem?>(null)
        private set

    var pointer by mutableStateOf(Offset.Zero)
        private set

    var hoverKey by mutableStateOf<String?>(null)
        private set

    private val targets = mutableMapOf<String, Rect>()

    var onDrop: ((DragItem, String) -> Unit)? = null

    fun register(key: String, rect: Rect) {
        targets[key] = rect
    }

    fun unregister(key: String) {
        targets.remove(key)
        if (hoverKey == key) hoverKey = null
    }

    fun start(item: DragItem, position: Offset) {
        current = item
        pointer = position
        hoverKey = targetAt(position)
    }

    fun move(delta: Offset) {
        pointer += delta
        hoverKey = targetAt(pointer)
    }

    fun finish() {
        val item = current
        val target = hoverKey
        if (item != null && target != null && target != item.key) {
            onDrop?.invoke(item, target)
        }
        cancel()
    }

    fun cancel() {
        current = null
        hoverKey = null
    }

    private fun targetAt(position: Offset): String? =
        targets.entries.firstOrNull { it.value.contains(position) }?.key
}

@Composable
fun Modifier.dropTarget(state: DragDropState, key: String): Modifier {
    DisposableEffect(state, key) {
        onDispose { state.unregister(key) }
    }
    return onGloballyPositioned { state.register(key, it.boundsInRoot()) }
}

@Composable
fun DragHandle(
    state: DragDropState,
    item: DragItem,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Rounded.DragIndicator,
) {
    var origin by remember { mutableStateOf(Offset.Zero) }
    Icon(
        imageVector = icon,
        contentDescription = stringResource(R.string.presunout),
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier
            .onGloballyPositioned { origin = it.boundsInRoot().topLeft }
            .pointerInput(item.key) {
                detectDragGestures(
                    onDragStart = { local -> state.start(item, origin + local) },
                    onDrag = { change, delta ->
                        change.consume()
                        state.move(delta)
                    },
                    onDragEnd = { state.finish() },
                    onDragCancel = { state.cancel() },
                )
            }
            .size(40.dp)
            .padding(8.dp),
    )
}

@Composable
fun DragContainer(
    state: DragDropState,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    var origin by remember { mutableStateOf(Offset.Zero) }
    Box(modifier.onGloballyPositioned { origin = it.boundsInRoot().topLeft }) {
        content()
        val item = state.current
        if (item != null) {
            val density = LocalDensity.current
            val x = with(density) { (state.pointer.x - origin.x - 60.dp.toPx()).toInt() }
            val y = with(density) { (state.pointer.y - origin.y - 26.dp.toPx()).toInt() }
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                shape = RoundedCornerShape(12.dp),
                shadowElevation = 8.dp,
                modifier = Modifier
                    .offset { IntOffset(x, y) }
                    .widthIn(max = 220.dp),
            ) {
                Text(
                    text = item.label,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                )
            }
        }
    }
}
