package app.plazo.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.plazo.data.ApiException
import app.plazo.data.Attachment
import app.plazo.data.Comment
import app.plazo.data.Snapshot
import app.plazo.data.Task
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TaskDetailScreen(vm: AppViewModel, data: Snapshot, me: String, task: Task, snackbar: SnackbarHostState) {
    val context = LocalContext.current
    val busy by vm.busy.collectAsStateWithLifecycle()
    val version by vm.version.collectAsStateWithLifecycle()
    var comments by remember(task.id) { mutableStateOf(emptyList<Comment>()) }
    var files by remember(task.id) { mutableStateOf(emptyList<Attachment>()) }
    var newComment by remember(task.id) { mutableStateOf("") }
    var dialog by remember(task.id) { mutableStateOf<String?>(null) }
    LaunchedEffect(task.id, version) {
        try {
            comments = vm.repository.comments(task.id)
            files = vm.repository.attachments(task.id)
        } catch (e: ApiException) {
            // Sin conexión se conserva lo último mostrado.
        }
    }
    val chooser = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) vm.act("Archivo adjuntado") { attach(task.id, uri) }
    }
    val mine = task.ownerId == me
    val answer = mine && task.pending
    val canEdit = !task.done && ((mine && task.accepted) || (!mine && task.pending))

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { },
                navigationIcon = {
                    IconButton(onClick = { vm.openTask(null) }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver") }
                },
                actions = {
                    if (!answer && (mine || !task.accepted)) IconButton(onClick = { dialog = "delete" }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Eliminar tarea")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(task.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            val status = when {
                answer -> "${data.person(task.createdBy)} te propone esta tarea."
                task.requestStatus == "rejected" -> "Solicitud rechazada" + if (task.responseNote.isBlank()) "." else ": ${task.responseNote}"
                task.pending -> "Esperando la respuesta de ${data.person(task.ownerId)}."
                else -> null
            }
            if (status != null) Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.medium) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(status, color = MaterialTheme.colorScheme.onSurface)
                    if (answer) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { vm.act("Solicitud aceptada") { accept(task.id) } }, enabled = !busy) { Text("Aceptar") }
                        OutlinedButton(onClick = { vm.edit(Editing(task)) }) { Text("Modificar") }
                        OutlinedButton(onClick = { dialog = "reject" }) { Text("Rechazar") }
                    }
                }
            }

            Field("Vence", formatDue(task))
            Field("Prioridad", PRIORITIES[task.priority].orEmpty())
            if (task.category.isNotBlank()) Field("Categoría", task.category)
            if (task.recurrence != "none") Field(
                "Repetición",
                recurrenceLabel(task) + task.recurrenceUntil?.let { " hasta el ${formatDate(LocalDate.parse(it))}" }.orEmpty(),
            )
            if (task.createdBy != task.ownerId) {
                Field("Asignada por", data.person(task.createdBy))
                Field("Responsable", data.person(task.ownerId))
            }
            task.completedAt?.let { Field("Completada", formatStamp(it)) }
            if (task.description.isNotBlank()) Text(task.description, Modifier.padding(top = 8.dp))

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (mine && task.accepted) Button(
                    onClick = { vm.act(if (task.done) "Tarea reabierta" else "Tarea completada") { setDone(task.id, !task.done) } }, enabled = !busy,
                ) { Text(if (task.done) "Reabrir" else "Completar") }
                if (canEdit) OutlinedButton(onClick = { vm.edit(Editing(task)) }) { Text("Modificar") }
            }

            SectionTitle("Archivos")
            files.forEach { file ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = {
                            vm.act { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(fileLink(file)))) }
                        },
                        modifier = Modifier.weight(1f),
                    ) { Text(file.name, Modifier.fillMaxWidth()) }
                    if (mine || file.uploaderId == me) IconButton(onClick = { vm.act("Archivo quitado") { deleteAttachment(file) } }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Quitar ${file.name}")
                    }
                }
            }
            OutlinedButton(onClick = { chooser.launch("*/*") }, enabled = !busy) { Text(if (busy) "Un momento…" else "Adjuntar archivo") }

            SectionTitle("Comentarios")
            comments.forEach { comment ->
                Column(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${data.person(comment.authorId)}, ${formatStamp(comment.createdAt)}", Modifier.weight(1f),
                            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (comment.authorId == me) TextButton(onClick = { vm.act { deleteComment(comment.id) } }) { Text("Borrar") }
                    }
                    Text(comment.body)
                }
            }
            OutlinedTextField(newComment, { newComment = it.take(4000) }, Modifier.fillMaxWidth(), placeholder = { Text("Escribe un comentario") })
            OutlinedButton(
                onClick = { vm.act(onDone = { newComment = "" }) { addComment(task.id, newComment) } },
                enabled = newComment.isNotBlank() && !busy,
            ) { Text("Comentar") }
        }
    }

    if (dialog == "delete") AlertDialog(
        onDismissRequest = { dialog = null },
        title = { Text("¿Eliminar esta tarea?") },
        text = { Text("También se borrarán sus comentarios y archivos. No se puede deshacer.") },
        confirmButton = {
            TextButton(onClick = { dialog = null; vm.act("Tarea eliminada", onDone = { vm.openTask(null) }) { deleteTask(task.id) } }) { Text("Eliminar") }
        },
        dismissButton = { TextButton(onClick = { dialog = null }) { Text("Conservar") } },
    )
    if (dialog == "reject") {
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("Rechazar solicitud") },
            text = { OutlinedTextField(note, { note = it.take(1000) }, label = { Text("Motivo (opcional)") }) },
            confirmButton = {
                TextButton(onClick = { dialog = null; vm.act("Solicitud rechazada", onDone = { vm.openTask(null) }) { reject(task.id, note) } }) { Text("Rechazar") }
            },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text("Volver") } },
        )
    }
}

@Composable
private fun Field(label: String, value: String) {
    Row {
        Text(label, Modifier.width(120.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, Modifier.weight(1f))
    }
}
