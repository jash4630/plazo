package app.plazo.data

import app.plazo.BuildConfig
import app.plazo.i18n.tr
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener

val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

class ApiException(message: String, val code: Int) : Exception(message)

/** Cliente de Supabase: autenticación, datos (REST) y archivos. */
class Api(private val sessions: SessionStore) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(90, TimeUnit.SECONDS)
        .build()
    /** Para el tiempo real: detecta en 20 segundos si la red se ha caído. */
    private val live = http.newBuilder().pingInterval(20, TimeUnit.SECONDS).build()
    private val refreshLock = Mutex()

    // ---- Sesión ----

    suspend fun signIn(email: String, password: String) =
        openSession("token?grant_type=password", obj("email" to email, "password" to password))

    suspend fun signUp(email: String, password: String, name: String) = openSession(
        "signup",
        JsonObject(obj("email" to email, "password" to password) + ("data" to obj("full_name" to name))),
    )

    suspend fun changePassword(password: String) {
        send("PUT", "/auth/v1/user", body(obj("password" to password)))
    }

    private suspend fun openSession(path: String, data: JsonObject) {
        val text = execute(builder("/auth/v1/$path").post(body(data)).build())
        if ("access_token" !in json.parseToJsonElement(text).jsonObject) {
            throw ApiException(tr("Cuenta creada, pero Supabase exige confirmar el correo. Revisa la fase 1 de la guía."), 0)
        }
        sessions.save(json.decodeFromString<Session>(text))
    }

    /** Devuelve un token válido. El cerrojo evita renovarlo dos veces a la vez. */
    private suspend fun token(): String = refreshLock.withLock {
        val current = sessions.session.value ?: throw ApiException(tr("Vuelve a iniciar sesión."), 401)
        if (current.expiresAt - 60 > System.currentTimeMillis() / 1000) return@withLock current.accessToken
        try {
            openSession("token?grant_type=refresh_token", obj("refresh_token" to current.refreshToken))
        } catch (e: ApiException) {
            if (e.code in listOf(400, 401, 403)) sessions.clear()
            throw e
        }
        sessions.session.value?.accessToken ?: throw ApiException(tr("Vuelve a iniciar sesión."), 401)
    }

    // ---- Datos ----

    suspend fun get(query: String): String = send("GET", "/rest/v1/$query", null)
    suspend fun insert(table: String, data: JsonObject) { send("POST", "/rest/v1/$table", body(data)) }
    suspend fun update(query: String, data: JsonObject) { send("PATCH", "/rest/v1/$query", body(data)) }
    suspend fun delete(query: String) { send("DELETE", "/rest/v1/$query", null) }

    // ---- Archivos ----

    suspend fun upload(path: String, bytes: ByteArray, mime: String) {
        send("POST", "/storage/v1/object/$BUCKET/$path", bytes.toRequestBody(mime.toMediaType()))
    }

    suspend fun deleteFile(path: String) { send("DELETE", "/storage/v1/object/$BUCKET/$path", null) }

    /** Enlace de descarga que caduca a los 5 minutos. */
    suspend fun fileLink(path: String): String {
        val text = send("POST", "/storage/v1/object/sign/$BUCKET/$path", body(JsonObject(mapOf("expiresIn" to JsonPrimitive(300)))))
        val signed = json.parseToJsonElement(text).jsonObject.getValue("signedURL").jsonPrimitive.content
        return "${BuildConfig.SUPABASE_URL}/storage/v1$signed"
    }

    // ---- Tiempo real ----

    /** Emite cada vez que cambia algo en el servidor. Termina con error si se corta la conexión. */
    fun changes(): Flow<Unit> = callbackFlow {
        var bearer = token()
        val url = "${BuildConfig.SUPABASE_URL}${Realtime.PATH}?apikey=${BuildConfig.SUPABASE_KEY}&vsn=1.0.0"
        val listener = object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) { webSocket.send(Realtime.join(bearer)) }
            override fun onMessage(webSocket: WebSocket, text: String) {
                when (Realtime.read(text)) {
                    Realtime.Event.READY, Realtime.Event.CHANGE -> trySend(Unit)
                    Realtime.Event.ERROR -> this@callbackFlow.close(IOException("Suscripción rechazada"))
                    Realtime.Event.OTHER -> Unit
                }
            }
            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                this@callbackFlow.close(IOException("Conexión cerrada: $code"))
            }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) { this@callbackFlow.close(t) }
        }
        val socket = live.newWebSocket(Request.Builder().url(url).build(), listener)
        launch {
            var ref = 2
            while (true) {
                delay(25_000)
                val fresh = token() // la sesión caduca cada hora: se renueva sin cortar la conexión
                if (fresh != bearer) {
                    bearer = fresh
                    socket.send(Realtime.renew(fresh, ref++))
                }
                socket.send(Realtime.heartbeat(ref++))
            }
        }
        awaitClose { socket.cancel() }
    }.conflate()

    // ---- Transporte ----

    private suspend fun send(method: String, path: String, body: RequestBody?): String {
        val bearer = token()
        return execute(
            builder(path).header("Authorization", "Bearer $bearer").header("Prefer", "return=minimal").method(method, body).build()
        )
    }

    private fun builder(path: String) =
        Request.Builder().url(BuildConfig.SUPABASE_URL + path).header("apikey", BuildConfig.SUPABASE_KEY)

    private suspend fun execute(request: Request): String = withContext(Dispatchers.IO) {
        try {
            http.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                if (!response.isSuccessful) throw ApiException(readable(text, response.code), response.code)
                text
            }
        } catch (e: IOException) {
            throw ApiException(tr("No hay conexión con el servidor. Comprueba internet y vuelve a intentarlo."), 0)
        }
    }

    private fun readable(text: String, code: Int): String {
        val fields: Map<String, JsonElement> = try { json.parseToJsonElement(text).jsonObject } catch (e: Exception) { emptyMap() }
        val message = listOf("message", "msg", "error_description", "error")
            .firstNotNullOfOrNull { (fields[it] as? JsonPrimitive)?.contentOrNull }.orEmpty()
        return when {
            message.contains("invalid login", true) -> tr("El correo o la contraseña no son correctos.")
            message.contains("already registered", true) -> tr("Ya existe una cuenta con ese correo.")
            message.contains("row-level security", true) || message.contains("permission denied", true) ->
                tr("No tienes permiso para hacer este cambio.")
            message.isBlank() -> tr("El servidor ha respondido con un error ({0}).", code)
            else -> tr(message) // los mensajes de la base de datos también están traducidos
        }
    }

    private fun body(data: JsonObject): RequestBody = data.toString().toRequestBody("application/json".toMediaType())

    private companion object { const val BUCKET = "adjuntos" }
}

fun obj(vararg fields: Pair<String, String>): JsonObject = JsonObject(fields.associate { it.first to JsonPrimitive(it.second) })
