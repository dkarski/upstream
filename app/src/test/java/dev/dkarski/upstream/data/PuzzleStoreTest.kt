package dev.dkarski.upstream.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class PuzzleStoreTest {
    @get:Rule val tmp = TemporaryFolder()

    private val b1 = "o".repeat(36)
    private val b2 = "A".repeat(2) + "o".repeat(34)

    private fun store(dir: File = File(tmp.root, "p")) = PuzzleStore(dir, async = false)

    @Test fun `empty store loads nothing`() {
        val s = store().load(10)
        assertTrue(s.records.isEmpty()); assertNull(s.lastOpened); assertTrue(s.recovered.isEmpty())
    }

    @Test fun `a record and the last opened puzzle survive a restart`() {
        val dir = File(tmp.root, "p")
        store(dir).apply { saveRecord(3, PuzzleRecord(listOf(b1, b2), true)); saveLastOpened(3) }
        val s = store(dir).load(10)
        assertEquals(PuzzleRecord(listOf(b1, b2), true), s.records[3])
        assertEquals(3, s.lastOpened)
    }

    @Test fun `puzzles are independent files`() {
        val dir = File(tmp.root, "p")
        store(dir).apply { saveRecord(1, PuzzleRecord(listOf(b1))); saveRecord(2, PuzzleRecord(listOf(b2), true)) }
        File(dir, "puzzle-1.txt").writeText("garbage")
        val s = store(dir).load(10)
        assertNull(s.records[1])                       // damaged, no backup: only this puzzle is lost
        assertEquals(PuzzleRecord(listOf(b2), true), s.records[2])
        assertTrue(s.recovered.contains("puzzle 1 lost"))
    }

    @Test fun `a damaged file is restored from the last good backup`() {
        val dir = File(tmp.root, "p")
        store(dir).apply { saveRecord(1, PuzzleRecord(listOf(b1))); saveRecord(1, PuzzleRecord(listOf(b1, b2))) }
        File(dir, "puzzle-1.txt").writeText("UPSTREAM-PUZZLE 1\nid 1\nsolved 0\nhistory zzz\ncrc 0\n")
        val s = store(dir).load(10)
        assertEquals(PuzzleRecord(listOf(b1)), s.records[1]) // the state before the last move, not a restart
        assertTrue(s.recovered.contains("puzzle 1 from backup"))
    }

    @Test fun `a truncated write is detected by the checksum`() {
        val dir = File(tmp.root, "p")
        store(dir).saveRecord(1, PuzzleRecord(listOf(b1, b2)))
        val f = File(dir, "puzzle-1.txt")
        f.writeText(f.readText().dropLast(20))
        assertNull(store(dir).load(10).records[1])
    }

    @Test fun `a crash between rename steps leaves the backup readable`() {
        val dir = File(tmp.root, "p")
        store(dir).apply { saveRecord(1, PuzzleRecord(listOf(b1))); saveRecord(1, PuzzleRecord(listOf(b1, b2))) }
        // Simulate: main moved to .bak, new file not yet in place.
        File(dir, "puzzle-1.txt").delete()
        assertEquals(PuzzleRecord(listOf(b1)), store(dir).load(10).records[1])
    }

    @Test fun `a damaged file never replaces a good backup`() {
        val dir = File(tmp.root, "p")
        val s = store(dir)
        s.saveRecord(1, PuzzleRecord(listOf(b1)))
        s.saveRecord(1, PuzzleRecord(listOf(b1, b2)))  // good: main = 2 moves, bak = 1 move
        File(dir, "puzzle-1.txt").writeText("damaged")
        s.saveRecord(1, PuzzleRecord(emptyList(), true)) // writing over a damaged main
        assertEquals(PuzzleRecord(emptyList(), true), store(dir).load(10).records[1])
        assertEquals(PuzzleRecord(listOf(b1)), PuzzleStore.decodeRecord(File(dir, "puzzle-1.txt.bak").readText(), 1))
    }

    @Test fun `a lost index falls back to the most recent puzzle and keeps solved marks`() {
        val dir = File(tmp.root, "p")
        store(dir).apply {
            saveRecord(4, PuzzleRecord(listOf(b1), true)); saveLastOpened(4)
        }
        File(dir, "index.txt").delete(); File(dir, "index.txt.bak").delete()
        val s = store(dir).load(10)
        assertEquals(4, s.lastOpened)
        assertTrue(s.records.getValue(4).solvedBefore)
    }

    @Test fun `an id outside the puzzle range is ignored`() {
        val dir = File(tmp.root, "p")
        store(dir).saveLastOpened(99)
        assertNull(store(dir).load(10).lastOpened)
    }

    @Test fun `a file for another puzzle is not accepted`() {
        val dir = File(tmp.root, "p")
        store(dir).saveRecord(1, PuzzleRecord(listOf(b1)))
        File(dir, "puzzle-1.txt").copyTo(File(dir, "puzzle-2.txt"))
        assertFalse(store(dir).load(10).records.containsKey(2))
    }

    @Test fun `async writes are on disk after flush and the newest state wins`() {
        val dir = File(tmp.root, "p")
        val s = PuzzleStore(dir, async = true)
        repeat(50) { i -> s.saveRecord(7, PuzzleRecord(List(i % 5) { b1 })) }
        s.saveRecord(7, PuzzleRecord(listOf(b1, b2), true))
        s.flush()
        assertEquals(PuzzleRecord(listOf(b1, b2), true), store(dir).load(10).records[7])
    }
}
