package app.plazo.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.plazo.R
import app.plazo.data.Notice
import app.plazo.data.Task
import app.plazo.data.localTime
import app.plazo.i18n.I18n
import app.plazo.i18n.tr
import app.plazo.reminders.Notifier
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.abs

val PRIORITIES get() = mapOf(1 to tr("Baja"), 2 to tr("Normal"), 3 to tr("Alta"), 4 to tr("Urgente"))
val ROLES get() = mapOf("admin" to tr("Administrador"), "member" to tr("Miembro"), "guest" to tr("Colaborador limitado"))
val RECURRENCES get() = mapOf(
    "none" to tr("No se repite"), "daily" to tr("Por días"), "weekly" to tr("Por semanas"), "monthly" to tr("Por meses"), "yearly" to tr("Por años"),
)

fun formatDate(date: LocalDate): String =
    date.format(DateTimeFormatter.ofPattern(if (date.year == LocalDate.now().year) "EEE d MMM" else "EEE d MMM yyyy", I18n.locale))
fun formatStamp(stamp: String): String = localTime(stamp).format(DateTimeFormatter.ofPattern("d MMM, HH:mm", I18n.locale))
fun formatDue(task: Task): String =
    task.due?.let { date -> formatDate(date) + task.dueTime?.let { ", ${it.take(5)}" }.orEmpty() } ?: tr("Sin fecha límite")

fun recurrenceLabel(task: Task): String {
    val single = task.recurrenceInterval == 1
    val text = when (task.recurrence) {
        "daily" -> if (single) "Cada día" else "Cada {0} días"
        "weekly" -> if (single) "Cada semana" else "Cada {0} semanas"
        "monthly" -> if (single) "Cada mes" else "Cada {0} meses"
        "yearly" -> if (single) "Cada año" else "Cada {0} años"
        else -> return ""
    }
    return tr(text, task.recurrenceInterval)
}

/** Texto de un aviso en el idioma actual. Los anteriores a 003_idiomas.sql solo existen en español. */
fun noticeText(notice: Notice): String {
    val data = notice.data ?: return notice.message
    val text = when (notice.type) {
        "task_request" -> "{0} te propone: {1}"
        "task_accepted" -> if (data.changed) "{0} ha aceptado con cambios: {1}" else "{0} ha aceptado: {1}"
        "task_rejected" -> "{0} ha rechazado: {1}"
        "task_done" -> "{0} ha completado: {1}"
        "task_modified" -> "{0} ha modificado: {1}"
        "comment" -> "{0} ha comentado en: {1}"
        "user_pending" -> "{0} quiere acceder. Apruébalo en Configuración."
        else -> return notice.message
    }
    val base = tr(text, data.actor, data.title)
    val due = data.due ?: return if (data.note == null) base else "$base (${data.note})"
    return tr("{0} (vence el {1})", base, formatDate(LocalDate.parse(due)))
}

/** Botón que despliega una lista de opciones. */
@Composable
fun <T> Picker(value: T, options: Map<T, String>, modifier: Modifier = Modifier, enabled: Boolean = true, onChange: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedButton(
            onClick = { open = true }, enabled = enabled, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
            Text(options[value].orEmpty(), Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { (key, label) ->
                DropdownMenuItem(text = { Text(label) }, onClick = { open = false; onChange(key) })
            }
        }
    }
}

/** Cuenta atrás: días restantes y las tres marcas de aviso (7, 3 y 1 día). */
@Composable
fun Countdown(task: Task) {
    val urgency = LocalUrgency.current
    val colors = MaterialTheme.colorScheme
    val days = if (task.done) null else task.daysLeft()
    val late = task.overdue()
    val (ink, background) = when {
        days == null -> colors.onSurfaceVariant to Color.Transparent
        late || days <= 1 -> urgency.hot to urgency.hotBg
        days <= 3 -> urgency.warm to urgency.warmBg
        days <= 7 -> colors.primary to Color.Transparent
        else -> colors.onSurfaceVariant to Color.Transparent
    }
    Column(
        Modifier.width(74.dp).fillMaxHeight().background(background).padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        if (days == null) {
            Text("–", color = ink)
        } else {
            Text(abs(days).toString(), color = if (days > 7) colors.onSurface else ink,
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                when { days == -1 -> tr("día tarde"); days < 0 -> tr("días tarde"); days == 1 -> tr("día"); else -> tr("días") },
                color = ink, style = MaterialTheme.typography.labelMedium, maxLines = 1,
            )
            Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                listOf(7, 3, 1).forEach { mark ->
                    Box(Modifier.size(13.dp, 3.dp).background(if (days <= mark) ink else colors.outlineVariant, RoundedCornerShape(2.dp)))
                }
            }
        }
    }
}

@Composable
fun TaskCard(task: Task, detail: String?, onToggle: (() -> Unit)?, onOpen: () -> Unit) {
    val urgency = LocalUrgency.current
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.height(IntrinsicSize.Min).clickable(onClick = onOpen), verticalAlignment = Alignment.CenterVertically) {
            Countdown(task)
            if (onToggle != null) Checkbox(checked = task.done, onCheckedChange = { onToggle() })
            Column(Modifier.weight(1f).padding(start = if (onToggle == null) 14.dp else 0.dp, end = 14.dp, top = 12.dp, bottom = 12.dp)) {
                Text(
                    task.title, fontWeight = FontWeight.SemiBold, maxLines = 3, overflow = TextOverflow.Ellipsis,
                    textDecoration = if (task.done) TextDecoration.LineThrough else null,
                )
                val moment = if (task.done && task.completedAt != null) tr("Completada el {0}", formatStamp(task.completedAt)) else formatDue(task)
                val parts = listOf(moment, task.category, recurrenceLabel(task), detail.orEmpty()).filter { it.isNotBlank() }
                Text(parts.joinToString(", "), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                if (task.priority >= 3) Text(
                    tr("Prioridad {0}", PRIORITIES[task.priority].orEmpty().lowercase()), fontWeight = FontWeight.SemiBold,
                    color = if (task.priority == 4) urgency.hot else urgency.warm, style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.padding(top = 18.dp, bottom = 6.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
}

@Composable
fun Hint(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Campo de contraseña con el ojo para mostrarla u ocultarla. Siempre empieza oculta. */
@Composable
fun PasswordField(value: String, label: String, hint: String? = null, onChange: (String) -> Unit) {
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value, onChange, Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        supportingText = if (hint == null) null else { { Text(hint) } },
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(
                    painterResource(if (visible) R.drawable.ic_eye_off else R.drawable.ic_eye),
                    contentDescription = if (visible) tr("Ocultar contraseña") else tr("Mostrar contraseña"),
                )
            }
        },
    )
}

/** Cambia el idioma y vuelve a crear la pantalla para aplicarlo en todas partes. */
@Composable
fun LanguagePicker(modifier: Modifier = Modifier) {
    val activity = LocalContext.current as? ComponentActivity
    val names = mapOf("auto" to tr("Como el sistema"), "es" to "Español", "ca" to "Català", "en" to "English")
    Picker(I18n.setting, I18n.OPTIONS.associateWith { names[it].orEmpty() }, modifier) { value ->
        activity?.let {
            I18n.save(it, value)
            Notifier.createChannels(it)
            it.recreate()
        }
    }
}
