package kbtu.hw2.library.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import kbtu.hw2.library.R
import kbtu.hw2.library.domain.Loan
import kbtu.hw2.library.domain.LoanStatus
import kbtu.hw2.library.ui.common.formatDate

object LoanNotifications {
    private const val CHANNEL_ID = "loan_reminders"
    private const val PREFS = "loan_reminders"
    private const val KEY_NOTIFIED = "notified"

    /** Notification channels are required on Android 8+. Created once at app start. */
    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(CHANNEL_ID, "Loan reminders", NotificationManager.IMPORTANCE_DEFAULT)
            .apply { description = "Due date and overdue alerts for borrowed books" }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    /**
     * Posts one reminder per loan and status. Reminders already shown are remembered,
     * so the background worker does not repeat them every run.
     */
    @SuppressLint("MissingPermission") // guarded by canNotify()
    fun showReminders(context: Context, loans: List<Loan>) {
        if (loans.isEmpty() || !canNotify(context)) return

        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val notified = prefs.getStringSet(KEY_NOTIFIED, emptySet()).orEmpty().toMutableSet()
        val now = System.currentTimeMillis()
        val manager = NotificationManagerCompat.from(context)

        for (loan in loans) {
            val status = loan.statusAt(now)
            if (!notified.add("${loan.id}:${status.name}")) continue

            val text = if (status == LoanStatus.OVERDUE) {
                "\"${loan.bookTitle}\" is overdue. Please return it."
            } else {
                "\"${loan.bookTitle}\" is due on ${loan.dueAt.formatDate()}."
            }
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_book)
                .setContentTitle("Library loan reminder")
                .setContentText(text)
                .setAutoCancel(true)
                .build()
            manager.notify((loan.id * 10 + status.ordinal).toInt(), notification)
        }
        prefs.edit().putStringSet(KEY_NOTIFIED, notified).apply()
    }

    /** Android 13+ needs the runtime permission; the user can also disable notifications in settings. */
    private fun canNotify(context: Context): Boolean {
        val permitted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        return permitted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }
}
