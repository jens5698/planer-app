package de.planer.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.planer.app.data.TaskRepository
import de.planer.app.data.ThemeDefinition
import de.planer.app.data.themeAt
import de.planer.app.data.themeWeekStart
import de.planer.app.data.upcomingSaturdays
import de.planer.app.ui.components.ReorderableLists
import de.planer.app.ui.components.SectionCard
import de.planer.app.ui.components.ThemeWeekPicker
import de.planer.app.ui.components.themeRange
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Ein Wochenthema mit Definitionsliste und allen Zeiträumen (aktuell, künftig, vergangen). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeDetailScreen(repository: TaskRepository, themeId: Long, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val themes by remember { repository.observeThemes() }.collectAsState(initial = emptyList())
    val item = themes.firstOrNull { it.theme.id == themeId }
    val today = LocalDate.now()
    val thisWeek = themeWeekStart(today)

    val definitions by remember(themeId) { repository.observeDefinitions(themeId) }.collectAsState(initial = emptyList())
    // null = kein Dialog, id 0 = neuer Punkt.
    var editing by remember { mutableStateOf<ThemeDefinition?>(null) }

    var adding by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf<LocalDate?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(item?.theme?.title.orEmpty(), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück") }
                },
                actions = {
                    IconButton(onClick = { renaming = true }) { Icon(Icons.Filled.Edit, contentDescription = "Thema umbenennen") }
                    IconButton(onClick = { deleting = true }) { Icon(Icons.Outlined.Delete, contentDescription = "Thema löschen") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { adding = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Zeitraum") },
                containerColor = MaterialTheme.colorScheme.primary,
            )
        },
    ) { padding ->
        if (item == null) return@Scaffold
        val starts = item.starts
        val sections = listOf(
            "Aktuell" to starts.filter { it == thisWeek },
            "Künftig" to starts.filter { it.isAfter(thisWeek) },
            "Vergangen" to starts.filter { it.isBefore(thisWeek) }.reversed(),
        )
        LazyColumn(Modifier.fillMaxSize().padding(padding)) {
            item(key = "Definition") {
                SectionCard("Definition", definitions.size, collapsed = false, onToggle = {}) {
                    ReorderableLists(
                        lists = definitions,
                        idOf = { it.id },
                        onReorder = { ids -> scope.launch { repository.reorderDefinitions(ids) } },
                    ) { definition, handle ->
                        ListItem(
                            headlineContent = { Text(definition.text) },
                            trailingContent = {
                                Box(handle.size(48.dp), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.DragHandle, contentDescription = "Zum Verschieben ziehen", tint = MaterialTheme.colorScheme.outline)
                                }
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier.clickable { editing = definition },
                        )
                    }
                    Row(
                        Modifier.fillMaxWidth()
                            .clickable { editing = ThemeDefinition(themeId = themeId, text = "") }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(14.dp))
                        Text("Punkt hinzufügen", color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            sections.forEach { (title, weeks) ->
                // "Vergangen" steht immer da, auch wenn es noch nichts zu zeigen gibt.
                if (weeks.isEmpty() && title != "Vergangen") return@forEach
                item(key = title) {
                    SectionCard(title, weeks.size, collapsed = false, onToggle = {}) {
                        if (weeks.isEmpty()) {
                            Text(
                                "Keine vergangenen Zeiträume.",
                                Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                                color = MaterialTheme.colorScheme.outline,
                            )
                        }
                        weeks.forEach { start ->
                            ListItem(
                                headlineContent = { Text(themeRange(start, today)) },
                                trailingContent = {
                                    IconButton(onClick = { removing = start }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Zeitraum entfernen", tint = MaterialTheme.colorScheme.outline)
                                    }
                                },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            )
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(88.dp)) }
        }
    }

    if (item == null) return

    if (adding) {
        // Vorschlag: die nächste freie Woche.
        var start by remember { mutableStateOf(upcomingSaturdays(today, 12).firstOrNull { themeAt(themes, it) == null }) }
        var saving by remember { mutableStateOf(false) }
        val chosen = start
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text("Zeitraum zuordnen") },
            text = { ThemeWeekPicker(themes, chosen, onSelect = { start = it }, today = today, optional = false) },
            confirmButton = {
                TextButton(
                    enabled = chosen != null && !saving && themeAt(themes, chosen) == null,
                    onClick = {
                        saving = true
                        scope.launch {
                            if (chosen != null && repository.addThemeWeek(themeId, chosen)) adding = false else saving = false
                        }
                    },
                ) { Text("Zuordnen") }
            },
            dismissButton = { TextButton(onClick = { adding = false }) { Text("Abbrechen") } },
        )
    }

    editing?.let { definition ->
        var text by remember(definition) { mutableStateOf(definition.text) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(if (definition.id == 0L) "Neuer Punkt" else "Punkt bearbeiten") },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Beschreibung") },
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(enabled = text.isNotBlank(), onClick = {
                    editing = null
                    scope.launch {
                        if (definition.id == 0L) repository.addDefinition(themeId, text)
                        else repository.updateDefinition(definition.id, text)
                    }
                }) { Text("Speichern") }
            },
            dismissButton = {
                Row {
                    if (definition.id != 0L) {
                        TextButton(onClick = {
                            editing = null
                            scope.launch { repository.deleteDefinition(definition.id) }
                        }) { Text("Löschen", color = MaterialTheme.colorScheme.error) }
                    }
                    TextButton(onClick = { editing = null }) { Text("Abbrechen") }
                }
            },
        )
    }

    if (renaming) {
        var title by remember { mutableStateOf(item.theme.title) }
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text("Thema umbenennen") },
            text = {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Thema") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(enabled = title.isNotBlank(), onClick = {
                    renaming = false
                    scope.launch { repository.renameTheme(themeId, title) }
                }) { Text("Speichern") }
            },
            dismissButton = { TextButton(onClick = { renaming = false }) { Text("Abbrechen") } },
        )
    }

    removing?.let { start ->
        ConfirmDialog(
            title = "Zeitraum entfernen?",
            text = "${themeRange(start, today)} gehört dann nicht mehr zu „${item.theme.title}“.",
            confirm = "Entfernen",
            onDismiss = { removing = null },
            onConfirm = { removing = null; scope.launch { repository.removeThemeWeek(themeId, start) } },
        )
    }

    if (deleting) {
        ConfirmDialog(
            title = "Thema löschen?",
            text = "„${item.theme.title}“ wird mit Definitionsliste und allen Zeiträumen gelöscht, auch den vergangenen.",
            confirm = "Löschen",
            onDismiss = { deleting = false },
            onConfirm = { deleting = false; scope.launch { repository.deleteTheme(item.theme); onBack() } },
        )
    }
}

@Composable
private fun ConfirmDialog(title: String, text: String, confirm: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirm, color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } },
    )
}
