package app.plazo.reminders

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.plazo.MainActivity
import app.plazo.R
import app.plazo.data.Notice
import java.time.OffsetDateTime

/** Todo lo que aparece en la barra de notificaciones sale de aquí. */
object Notifier {
    private const val DUE = "due"
    private const val PEOPLE = "people"

    fun createChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(DUE, "Vencimientos", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Avisos a 7, 3 y 1 día del vencimiento"
            }
        )
        manager.createNotificationChannel(
            NotificationChannel(PEOPLE, "Solicitudes y respuestas", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Tareas propuestas, respuestas y comentarios"
            }
        )
    }

    fun showReminder(context: Context, reminder: Reminder): Boolean {
        val whenText = when (reminder.daysLeft) {
            0 -> "Vence hoy"
            1 -> "Falta 1 día para el vencimiento"
            else -> "Faltan ${reminder.daysLeft} días para el vencimiento"
        }
        val time = reminder.task.dueTime?.let { " (a las ${it.take(5)})" }.orEmpty()
        return show(context, DUE, "due-${reminder.task.id}", reminder.task.title, whenText + time, reminder.task.id)
    }

    /** Muestra los avisos sin leer que aún no se habían mostrado en este teléfono. */
    @Synchronized
    fun showNew(context: Context, notices: List<Notice>) {
        val prefs = context.getSharedPreferences("notices", Context.MODE_PRIVATE)
        val last = prefs.getLong("last", 0)
        val fresh = notices.filter { it.readAt == null && instant(it) > last }.sortedBy(::instant)
        for (notice in fresh) {
            val title = when (notice.type) {
                "task_request" -> "Nueva solicitud de tarea"
                "task_accepted" -> "Solicitud aceptada"
                "task_rejected" -> "Solicitud rechazada"
                "task_done" -> "Tarea completada"
                "task_modified" -> "Tarea modificada"
                "comment" -> "Nuevo comentario"
                "user_pending" -> "Usuario por aprobar"
                else -> "JashFlow"
            }
            if (!show(context, PEOPLE, notice.id, title, notice.message, notice.taskId)) return
            prefs.edit().putLong("last", instant(notice)).apply()
        }
    }

    fun clear(context: Context) {
        NotificationManagerCompat.from(context).cancelAll()
        listOf("notices", "reminders").forEach { context.getSharedPreferences(it, Context.MODE_PRIVATE).edit().clear().apply() }
    }

    /** Microsegundos: dos avisos seguidos pueden caer en el mismo milisegundo. */
    private fun instant(notice: Notice): Long =
        OffsetDateTime.parse(notice.createdAt).toInstant().let { it.epochSecond * 1_000_000 + it.nano / 1000 }

    @SuppressLint("MissingPermission") // se comprueba con areNotificationsEnabled()
    private fun show(context: Context, channel: String, tag: String, title: String, text: String, taskId: String?): Boolean {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return false
        val open = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(MainActivity.TASK_ID, taskId)
        val pending = PendingIntent.getActivity(
            context, tag.hashCode(), open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFF635BEE.toInt())
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()
        manager.notify(tag, 1, notification)
        return true
    }
}
