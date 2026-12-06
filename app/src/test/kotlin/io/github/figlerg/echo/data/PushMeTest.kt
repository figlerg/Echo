package io.github.figlerg.echo.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId

class PushMeTest {

    private val vienna = ZoneId.of("Europe/Vienna")

    @Test
    fun `practice day follows the local date`() {
        // 2026-12-06 22:59 UTC is already 23:59 in Vienna, 23:00 UTC is past midnight there.
        assertEquals("2026-12-06", PushMe.practiceDay(1_796_597_940_000, vienna))
        assertEquals("2026-12-07", PushMe.practiceDay(1_796_598_000_000, vienna))
    }

    @Test
    fun `key follows the contract`() {
        assertEquals("echo:practice", PushMe.PRACTICE_KEY)
        assertEquals("io.github.figlerg.pushme.action.DONE", PushMe.ACTION_DONE)
    }
}
