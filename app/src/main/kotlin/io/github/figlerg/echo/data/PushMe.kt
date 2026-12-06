package io.github.figlerg.echo.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Tells PushMe that the owner practised, so a routine like "Gitarre üben" ticks itself off.
 * Contract: figlerg/design, integrations/done-to-pushme.md.
 */
object PushMe {
    const val PACKAGE = "io.github.figlerg.pushme"
    const val ACTION_DONE = "io.github.figlerg.pushme.action.DONE"
    const val PRACTICE_KEY = "echo:practice"

    /** The local day an answer belongs to, as stored to send the report once per day. */
    fun practiceDay(time: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        LocalDate.ofInstant(Instant.ofEpochMilli(time), zone).toString()

    /**
     * Sends the practice report. Only to a PushMe signed with the same key as this app, which is also
     * what the signature permission needs; anything else is skipped quietly.
     */
    fun reportPractice(context: Context, time: Long) {
        val packages = context.packageManager
        val samesigned = runCatching { packages.checkSignatures(context.packageName, PACKAGE) }
            .getOrDefault(PackageManager.SIGNATURE_UNKNOWN_PACKAGE) == PackageManager.SIGNATURE_MATCH
        if (!samesigned) return
        context.sendBroadcast(
            Intent(ACTION_DONE)
                .setPackage(PACKAGE)
                .putExtra("key", PRACTICE_KEY)
                .putExtra("at", time),
        )
    }
}
