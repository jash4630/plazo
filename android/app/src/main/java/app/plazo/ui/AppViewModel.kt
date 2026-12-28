package app.plazo.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.plazo.PlazoApp
import app.plazo.data.ApiException
import app.plazo.data.Repository
import app.plazo.data.Task
import app.plazo.i18n.tr
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/** Destino del formulario: tarea nueva (task = null) o existente. */
data class Editing(val task: Task? = null, val date: String? = null)

class AppViewModel(application: Application) : AndroidViewModel(application) {
    val repository: Repository = (application as PlazoApp).repository
    private val prefs = application.getSharedPreferences("settings", Context.MODE_PRIVATE)

    val session = repository.sessions.session
    val data = repository.data
    val theme = MutableStateFlow(prefs.getString("theme", "auto") ?: "auto")
    val openTaskId = MutableStateFlow<String?>(null)
    val editing = MutableStateFlow<Editing?>(null)
    val busy = MutableStateFlow(false)
    val message = MutableStateFlow<String?>(null)
    /** Aumenta con cada sincronización: refresca comentarios y archivos. */
    val version = MutableStateFlow(0)
    val offline = MutableStateFlow(false)

    fun openTask(id: String?) { openTaskId.value = id }
    fun edit(target: Editing?) { editing.value = target }
    fun setTheme(value: String) {
        prefs.edit().putString("theme", value).apply()
        theme.value = value
    }

    fun signOut() {
        openTaskId.value = null
        editing.value = null
        repository.signOut()
    }

    suspend fun refresh() {
        try {
            repository.sync()
            offline.value = false
            version.value++
        } catch (e: ApiException) {
            if (e.code == 0) offline.value = true else message.value = e.message
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            message.value = tr("Ha ocurrido un error inesperado. Vuelve a intentarlo.")
        }
    }

    /** Mantiene la conexión en directo y la recupera si se corta. No termina nunca: se cancela al salir. */
    suspend fun live() {
        var wait = 2_000L
        while (true) {
            try {
                repository.changes().collect {
                    wait = 2_000
                    delay(250) // agrupa los cambios que llegan juntos
                    refresh()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Sin conexión en directo sigue funcionando la sincronización periódica.
            }
            delay(wait)
            wait = (wait * 2).coerceAtMost(60_000)
        }
    }

    /** Ejecuta un cambio y sincroniza. onDone solo se llama si ha salido bien. */
    fun act(done: String? = null, onDone: () -> Unit = {}, work: suspend Repository.() -> Unit) {
        if (busy.value) return
        busy.value = true
        viewModelScope.launch {
            try {
                repository.work()
                message.value = done
                onDone()
                refresh()
            } catch (e: ApiException) {
                message.value = e.message
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message.value = tr("Ha ocurrido un error inesperado. Vuelve a intentarlo.")
            } finally {
                busy.value = false
            }
        }
    }
}
