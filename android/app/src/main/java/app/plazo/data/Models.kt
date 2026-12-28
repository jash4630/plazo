package app.plazo.data

import app.plazo.i18n.tr
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

@Serializable
data class Task(
    val id: String,
    @SerialName("owner_id") val ownerId: String,
    @SerialName("created_by") val createdBy: String? = null,
    val title: String,
    val description: String = "",
    val category: String = "",
    val priority: Int = 2,
    @SerialName("due_date") val dueDate: String? = null,
    @SerialName("due_time") val dueTime: String? = null,
    val status: String = "open",
    @SerialName("request_status") val requestStatus: String = "accepted",
    @SerialName("response_note") val responseNote: String = "",
    val recurrence: String = "none",
    @SerialName("recurrence_interval") val recurrenceInterval: Int = 1,
    @SerialName("recurrence_until") val recurrenceUntil: String? = null,
    @SerialName("completed_at") val completedAt: String? = null,
    @SerialName("created_at") val createdAt: String,
) {
    val due: LocalDate? get() = dueDate?.let(LocalDate::parse)
    val time: LocalTime? get() = dueTime?.let(LocalTime::parse)
    val done: Boolean get() = status == "done"
    val accepted: Boolean get() = requestStatus == "accepted"
    val pending: Boolean get() = requestStatus == "pending"

    fun daysLeft(today: LocalDate = LocalDate.now()): Int? = due?.let { ChronoUnit.DAYS.between(today, it).toInt() }
    fun overdue(now: LocalDateTime = LocalDateTime.now()): Boolean {
        val date = due ?: return false
        return !done && (date < now.toLocalDate() || (date == now.toLocalDate() && time?.isBefore(now.toLocalTime()) == true))
    }
}

@Serializable
data class Profile(
    val id: String,
    val email: String,
    @SerialName("full_name") val fullName: String = "",
    val role: String = "member",
    val active: Boolean = false,
) {
    val name: String get() = fullName.ifBlank { email }
}

@Serializable
data class Permission(
    @SerialName("owner_id") val ownerId: String,
    @SerialName("grantee_id") val granteeId: String,
)

@Serializable
data class Notice(
    val id: String,
    val type: String,
    @SerialName("task_id") val taskId: String? = null,
    val message: String,
    val data: NoticeData? = null,
    @SerialName("read_at") val readAt: String? = null,
    @SerialName("created_at") val createdAt: String,
)

/** Datos del aviso, para mostrarlo en el idioma de cada persona. */
@Serializable
data class NoticeData(
    val actor: String = "",
    val title: String = "",
    val changed: Boolean = false,
    val due: String? = null,
    val note: String? = null,
)

@Serializable
data class Comment(
    val id: String,
    @SerialName("author_id") val authorId: String? = null,
    val body: String,
    @SerialName("created_at") val createdAt: String,
)

@Serializable
data class Attachment(
    val id: String,
    @SerialName("uploader_id") val uploaderId: String? = null,
    val name: String,
    val path: String,
    val size: Long = 0,
)

@Serializable
data class SessionUser(val id: String)

@Serializable
data class Session(
    @SerialName("access_token") val accessToken: String,
    @SerialName("refresh_token") val refreshToken: String,
    @SerialName("expires_at") val expiresAt: Long,
    val user: SessionUser,
)

/** Copia local de todo lo que ve el usuario. Se guarda para poder consultarla sin conexión. */
@Serializable
data class Snapshot(
    val tasks: List<Task> = emptyList(),
    val profiles: List<Profile> = emptyList(),
    val permissions: List<Permission> = emptyList(),
    val notices: List<Notice> = emptyList(),
) {
    fun person(id: String?): String = profiles.find { it.id == id }?.name ?: tr("Usuario eliminado")
}

/** Campos del formulario de tarea. */
data class TaskDraft(
    val ownerId: String,
    val title: String = "",
    val description: String = "",
    val category: String = "",
    val priority: Int = 2,
    val dueDate: LocalDate? = null,
    val dueTime: LocalTime? = null,
    val recurrence: String = "none",
    val interval: Int = 1,
    val until: LocalDate? = null,
) {
    fun toJson(extra: Map<String, String> = emptyMap()): JsonObject = JsonObject(
        mapOf(
            "owner_id" to JsonPrimitive(ownerId),
            "title" to JsonPrimitive(title.trim()),
            "description" to JsonPrimitive(description.trim()),
            "category" to JsonPrimitive(category.trim()),
            "priority" to JsonPrimitive(priority),
            "due_date" to text(dueDate?.toString()),
            "due_time" to text(if (dueDate == null) null else dueTime?.toString()),
            "recurrence" to JsonPrimitive(recurrence),
            "recurrence_interval" to JsonPrimitive(interval),
            "recurrence_until" to text(if (recurrence == "none") null else until?.toString()),
        ) + extra.mapValues { JsonPrimitive(it.value) }
    )

    private fun text(value: String?) = if (value == null) JsonNull else JsonPrimitive(value)
}

fun Task.toDraft() = TaskDraft(
    ownerId, title, description, category, priority, due, time, recurrence, recurrenceInterval,
    recurrenceUntil?.let(LocalDate::parse),
)

fun localTime(stamp: String): LocalDateTime =
    OffsetDateTime.parse(stamp).atZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime()
