package app.plazo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.plazo.data.Snapshot
import app.plazo.data.Task
import app.plazo.i18n.I18n
import app.plazo.i18n.tr
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

@Composable
fun CalendarScreen(vm: AppViewModel, data: Snapshot, me: String, canCreate: Boolean) {
    var selectedText by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var monthText by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    val selected = LocalDate.parse(selectedText)
    val month = YearMonth.parse(monthText)
    val byDay = data.tasks.filter { it.ownerId == me && it.accepted && it.dueDate != null }.groupBy { it.dueDate }
    val ofDay = byDay[selectedText].orEmpty()

    LazyColumn(
        Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    month.atDay(1).format(DateTimeFormatter.ofPattern("LLLL yyyy", I18n.locale)).replaceFirstChar { it.titlecase(I18n.locale) },
                    Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold,
                )
                IconButton(onClick = { monthText = month.minusMonths(1).toString() }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = tr("Mes anterior"))
                }
                TextButton(onClick = { monthText = YearMonth.now().toString(); selectedText = LocalDate.now().toString() }) { Text(tr("Hoy")) }
                IconButton(onClick = { monthText = month.plusMonths(1).toString() }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = tr("Mes siguiente"))
                }
            }
        }
        item { MonthGrid(month, selected, byDay) { selectedText = it.toString() } }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionTitle(formatDate(selected).replaceFirstChar { it.titlecase(I18n.locale) }, Modifier.weight(1f))
                if (canCreate) TextButton(onClick = { vm.edit(Editing(date = selectedText)) }) { Text(tr("Añadir en este día")) }
            }
        }
        if (ofDay.isEmpty()) item { Hint(tr("No vence ninguna tarea este día.")) }
        taskItems(ofDay, vm, data, me)
    }
}

@Composable
private fun MonthGrid(month: YearMonth, selected: LocalDate, byDay: Map<String?, List<Task>>, onSelect: (LocalDate) -> Unit) {
    val offset = month.atDay(1).dayOfWeek.value - 1 // lunes = 0
    val weeks = (offset + month.lengthOfMonth() + 6) / 7
    val colors = MaterialTheme.colorScheme
    val urgency = LocalUrgency.current
    Column {
        Row {
            tr("L M X J V S D").split(" ").forEach {
                Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
            }
        }
        repeat(weeks) { week ->
            Row(Modifier.fillMaxWidth()) {
                repeat(7) { column ->
                    val number = week * 7 + column - offset + 1
                    if (number !in 1..month.lengthOfMonth()) {
                        Box(Modifier.weight(1f).height(52.dp))
                    } else {
                        val date = month.atDay(number)
                        val tasks = byDay[date.toString()].orEmpty()
                        val chosen = date == selected
                        Column(
                            Modifier.weight(1f).height(52.dp).padding(2.dp).clip(MaterialTheme.shapes.small)
                                .background(if (chosen) colors.primary else Color.Transparent)
                                .clickable { onSelect(date) }
                                .semantics { contentDescription = tr("{0}, {1} tareas", formatDate(date), tasks.size) },
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                        ) {
                            val today = date == LocalDate.now()
                            Text(
                                number.toString(), fontWeight = if (today) FontWeight.Bold else FontWeight.Normal,
                                color = if (chosen) colors.onPrimary else if (today) colors.primary else colors.onSurface,
                            )
                            Row(Modifier.height(8.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                                tasks.take(3).forEach { task ->
                                    val dot = when {
                                        chosen -> colors.onPrimary
                                        task.done -> colors.outline
                                        task.overdue() || task.priority == 4 -> urgency.hot
                                        task.priority == 3 -> urgency.warm
                                        else -> colors.primary
                                    }
                                    Box(Modifier.size(6.dp).background(dot, CircleShape))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
