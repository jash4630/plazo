package app.plazo.reminders

import app.plazo.data.Task
import app.plazo.data.localTime
import java.time.LocalDateTime
import java.time.LocalTime

data class Reminder(val task: Task, val mark: Int, val daysLeft: Int) {
    /** Incluye la fecha: si cambia el vencimiento, los avisos vuelven a contar. */
    val key: String get() = "${task.id}|${task.dueDate}|$mark"
}

/** Reglas de los avisos. Sin dependencias de Android para poder probarlas (RemindersTest). */
object Reminders {
    /** Días de antelación. Para añadir otro aviso basta con cambiar esta lista. */
    val MARKS = listOf(7, 3, 1)

    /** Hora del día a la que llegan los avisos. */
    val HOUR: LocalTime = LocalTime.of(9, 0)

    /**
     * Avisos que tocan ahora. Si el teléfono estuvo apagado se recupera el último pendiente,
     * pero no se avisa de marcas anteriores a la creación de la tarea.
     */
    fun current(tasks: List<Task>, now: LocalDateTime): List<Reminder> = tasks.mapNotNull { task ->
        val due = task.due ?: return@mapNotNull null
        val left = task.daysLeft(now.toLocalDate()) ?: return@mapNotNull null
        if (left < 0) return@mapNotNull null
        val mark = MARKS.sorted().firstOrNull { !due.minusDays(it.toLong()).atTime(HOUR).isAfter(now) }
            ?: return@mapNotNull null
        if (due.minusDays(mark.toLong()).atTime(HOUR).isBefore(localTime(task.createdAt))) null
        else Reminder(task, mark, left)
    }

    /** Momento del siguiente aviso futuro, o null si no hay ninguno. */
    fun next(tasks: List<Task>, now: LocalDateTime): LocalDateTime? = tasks
        .mapNotNull { it.due }
        .flatMap { due -> MARKS.map { due.minusDays(it.toLong()).atTime(HOUR) } }
        .filter { it.isAfter(now) }
        .minOrNull()
}
