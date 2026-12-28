package app.plazo.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.plazo.R

@Composable
fun LoginScreen(vm: AppViewModel, snackbar: SnackbarHostState) {
    var create by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    val busy by vm.busy.collectAsStateWithLifecycle()
    val ready = email.contains('@') && if (create) name.isNotBlank() && password.length >= 10 else password.isNotEmpty()

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
        ) {
            BrandCard()
            Text(if (create) "Crea tu cuenta" else "Entra en tus tareas", style = MaterialTheme.typography.headlineMedium)
            if (create) OutlinedTextField(
                name, { name = it.take(80) }, Modifier.fillMaxWidth(), label = { Text("Nombre") }, singleLine = true,
            )
            OutlinedTextField(
                email, { email = it.trim() }, Modifier.fillMaxWidth(), label = { Text("Correo electrónico") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            )
            OutlinedTextField(
                password, { password = it }, Modifier.fillMaxWidth(), label = { Text("Contraseña") }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                supportingText = if (create) { { Text("Mínimo 10 caracteres.") } } else null,
            )
            Button(
                onClick = { vm.act { if (create) signUp(email, password, name.trim()) else signIn(email, password) } },
                enabled = ready && !busy, modifier = Modifier.fillMaxWidth(),
            ) { Text(if (busy) "Un momento…" else if (create) "Crear cuenta" else "Entrar") }
            TextButton(onClick = { create = !create }) { Text(if (create) "Ya tengo cuenta" else "Crear una cuenta nueva") }
        }
    }
}

/** Logotipo sobre azul noche, igual en modo claro y oscuro. */
@Composable
private fun BrandCard() {
    Column(
        Modifier.fillMaxWidth().background(Color(0xFF111827), MaterialTheme.shapes.large).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Image(painterResource(R.drawable.logo), contentDescription = null, modifier = Modifier.size(84.dp))
        Row(Modifier.padding(top = 8.dp)) {
            Text("Jash", color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("Flow", color = Color(0xFFA5B4FC), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        }
        Text("Organiza. Prioriza. Avanza.", color = Color(0xFFC7D2FE), style = MaterialTheme.typography.bodyLarge)
        Text("Personal Task Manager", color = Color(0xFFCBD2E0), style = MaterialTheme.typography.bodyMedium)
    }
}
