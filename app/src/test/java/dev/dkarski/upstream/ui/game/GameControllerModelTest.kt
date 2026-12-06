package dev.dkarski.upstream.ui.game

import dev.dkarski.upstream.data.PuzzleStore
import dev.dkarski.upstream.game.Board
import dev.dkarski.upstream.game.Catalog
import dev.dkarski.upstream.game.Levels
import dev.dkarski.upstream.game.Solver
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.random.Random

/**
 * Model-based test of the "put aside and come back" rules (UX-02 ... UX-26): long seeded random sequences of moves,
 * undo, restart, opening, next and "close and reopen the app" are applied to [GameController] and to a small
 * independent reference model; every step compares the two for ALL puzzles. This replaces re-checking combinations of
 * states one by one on the device. The model is deliberately written from the rules, not from the code.
 */
class GameControllerModelTest {
    @get:Rule val tmp = TemporaryFolder()

    private val levels = Levels.parse(File("src/main/assets/levels.txt").readText())
    private val catalog = Catalog.parse(File("src/main/assets/places.txt").readText(), levels.size)

    /** What the rules say is kept per puzzle: the history of the current attempt and the "solved before" mark. */
    private class Model(var history: List<String> = emptyList(), var solvedBefore: Boolean = false)

    private class World(val levels: List<dev.dkarski.upstream.game.Level>, val catalog: Catalog) {
        val records = HashMap<Int, Model>()
        var current = catalog.first
        fun rec(id: Int) = records.getOrPut(id) { Model() }
        fun board(id: Int): Board = records[id]?.history?.lastOrNull()?.let(Board::parse) ?: levels[id].start
        fun isSolvedState(id: Int) = board(id).isSolved
    }

    private fun run(seed: Int, steps: Int) {
        val dir = File(tmp.root, "run-$seed")
        fun open() = GameController(levels, catalog, PuzzleStore(File(dir, "puzzles"), async = false))
        var game = open()
        val world = World(levels, catalog)
        val random = Random(seed)
        // Few puzzles are visited often, so that attempts, solved marks and re-solving actually happen.
        val pool = (listOf(catalog.first, catalog.last) + List(6) { random.nextInt(levels.size) }).distinct()

        repeat(steps) { step ->
            val what: String
            when (val op = random.nextInt(100)) {
                in 0..34 -> { // a legal move of a random piece, not necessarily useful
                    val b = game.board
                    val movable = b.pieces.indices.filter { !b.pieces[it].isWall && b.moveRange(it) != 0..0 }
                    val piece = movable[random.nextInt(movable.size)]
                    val range = b.moveRange(piece)
                    val delta = (range.first..range.last).filter { it != 0 }.random(random)
                    what = "move $piece $delta"
                    game.move(piece, delta)
                    val id = world.current
                    if (!world.isSolvedState(id)) {
                        val next = world.board(id).move(piece, delta)
                        world.rec(id).history += next.encode()
                        if (next.isSolved) world.rec(id).solvedBefore = true
                    }
                }
                in 35..49 -> { // a step along the optimal solution, so that solving happens often
                    val first = Solver.solve(game.board)?.firstOrNull()
                    what = "solve-step $first"
                    if (first != null) {
                        game.move(first.piece, first.delta)
                        val id = world.current
                        val next = world.board(id).move(first.piece, first.delta)
                        world.rec(id).history += next.encode()
                        if (next.isSolved) world.rec(id).solvedBefore = true
                    }
                }
                in 50..59 -> { what = "undo"; game.undo(); world.rec(world.current).let { if (it.history.isNotEmpty()) it.history = it.history.dropLast(1) } }
                in 60..64 -> { what = "restart"; game.restart(); world.rec(world.current).history = emptyList() }
                in 65..84 -> {
                    val id = pool[random.nextInt(pool.size)]
                    what = "open $id"
                    game.open(id)
                    if (id != world.current) {
                        if (world.records[id]?.history?.isNotEmpty() == true && world.isSolvedState(id)) world.rec(id).history = emptyList()
                        world.current = id
                    }
                }
                in 85..92 -> {
                    what = "next"
                    game.next()
                    catalog.next(world.current)?.let { id ->
                        if (world.records[id]?.history?.isNotEmpty() == true && world.isSolvedState(id)) world.rec(id).history = emptyList()
                        world.current = id
                    }
                }
                else -> { what = "close and reopen the app ($op)"; game.flush(); game = open() }
            }
            check(seed, step, what, game, world)
        }
    }

    private fun check(seed: Int, step: Int, what: String, game: GameController, world: World) {
        val at = "seed $seed, step $step ($what)"
        assertEquals("$at: open puzzle", world.current, game.currentId)
        assertEquals("$at: board", world.board(world.current), game.board)
        assertEquals("$at: solved", world.board(world.current).isSolved, game.isSolved)
        assertEquals("$at: Undo/Restart active exactly with a history", world.rec(world.current).history.isNotEmpty(), game.hasHistory)
        for (id in levels.indices) {
            val m = world.records[id]
            val solvedBefore = m?.solvedBefore == true
            val attempt = m != null && m.history.isNotEmpty() && !world.isSolvedState(id)
            assertEquals("$at: solved mark of $id", solvedBefore, game.wasSolved(id))
            assertEquals("$at: started attempt of $id", attempt, game.hasAttempt(id))
        }
        // Invariants stated by the requirements, independent of the model.
        if (game.isSolved) assertEquals("$at: a solved puzzle was solved before", true, game.wasSolved(game.currentId))
        assertEquals("$at: never both 'attempt' and 'solved state'", false, game.hasAttempt(game.currentId) && game.isSolved)
    }

    @Test fun `random sequences of play, switching and reopening agree with the rules`() {
        (1..8).forEach { run(seed = it, steps = 300) }
    }

    @Test fun `the same state is restored after reopening at every step of a full playthrough of two puzzles`() {
        val dir = File(tmp.root, "playthrough")
        fun open() = GameController(levels, catalog, PuzzleStore(File(dir, "puzzles"), async = false))
        var game = open()
        repeat(2) {
            val solution = Solver.solve(game.board)!!
            solution.forEach { m ->
                game.move(m.piece, m.delta)
                val before = Triple(game.currentId, game.board, game.hasHistory)
                game = open()
                assertEquals(before, Triple(game.currentId, game.board, game.hasHistory))
            }
            assertEquals(true, game.isSolved)
            if (!game.isLast) { game.next(); game = open() }
        }
    }
}
