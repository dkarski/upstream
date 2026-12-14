package dev.dkarski.upstream.data

import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.zip.CRC32

/**
 * What is kept for one puzzle, independent of every other one.
 * [history] holds the encoded board after each move of the current attempt (empty = the starting layout).
 * [solvedBefore] is true once the puzzle has ever been solved; restarting or retrying never clears it.
 */
data class PuzzleRecord(val history: List<String> = emptyList(), val solvedBefore: Boolean = false)

/**
 * Local, offline storage of "put aside and come back": one small file per puzzle plus a pointer to the last opened one.
 *
 * Reliability rules:
 * - A file is written to a temporary name, flushed to disk, and only then renamed over the old one. The last good file
 *   is kept as `.bak` (a corrupt file never overwrites a good backup). A crash at any moment leaves either the old or
 *   the new complete state.
 * - Every file carries a format version and a CRC32; a damaged file is ignored and its backup is used instead.
 * - Each puzzle is its own file, so damage to one never touches another. Only when both the file and its backup of
 *   a single puzzle are unreadable does that one puzzle return to its starting layout.
 * - The "solved before" flag is written into the puzzle's own file, so even a lost pointer file loses nothing.
 * - Writes run on one background thread and the newest state of a puzzle replaces older queued ones, so moving a piece
 *   never waits for the disk. [flush] waits for queued writes (called when the app leaves the screen).
 */
class PuzzleStore(private val dir: File, private val async: Boolean = true) {
    private val executor: ExecutorService? = if (async) Executors.newSingleThreadExecutor { r -> Thread(r, "puzzle-store").apply { isDaemon = true } } else null
    private val pending = LinkedHashMap<String, () -> Unit>()

    init {
        dir.mkdirs()
    }

    /** Result of reading everything at start: records by level id, and the pointer to the last opened puzzle. */
    data class Snapshot(val records: Map<Int, PuzzleRecord>, val lastOpened: Int?, val recovered: List<String>)

    fun load(levelCount: Int): Snapshot {
        val records = HashMap<Int, PuzzleRecord>()
        val recovered = ArrayList<String>()
        for (id in 0 until levelCount) {
            val main = puzzleFile(id)
            val result = readRecord(main, id)
            when (result.second) {
                Source.Missing -> Unit
                Source.Main -> records[id] = result.first!!
                Source.Backup -> { records[id] = result.first!!; recovered += "puzzle $id from backup" }
                Source.Lost -> recovered += "puzzle $id lost"
            }
        }
        val index = readIndex()
        val fallback = (0 until levelCount).filter { it in records }.maxByOrNull { lastModified(puzzleFile(it)) }
        val last = index?.takeIf { it in 0 until levelCount } ?: fallback
        return Snapshot(records, last, recovered)
    }

    fun saveRecord(id: Int, record: PuzzleRecord) = submit("p$id") { write(puzzleFile(id), encodeRecord(id, record)) }

    fun saveLastOpened(id: Int) = submit("index") { write(indexFile(), encodeIndex(id)) }

    /** Waits until queued writes are on disk. */
    fun flush() {
        val e = executor ?: return
        runCatching { e.submit {}.get(3, TimeUnit.SECONDS) }
    }

    private fun submit(key: String, job: () -> Unit) {
        val e = executor
        if (e == null) { job(); return }
        synchronized(pending) { pending[key] = job }
        e.execute {
            val next = synchronized(pending) {
                val entry = pending.entries.firstOrNull()
                entry?.also { pending.remove(it.key) }?.value
            }
            runCatching { next?.invoke() }
        }
    }

    // ----------------------------------------------------------------------------------------------- files

    private fun puzzleFile(id: Int) = File(dir, "puzzle-$id.txt")
    private fun indexFile() = File(dir, "index.txt")
    private fun backup(f: File) = File(f.parentFile, f.name + ".bak")
    private fun lastModified(f: File) = f.lastModified()

    private enum class Source { Missing, Main, Backup, Lost }

    private fun readRecord(main: File, id: Int): Pair<PuzzleRecord?, Source> {
        val bak = backup(main)
        if (!main.exists() && !bak.exists()) return null to Source.Missing
        decodeRecord(readText(main), id)?.let { return it to Source.Main }
        decodeRecord(readText(bak), id)?.let { return it to Source.Backup }
        return null to Source.Lost
    }

    private fun readIndex(): Int? {
        val f = indexFile()
        return decodeIndex(readText(f)) ?: decodeIndex(readText(backup(f)))
    }

    private fun readText(f: File): String? = runCatching { if (f.exists()) f.readText(StandardCharsets.UTF_8) else null }.getOrNull()

    private fun write(target: File, content: String) {
        val tmp = File(target.parentFile, target.name + ".tmp")
        FileOutputStream(tmp).use { out ->
            out.write(content.toByteArray(StandardCharsets.UTF_8))
            out.flush()
            out.fd.sync()
        }
        val bak = backup(target)
        if (target.exists()) {
            // Keep the last good state as the backup, but never replace a good backup with a damaged file.
            if (isValid(target)) Files.move(target.toPath(), bak.toPath(), StandardCopyOption.REPLACE_EXISTING)
            else target.delete()
        }
        Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
    }

    private fun isValid(f: File): Boolean {
        val text = readText(f) ?: return false
        return if (f.name.startsWith("index")) decodeIndex(text) != null else decodeAny(text) != null
    }

    // ----------------------------------------------------------------------------------------------- format

    internal companion object {
        const val RECORD_MAGIC = "UPSTREAM-PUZZLE 1"
        const val INDEX_MAGIC = "UPSTREAM-INDEX 1"

        fun encodeRecord(id: Int, r: PuzzleRecord): String =
            seal(listOf(RECORD_MAGIC, "id $id", "solved ${if (r.solvedBefore) 1 else 0}", "history " + r.history.joinToString(",")))

        fun encodeIndex(last: Int): String = seal(listOf(INDEX_MAGIC, "last $last"))

        private fun seal(lines: List<String>): String {
            val body = lines.joinToString("\n") + "\n"
            val crc = CRC32().apply { update(body.toByteArray(StandardCharsets.UTF_8)) }.value
            return body + "crc " + java.lang.Long.toHexString(crc) + "\n"
        }

        /** The lines before the crc line, or null when the text is incomplete or its checksum does not match. */
        private fun unseal(text: String?): List<String>? {
            if (text == null) return null
            val lines = text.split('\n')
            val crcLine = lines.lastOrNull { it.isNotEmpty() } ?: return null
            if (!crcLine.startsWith("crc ")) return null
            val bodyEnd = text.lastIndexOf("crc ")
            val body = text.substring(0, bodyEnd)
            val crc = CRC32().apply { update(body.toByteArray(StandardCharsets.UTF_8)) }.value
            if (java.lang.Long.toHexString(crc) != crcLine.removePrefix("crc ").trim()) return null
            return body.split('\n').filter { it.isNotEmpty() }
        }

        private val BOARD = Regex("[A-Za-z]{36}")

        fun decodeRecord(text: String?, id: Int): PuzzleRecord? {
            val lines = unseal(text) ?: return null
            if (lines.size < 4 || lines[0] != RECORD_MAGIC || lines[1] != "id $id") return null
            val solved = when (lines[2]) { "solved 1" -> true; "solved 0" -> false; else -> return null }
            if (!lines[3].startsWith("history")) return null
            val history = lines[3].removePrefix("history").trim().split(',').filter { it.isNotEmpty() }
            if (history.any { !BOARD.matches(it) }) return null
            return PuzzleRecord(history, solved)
        }

        private fun decodeAny(text: String): Any? {
            val lines = unseal(text) ?: return null
            val id = lines.getOrNull(1)?.removePrefix("id ")?.trim()?.toIntOrNull() ?: return null
            return decodeRecord(text, id)
        }

        fun decodeIndex(text: String?): Int? {
            val lines = unseal(text) ?: return null
            if (lines.size < 2 || lines[0] != INDEX_MAGIC || !lines[1].startsWith("last ")) return null
            return lines[1].removePrefix("last ").trim().toIntOrNull()
        }
    }
}
