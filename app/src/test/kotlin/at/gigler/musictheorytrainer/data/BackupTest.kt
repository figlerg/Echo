package at.gigler.musictheorytrainer.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BackupTest {

    private val answer = PracticeEntry(1_700_000_000_000, Exercise.SHEET, InputMode.RECORDER, true, 9, "range=RECORDER").encode()
    private val miss = PracticeEntry(1_700_000_060_000, Exercise.PIANO, InputMode.TEXT, false, 9, "").encode()

    @Test
    fun `round trip keeps preferences and log`() {
        val backup = Backup(
            listOf(
                BackupPref("int", "score_sheet_total", "12"),
                BackupPref("long", "period_start", "1700000000000"),
                BackupPref("bool", "sound", "true"),
                BackupPref("string", "strings", "0,1,2"),
            ),
            listOf(answer, miss),
        )
        assertEquals(backup, Backup.decode(backup.encode()))
    }

    @Test
    fun `other files are not a backup`() {
        assertNull(Backup.decode("hello\nworld"))
        assertNull(Backup.decode(""))
    }

    @Test
    fun `unknown and broken lines are skipped`() {
        val text = "trainer-backup\t2\nsomething new\tx\npref\tint\tonly-three\nlog\tnot an entry\nlog\t$answer\n"
        assertEquals(Backup(emptyList(), listOf(answer)), Backup.decode(text))
    }

    @Test
    fun `importing twice adds nothing`() {
        assertEquals(listOf(miss), Backup.newLogLines(listOf(answer), listOf(answer, miss)))
        assertEquals(emptyList<String>(), Backup.newLogLines(listOf(answer, miss), listOf(miss, answer)))
        assertEquals(listOf(answer), Backup.newLogLines(emptyList(), listOf(answer, answer)))
    }
}
