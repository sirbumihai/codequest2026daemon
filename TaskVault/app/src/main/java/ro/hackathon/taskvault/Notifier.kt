package ro.hackathon.taskvault

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/**
 * Notificări locale. Serverul (tabela notifications) spune doar taskId-ul închis; aplicația află prin polling
 * că un task a devenit CLOSED, apoi decriptează LOCAL titlul și îl afișează.
 *
 * Canal cu importanță HIGH, ca notificarea să apară ca popup (heads-up), nu doar ca iconiță în bara de stare.
 * Importanța unui canal nu se poate schimba după creare, de aceea are un id nou (v2).
 */
object Notifier {
    private const val CHANNEL = "task_closed_v2"

    fun init(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(NotificationManager::class.java)
            nm.deleteNotificationChannel("task_done")   // canalul vechi, cu importanță DEFAULT
            val ch = NotificationChannel(CHANNEL, "Task-uri închise", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Anunță toți participanții când un task este închis"
                enableVibration(true)
            }
            nm.createNotificationChannel(ch)
        }
    }

    fun hasPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun enabled(context: Context): Boolean =
        hasPermission(context) && NotificationManagerCompat.from(context).areNotificationsEnabled()

    /** Deschide setările de notificări ale aplicației (dacă userul a refuzat permisiunea). */
    fun openSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    /** @return true dacă notificarea de sistem a fost afișată. */
    fun taskDone(context: Context, taskId: String, title: String): Boolean {
        if (!enabled(context)) return false
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.checkbox_on_background)
            .setContentTitle("Task închis ✔")
            .setContentText(title)
            .setPriority(NotificationCompat.PRIORITY_HIGH)          // pentru Android < 8
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)   // pe lock screen nu apare titlul
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        return try {
            NotificationManagerCompat.from(context).notify(taskId.hashCode(), n)
            true
        } catch (_: SecurityException) {
            false
        }
    }
}
