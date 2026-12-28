package app.plazo.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import app.plazo.data.Profile
import app.plazo.data.Snapshot
import app.plazo.i18n.tr

@Composable
fun PeopleScreen(vm: AppViewModel, data: Snapshot, me: String, role: String) {
    val context = LocalContext.current
    val theme by vm.theme.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    var password by remember { mutableStateOf("") }
    val others = data.profiles.filter { it.id != me && it.active }

    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(tr("Personas y ajustes"), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)

        val unread = data.notices.count { it.readAt == null }
        SectionTitle(if (unread > 0) tr("Avisos ({0} sin leer)", unread) else tr("Avisos"))
        if (data.notices.isEmpty()) Hint(tr("Aquí verás solicitudes, respuestas y comentarios."))
        data.notices.take(10).forEach { notice ->
            val exists = data.tasks.any { it.id == notice.taskId }
            Column(Modifier.fillMaxWidth().clickable(enabled = exists) { vm.openTask(notice.taskId) }.padding(vertical = 6.dp)) {
                Text(noticeText(notice), fontWeight = if (notice.readAt == null) FontWeight.SemiBold else FontWeight.Normal)
                Text(formatStamp(notice.createdAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (unread > 0) TextButton(onClick = { vm.act { markNoticesRead() } }) { Text(tr("Marcar como leídos")) }

        SectionTitle(tr("Quién puede asignarme tareas"))
        Hint(if (others.isEmpty()) tr("Aún no hay más personas con acceso.") else tr("Lo que te propongan llegará como solicitud: tú decides si la aceptas."))
        others.forEach { person ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                PersonName(person, Modifier.weight(1f))
                Switch(
                    checked = data.permissions.any { it.ownerId == me && it.granteeId == person.id }, enabled = !busy,
                    onCheckedChange = { allowed -> vm.act { setAllowed(person.id, allowed) } },
                )
            }
        }

        if (role == "admin") {
            SectionTitle(tr("Usuarios y roles"))
            Hint(tr("Los miembros crean y asignan tareas. Los colaboradores limitados solo reciben, completan y comentan."))
            data.profiles.sortedBy { it.active }.forEach { person ->
                PersonName(person, Modifier.padding(top = 8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Picker(person.role, ROLES, Modifier.weight(1f), enabled = !busy) { value -> vm.act(tr("Rol actualizado")) { setRole(person.id, value) } }
                    if (person.id != me) OutlinedButton(
                        onClick = { vm.act(if (person.active) tr("Acceso retirado") else tr("Acceso concedido")) { setActive(person.id, !person.active) } },
                        enabled = !busy,
                    ) { Text(if (person.active) tr("Retirar acceso") else tr("Dar acceso")) }
                }
            }
        }

        SectionTitle(tr("Avisos en segundo plano"))
        Hint(tr("Si llegan tarde, quita la restricción de batería a JashFlow en los ajustes de Android."))
        OutlinedButton(onClick = { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }) { Text(tr("Ajustes de batería")) }

        SectionTitle(tr("Aspecto"))
        Picker(theme, mapOf("auto" to tr("Como el sistema"), "light" to tr("Claro"), "dark" to tr("Oscuro"))) { vm.setTheme(it) }

        SectionTitle(tr("Idioma"))
        LanguagePicker()

        SectionTitle(tr("Tu cuenta"))
        data.profiles.find { it.id == me }?.let { PersonName(it) }
        PasswordField(password, tr("Nueva contraseña"), tr("Mínimo 10 caracteres.")) { password = it }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { vm.act(tr("Contraseña cambiada"), onDone = { password = "" }) { changePassword(password) } },
                enabled = password.length >= 10 && !busy,
            ) { Text(tr("Cambiar contraseña")) }
            OutlinedButton(onClick = vm::signOut) { Text(tr("Cerrar sesión")) }
        }
    }
}

@Composable
private fun PersonName(person: Profile, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(person.name, fontWeight = FontWeight.Medium)
        Text(
            person.email + if (person.active) "" else " (${tr("sin acceso")})",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
