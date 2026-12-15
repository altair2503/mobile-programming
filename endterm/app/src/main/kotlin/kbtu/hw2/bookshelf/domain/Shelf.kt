package kbtu.hw2.bookshelf.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.IsoFields

const val DAY_MILLIS: Long = 24L * 60 * 60 * 1000

enum class ShelfStatus(val label: String) {
    WANT_TO_READ("Want to read"),
    CURRENTLY_READING("Currently reading"),
    READ("Read"),
}

/** The current user's entry for one book: its shelf and reading progress. */
data class ShelfEntry(
    val bookId: String,
    val bookTitle: String,
    val bookAuthor: String,
    val bookCoverUrl: String?,
    val bookPages: Int,
    val status: ShelfStatus,
    val currentPage: Int,
    val startedAt: Long?,
    val finishedAt: Long?,
    val updatedAt: Long,
) {
    /** Reading progress from 0.0 to 1.0. */
    val progress: Float
        get() = if (bookPages == 0) 0f else (currentPage.toFloat() / bookPages).coerceIn(0f, 1f)
}

/** Share of shelf entries marked READ, from 0.0 to 1.0. An empty shelf gives 0. */
fun readShareOf(entries: List<ShelfEntry>): Float {
    if (entries.isEmpty()) return 0f
    val read = entries.count { it.status == ShelfStatus.READ }
    return (read.toFloat() / entries.size).coerceIn(0f, 1f)
}

/** One notification to show. [key] identifies it, so the same reminder is not posted twice. */
data class ReadingReminder(val key: String, val title: String, val text: String)

object ReadingPolicy {
    const val MIN_GOAL = 1
    const val MAX_GOAL = 365
    const val MIN_RATING = 1
    const val MAX_RATING = 5
    const val MAX_REVIEW_LENGTH = 2000
    const val STALE_AFTER_MILLIS = 7 * DAY_MILLIS
    const val DEFAULT_GOAL_MINUTES = 15L
    const val MIN_GOAL_MINUTES = 1L
    const val MAX_GOAL_MINUTES = 240L

    /** Parses a reading-goal duration in minutes, or returns null if it is not a whole number in range. */
    fun parseGoalMinutes(input: String): Long? =
        input.trim().toLongOrNull()?.takeIf { it in MIN_GOAL_MINUTES..MAX_GOAL_MINUTES }

    /** Books being read whose progress has not changed for a week. */
    fun staleBooks(entries: List<ShelfEntry>, now: Long): List<ShelfEntry> =
        entries.filter { it.status == ShelfStatus.CURRENTLY_READING && now - it.updatedAt >= STALE_AFTER_MILLIS }

    /**
     * Books the user should have finished by today to be on pace for the yearly goal,
     * assuming an even pace over the year.
     */
    fun expectedBooksByToday(goal: Int, now: Long, zone: ZoneId): Int {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val daysInYear = today.lengthOfYear()
        return (goal * today.dayOfYear) / daysInYear
    }

    /** Reminders for stale books and for a reading goal that is falling behind. */
    fun reminders(
        shelf: List<ShelfEntry>,
        profile: Profile,
        now: Long,
        zone: ZoneId,
    ): List<ReadingReminder> {
        val stale = staleBooks(shelf, now).map { entry ->
            ReadingReminder(
                key = "stale:${entry.bookId}:${entry.updatedAt}",
                title = "Time to pick up \"${entry.bookTitle}\"?",
                text = "No progress for a week. Update your page so your shelf stays current.",
            )
        }

        val expected = expectedBooksByToday(profile.readingGoal, now, zone)
        val pace = if (profile.readThisYear < expected) {
            val today: LocalDate = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
            val week = today.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)
            listOf(
                ReadingReminder(
                    key = "pace:${today.year}:$week",
                    title = "Reading goal check-in",
                    text = "You have read ${profile.readThisYear} of the ${profile.readingGoal} books " +
                        "planned for ${today.year}. About $expected were expected by now.",
                ),
            )
        } else {
            emptyList()
        }
        return stale + pace
    }
}
