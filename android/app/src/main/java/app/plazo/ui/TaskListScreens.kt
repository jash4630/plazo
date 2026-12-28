package app.plazo.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.plazo.data.Snapshot
import app.plazo.data.Task
import app.plazo.data.localTime
import app.plazo.i18n.I18n
import app.plazo.i18n.tr
import java.text.Normalizer
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private fun plain(text: String) = Normalizer.normalize(text, Normalizer.Form.NFD).replace(Regex("\\p{M}"), "").lowercase()

/** Lista agrupada con buscador y filtros, común a todas las pestañas de tareas. */
@Composable
private fun FilteredList(
    vm: AppViewModel, data: Snapshot, me: String, title: String, empty: String, base: List<Task>,
    header: @Composable () -> Unit = {}, group: (Task) -> String, order: List<String> = emptyList(),
) {
    var text by rememberSaveable { mutableStateOf("") }
    var priority by rememberSaveable { mutableIntStateOf(0) }
    var category by rememberSaveable { mutableStateOf("") }
    val offline by vm.offline.collectAsStateWithLifecycle()
    val categories = base.map { it.category }.filter { it.isNotBlank() }.distinct().sorted()
    val shown = base.filter {
        (priority == 0 || it.priority == priority) && (category.isBlank() || it.category == category) &&
            plain("${it.title} ${it.description} ${it.category}").contains(plain(text.trim()))
    }
    val groups = shown.groupBy(group).entries.sortedBy { entry -> order.indexOf(entry.key) }

    LazyColumn(
        Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold) }
        if (offline) item { Hint(tr("Sin conexión: ves la última copia guardada.")) }
        item { header() }
        item {
            OutlinedTextField(
                text, { text = it }, Modifier.fillMaxWidth(), placeholder = { Text(tr("Buscar tareas")) }, singleLine = true,
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) }, shape = MaterialTheme.shapes.small,
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Picker(priority, mapOf(0 to tr("Prioridad")) + PRIORITIES, Modifier.weight(1f)) { priority = it }
                Picker(category, mapOf("" to tr("Categoría")) + categories.associateWith { it }, Modifier.weight(1f)) { category = it }
            }
        }
        if (shown.isEmpty()) item { Hint(if (base.isEmpty()) empty else tr("Ninguna tarea coincide con la búsqueda.")) }
        groups.forEach { (label, tasks) ->
            item(key = "g-$label") { SectionTitle("$label (${tasks.size})") }
            taskItems(tasks, vm, data, me)
        }
    }
}

fun LazyListScope.taskItems(tasks: List<Task>, vm: AppViewModel, data: Snapshot, me: String) {
    items(tasks, key = { it.id }) { task ->
        val detail = when {
            task.ownerId != me -> tr("Para {0}", data.person(task.ownerId))
            task.createdBy != me -> tr("De {0}", data.person(task.createdBy))
            else -> null
        }
        val toggle: (() -> Unit)? = if (task.ownerId == me && task.accepted) {
            { vm.act(if (task.done) tr("Tarea reabierta") else tr("Tarea completada")) { setDone(task.id, !task.done) } }
        } else null
        TaskCard(task, detail, toggle) { vm.openTask(task.id) }
    }
}

@Composable
fun TasksScreen(vm: AppViewModel, data: Snapshot, me: String) {
    var sent by rememberSaveable { mutableStateOf(false) }
    val base = if (sent) data.tasks.filter { it.createdBy == me && it.ownerId != me }
    else data.tasks.filter { it.ownerId == me && it.accepted && !it.done }
        .sortedWith(compareBy<Task> { it.dueDate ?: "9999" }.thenByDescending { it.priority }.thenBy { it.time ?: LocalTime.MAX })
    FilteredList(
        vm, data, me, title = tr("Mis tareas"),
        empty = if (sent) tr("No has asignado tareas a nadie.") else tr("No tienes tareas pendientes. Crea una con «Nueva tarea»."),
        base = base,
        header = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !sent, onClick = { sent = false }, label = { Text(tr("Para mí")) })
                FilterChip(selected = sent, onClick = { sent = true }, label = { Text(tr("Asignadas por mí")) })
            }
        },
        group = { task ->
            val days = task.daysLeft()
            when {
                sent && task.done -> tr("Completadas")
                sent && task.pending -> tr("Esperando respuesta")
                sent && task.accepted -> tr("Aceptadas")
                sent -> tr("Rechazadas")
                days == null -> tr("Sin fecha")
                task.overdue() -> tr("Vencidas")
                days == 0 -> tr("Hoy")
                days <= 7 -> tr("Próximos 7 días")
                else -> tr("Más adelante")
            }
        },
        order = if (sent) listOf(tr("Esperando respuesta"), tr("Aceptadas"), tr("Rechazadas"), tr("Completadas"))
        else listOf(tr("Vencidas"), tr("Hoy"), tr("Próximos 7 días"), tr("Más adelante"), tr("Sin fecha")),
    )
}

@Composable
fun RequestsScreen(vm: AppViewModel, data: Snapshot, me: String) = FilteredList(
    vm, data, me, title = tr("Solicitudes"), empty = tr("No tienes solicitudes por responder."),
    base = data.tasks.filter { it.ownerId == me && it.pending }, group = { tr("Por responder") },
)

@Composable
fun HistoryScreen(vm: AppViewModel, data: Snapshot, me: String) = FilteredList(
    vm, data, me, title = tr("Historial"), empty = tr("Las tareas que completes aparecerán aquí."),
    base = data.tasks.filter { it.ownerId == me && it.done },
    group = { task ->
        task.completedAt?.let { localTime(it).format(DateTimeFormatter.ofPattern("LLLL yyyy", I18n.locale)) }.orEmpty()
            .replaceFirstChar { it.titlecase(I18n.locale) }
    },
)
