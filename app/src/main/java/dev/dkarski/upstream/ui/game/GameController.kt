package dev.dkarski.upstream.ui.game

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.setValue
import dev.dkarski.upstream.data.PuzzleRecord
import dev.dkarski.upstream.data.PuzzleStore
import dev.dkarski.upstream.game.Board
import dev.dkarski.upstream.game.Catalog
import dev.dkarski.upstream.game.Level

/**
 * State of the game for the UI. Every puzzle keeps its own layout and move history ("put aside and come back");
 * every change is stored at once, so closing the app never loses a move and switching puzzles never loses work.
 */
class GameController(val levels: List<Level>, val catalog: Catalog, private val store: PuzzleStore) {
    private val records = mutableStateMapOf<Int, PuzzleRecord>()
    var currentId by mutableIntStateOf(catalog.first)
        private set

    /** Problems found while reading saved games (for diagnostics and tests; the UI never shows them). */
    val recovered: List<String>

    init {
        val snapshot = store.load(levels.size)
        records.putAll(snapshot.records)
        currentId = snapshot.lastOpened ?: catalog.first
        recovered = snapshot.recovered
    }

    val level: Level get() = levels[currentId]
    val record: PuzzleRecord get() = records[currentId] ?: PuzzleRecord()
    val board: Board get() = record.history.lastOrNull()?.let(Board::parse) ?: level.start
    val isSolved: Boolean get() = board.isSolved
    val isLast: Boolean get() = catalog.next(currentId) == null

    /** Undo and Restart are available exactly when there is a move history. */
    val hasHistory: Boolean get() = record.history.isNotEmpty()

    val placeIndex: Int get() = catalog.placeIndexOf(currentId)
    val number: Int get() = catalog.numberOf(currentId)

    /** The puzzle has been solved at least once (independent of the current attempt). */
    fun wasSolved(id: Int): Boolean = records[id]?.solvedBefore == true

    /** There is a started attempt that can be resumed: moves were made and the puzzle is not in its solved state. */
    fun hasAttempt(id: Int): Boolean = records[id]?.let { it.history.isNotEmpty() && !isSolvedState(it.history.last()) } == true

    fun move(piece: Int, delta: Int) {
        if (delta == 0 || board.isSolved) return
        // A drag ends with what it measured when it started: Undo or Next under a second finger can change the board meanwhile.
        if (piece !in board.pieces.indices || delta !in board.moveRange(piece)) return
        val next = board.move(piece, delta)
        update(currentId, record.copy(history = record.history + next.encode(), solvedBefore = record.solvedBefore || next.isSolved))
    }

    fun undo() {
        if (record.history.isNotEmpty()) update(currentId, record.copy(history = record.history.dropLast(1)))
    }

    /** Back to the starting layout and an empty history; the "solved before" mark stays. */
    fun restart() {
        if (record.history.isNotEmpty()) update(currentId, record.copy(history = emptyList()))
    }

    /**
     * Opens a puzzle. A started attempt is resumed exactly. A puzzle that is only finished (its saved state is the
     * solved board) starts a new attempt from the starting layout; its "solved before" mark is kept. Opening the puzzle
     * that is already open changes nothing.
     */
    fun open(id: Int) {
        if (id !in levels.indices || id == currentId) return
        val target = records[id]
        if (target != null && target.history.isNotEmpty() && isSolvedState(target.history.last())) {
            update(id, target.copy(history = emptyList()))
        }
        currentId = id
        store.saveLastOpened(id)
    }

    /** The next puzzle in the catalog order, across places; null after the last one. */
    fun next() { catalog.next(currentId)?.let(::open) }

    fun flush() = store.flush()

    private fun isSolvedState(encoded: String) = Board.parse(encoded).isSolved

    private fun update(id: Int, value: PuzzleRecord) {
        records[id] = value
        store.saveRecord(id, value)
    }
}
