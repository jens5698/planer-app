package de.planer.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.zIndex

/** Tauscht das Element an [index] mit seinem Nachbarn in Richtung [step] (+1 oder -1). */
fun <T> List<T>.swapped(index: Int, step: Int): List<T> =
    toMutableList().also { val other = index + step; it[index] = this[other]; it[other] = this[index] }

/**
 * Einträge untereinander (z. B. Listen oder Wochenthemen), umsortierbar durch Ziehen am Griff
 * oder nach langem Drücken auf die ganze Zeile. [row] bekommt den
 * Modifier für den Griff; nach dem Loslassen wird [onReorder] mit der neuen Reihenfolge gerufen.
 */
@Composable
fun <T> ReorderableLists(
    lists: List<T>,
    idOf: (T) -> Long,
    onReorder: (List<Long>) -> Unit,
    row: @Composable (list: T, handle: Modifier) -> Unit,
) {
    var order by remember(lists) { mutableStateOf(lists) }
    var draggingId by remember { mutableStateOf<Long?>(null) }
    var offset by remember { mutableFloatStateOf(0f) }
    val heights = remember { mutableStateMapOf<Long, Int>() }

    // true, solange die Zeile nach langem Drücken gezogen wird; der Griff hat Vorrang.
    var byLongPress by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current

    fun finish() {
        if (order.map(idOf) != lists.map(idOf)) onReorder(order.map(idOf))
        draggingId = null
        byLongPress = false
        offset = 0f
    }

    fun dragBy(id: Long, dy: Float) {
        offset += dy
        val index = order.indexOfFirst { idOf(it) == id }
        // Sobald die Zeile über die Hälfte des Nachbarn gezogen ist, Plätze tauschen.
        if (offset > 0 && index < order.lastIndex) {
            val h = heights[idOf(order[index + 1])] ?: return
            if (offset > h / 2f) { order = order.swapped(index, 1); offset -= h }
        } else if (offset < 0 && index > 0) {
            val h = heights[idOf(order[index - 1])] ?: return
            if (-offset > h / 2f) { order = order.swapped(index, -1); offset += h }
        }
    }

    Column {
        order.forEach { list ->
            // key hält die Geste an der Zeile fest, wenn sie beim Ziehen den Platz wechselt.
            key(idOf(list)) {
                val dragging = idOf(list) == draggingId
                val handle = Modifier.pointerInput(idOf(list), lists) {
                    detectDragGestures(
                        onDragStart = { draggingId = idOf(list); byLongPress = false; offset = 0f },
                        onDragEnd = { finish() },
                        onDragCancel = { finish() },
                        onDrag = { change, amount -> change.consume(); dragBy(idOf(list), amount.y) },
                    )
                }
                val wholeRow = Modifier.pointerInput(idOf(list), lists) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = {
                            if (draggingId == null) {
                                draggingId = idOf(list)
                                byLongPress = true
                                offset = 0f
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        },
                        onDragEnd = { if (byLongPress) finish() },
                        onDragCancel = { if (byLongPress) finish() },
                        onDrag = { change, amount ->
                            if (byLongPress) { change.consume(); dragBy(idOf(list), amount.y) }
                        },
                    )
                }
                Box(
                    Modifier
                        .onSizeChanged { heights[idOf(list)] = it.height }
                        .zIndex(if (dragging) 1f else 0f)
                        .graphicsLayer { translationY = if (dragging) offset else 0f }
                        .background(if (dragging) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent)
                        .then(wholeRow),
                ) {
                    row(list, handle)
                }
            }
        }
    }
}
