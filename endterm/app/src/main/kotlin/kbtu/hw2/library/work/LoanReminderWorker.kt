package kbtu.hw2.library.work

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
import kbtu.hw2.library.LibraryApplication
import kbtu.hw2.library.notifications.LoanNotifications
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit

/**
 * Background sync of loans. Posts reminders for loans that are overdue or due within two days.
 * Runs only with a network connection; transient failures are retried with exponential backoff.
 */
class LoanReminderWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val repository = (applicationContext as LibraryApplication).repository
        return try {
            repository.refreshLoans(force = true)
            val due = repository.loansNeedingReminder(System.currentTimeMillis(), REMINDER_WINDOW_MS)
            LoanNotifications.showReminders(applicationContext, due)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (runAttemptCount < MAX_ATTEMPTS) Result.retry() else Result.failure()
        }
    }

    companion object {
        private const val UNIQUE_NAME = "loan-reminders"
        private const val REMINDER_WINDOW_MS = 2 * 24 * 60 * 60 * 1000L
        private const val MAX_ATTEMPTS = 3

        /** Schedules the periodic job once; KEEP leaves an existing schedule untouched. */
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<LoanReminderWorker>(6, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(UNIQUE_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
