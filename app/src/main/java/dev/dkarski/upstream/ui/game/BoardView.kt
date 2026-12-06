package dev.dkarski.upstream.ui.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import dev.dkarski.upstream.data.ControlMode
import dev.dkarski.upstream.game.Board
import dev.dkarski.upstream.game.SIZE
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The board and its touch handling. No animation: a dragged piece jumps from cell to cell, so the E Ink panel
 * redraws at most once per crossed cell; a tap-selected piece shows its reachable cells as rings.
 */
@Composable
fun BoardView(
    board: Board,
    painter: BoardPainter,
    control: ControlMode,
    selected: Int,
    onSelect: (Int) -> Unit,
    onMove: (piece: Int, delta: Int) -> Unit,
    description: String,
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
    exitTarget: Boolean = false,
    overlayExtra: BoardOverlay = BoardOverlay(),
) {
    BoxWithConstraints(modifier, contentAlignment = androidx.compose.ui.Alignment.Center) {
        val geometry = remember(constraints.maxWidth, constraints.maxHeight, painter.margins) {
            BoardGeometry(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat(), painter.margins)
        }
        val density = LocalDensity.current
        val boxWidth = with(density) { geometry.widthPx.toInt().toDp() }
        val boxHeight = with(density) { geometry.heightPx.toInt().toDp() }
        var dragPiece by remember { mutableIntStateOf(-1) }
        var dragDelta by remember { mutableIntStateOf(0) }
        val currentBoard by rememberUpdatedState(board)
        val currentSelected by rememberUpdatedState(selected)
        val currentOnSelect by rememberUpdatedState(onSelect)
        val currentOnMove by rememberUpdatedState(onMove)
        val slop = LocalViewConfiguration.current.touchSlop
        val overlay = overlayExtra.copy(selected = if (interactive) selected else overlayExtra.selected, dragPiece = if (interactive) dragPiece else overlayExtra.dragPiece, dragDelta = if (interactive) dragDelta else overlayExtra.dragDelta, showReachable = if (interactive) control != ControlMode.Drag else overlayExtra.showReachable)
        // Software-rendered board, redrawn only when something on it changes. Drawing the curved outlines through
        // the GPU path renderer cost ~0.6 s on the first frame on the Kompakt (MT6761); a bitmap costs a few ms
        // and gives exact 1-bit pixels.
        val w = geometry.widthPx.toInt().coerceAtLeast(1)
        val h = geometry.heightPx.toInt().coerceAtLeast(1)
        val image = remember(board, painter, overlay, w, h) {
            ImageBitmap(w, h).also { bitmap ->
                androidx.compose.ui.graphics.Canvas(bitmap).apply {
                    drawRect(0f, 0f, w.toFloat(), h.toFloat(), androidx.compose.ui.graphics.Paint().apply { color = androidx.compose.ui.graphics.Color.White })
                    painter.paint(this, board, geometry, overlay)
                }
            }
        }

        Canvas(
            Modifier
                .size(boxWidth, boxHeight)
                .semantics { contentDescription = description }
                .pointerInput(control, geometry, interactive) {
                    if (!interactive) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val b = currentBoard
                        val cell = geometry.cellAt(down.position)
                        val piece = cell?.let { (r, c) -> b.pieceAt(r, c) } ?: -1
                        val draggable = control != ControlMode.Tap && piece >= 0 && !b.pieces[piece].isWall && !b.isSolved
                        val range = if (draggable) b.moveRange(piece) else 0..0
                        var dragged = false
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (draggable) {
                                val offset = change.position - down.position
                                val along = if (b.pieces[piece].horizontal) offset.x else offset.y
                                if (!dragged && abs(along) > slop) dragged = true
                                if (dragged) {
                                    change.consume()
                                    val d = (along / geometry.cell).roundToInt().coerceIn(range)
                                    // State changes only when the piece crosses into another cell.
                                    if (dragPiece != piece) dragPiece = piece
                                    if (d != dragDelta) dragDelta = d
                                }
                            }
                            if (!change.pressed) break
                        }
                        if (dragged) {
                            val d = dragDelta
                            dragPiece = -1
                            dragDelta = 0
                            currentOnSelect(-1)
                            currentOnMove(piece, d)
                        } else if (control != ControlMode.Drag && !b.isSolved) {
                            val sel = currentSelected
                            val exitDelta = if (exitTarget && sel == b.targetIndex && sel >= 0) SIZE - b.pieces[sel].length - b.pieces[sel].col else 0
                            if (exitDelta != 0 && geometry.inExitZone(down.position) && exitDelta in b.moveRange(sel)) {
                                currentOnSelect(-1); currentOnMove(sel, exitDelta)
                            } else handleTap(b, cell, piece, sel, currentOnSelect, currentOnMove)
                        }
                    }
                },
        ) {
            drawImage(image)
        }
    }
}

/** Tap a piece to select it; tap a ring (a reachable empty cell) to move the selected piece there. */
internal fun handleTap(board: Board, cell: Pair<Int, Int>?, piece: Int, selected: Int, onSelect: (Int) -> Unit, onMove: (Int, Int) -> Unit) {
    when {
        cell == null -> onSelect(-1)
        piece >= 0 && !board.pieces[piece].isWall -> onSelect(if (piece == selected) -1 else piece)
        selected >= 0 -> {
            val target = board.reachableCells(selected).firstOrNull { (r, c, _) -> r == cell.first && c == cell.second }
            onSelect(-1)
            if (target != null) onMove(selected, target.third)
        }
        else -> onSelect(-1)
    }
}
