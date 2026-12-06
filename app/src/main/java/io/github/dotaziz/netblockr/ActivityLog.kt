package io.github.dotaziz.netblockr

import android.content.Context
import java.io.File

/** On-device activity log: blocked lookups, schedule changes, list updates and setup changes. Never leaves the phone. */
object ActivityLog {
    private const val MAX_LINES = 2000
    private const val REPEAT_WINDOW_MS = 60_000L

    class Entry(val time: Long, val type: String, val message: String)

    private val lastBlocked = HashMap<String, Long>()
    private var writes = 0

    private fun file(context: Context) = File(context.filesDir, "activity.log")

    @Synchronized
    fun add(context: Context, type: String, message: String) {
        val clean = message.replace('\t', ' ').replace('\n', ' ')
        file(context).appendText("${System.currentTimeMillis()}\t$type\t$clean\n")
        if (++writes % 200 == 0) trim(context)
    }

    /** Logs a blocked lookup, once per domain per minute, so retries don't flood the log. */
    fun blocked(context: Context, domain: String, reason: String) {
        val now = System.currentTimeMillis()
        synchronized(lastBlocked) {
            if (now - (lastBlocked[domain] ?: 0) < REPEAT_WINDOW_MS) return
            lastBlocked[domain] = now
            if (lastBlocked.size > 5000) lastBlocked.clear()
        }
        add(context, "blocked", "$domain ($reason)")
    }

    @Synchronized
    fun recent(context: Context, limit: Int): List<Entry> {
        val f = file(context)
        if (!f.exists()) return emptyList()
        return f.readLines().takeLast(limit).asReversed().mapNotNull { line ->
            val parts = line.split('\t', limit = 3)
            if (parts.size == 3) parts[0].toLongOrNull()?.let { Entry(it, parts[1], parts[2]) } else null
        }
    }

    private fun trim(context: Context) {
        val f = file(context)
        val lines = f.readLines()
        if (lines.size > MAX_LINES) f.writeText(lines.takeLast(MAX_LINES / 2).joinToString("\n", postfix = "\n"))
    }
}
