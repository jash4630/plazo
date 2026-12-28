package app.plazo.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.plazo.PlazoApp
import app.plazo.data.Task
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Muestra los avisos que tocan y programa una alarma para el siguiente.
 * Funciona con la app cerrada y sin conexión, porque usa la copia local de las tareas.
 */
object ReminderEngine {
    @Synchronized
    fun check(context: Context, tasks: List<Task>) {
        val now = LocalDateTime.now()
        val prefs = context.getSharedPreferences("reminders", Context.MODE_PRIVATE)
        val sent = prefs.getStringSet("sent", emptySet()).orEmpty()
        val current = Reminders.current(tasks, now)
        // Solo se marca como enviado lo que Android ha podido mostrar.
        val delivered = current.filter { it.key !in sent && Notifier.showReminder(context, it) }.map { it.key }
        val ids = tasks.map { it.id }.toSet()
        val kept = sent.filter { it.substringBefore('|') in ids }
        prefs.edit().putStringSet("sent", (kept + delivered).toSet()).apply()

        val alarms = context.getSystemService(AlarmManager::class.java)
        val intent = PendingIntent.getBroadcast(
            context, 0, Intent(context, ReminderReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val next = Reminders.next(tasks, now)
        if (next == null) alarms.cancel(intent)
        else alarms.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP, next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), intent,
        )
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as PlazoApp
        ReminderEngine.check(app, app.repository.activeTasks())
        SyncWorker.schedule(app)
    }
}
