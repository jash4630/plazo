package app.plazo.reminders

import android.content.Context
import app.plazo.PlazoApp
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

/**
 * Notificaciones inmediatas. Son opcionales: sin app/google-services.json la app
 * funciona igual y las solicitudes llegan con la sincronización de cada 15 minutos.
 */
object Push {
    fun available(context: Context) = FirebaseApp.getApps(context).isNotEmpty()

    /** Pide el identificador de este móvil a Firebase y lo registra en Supabase. */
    fun register(context: Context) {
        if (!available(context)) return
        FirebaseMessaging.getInstance().token.addOnSuccessListener { token -> remember(context, token) }
    }

    /** Al cerrar sesión se anula el identificador: este móvil deja de recibir avisos. */
    fun forget(context: Context) {
        if (available(context)) FirebaseMessaging.getInstance().deleteToken()
    }

    fun remember(context: Context, token: String) {
        val app = context.applicationContext as PlazoApp
        if (app.repository.deviceToken == token) return
        app.repository.deviceToken = token
        SyncWorker.now(app)
    }
}

class PushService : FirebaseMessagingService() {
    override fun onNewToken(token: String) = Push.remember(this, token)

    /** El mensaje llega vacío: solo indica que hay novedades. Android da unos 20 segundos. */
    override fun onMessageReceived(message: RemoteMessage) {
        val app = applicationContext as PlazoApp
        try {
            runBlocking { withTimeout(15_000) { app.repository.sync() } }
        } catch (e: Exception) {
            SyncWorker.now(app) // se reintenta en cuanto haya conexión
        }
    }
}
