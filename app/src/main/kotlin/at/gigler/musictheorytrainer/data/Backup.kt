package at.gigler.musictheorytrainer.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** One stored preference: its type (int, long, bool, float, double, string), key name and value. */
data class BackupPref(val type: String, val name: String, val value: String)

/**
 * Everything the app keeps, as one text file the owner can save anywhere and read back in: the
 * preferences (settings, counters, best scores) and the practice log. Line based and tab separated
 * like the log itself. The header stays the same when the app is renamed, so a file from the old app
 * reads into the new one.
 */
data class Backup(val prefs: List<BackupPref>, val log: List<String>) {

    fun encode(): String = buildString {
        append("$HEADER\t$VERSION\n")
        prefs.forEach { append("pref\t${it.type}\t${it.name}\t${it.value}\n") }
        log.forEach { append("log\t$it\n") }
    }

    companion object {
        const val HEADER = "trainer-backup"
        const val VERSION = 1

        /** Null if the text is not a backup at all; unknown lines are skipped, so newer files still read. */
        fun decode(text: String): Backup? {
            val lines = text.lines()
            if (lines.firstOrNull()?.substringBefore('\t') != HEADER) return null
            val prefs = mutableListOf<BackupPref>()
            val log = mutableListOf<String>()
            for (line in lines.drop(1)) {
                when {
                    line.startsWith("pref\t") -> line.split('\t', limit = 4).takeIf { it.size == 4 }
                        ?.let { prefs += BackupPref(it[1], it[2], it[3]) }
                    line.startsWith("log\t") -> line.removePrefix("log\t").takeIf { PracticeEntry.decode(it) != null }
                        ?.let { log += it }
                }
            }
            return Backup(prefs, log)
        }

        /** Log lines from [incoming] that [existing] does not have yet, so importing twice adds nothing. */
        fun newLogLines(existing: List<String>, incoming: List<String>): List<String> {
            val known = existing.toHashSet()
            return incoming.filter { known.add(it) }
        }
    }
}

/** Reads and writes backups through files the owner picks, no storage permission needed. */
class BackupFiles(private val context: Context, private val store: AppStore, private val log: PracticeLog) {

    suspend fun write(uri: Uri) {
        val backup = Backup(store.exportPrefs(), log.lines())
        withContext(Dispatchers.IO) {
            context.contentResolver.openOutputStream(uri, "wt")?.bufferedWriter()?.use { it.write(backup.encode()) }
                ?: error("Datei lässt sich nicht schreiben")
        }
    }

    /** Settings and counters are replaced, the practice log gains what it does not have. Returns the added answers. */
    suspend fun read(uri: Uri): Int {
        val text = withContext(Dispatchers.IO) {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        } ?: error("Datei lässt sich nicht lesen")
        val backup = Backup.decode(text) ?: error("Keine Sicherung dieser App")
        store.importPrefs(backup.prefs)
        return log.add(Backup.newLogLines(log.lines(), backup.log))
    }
}
