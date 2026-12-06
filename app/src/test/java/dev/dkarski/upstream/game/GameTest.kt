package dev.dkarski.upstream.game

import dev.dkarski.upstream.ui.game.handleTap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class GameTest {
    // A 42-move board (PoC chapter IV, level 15) used for the mechanic tests.
    private val showcase = "GBBBCCGHoooKGHAAoKDDDJoKooIJEEFFIooo"

    private fun Board.index(id: Char) = pieces.indexOfFirst { it.id == id }

    @Test
    fun parsesPiecesLengthAndOrientation() {
        val b = Board.parse(showcase)
        assertEquals(11, b.pieces.size)
        assertEquals(b.encode(), showcase)
        val g = b.pieces[b.index('G')]
        assertEquals(Piece('G', 0, 0, 3, false), g)
        assertEquals(Piece('A', 2, 2, 2, true), b.pieces[b.targetIndex])
    }

    @Test
    fun moveRangeStopsAtPiecesAndEdges() {
        val b = Board.parse(showcase)
        assertEquals(0..1, b.moveRange(b.index('J'))) // row 5 below is free, A above blocks
        assertEquals(0..1, b.moveRange(b.index('A'))) // one free cell to the right, H on the left
        assertEquals(0..0, b.moveRange(b.index('K')))
        assertEquals(0..0, b.moveRange(b.index('E'))) // J on the left, the edge on the right
    }

    @Test
    fun blockedMoveIsRejected() {
        val b = Board.parse(showcase)
        assertThrows(IllegalArgumentException::class.java) { b.move(b.index('K'), 1) }
    }

    @Test
    fun targetLeavesThroughTheExit() {
        val b = Board.parse("oooooooooooo" + "ooooAA" + "oooooooooooooooooo")
        assertTrue(b.isSolved)
        val c = Board.parse("oooooooooooo" + "AAoooo" + "oooooooooooooooooo")
        assertFalse(c.isSolved)
        assertTrue(c.move(c.targetIndex, 4).isSolved)
    }

    @Test
    fun wallsAreFixed() {
        val b = Board.parse("xooooo" + "oooooo" + "AAoooo" + "oooooo" + "oooooo" + "ooooox")
        val wall = b.pieces.indexOfFirst { it.isWall }
        assertEquals(0..0, b.moveRange(wall))
    }

    @Test
    fun tapSelectsThenMovesToARing() {
        var b = Board.parse(showcase)
        var selected = -1
        val j = b.index('J')
        handleTap(b, 3 to 3, j, selected, { selected = it }, { p, d -> b = b.move(p, d) })
        assertEquals(j, selected)
        handleTap(b, 5 to 3, -1, selected, { selected = it }, { p, d -> b = b.move(p, d) })
        assertEquals(-1, selected)
        assertEquals(Piece('J', 4, 3, 2, false), b.pieces[j])
    }

    @Test
    fun everyShippedLevelHasTheDatabaseOptimum() {
        val levels = Levels.parse(File("src/main/assets/levels.txt").readText())
        assertEquals(120, levels.size)
        assertEquals((0 until 120).toList(), levels.map { it.id })
        levels.forEach { level ->
            val solution = Solver.solve(level.start)
            assertNotNull("level ${level.id} unsolvable", solution)
            assertEquals("level ${level.id} ${level.board}", level.minMoves, solution!!.size)
            // Replaying the solution reaches the exit.
            assertTrue(solution.fold(level.start) { b, m -> b.move(m.piece, m.delta) }.isSolved)
        }
    }
}
