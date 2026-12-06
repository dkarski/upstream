package dev.dkarski.upstream.data

import dev.dkarski.upstream.game.Board
import dev.dkarski.upstream.game.Catalog
import dev.dkarski.upstream.game.Levels
import dev.dkarski.upstream.game.Solver
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * Saved-game states for the on-device smoke flows (`scripts/fixtures/<name>/`), written by the REAL [PuzzleStore]
 * so that no copy of the file format or checksum exists anywhere else. Test code only: nothing here is in the app.
 *
 * The test fails when a committed fixture differs from what the store writes now (format change or level change).
 * Regenerate with `UPSTREAM_FIXTURES=update ./gradlew :app:testDebugUnitTest --tests '*E2eFixturesTest'`.
 */
class E2eFixturesTest {
    @get:Rule val tmp = TemporaryFolder()

    private val levels = Levels.parse(File("src/main/assets/levels.txt").readText())
    private val catalog = Catalog.parse(File("src/main/assets/places.txt").readText(), levels.size)
    private val root = File("../scripts/fixtures")

    /** The board after the first [moves] optimal moves of [id]; [moves] = null: all of them (solved). */
    private fun history(id: Int, moves: Int?): List<String> {
        var board: Board = levels[id].start
        val solution = Solver.solve(board)!!
        return solution.take(moves ?: solution.size).map { m -> board = board.move(m.piece, m.delta); board.encode() }
    }

    private fun lastMoveOff(id: Int) = Solver.solve(levels[id].start)!!.size - 1

    private fun fixtures(): Map<String, Pair<Map<Int, PuzzleRecord>, Int>> {
        val last = catalog.last
        return mapOf(
            // Puzzles 1 and 2 of the first place each have one move made; puzzle 1 is open (UX-05, 06, 08, 09, 10).
            "two-started" to (mapOf(0 to PuzzleRecord(history(0, 1)), 1 to PuzzleRecord(history(1, 1))) to 0),
            // Puzzle 1 solved, still open (UX-11, 12, 13, 15).
            "solved-open" to (mapOf(0 to PuzzleRecord(history(0, null), solvedBefore = true)) to 0),
            // Puzzle 1 one move short of the solution (one real gesture finishes it).
            "one-move-left" to (mapOf(0 to PuzzleRecord(history(0, lastMoveOff(0)))) to 0),
            // Puzzle 24 of place 2 (id 47) one move short; its successor is in another place (UX-14).
            "place-end-one-move-left" to (mapOf(47 to PuzzleRecord(history(47, lastMoveOff(47)))) to 47),
            // The very last puzzle one move short (UX-18).
            "last-one-move-left" to (mapOf(last to PuzzleRecord(history(last, lastMoveOff(last)))) to last),
            // Puzzle 1 solved before and a new attempt kept; puzzle 2 open and started (UX-17, 24, 25).
            "solved-and-retry" to (mapOf(0 to PuzzleRecord(history(0, 1), solvedBefore = true), 1 to PuzzleRecord(history(1, 1))) to 1),
        )
    }

    private fun write(name: String, records: Map<Int, PuzzleRecord>, lastOpened: Int, into: File) {
        val dir = File(into, name).also { it.deleteRecursively() }
        PuzzleStore(dir, async = false).apply { records.forEach { (id, r) -> saveRecord(id, r) }; saveLastOpened(lastOpened) }
        // a backup of a first write does not exist; keep fixtures to the files the app needs
        dir.listFiles()!!.filter { it.name.endsWith(".bak") || it.name.endsWith(".tmp") }.forEach { it.delete() }
    }

    private fun snapshot(dir: File) = dir.walkTopDown().filter { it.isFile }.associate { it.relativeTo(dir).path to it.readText() }

    @Test fun `the committed on-device fixtures match what the store writes`() {
        val update = System.getenv("UPSTREAM_FIXTURES") == "update"
        for ((name, spec) in fixtures()) {
            val (records, last) = spec
            val fresh = File(tmp.root, "fresh").also { it.mkdirs() }
            write(name, records, last, fresh)
            if (update) { write(name, records, last, root.also { it.mkdirs() }); continue }
            assertEquals("fixture $name is out of date (regenerate, see the class comment)", snapshot(File(fresh, name)), snapshot(File(root, name)))
        }
    }
}
