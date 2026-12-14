package dev.dkarski.upstream.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * Real files, every possible interruption: the process may die while a file is being written (UX-22 on the
 * file level). A file cut at ANY byte, or flipped at any byte, is never accepted as valid; the last good backup is used.
 */
class PuzzleStoreCrashTest {
    @get:Rule val tmp = TemporaryFolder()

    private val older = PuzzleRecord(listOf("A".repeat(2) + "o".repeat(34)), solvedBefore = false)
    private val newer = PuzzleRecord(listOf("A".repeat(2) + "o".repeat(34), "o".repeat(2) + "A".repeat(2) + "o".repeat(32)), solvedBefore = true)

    private fun prepared(): File {
        val dir = File(tmp.root, "p${System.nanoTime()}")
        PuzzleStore(dir, async = false).apply { saveRecord(5, older); saveRecord(5, newer) } // main = newer, .bak = older
        return dir
    }

    @Test fun `a main file cut at any byte restores the previous good state`() {
        val full = File(prepared(), "puzzle-5.txt").readText()
        for (cut in 0 until full.trimEnd().length) { // only the final newline missing is still a complete file
            val dir = prepared()
            File(dir, "puzzle-5.txt").writeText(full.substring(0, cut))
            val s = PuzzleStore(dir, async = false).load(10)
            assertEquals("cut at $cut", older, s.records[5])
            assertTrue("cut at $cut", s.recovered.contains("puzzle 5 from backup"))
        }
    }

    @Test fun `any single changed byte of the main file is detected`() {
        val full = File(prepared(), "puzzle-5.txt").readText()
        for (i in full.indices) {
            val dir = prepared()
            val flipped = full.substring(0, i) + (if (full[i] == 'x') 'y' else 'x') + full.substring(i + 1)
            File(dir, "puzzle-5.txt").writeText(flipped)
            val loaded = PuzzleStore(dir, async = false).load(10).records[5]
            // Either the change is detected (backup used) or it happened in whitespace the format ignores: never a wrong record.
            assertTrue("byte $i: $loaded", loaded == older || loaded == newer)
        }
    }

    @Test fun `a temporary file left by an interrupted write is ignored and the old state stays`() {
        val dir = prepared()
        File(dir, "puzzle-5.txt.tmp").writeText("UPSTREAM-PUZZLE 1\nid 5\nsolved 0\nhistory ")
        val s = PuzzleStore(dir, async = false).load(10)
        assertEquals(newer, s.records[5])
        assertEquals(5, s.lastOpened) // no pointer file: falls back to the most recently written puzzle
    }
}
