package dev.dkarski.upstream.ui.game

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BlendMode
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.nativeCanvas
import dev.dkarski.upstream.game.Board
import dev.dkarski.upstream.game.SIZE
import dev.dkarski.upstream.game.Species
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The final Upstream illustration family (fish-contours-v03, plants v02 + v03 corrections, hero "certa"), drawn as
 * literal 1-bit PNGs, one pair (normal, selected) per species at the 70.2 px cell of the 480 px board.
 */
class IllustrationAtlas(private val assets: AssetManager) {
    private val cache = HashMap<String, Bitmap>()

    fun image(species: String, selected: Boolean): Bitmap {
        val state = if (selected && species != Species.HERO) "selected" else "normal"
        return cache.getOrPut("$species/$state") {
            assets.open("chapter-family/$species/bold-$state.png").use {
                requireNotNull(BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inScaled = false }))
            }.apply { density = Bitmap.DENSITY_NONE }
        }
    }
}

/**
 * How the water is framed (UX iterations 1 and 2; variants in research/ux-iteration-2). All share one margin set, so
 * the board is the same size and the side margins are symmetric in every variant.
 */
enum class FrameStyle(val margins: Margins = Margins(.3f, .38f, .54f, .38f)) {
    /** Fine closed frame of one thickness; the gap in the right edge and the arrow alone show the exit (owner's choice, iteration 3). */
    Plain,
}

/**
 * A painter for one place: [species] decides which picture each piece gets. A solved hero is drawn leaving through
 * the exit. Equal painters share the cached board.
 */
internal data class UpstreamPainter(
    val atlas: IllustrationAtlas,
    val species: Species,
    val frame: FrameStyle = FrameStyle.Plain,
    /** Tutorial boards are cropped tighter than the game board; null = the frame's own margins. */
    val tight: Margins? = null,
) : BoardPainter {
    override val margins get() = tight ?: frame.margins

    override fun paint(canvas: Canvas, board: Board, g: BoardGeometry, overlay: BoardOverlay) {
        val c = canvas.nativeCanvas
        val ink = Paint().apply {
            color = Color.BLACK; isAntiAlias = false; isDither = false; isFilterBitmap = false
            strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        }
        val hero = board.pieces[board.targetIndex]
        val heroIndex = board.targetIndex
        val draggedHero = overlay.dragPiece == heroIndex && hero.col + overlay.dragDelta + hero.length == SIZE
        val solvedOut = board.isSolved || draggedHero
        // The exit as a second way to finish: with the hero selected and the way clear, the last ring inside the board stays
        // and a ring outside the frame replaces the arrow; both complete the same move.
        val exitReady = !board.isSolved && overlay.showReachable && overlay.selected == heroIndex && overlay.dragPiece < 0 &&
            (SIZE - hero.length - hero.col) in board.moveRange(heroIndex)
        drawFrame(c, ink, g, solvedOut, exitReady)

        val shown = board.pieces.mapIndexed { index, piece -> if (index == overlay.dragPiece) piece.shifted(overlay.dragDelta) else piece }
        // A hero that has swum out leaves its cells: the grid dots are drawn there too, also behind its visible tail.
        val occupied = Board(if (solvedOut) shown.filterNot { it.isTarget } else shown)
        val rings = overlay.rings(board)
        for (row in 0..5) for (col in 0..5) if (!occupied.isOccupied(row, col) && (row to col) !in rings && (row to col) !in overlay.marks) {
            val p = g.centre(row, col)
            c.drawCircle(p.x.roundToInt().toFloat(), p.y.roundToInt().toFloat(), 2f, ink)
        }
        ink.style = Paint.Style.FILL
        for ((row, col) in overlay.marks) {
            val p = g.centre(row, col)
            c.drawCircle(p.x.roundToInt().toFloat(), p.y.roundToInt().toFloat(), 6f, ink)
        }
        // White sprite paper must not erase the frame's stone tips at the grid edge.
        val bitmapInk = Paint().apply { isAntiAlias = false; isDither = false; isFilterBitmap = false; blendMode = BlendMode.DARKEN }
        shown.forEachIndexed { index, piece ->
            val rect = g.pieceRect(piece, 0f)
            // Leaving is the last move itself: the hero is shown leaving, only its tail is left in the picture.
            val out = if (solvedOut && piece.isTarget) ((piece.length - .8f) * g.cell).roundToInt() else 0
            val x = rect.left.roundToInt().toFloat() + out; val y = rect.top.roundToInt().toFloat()
            val selected = index == overlay.selected || index == overlay.dragPiece
            if (piece.isWall) {
                // The shipped puzzles have no walls; a fixed stone keeps the board valid if one is ever added.
                ink.style = Paint.Style.FILL
                c.drawOval(RectF(x + 12 * g.u, y + 12 * g.u, x + rect.width - 12 * g.u, y + rect.height - 12 * g.u), ink)
                return@forEachIndexed
            }
            val name = if (piece.isTarget) Species.HERO else species.forPiece(piece.length, piece.horizontal)
            val image = atlas.image(name, selected)
            // Pixel-exact at the reference cell size; scaled only on other screen sizes.
            if (abs(g.cell - 480f / 6.84f) < .01f) c.drawBitmap(image, x, y, bitmapInk)
            else c.drawBitmap(image, null, RectF(x, y, x + rect.width, y + rect.height), bitmapInk)
            if (selected) {
                ink.style = Paint.Style.STROKE; ink.strokeWidth = 3f
                for ((cx, sx) in listOf(x + 3 to 1, x + rect.width - 3 to -1)) {
                    for ((cy, sy) in listOf(y + 3 to 1, y + rect.height - 3 to -1)) {
                        c.drawPath(Path().apply { moveTo(cx, cy + sy * 9); lineTo(cx, cy); lineTo(cx + sx * 10, cy) }, ink)
                    }
                }
                ink.style = Paint.Style.FILL
            }
        }
        ink.style = Paint.Style.STROKE; ink.strokeWidth = 3f
        for ((row, col) in rings) {
            val p = g.centre(row, col)
            c.drawCircle(p.x.roundToInt().toFloat(), p.y.roundToInt().toFloat(), (8 * g.u).roundToInt().toFloat(), ink)
        }
        for (i in overlay.hintPieces) drawAxisArrows(c, ink, board, i, g)
    }

    /** Tutorial: arrows in the free cells along the piece's line, one head per direction it can go. */
    private fun drawAxisArrows(c: android.graphics.Canvas, ink: Paint, board: Board, index: Int, g: BoardGeometry) {
        val p = board.pieces[index]
        val range = board.moveRange(index)
        // A white band under the arrow hides the board's dots there; the arrow itself is drawn thicker than the rings.
        val band = Paint(ink).apply { color = Color.WHITE; style = Paint.Style.STROKE; strokeWidth = 16 * g.u }
        ink.style = Paint.Style.STROKE; ink.strokeWidth = 5f; ink.strokeCap = Paint.Cap.ROUND
        fun arrow(from: Float, to: Float, fixed: Float) {
            val dir = if (to > from) 1 else -1
            val a = 11 * g.u
            for (paint in listOf(band, ink)) {
                if (p.horizontal) {
                    c.drawLine(from, fixed, to, fixed, paint)
                    c.drawLine(to, fixed, to - dir * a, fixed - a, paint); c.drawLine(to, fixed, to - dir * a, fixed + a, paint)
                } else {
                    c.drawLine(fixed, from, fixed, to, paint)
                    c.drawLine(fixed, to, fixed - a, to - dir * a, paint); c.drawLine(fixed, to, fixed + a, to - dir * a, paint)
                }
            }
        }
        val rect = g.pieceRect(p, 0f)
        val mid = g.centre(p.row, p.col).let { if (p.horizontal) rect.center.y else rect.center.x }
        if (range.first < 0) {
            val start = if (p.horizontal) rect.left else rect.top
            arrow(start - 4 * g.u, start + range.first * g.cell + 14 * g.u, mid)
        }
        if (range.last > 0) {
            val end = if (p.horizontal) rect.right else rect.bottom
            arrow(end + 4 * g.u, end + range.last * g.cell - 14 * g.u, mid)
        }
        ink.strokeCap = Paint.Cap.BUTT
    }

    private fun drawFrame(c: android.graphics.Canvas, ink: Paint, g: BoardGeometry, solvedOut: Boolean, exitReady: Boolean) {
        val stoneAt = listOf(.6f, 4.9f)
        val white = Paint(ink).apply { color = Color.WHITE; style = Paint.Style.FILL }
        fun stones(b: Float) {
            for (f in stoneAt) {
                val x = (g.originX + f * g.cell).roundToInt().toFloat()
                val stone = Path().apply { moveTo(x - 12, b); cubicTo(x - 9, b - 11, x + 10, b - 11, x + 12, b); close() }
                c.drawPath(stone, white); c.drawPath(stone, ink)
            }
        }
        fun chevron(x: Float, y: Float) {
            ink.style = Paint.Style.STROKE; ink.strokeWidth = 3f
            c.drawPath(Path().apply { moveTo(x, y - 9 * g.u); lineTo(x + 9 * g.u, y); lineTo(x, y + 9 * g.u) }, ink)
        }
        val l = (g.originX - 7 * g.u).roundToInt().toFloat()
        val t = (g.originY - 8 * g.u).roundToInt().toFloat()
        val r = (g.gridRight + 7 * g.u).roundToInt().toFloat()
        val b = (g.gridBottom + 6 * g.u).roundToInt().toFloat()
        val gapTop = g.exitTop.roundToInt().toFloat()
        val gapBottom = g.exitBottom.roundToInt().toFloat()
        val midY = (gapTop + gapBottom) / 2
        ink.style = Paint.Style.STROKE; ink.strokeWidth = 2f
        c.drawRoundRect(RectF(l, t, r, b), 14f, 14f, ink)
        c.drawLine(r, gapTop, r, gapBottom, white.apply { style = Paint.Style.STROKE; strokeWidth = 6f; strokeCap = Paint.Cap.BUTT })
        white.style = Paint.Style.FILL
        ink.strokeWidth = 2f
        stones(b)
        val x = r + 17 * g.u
        if (exitReady) {
            // The exit target replaces the arrow and looks like the rings inside the board.
            ink.strokeWidth = 3f
            c.drawCircle(x.roundToInt().toFloat(), midY.roundToInt().toFloat(), (8 * g.u).roundToInt().toFloat(), ink)
        } else if (!solvedOut) chevron(x - 2 * g.u, midY)
        ink.style = Paint.Style.STROKE; ink.strokeWidth = 2f
    }
}
