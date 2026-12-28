package app.plazo.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import app.plazo.i18n.tr
import app.plazo.reminders.Notifier
import app.plazo.reminders.Push
import app.plazo.reminders.ReminderEngine
import java.io.File
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString

/** Única fuente de datos de la app. Pantallas y tareas en segundo plano pasan por aquí. */
class Repository(private val context: Context) {
    val sessions = SessionStore(context)
    private val api = Api(sessions)
    private val cache = File(context.filesDir, "snapshot.json")
    private val pushPrefs = context.getSharedPreferences("push", Context.MODE_PRIVATE)
    private val syncLock = Mutex()
    private val state = MutableStateFlow(readCache())
    val data: StateFlow<Snapshot> = state

    /** Identificador de este móvil en Firebase; null si aún no se conoce. */
    var deviceToken: String?
        get() = pushPrefs.getString("token", null)
        set(value) = pushPrefs.edit().putString("token", value).apply()

    val userId: String? get() = sessions.session.value?.user?.id

    /** Tareas propias, aceptadas y sin completar: las que generan avisos. */
    fun activeTasks(): List<Task> = state.value.tasks.filter { it.ownerId == userId && it.accepted && !it.done }

    // ---- Sesión ----

    suspend fun signIn(email: String, password: String) { api.signIn(email, password); started() }
    suspend fun signUp(email: String, password: String, name: String) { api.signUp(email, password, name); started() }
    suspend fun changePassword(password: String) = api.changePassword(password)

    private suspend fun started() { Push.register(context); sync() }

    fun signOut() {
        Push.forget(context)
        pushPrefs.edit().clear().apply()
        sessions.clear()
        state.value = Snapshot()
        cache.delete()
        Notifier.clear(context)
        ReminderEngine.check(context, emptyList())
    }

    // ---- Sincronización ----

    /** Avisa en directo de cada cambio mientras se esté escuchando. */
    fun changes(): Flow<Unit> = api.changes()

    suspend fun sync() = syncLock.withLock {
        val user = userId ?: return@withLock
        val fresh = coroutineScope {
            val open = async { api.get("tasks?select=*&status=eq.open&order=due_date.asc.nullslast&limit=1000") }
            val done = async { api.get("tasks?select=*&status=eq.done&order=completed_at.desc&limit=1000") }
            val profiles = async { api.get("profiles?select=*&order=full_name") }
            val permissions = async { api.get("assign_permissions?select=*") }
            val notices = async { api.get("notifications?select=*&order=created_at.desc&limit=50") }
            Snapshot(
                json.decodeFromString<List<Task>>(open.await()) + json.decodeFromString<List<Task>>(done.await()),
                json.decodeFromString<List<Profile>>(profiles.await()),
                json.decodeFromString<List<Permission>>(permissions.await()),
                json.decodeFromString<List<Notice>>(notices.await()),
            )
        }
        if (userId != user) return@withLock // cerró sesión mientras se descargaba
        state.value = fresh
        withContext(Dispatchers.IO) { cache.writeText(json.encodeToString(fresh)) }
        Notifier.showNew(context, fresh.notices)
        ReminderEngine.check(context, activeTasks())
        registerDevice(user)
    }

    /** Registra el móvil una vez por usuario. Si falla, se reintenta en la próxima sincronización. */
    private suspend fun registerDevice(user: String) {
        val token = deviceToken ?: return
        val mark = "$user|$token"
        if (pushPrefs.getString("registered", null) == mark) return
        try {
            api.insert("rpc/register_device", obj("device_token" to token))
            pushPrefs.edit().putString("registered", mark).apply()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Sin 002_notificaciones_push.sql la app sigue funcionando sin avisos inmediatos.
        }
    }

    private fun readCache(): Snapshot = try {
        if (userId != null && cache.exists()) json.decodeFromString<Snapshot>(cache.readText()) else Snapshot()
    } catch (e: Exception) {
        Snapshot()
    }

    // ---- Tareas ----

    suspend fun createTask(draft: TaskDraft) = api.insert("tasks", draft.toJson(mapOf("created_by" to requireUser())))
    suspend fun updateTask(id: String, draft: TaskDraft, accept: Boolean) =
        api.update("tasks?id=eq.$id", draft.toJson(if (accept) mapOf("request_status" to "accepted") else emptyMap()))
    suspend fun setDone(id: String, done: Boolean) = api.update("tasks?id=eq.$id", obj("status" to if (done) "done" else "open"))
    suspend fun accept(id: String) = api.update("tasks?id=eq.$id", obj("request_status" to "accepted"))
    suspend fun reject(id: String, note: String) =
        api.update("tasks?id=eq.$id", obj("request_status" to "rejected", "response_note" to note.trim()))
    suspend fun deleteTask(id: String) {
        attachments(id).forEach { api.deleteFile(it.path) }
        api.delete("tasks?id=eq.$id")
    }

    // ---- Comentarios y archivos ----

    suspend fun comments(taskId: String): List<Comment> =
        json.decodeFromString(api.get("comments?select=*&task_id=eq.$taskId&order=created_at"))
    suspend fun addComment(taskId: String, body: String) = api.insert("comments", obj("task_id" to taskId, "body" to body.trim()))
    suspend fun deleteComment(id: String) = api.delete("comments?id=eq.$id")

    suspend fun attachments(taskId: String): List<Attachment> =
        json.decodeFromString(api.get("attachments?select=*&task_id=eq.$taskId&order=created_at"))
    suspend fun fileLink(file: Attachment): String = api.fileLink(file.path) + "&download=" + Uri.encode(file.name)
    suspend fun deleteAttachment(file: Attachment) {
        api.deleteFile(file.path)
        api.delete("attachments?id=eq.${file.id}")
    }

    suspend fun attach(taskId: String, uri: Uri) {
        val resolver = context.contentResolver
        var name = "archivo"
        val bytes = withContext(Dispatchers.IO) {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) name = cursor.getString(0) ?: name
            }
            resolver.openInputStream(uri)?.use { input ->
                // Lee como mucho 10 MB + 1 byte para no agotar la memoria con archivos enormes.
                val out = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(64 * 1024)
                while (out.size() <= MAX_FILE) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    out.write(buffer, 0, read)
                }
                out.toByteArray()
            }
        } ?: throw ApiException(tr("No se ha podido leer el archivo."), 0)
        if (bytes.size > MAX_FILE) throw ApiException(tr("El archivo supera el máximo de 10 MB."), 0)
        val mime = resolver.getType(uri) ?: "application/octet-stream"
        val extension = Regex("\\.[A-Za-z0-9]{1,10}$").find(name)?.value.orEmpty()
        val path = "$taskId/${UUID.randomUUID()}$extension"
        api.upload(path, bytes, mime)
        api.insert(
            "attachments",
            obj("task_id" to taskId, "name" to name.take(255), "path" to path, "size" to bytes.size.toString(), "mime" to mime),
        )
    }

    // ---- Personas ----

    suspend fun setRole(id: String, role: String) = api.update("profiles?id=eq.$id", obj("role" to role))
    suspend fun setActive(id: String, active: Boolean) = api.update("profiles?id=eq.$id", obj("active" to active.toString()))
    suspend fun setAllowed(id: String, allowed: Boolean) {
        val me = requireUser()
        if (allowed) api.insert("assign_permissions", obj("owner_id" to me, "grantee_id" to id))
        else api.delete("assign_permissions?owner_id=eq.$me&grantee_id=eq.$id")
    }

    suspend fun markNoticesRead() {
        if (state.value.notices.any { it.readAt == null }) {
            api.update("notifications?read_at=is.null", obj("read_at" to Instant.now().toString()))
        }
    }

    private fun requireUser() = userId ?: throw ApiException(tr("Vuelve a iniciar sesión."), 401)

    private companion object { const val MAX_FILE = 10 * 1024 * 1024 }
}
