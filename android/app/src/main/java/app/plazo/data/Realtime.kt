package app.plazo.data

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

/** Mensajes de Supabase Realtime (protocolo 1.0.0). Sin red, para poder probarlos (RealtimeTest). */
object Realtime {
    const val PATH = "/realtime/v1/websocket"
    private const val TOPIC = "realtime:jashflow"

    enum class Event { READY, CHANGE, ERROR, OTHER }

    /** Se suscribe a todas las tablas; el servidor solo avisa de lo que el usuario puede ver. */
    fun join(token: String): String = message(
        TOPIC, "phx_join", "1",
        json.parseToJsonElement(
            """{"config":{"broadcast":{"ack":false,"self":false},"presence":{"key":"","enabled":false},""" +
                """"postgres_changes":[{"event":"*","schema":"public"}],"private":false}}"""
        ).jsonObject + ("access_token" to JsonPrimitive(token)),
    )

    fun renew(token: String, ref: Int): String = message(TOPIC, "access_token", ref.toString(), mapOf("access_token" to JsonPrimitive(token)))

    fun heartbeat(ref: Int): String = message("phoenix", "heartbeat", ref.toString(), emptyMap())

    fun read(text: String): Event = try {
        val message = json.parseToJsonElement(text).jsonObject
        val payload = message["payload"] as? JsonObject
        val status = (payload?.get("status") as? JsonPrimitive)?.contentOrNull
        when ((message["event"] as? JsonPrimitive)?.contentOrNull) {
            "postgres_changes" -> Event.CHANGE
            "system" -> if (status == "ok") Event.READY else Event.ERROR
            "phx_reply" -> if (status == "error") Event.ERROR else Event.OTHER
            "phx_error", "phx_close" -> Event.ERROR
            else -> Event.OTHER
        }
    } catch (e: Exception) {
        Event.OTHER
    }

    private fun message(topic: String, event: String, ref: String, payload: Map<String, JsonElement>): String {
        val fields = mapOf(
            "topic" to JsonPrimitive(topic), "event" to JsonPrimitive(event), "payload" to JsonObject(payload), "ref" to JsonPrimitive(ref),
        )
        return JsonObject(if (topic == TOPIC) fields + ("join_ref" to JsonPrimitive("1")) else fields).toString()
    }
}
