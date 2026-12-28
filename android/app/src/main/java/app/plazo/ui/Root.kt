package app.plazo.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import app.plazo.data.Snapshot
import app.plazo.i18n.tr
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class Tab(val label: String, val icon: ImageVector)

private val TABS = listOf(
    Tab("Tareas", Icons.AutoMirrored.Filled.List),
    Tab("Calendario", Icons.Filled.DateRange),
    Tab("Solicitudes", Icons.Filled.Email),
    Tab("Historial", Icons.Filled.CheckCircle),
    Tab("Configuración", Icons.Filled.Settings),
)

@Composable
fun Root(vm: AppViewModel) {
    val session by vm.session.collectAsStateWithLifecycle()
    val data by vm.data.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(message) {
        message?.let {
            // Primero se libera el mensaje para que otro igual vuelva a mostrarse.
            launch { snackbar.showSnackbar(it) }
            delay(4000)
            vm.message.value = null
        }
    }

    val user = session?.user?.id
    if (user == null) {
        LoginScreen(vm, snackbar)
        return
    }

    // Con la app abierta los cambios llegan en directo, con un repaso cada 30 segundos por si
    // se corta la conexión. Con la app cerrada se encarga SyncWorker.
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(user) {
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            launch { vm.live() }
            while (true) {
                vm.refresh()
                delay(30_000)
            }
        }
    }
    AskNotificationPermission()

    val me = data.profiles.find { it.id == user }
    when {
        me == null -> Waiting(tr("Sincronizando…"), tr("Si tarda, comprueba la conexión a internet."), vm)
        !me.active -> Waiting(tr("Tu cuenta espera aprobación"), tr("Un administrador tiene que darte acceso."), vm)
        else -> Home(vm, data, user, me.role, snackbar)
    }
}

@Composable
private fun Home(vm: AppViewModel, data: Snapshot, me: String, role: String, snackbar: SnackbarHostState) {
    val openId by vm.openTaskId.collectAsStateWithLifecycle()
    val editing by vm.editing.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }

    // Conserva la búsqueda y la posición de cada pestaña al volver de una tarea.
    val tabState = rememberSaveableStateHolder()

    val target = editing
    val task = data.tasks.find { it.id == openId }
    if (target != null) {
        BackHandler { vm.edit(null) }
        TaskEditorScreen(vm, data, me, target, snackbar)
        return
    }
    if (task != null) {
        BackHandler { vm.openTask(null) }
        TaskDetailScreen(vm, data, me, task, snackbar)
        return
    }
    BackHandler(enabled = tab != 0) { tab = 0 }

    val requests = data.tasks.count { it.ownerId == me && it.pending }
    val waiting = if (role == "admin") data.profiles.count { !it.active } else 0
    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            if (role != "guest" && tab < 2) ExtendedFloatingActionButton(
                onClick = { vm.edit(Editing()) },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(tr("Nueva tarea")) },
                containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary,
            )
        },
        bottomBar = {
            NavigationBar {
                TABS.forEachIndexed { index, item ->
                    val count = when (index) { 2 -> requests; 4 -> waiting; else -> 0 }
                    NavigationBarItem(
                        selected = tab == index,
                        onClick = { tab = index },
                        icon = {
                            BadgedBox(badge = { if (count > 0) Badge { Text(count.toString()) } }) {
                                Icon(item.icon, contentDescription = null)
                            }
                        },
                        label = { Text(tr(item.label), maxLines = 1, softWrap = false, fontSize = 10.sp, letterSpacing = 0.sp) },
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            tabState.SaveableStateProvider(tab) {
                when (tab) {
                    0 -> TasksScreen(vm, data, me)
                    1 -> CalendarScreen(vm, data, me, canCreate = role != "guest")
                    2 -> RequestsScreen(vm, data, me)
                    3 -> HistoryScreen(vm, data, me)
                    else -> PeopleScreen(vm, data, me, role)
                }
            }
        }
    }
}

@Composable
private fun Waiting(title: String, text: String, vm: AppViewModel) {
    Scaffold { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Hint(text)
            Button(onClick = { vm.act { } }) { Text(tr("Comprobar ahora")) }
            OutlinedButton(onClick = vm::signOut) { Text(tr("Cerrar sesión")) }
        }
    }
}

@Composable
private fun AskNotificationPermission() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) { launcher.launch(Manifest.permission.POST_NOTIFICATIONS) }
}
