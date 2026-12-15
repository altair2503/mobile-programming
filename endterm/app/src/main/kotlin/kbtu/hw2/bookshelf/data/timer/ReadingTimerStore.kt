package kbtu.hw2.bookshelf.data.timer

import android.content.Context
import kbtu.hw2.bookshelf.domain.ReadingTimer
import kbtu.hw2.bookshelf.domain.TimerPhase

/**
 * Keeps the timer of each book on disk, so it survives leaving the screen and restarting the app.
 */
class ReadingTimerStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(bookId: String): ReadingTimer? {
        val phase = prefs.getString(key(bookId, FIELD_PHASE), null) ?: return null
        return ReadingTimer(
            phase = TimerPhase.valueOf(phase),
            totalMillis = prefs.getLong(key(bookId, FIELD_TOTAL), 0L),
            pausedRemainingMillis = prefs.getLong(key(bookId, FIELD_PAUSED), 0L),
            endsAtMillis = prefs.getLong(key(bookId, FIELD_ENDS_AT), 0L),
        )
    }

    fun save(bookId: String, timer: ReadingTimer) {
        prefs.edit()
            .putString(key(bookId, FIELD_PHASE), timer.phase.name)
            .putLong(key(bookId, FIELD_TOTAL), timer.totalMillis)
            .putLong(key(bookId, FIELD_PAUSED), timer.pausedRemainingMillis)
            .putLong(key(bookId, FIELD_ENDS_AT), timer.endsAtMillis)
            .apply()
    }

    fun clear(bookId: String) {
        val editor = prefs.edit()
        listOf(FIELD_PHASE, FIELD_TOTAL, FIELD_PAUSED, FIELD_ENDS_AT).forEach { field ->
            editor.remove(key(bookId, field))
        }
        editor.apply()
    }

    private fun key(bookId: String, field: String) = "$bookId.$field"

    private companion object {
        const val PREFS = "reading_timers"
        const val FIELD_PHASE = "phase"
        const val FIELD_TOTAL = "total"
        const val FIELD_PAUSED = "paused"
        const val FIELD_ENDS_AT = "endsAt"
    }
}
