package kbtu.hw2.bookshelf.notifications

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
import kbtu.hw2.bookshelf.R
import kbtu.hw2.bookshelf.domain.ReadingReminder

object ReadingNotifications {
    private const val CHANNEL_ID = "reading_reminders"
    private const val PREFS = "reading_reminders"
    private const val KEY_SENT = "sent"

    /** Notification channels are required on Android 8+. Created once at app start. */
    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(CHANNEL_ID, "Reading reminders", NotificationManager.IMPORTANCE_DEFAULT)
            .apply { description = "Reminders about books you are reading and your yearly reading goal" }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    /**
     * Posts each reminder once. Reminders already shown are remembered, so the background
     * worker does not repeat them on every run.
     */
    @SuppressLint("MissingPermission") // guarded by canNotify()
    fun show(context: Context, reminders: List<ReadingReminder>) {
        if (reminders.isEmpty() || !canNotify(context)) return

        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val sent = prefs.getStringSet(KEY_SENT, emptySet()).orEmpty().toMutableSet()
        val manager = NotificationManagerCompat.from(context)

        for (reminder in reminders) {
            if (!sent.add(reminder.key)) continue
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_book)
                .setContentTitle(reminder.title)
                .setContentText(reminder.text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(reminder.text))
                .setAutoCancel(true)
                .build()
            manager.notify(reminder.key.hashCode(), notification)
        }
        prefs.edit().putStringSet(KEY_SENT, sent).apply()
    }

    /** Android 13+ needs the runtime permission; the user can also disable notifications in settings. */
    fun canNotify(context: Context): Boolean {
        val permitted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        return permitted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }
}
