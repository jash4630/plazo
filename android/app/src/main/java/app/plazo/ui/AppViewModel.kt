package app.plazo.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.plazo.PlazoApp
import app.plazo.data.ApiException
import app.plazo.data.Repository
import app.plazo.data.Task
import kotlinx.coroutines.CancellationException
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
            message.value = UNEXPECTED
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
                message.value = UNEXPECTED
            } finally {
                busy.value = false
            }
        }
    }

    private companion object { const val UNEXPECTED = "Ha ocurrido un error inesperado. Vuelve a intentarlo." }
}
