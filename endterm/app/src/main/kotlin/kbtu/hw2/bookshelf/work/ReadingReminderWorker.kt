package kbtu.hw2.bookshelf.work

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ListenableWorker.Result
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kbtu.hw2.bookshelf.BookshelfApplication
import kbtu.hw2.bookshelf.domain.ReadingPolicy
import kbtu.hw2.bookshelf.notifications.ReadingNotifications
import kotlinx.coroutines.CancellationException
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/**
 * Background check of the shelf and the reading goal. Posts reminders for books left unread for a week
 * and for a reading goal that is falling behind. Runs only with a network connection;
 * transient failures are retried with exponential backoff.
 */
class ReadingReminderWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as BookshelfApplication
        return try {
            val repository = app.repository
            repository.refreshShelf(force = true)
            // Guests have no shelf and no goal, so there is nothing to remind them about.
            if (!repository.isSignedIn()) return Result.success()

            val profile = app.authRepository.loadProfile()
            val reminders = ReadingPolicy.reminders(
                shelf = repository.currentShelf(),
                profile = profile,
                now = System.currentTimeMillis(),
                zone = ZoneId.systemDefault(),
            )
            ReadingNotifications.show(applicationContext, reminders)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (runAttemptCount < MAX_ATTEMPTS) Result.retry() else Result.failure()
        }
    }

    companion object {
        private const val UNIQUE_NAME = "reading-reminders"
        private const val MAX_ATTEMPTS = 3

        /** Schedules the periodic job once; KEEP leaves an existing schedule untouched. */
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<ReadingReminderWorker>(6, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(UNIQUE_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
