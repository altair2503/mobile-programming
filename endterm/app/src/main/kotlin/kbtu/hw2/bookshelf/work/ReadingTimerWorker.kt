package kbtu.hw2.bookshelf.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ListenableWorker.Result
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kbtu.hw2.bookshelf.domain.ReadingReminder
import kbtu.hw2.bookshelf.notifications.ReadingNotifications
import java.util.concurrent.TimeUnit

/**
 * One-time "time to read" reminder for a book, scheduled from the book screen.
 * Posts through the same channel as the periodic reminders.
 */
class ReadingTimerWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val title = inputData.getString(KEY_TITLE)
        if (inputData.getString(KEY_BOOK_ID) == null || title == null) return Result.failure()
        ReadingNotifications.show(
            applicationContext,
            listOf(
                // The request id makes each timer unique, so the same book can be reminded again later.
                ReadingReminder(
                    key = "timer:$id",
                    title = "Time to read \"$title\"",
                    text = "Your reading goal time is up. Open Reading Tracker and keep going.",
                ),
            ),
        )
        return Result.success()
    }

    companion object {
        private const val KEY_BOOK_ID = "bookId"
        private const val KEY_TITLE = "title"

        /**
         * Schedules the "time is up" notification after [delayMillis].
         * A new call replaces the previous timer of the same book.
         */
        fun schedule(context: Context, bookId: String, title: String, delayMillis: Long) {
            val request = OneTimeWorkRequestBuilder<ReadingTimerWorker>()
                .setInitialDelay(delayMillis.coerceAtLeast(0L), TimeUnit.MILLISECONDS)
                .setInputData(workDataOf(KEY_BOOK_ID to bookId, KEY_TITLE to title))
                .build()
            WorkManager.getInstance(context)
                .enqueueUniqueWork(uniqueName(bookId), ExistingWorkPolicy.REPLACE, request)
        }

        /** Cancels the pending notification of a book's timer (pause, reset, close). */
        fun cancel(context: Context, bookId: String) {
            WorkManager.getInstance(context).cancelUniqueWork(uniqueName(bookId))
        }

        private fun uniqueName(bookId: String) = "reading-timer-$bookId"
    }
}
