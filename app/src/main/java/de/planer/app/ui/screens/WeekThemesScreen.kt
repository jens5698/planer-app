package de.planer.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.planer.app.data.TaskRepository
import de.planer.app.data.ThemeStatus
import de.planer.app.data.ThemeWithWeeks
import de.planer.app.data.themeAt
import de.planer.app.data.themeStatus
import de.planer.app.ui.components.ReorderableLists
import de.planer.app.ui.components.SectionCard
import de.planer.app.ui.components.ThemeAmber
import de.planer.app.ui.components.ThemeWeekPicker
import de.planer.app.ui.components.themeRange
import kotlinx.coroutines.launch
import java.time.LocalDate

private fun statusText(status: ThemeStatus, today: LocalDate): String = when (status) {
    ThemeStatus.Current -> "aktuell"
    ThemeStatus.Past -> "vergangen"
    ThemeStatus.Unassigned -> "nicht zugeordnet"
    is ThemeStatus.Planned -> themeRange(status.start, today) + if (status.more > 0) " (+${status.more})" else ""
}

/** Tab "Wochenthemen": alle Themen mit Status, per Griff umsortierbar. Antippen öffnet die Zeiträume. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeekThemesScreen(repository: TaskRepository, onOpenTheme: (Long) -> Unit) {
    val scope = rememberCoroutineScope()
    val loaded by remember { repository.observeThemes() }.collectAsState(initial = null)
    val themes = loaded.orEmpty()
    val today = LocalDate.now()
    var adding by rememberSaveable { mutableStateOf(false) }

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
                onClick = { adding = true },
                shape = CircleShape,
                containerColor = MaterialTheme.colorScheme.primary,
            ) { Icon(Icons.Filled.Add, contentDescription = "Thema hinzufügen") }
        },
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding)) {
            if (loaded?.isEmpty() == true) {
                item {
                    Text(
                        "Noch keine Wochenthemen. Zeiträume von Samstag bis Freitag kannst du sofort oder später zuordnen.",
                        Modifier.padding(24.dp),
                        color = MaterialTheme.colorScheme.outline,
                    )
                }
            }
            if (themes.isNotEmpty()) {
                item(key = "themes") {
                    SectionCard("Themen", themes.size, collapsed = false, onToggle = {}) {
                        ReorderableLists(
                            lists = themes,
                            idOf = { it.theme.id },
                            onReorder = { ids -> scope.launch { repository.reorderThemes(ids) } },
                        ) { item, handle ->
                            val status = themeStatus(item.starts, today)
                            ListItem(
                                leadingContent = { Icon(Icons.Outlined.Lightbulb, contentDescription = null, tint = ThemeAmber) },
                                headlineContent = { Text(item.theme.title) },
                                supportingContent = {
                                    Text(
                                        statusText(status, today),
                                        color = when (status) {
                                            ThemeStatus.Current -> ThemeAmber
                                            is ThemeStatus.Planned -> MaterialTheme.colorScheme.primary
                                            else -> MaterialTheme.colorScheme.outline
                                        },
                                    )
                                },
                                trailingContent = {
                                    Box(handle.size(48.dp), contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Filled.DragHandle,
                                            contentDescription = "Zum Verschieben ziehen",
                                            tint = MaterialTheme.colorScheme.outline,
                                        )
                                    }
                                },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                modifier = Modifier.clickable { onOpenTheme(item.theme.id) },
                            )
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(88.dp)) }
        }
    }

    if (adding) {
        NewThemeDialog(
            themes = themes,
            today = today,
            onDismiss = { adding = false },
            onSave = { title, start -> scope.launch { if (repository.addTheme(title, start)) adding = false } },
        )
    }
}

@Composable
private fun NewThemeDialog(
    themes: List<ThemeWithWeeks>,
    today: LocalDate,
    onDismiss: () -> Unit,
    onSave: (String, LocalDate?) -> Unit,
) {
    var title by rememberSaveable { mutableStateOf("") }
    var startEpochDay by rememberSaveable { mutableStateOf<Long?>(null) }
    var saving by remember { mutableStateOf(false) }
    val start = startEpochDay?.let(LocalDate::ofEpochDay)
    val taken = start != null && themeAt(themes, start) != null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Neues Wochenthema") },
        text = {
            NewThemeForm(themes, today, title, onTitle = { title = it }, start, onStart = { startEpochDay = it?.toEpochDay() })
        },
        confirmButton = {
            TextButton(
                // saving verhindert, dass ein Doppeltipp das Thema zweimal anlegt.
                onClick = { saving = true; onSave(title, start) },
                enabled = title.isNotBlank() && !taken && !saving,
            ) { Text("Speichern") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } },
    )
}

@Composable
internal fun NewThemeForm(
    themes: List<ThemeWithWeeks>,
    today: LocalDate,
    title: String,
    onTitle: (String) -> Unit,
    start: LocalDate?,
    onStart: (LocalDate?) -> Unit,
) {
    Column {
        OutlinedTextField(
            value = title,
            onValueChange = onTitle,
            label = { Text("Thema") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(16.dp))
        ThemeWeekPicker(themes, start, onSelect = onStart, today = today, optional = true)
    }
}
