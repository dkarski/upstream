package dev.dkarski.upstream.ui.game

import dev.dkarski.upstream.data.PuzzleStore
import dev.dkarski.upstream.game.Catalog
import dev.dkarski.upstream.game.Levels
import dev.dkarski.upstream.game.Solver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Acceptance scenarios of the "put aside and come back" model (UX-03 ... UX-18 and the re-solving cases). */
class GameControllerTest {
    @get:Rule val tmp = TemporaryFolder()

    private val levels = Levels.parse(File("src/main/assets/levels.txt").readText())
    private val catalog = Catalog.parse(File("src/main/assets/places.txt").readText(), levels.size)

    private fun game() = GameController(levels, catalog, PuzzleStore(File(tmp.root, "puzzles"), async = false))

    private fun GameController.solve() {
        Solver.solve(board)!!.forEach { move(it.piece, it.delta) }
    }

    /** One legal one-cell move that does not solve the puzzle (all used levels need at least four moves); returns piece and delta. */
    private fun GameController.wiggle(): Pair<Int, Int> {
        val b = board
        val piece = b.pieces.indices.first { !b.pieces[it].isWall && b.moveRange(it) != 0..0 }
        val delta = if (b.moveRange(piece).last > 0) 1 else -1
        move(piece, delta)
        return piece to delta
    }

    @Test fun `a new game opens the first puzzle with undo and restart inactive`() {
        val g = game()
        assertEquals(catalog.first, g.currentId)
        assertFalse(g.hasHistory); assertFalse(g.isSolved)
    }

    @Test fun `a move activates undo and restart, undo returns to an inactive state (UX-03)`() {
        val g = game()
        val start = g.board
        g.wiggle()
        assertTrue(g.hasHistory); assertNotEquals(start, g.board)
        g.undo()
        assertEquals(start, g.board); assertFalse(g.hasHistory)
    }

    @Test fun `a drag released after the board changed under it is ignored`() {
        val g = game()
        val start = g.board
        val (piece, delta) = g.wiggle()
        val after = g.board
        g.move(piece, delta + delta * 10) // no such move on this board
        g.move(start.pieces.size, 1) // no such piece
        assertEquals(after, g.board); assertEquals(1, g.record.history.size)
    }

    @Test fun `restoring the starting layout by moves keeps the history, so the actions stay active`() {
        val g = game()
        val start = g.board
        val (piece, delta) = g.wiggle()
        g.move(piece, -delta)
        assertEquals(start, g.board)
        assertTrue(g.hasHistory); assertTrue(g.hasAttempt(g.currentId))
    }

    @Test fun `restart restores the layout, clears the history and removes the started mark (UX-04)`() {
        val g = game()
        val start = g.board
        g.wiggle()
        g.restart()
        assertEquals(start, g.board); assertFalse(g.hasHistory); assertFalse(g.hasAttempt(g.currentId))
    }

    @Test fun `switching puzzles keeps layout and history of both, exactly (UX-05, UX-06)`() {
        val g = game()
        g.wiggle(); val a = g.board; val aHistory = g.record.history
        g.open(5); g.wiggle(); g.wiggle(); val b = g.board
        g.open(0)
        assertEquals(a, g.board); assertEquals(aHistory, g.record.history)
        g.open(5)
        assertEquals(b, g.board); assertEquals(2, g.record.history.size)
        assertTrue(g.hasAttempt(0)); assertTrue(g.hasAttempt(5))
    }

    @Test fun `closing and reopening the app restores the open puzzle and all others (UX-02, UX-07)`() {
        val g = game()
        g.wiggle(); g.open(7); g.wiggle(); val board7 = g.board
        val again = game()
        assertEquals(7, again.currentId); assertEquals(board7, again.board)
        again.open(0)
        assertTrue(again.hasAttempt(0)); assertTrue(again.record.history.size == 1)
    }

    @Test fun `solving leaves the solved board, marks it solved and offers the next puzzle (UX-11, UX-13)`() {
        val g = game()
        g.solve()
        assertTrue(g.isSolved); assertTrue(g.wasSolved(0)); assertFalse(g.hasAttempt(0)); assertFalse(g.isLast)
        g.next()
        assertEquals(1, g.currentId); assertFalse(g.isSolved)
    }

    @Test fun `closing on a solved puzzle opens the same solved board again (UX-12)`() {
        val g = game()
        g.solve()
        val again = game()
        assertEquals(0, again.currentId); assertTrue(again.isSolved)
    }

    @Test fun `next goes straight to the first puzzle of the next place (UX-14)`() {
        val g = game()
        g.open(23); g.solve(); g.next()
        assertEquals(24, g.currentId); assertEquals(1, g.number); assertEquals(1, g.placeIndex)
    }

    @Test fun `choosing a solved puzzle starts a new attempt and keeps the solved mark (UX-15)`() {
        val g = game()
        g.solve(); g.open(3); g.open(0)
        assertFalse(g.isSolved); assertFalse(g.hasHistory); assertTrue(g.wasSolved(0))
    }

    @Test fun `a started new attempt of a solved puzzle is resumed, with both marks (UX-17)`() {
        val g = game()
        g.solve(); g.open(3); g.open(0)
        g.wiggle(); val board = g.board
        g.open(3); g.open(0)
        assertEquals(board, g.board); assertTrue(g.hasAttempt(0)); assertTrue(g.wasSolved(0))
    }

    @Test fun `restart of a solved puzzle keeps the solved mark (UX-16)`() {
        val g = game()
        g.solve(); g.restart()
        assertFalse(g.hasAttempt(0)); assertTrue(g.wasSolved(0)); assertFalse(g.isSolved)
        assertTrue(game().wasSolved(0))
    }

    @Test fun `undo on the solved board makes a resumable attempt that is also marked solved`() {
        val g = game()
        g.solve(); g.undo()
        assertTrue(g.hasAttempt(0)); assertTrue(g.wasSolved(0)); assertFalse(g.isSolved)
    }

    @Test fun `selecting the open solved puzzle does not erase it`() {
        val g = game()
        g.solve(); g.open(0)
        assertTrue(g.isSolved)
    }

    @Test fun `solving the last puzzle ends calmly, with no next and no wrap-around (UX-18)`() {
        val g = game()
        g.open(119); g.solve()
        assertTrue(g.isSolved); assertTrue(g.isLast)
        g.next()
        assertEquals(119, g.currentId)
    }

    @Test fun `a damaged file loses only its own puzzle`() {
        val g = game()
        g.wiggle(); g.open(2); g.wiggle(); g.open(0)
        File(tmp.root, "puzzles/puzzle-2.txt").writeText("x"); File(tmp.root, "puzzles/puzzle-2.txt.bak").delete()
        val again = game()
        assertTrue(again.hasAttempt(0)); assertFalse(again.hasAttempt(2))
        assertTrue(again.recovered.isNotEmpty())
    }
}
