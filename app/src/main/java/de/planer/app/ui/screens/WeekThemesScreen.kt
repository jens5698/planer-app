package de.planer.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.planer.app.data.TaskRepository
import de.planer.app.data.WeekTheme
import de.planer.app.data.themeEnd
import de.planer.app.data.themeWeekStart
import de.planer.app.data.upcomingSaturdays
import de.planer.app.ui.components.SectionCard
import de.planer.app.ui.components.ThemeAmber
import de.planer.app.ui.components.themeRange
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val pickDay = DateTimeFormatter.ofPattern("EEEE, d. MMMM yyyy", Locale.GERMAN)

/** Tab "Wochenthemen": Themen anlegen, ändern und löschen, gruppiert nach Aktuell / Geplant / Vergangen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeekThemesScreen(repository: TaskRepository) {
    val scope = rememberCoroutineScope()
    val themes by remember { repository.observeThemes() }.collectAsState(initial = emptyList())
    val today = LocalDate.now()
    // null = kein Dialog, id 0 = neues Thema.
    var editing by remember { mutableStateOf<WeekTheme?>(null) }
    var collapsed by rememberSaveable { mutableStateOf(listOf("past")) }

    val current = themes.filter { it.isActiveOn(today) }.sortedBy { it.id }
    val planned = themes.filter { it.start.isAfter(today) }.sortedBy { it.startEpochDay }
    val past = themes.filter { it.end.isBefore(today) }.sortedByDescending { it.startEpochDay }
    val groups = listOf(
        Triple("current", "Aktuell", current),
        Triple("planned", "Geplant", planned),
        Triple("past", "Vergangen", past),
    ).filter { it.third.isNotEmpty() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Wochenthemen", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editing = WeekTheme(title = "", startEpochDay = themeWeekStart(today).toEpochDay()) },
                shape = CircleShape,
                containerColor = MaterialTheme.colorScheme.primary,
            ) { Icon(Icons.Filled.Add, contentDescription = "Thema hinzufügen") }
        },
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding)) {
            if (groups.isEmpty()) {
                item {
                    Text(
                        "Noch keine Wochenthemen. Ein Thema gilt von Samstag bis Freitag und steht dann oben in Heute, Planung und Kalender.",
                        Modifier.padding(24.dp),
                        color = MaterialTheme.colorScheme.outline,
                    )
                }
            }
            groups.forEach { (key, title, list) ->
                item(key = key) {
                    val isCollapsed = key in collapsed
                    SectionCard(title, list.size, isCollapsed, onToggle = {
                        collapsed = if (isCollapsed) collapsed - key else collapsed + key
                    }) {
                        list.forEach { theme -> ThemeRow(theme, today, onClick = { editing = theme }) }
                    }
                }
            }
            item { Spacer(Modifier.height(88.dp)) }
        }
    }

    editing?.let { theme ->
        ThemeDialog(
            initial = theme,
            today = today,
            onDismiss = { editing = null },
            onSave = { saved -> editing = null; scope.launch { repository.saveTheme(saved) } },
            onDelete = { editing = null; scope.launch { repository.deleteTheme(theme) } },
        )
    }
}

@Composable
private fun ThemeRow(theme: WeekTheme, today: LocalDate, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Lightbulb, contentDescription = null, tint = ThemeAmber, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(theme.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Text(themeRange(theme, today), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Bezeichnung eingeben, Anfangstag (Samstag) per Auswahlmenü oder Kalender wählen; Ende ist der Freitag danach. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ThemeDialog(
    initial: WeekTheme,
    today: LocalDate,
    onDismiss: () -> Unit,
    onSave: (WeekTheme) -> Unit,
    onDelete: () -> Unit,
) {
    var title by rememberSaveable { mutableStateOf(initial.title) }
    var startEpochDay by rememberSaveable { mutableStateOf(initial.startEpochDay) }
    var menuOpen by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    val start = LocalDate.ofEpochDay(startEpochDay)
    val options = (upcomingSaturdays(today, 12) + start).distinct().sorted()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id == 0L) "Neues Wochenthema" else "Wochenthema bearbeiten") },
        text = {
            Column {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Thema") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(16.dp))
                Text("Anfangstag (Samstag)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.outline)
                Box {
                    Row(
                        Modifier.fillMaxWidth().clickable { menuOpen = true }.padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(start.format(pickDay), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                        Icon(Icons.Filled.ArrowDropDown, contentDescription = "Anfangstag wählen")
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        options.forEach { sat ->
                            DropdownMenuItem(
                                text = { Text(sat.format(pickDay), fontWeight = if (sat == start) FontWeight.Bold else null) },
                                onClick = { startEpochDay = sat.toEpochDay(); menuOpen = false },
                            )
                        }
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("Anderer Samstag im Kalender …") },
                            leadingIcon = { Icon(Icons.Outlined.CalendarMonth, contentDescription = null) },
                            onClick = { menuOpen = false; picking = true },
                        )
                    }
                }
                Text(
                    "Endet am ${themeEnd(start).format(pickDay)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(initial.copy(title = title, startEpochDay = startEpochDay)) },
                enabled = title.isNotBlank(),
            ) { Text("Speichern") }
        },
        dismissButton = {
            Row {
                if (initial.id != 0L) {
                    IconButton(onClick = onDelete) { Icon(Icons.Outlined.Delete, contentDescription = "Thema löschen") }
                }
                TextButton(onClick = onDismiss) { Text("Abbrechen") }
            }
        },
    )

    if (picking) {
        // DatePicker rechnet in UTC-Mitternacht; nur Samstage sind wählbar.
        val state = rememberDatePickerState(
            initialSelectedDateMillis = start.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) =
                    Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).dayOfWeek == DayOfWeek.SATURDAY
            },
        )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        startEpochDay = themeWeekStart(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()).toEpochDay()
                    }
                    picking = false
                }) { Text("Übernehmen") }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text("Abbrechen") } },
        ) { DatePicker(state, title = { Text("Anfangstag (Samstag)", Modifier.padding(start = 24.dp, top = 16.dp)) }) }
    }
}
