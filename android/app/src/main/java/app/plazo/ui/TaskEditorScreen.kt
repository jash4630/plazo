package app.plazo.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.plazo.data.Snapshot
import app.plazo.data.TaskDraft
import app.plazo.data.toDraft
import app.plazo.i18n.tr
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

/** Crea o modifica. En una solicitud recibida, guardar equivale a "aceptar con cambios". */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskEditorScreen(vm: AppViewModel, data: Snapshot, me: String, target: Editing, snackbar: SnackbarHostState) {
    val task = target.task
    val answering = task != null && task.ownerId == me && !task.accepted
    var draft by remember(target) {
        mutableStateOf(task?.toDraft() ?: TaskDraft(ownerId = me, dueDate = target.date?.let(LocalDate::parse)))
    }
    var interval by remember(target) { mutableStateOf(draft.interval.toString()) }
    val busy by vm.busy.collectAsStateWithLifecycle()
    val people = mapOf(me to tr("Mí")) + data.permissions.filter { it.granteeId == me }
        .mapNotNull { permission -> data.profiles.find { it.id == permission.ownerId && it.active } }.associate { it.id to it.name }
    val repeats = draft.recurrence != "none"
    val every = interval.toIntOrNull()?.takeIf { it in 1..365 }
    val ready = draft.title.isNotBlank() && !busy && (!repeats || (draft.dueDate != null && every != null))

    fun save() {
        val final = draft.copy(interval = every ?: 1)
        val done = when {
            answering -> tr("Solicitud aceptada con cambios")
            task != null -> tr("Cambios guardados")
            final.ownerId == me -> tr("Tarea creada")
            else -> tr("Solicitud enviada")
        }
        vm.act(done, onDone = { vm.edit(null) }) {
            if (task == null) createTask(final) else updateTask(task.id, final, accept = answering)
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(if (answering) tr("Modificar y aceptar") else if (task != null) tr("Modificar tarea") else tr("Nueva tarea")) },
                navigationIcon = { IconButton(onClick = { vm.edit(null) }) { Icon(Icons.Filled.Close, contentDescription = tr("Cancelar")) } },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(draft.title, { draft = draft.copy(title = it.take(200)) }, Modifier.fillMaxWidth(), label = { Text(tr("Título")) })
            OutlinedTextField(
                draft.description, { draft = draft.copy(description = it.take(10_000)) }, Modifier.fillMaxWidth(),
                label = { Text(tr("Descripción")) }, minLines = 3,
            )
            if (task == null && people.size > 1) Labeled(tr("Para")) {
                Picker(draft.ownerId, people) { draft = draft.copy(ownerId = it) }
            }
            Labeled(tr("Fecha límite")) { DateField(draft.dueDate) { draft = draft.copy(dueDate = it) } }
            if (draft.dueDate != null) Labeled(tr("Hora (opcional)")) { TimeField(draft.dueTime) { draft = draft.copy(dueTime = it) } }
            Labeled(tr("Prioridad")) { Picker(draft.priority, PRIORITIES) { draft = draft.copy(priority = it) } }
            OutlinedTextField(
                draft.category, { draft = draft.copy(category = it.take(40)) }, Modifier.fillMaxWidth(), label = { Text(tr("Categoría")) }, singleLine = true,
            )
            Labeled(tr("Repetición")) { Picker(draft.recurrence, RECURRENCES) { draft = draft.copy(recurrence = it) } }
            if (repeats) {
                if (draft.dueDate == null) Text(tr("Elige una fecha límite para poder repetir la tarea."), color = MaterialTheme.colorScheme.error)
                OutlinedTextField(
                    interval, { interval = it.filter(Char::isDigit).take(3) }, Modifier.fillMaxWidth(), singleLine = true, isError = every == null,
                    label = { Text(tr("Repetir cada (número)")) }, supportingText = { Text(tr("De 1 a 365")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                Labeled(tr("Repetir hasta (opcional)")) { DateField(draft.until) { draft = draft.copy(until = it) } }
            }
            Button(onClick = ::save, enabled = ready, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                Text(if (answering) tr("Guardar y aceptar") else if (task != null) tr("Guardar cambios") else tr("Crear tarea"))
            }
        }
    }
}

@Composable
private fun Labeled(label: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        content()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateField(value: LocalDate?, onChange: (LocalDate?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { open = true }, shape = MaterialTheme.shapes.small, modifier = Modifier.weight(1f).height(48.dp)) {
            Text(value?.let(::formatDate) ?: tr("Elegir fecha"))
        }
        if (value != null) TextButton(onClick = { onChange(null) }) { Text(tr("Quitar")) }
    }
    if (open) {
        // El selector trabaja en UTC: se convierte sin pasar por la zona horaria local.
        val state = rememberDatePickerState((value ?: LocalDate.now()).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                    open = false
                }) { Text(tr("Aceptar")) }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text(tr("Cancelar")) } },
        ) { DatePicker(state) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeField(value: LocalTime?, onChange: (LocalTime?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { open = true }, shape = MaterialTheme.shapes.small, modifier = Modifier.weight(1f).height(48.dp)) {
            Text(value?.toString()?.take(5) ?: tr("Elegir hora"))
        }
        if (value != null) TextButton(onClick = { onChange(null) }) { Text(tr("Quitar")) }
    }
    if (open) {
        val state = rememberTimePickerState(value?.hour ?: 9, value?.minute ?: 0, true)
        AlertDialog(
            onDismissRequest = { open = false },
            confirmButton = { TextButton(onClick = { onChange(LocalTime.of(state.hour, state.minute)); open = false }) { Text(tr("Aceptar")) } },
            dismissButton = { TextButton(onClick = { open = false }) { Text(tr("Cancelar")) } },
            text = { TimePicker(state) },
        )
    }
}
