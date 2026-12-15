package kbtu.hw2.bookshelf.domain

enum class TimerPhase { IDLE, RUNNING, PAUSED, FINISHED }

/**
 * State of a reading timer. Times are wall-clock based: a running timer stores the moment it ends,
 * so it stays correct when the screen is closed or the app is restarted.
 */
data class ReadingTimer(
    val phase: TimerPhase,
    val totalMillis: Long,
    /** Time left while PAUSED. Equals the full duration while IDLE. */
    val pausedRemainingMillis: Long = totalMillis,
    /** Epoch millis when a RUNNING timer ends. */
    val endsAtMillis: Long = 0L,
) {
    fun remainingAt(now: Long): Long = when (phase) {
        TimerPhase.RUNNING -> (endsAtMillis - now).coerceAtLeast(0L)
        TimerPhase.PAUSED -> pausedRemainingMillis
        TimerPhase.IDLE -> totalMillis
        TimerPhase.FINISHED -> 0L
    }
}

/** What the timer card on the screen shows. */
data class TimerView(val phase: TimerPhase, val remainingMillis: Long, val totalMillis: Long) {
    /** Share of time left, from 0.0 to 1.0. */
    val progress: Float
        get() = if (totalMillis <= 0L) 0f else (remainingMillis.toFloat() / totalMillis).coerceIn(0f, 1f)
}

/** Transitions between timer states. Every function returns a new state and never changes its input. */
object ReadingTimerRules {
    const val STEP_MILLIS = 5 * 60_000L
    private const val MAX_TOTAL_MILLIS = ReadingPolicy.MAX_GOAL_MINUTES * 60_000L

    fun newTimer(minutes: Long): ReadingTimer = ReadingTimer(TimerPhase.IDLE, minutes * 60_000L)

    /** Starts the full duration. Works from IDLE or FINISHED; other phases are left as they are. */
    fun start(timer: ReadingTimer, now: Long): ReadingTimer {
        if (timer.phase != TimerPhase.IDLE && timer.phase != TimerPhase.FINISHED) return timer
        return ReadingTimer(TimerPhase.RUNNING, timer.totalMillis, endsAtMillis = now + timer.totalMillis)
    }

    fun pause(timer: ReadingTimer, now: Long): ReadingTimer {
        if (timer.phase != TimerPhase.RUNNING) return timer
        return ReadingTimer(
            TimerPhase.PAUSED,
            timer.totalMillis,
            pausedRemainingMillis = timer.remainingAt(now),
        )
    }

    fun resume(timer: ReadingTimer, now: Long): ReadingTimer {
        if (timer.phase != TimerPhase.PAUSED) return timer
        return ReadingTimer(
            TimerPhase.RUNNING,
            timer.totalMillis,
            endsAtMillis = now + timer.pausedRemainingMillis,
        )
    }

    /** Back to the full duration, not running. The user can start it again. */
    fun reset(timer: ReadingTimer): ReadingTimer = ReadingTimer(TimerPhase.IDLE, timer.totalMillis)

    /**
     * Adds [STEP_MILLIS] to the timer, without going over the maximum duration.
     * A finished timer cannot be extended.
     */
    fun addFiveMinutes(timer: ReadingTimer): ReadingTimer {
        val room = MAX_TOTAL_MILLIS - timer.totalMillis
        if (timer.phase == TimerPhase.FINISHED || room <= 0L) return timer
        val add = minOf(STEP_MILLIS, room)
        return when (timer.phase) {
            TimerPhase.IDLE -> ReadingTimer(TimerPhase.IDLE, timer.totalMillis + add)
            TimerPhase.RUNNING -> timer.copy(
                totalMillis = timer.totalMillis + add,
                endsAtMillis = timer.endsAtMillis + add,
            )
            TimerPhase.PAUSED -> timer.copy(
                totalMillis = timer.totalMillis + add,
                pausedRemainingMillis = timer.pausedRemainingMillis + add,
            )
            TimerPhase.FINISHED -> timer
        }
    }

    /** A running timer whose end time has passed becomes FINISHED. */
    fun settle(timer: ReadingTimer, now: Long): ReadingTimer {
        if (timer.phase == TimerPhase.RUNNING && now >= timer.endsAtMillis) {
            return ReadingTimer(TimerPhase.FINISHED, timer.totalMillis)
        }
        return timer
    }
}

/** "mm:ss", or "h:mm:ss" from one hour. Rounds up, so the display shows 00:00 only when time is up. */
fun formatCountdown(millis: Long): String {
    val seconds = (millis + 999L) / 1000L
    val hours = seconds / 3600L
    val minutes = (seconds % 3600L) / 60L
    val secs = seconds % 60L
    return if (hours > 0L) {
        "%d:%02d:%02d".format(hours, minutes, secs)
    } else {
        "%02d:%02d".format(minutes, secs)
    }
}
