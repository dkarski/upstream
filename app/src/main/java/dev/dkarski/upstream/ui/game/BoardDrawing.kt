package dev.dkarski.upstream.ui.game

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Canvas
import dev.dkarski.upstream.game.Board
import dev.dkarski.upstream.game.EXIT_ROW
import dev.dkarski.upstream.game.Piece
import dev.dkarski.upstream.game.SIZE

/** Space around the 6 x 6 grid, in cells. Left + right = .84 keeps the cell at the pixel-exact 70.18 px of the 480 px screen. */
data class Margins(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width get() = SIZE + left + right
    val height get() = SIZE + top + bottom
    companion object { fun even(m: Float) = Margins(m, m, m, m) }
}

/**
 * Board geometry for a canvas of [Margins]: the cell is the largest that fits [widthPx] x [heightPx]. The UI scripts
 * (scripts/uitest.py, scripts/ux_scenarios.py) assume the resulting geometry on the 480x800 Kompakt screen.
 */
class BoardGeometry(widthPx: Float, heightPx: Float, val margins: Margins = Margins.even(0.42f)) {
    val cell = minOf(widthPx / margins.width, heightPx / margins.height)
    val originX = cell * margins.left
    val originY = cell * margins.top
    val widthPx = cell * margins.width
    val heightPx = cell * margins.height
    val gridRight get() = originX + SIZE * cell
    val gridBottom get() = originY + SIZE * cell
    /** Touch zone of the exit target: the margin right of the grid, over the exit row (and half a cell around it). */
    fun inExitZone(point: Offset) = point.x >= gridRight && point.y in (originY + EXIT_ROW * cell - cell * .25f)..(originY + (EXIT_ROW + 1) * cell + cell * .25f)
    /** Exit gap (right edge, target row), slightly narrower than the cell. */
    val exitTop get() = originY + EXIT_ROW * cell + 6 * u
    val exitBottom get() = originY + (EXIT_ROW + 1) * cell - 6 * u
    /** Scale from the 72 px reference cell. */
    val u = cell / 72f

    fun cellRect(row: Int, col: Int) = Rect(originX + col * cell, originY + row * cell, originX + (col + 1) * cell, originY + (row + 1) * cell)

    fun pieceRect(p: Piece, inset: Float): Rect {
        val w = (if (p.horizontal) p.length else 1) * cell
        val h = (if (p.horizontal) 1 else p.length) * cell
        val x = originX + p.col * cell
        val y = originY + p.row * cell
        return Rect(x + inset, y + inset, x + w - inset, y + h - inset)
    }

    fun centre(row: Int, col: Int) = Offset(originX + (col + 0.5f) * cell, originY + (row + 0.5f) * cell)

    /** Cell under a touch point, or null outside the grid. */
    fun cellAt(point: Offset): Pair<Int, Int>? {
        val col = ((point.x - originX) / cell).toInt()
        val row = ((point.y - originY) / cell).toInt()
        if (point.x < originX || point.y < originY || row !in 0 until SIZE || col !in 0 until SIZE) return null
        return row to col
    }
}

/** Draws a complete board (frame, empty cells, pieces, rings) on a white canvas. Implementations are data classes,
 *  so equal painters share the cached bitmap. */
interface BoardPainter {
    /** Space around the grid for the frame, in cells. */
    val margins: Margins get() = Margins.even(0.3f)
    fun paint(canvas: Canvas, board: Board, g: BoardGeometry, overlay: BoardOverlay)
}

/** What the board shows besides the position itself. */
data class BoardOverlay(
    val selected: Int = -1,
    /** Shift shown for the piece being dragged (whole cells only: the board redraws once per cell). */
    val dragPiece: Int = -1,
    val dragDelta: Int = 0,
    val showReachable: Boolean = false,
    /** Tutorial only: an arrow along the axis of this piece over its free range, and emphasised empty cells. */
    val hintPieces: Set<Int> = emptySet(),
    val marks: Set<Pair<Int, Int>> = emptySet(),
)

/** Reachable cells to mark with rings (tap control), empty when nothing is selected. */
internal fun BoardOverlay.rings(board: Board): Set<Pair<Int, Int>> =
    if (showReachable && selected >= 0 && dragPiece < 0) board.reachableCells(selected).map { (r, c, _) -> r to c }.toSet() else emptySet()
