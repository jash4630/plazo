package app.plazo

import app.plazo.data.Task
import app.plazo.reminders.Reminders
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

class RemindersTest {
    private val task = Task(id = "1", ownerId = "a", title = "Informe", dueDate = "2027-01-20", createdAt = "2027-01-01T10:00:00+00:00")
    private fun marks(now: String, item: Task = task) = Reminders.current(listOf(item), LocalDateTime.parse(now)).map { it.mark to it.daysLeft }

    @Test fun avisaALos7y3y1Dias() {
        assertEquals(emptyList<Pair<Int, Int>>(), marks("2027-01-13T08:59"))
        assertEquals(listOf(7 to 7), marks("2027-01-13T09:00"))
        assertEquals(listOf(3 to 3), marks("2027-01-17T09:00"))
        assertEquals(listOf(1 to 1), marks("2027-01-19T09:00"))
    }

    @Test fun recuperaElAvisoSiElTelefonoEstabaApagado() = assertEquals(listOf(3 to 2), marks("2027-01-18T12:00"))

    @Test fun noAvisaDeTareasVencidas() = assertEquals(emptyList<Pair<Int, Int>>(), marks("2027-01-21T09:00"))

    @Test fun noAvisaDeMarcasAnterioresALaCreacion() =
        assertEquals(emptyList<Pair<Int, Int>>(), marks("2027-01-16T12:00", task.copy(createdAt = "2027-01-15T10:00:00+00:00")))

    @Test fun programaElSiguiente() {
        assertEquals(LocalDateTime.parse("2027-01-13T09:00"), Reminders.next(listOf(task), LocalDateTime.parse("2027-01-02T00:00")))
        assertEquals(LocalDateTime.parse("2027-01-17T09:00"), Reminders.next(listOf(task), LocalDateTime.parse("2027-01-13T09:00")))
        assertEquals(null, Reminders.next(listOf(task), LocalDateTime.parse("2027-01-19T09:00")))
    }
}
