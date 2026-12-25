package de.planer.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.planer.app.data.ThemeWithWeeks
import de.planer.app.data.themeAt
import de.planer.app.data.themeEnd
import de.planer.app.data.themeWeekStart
import de.planer.app.data.upcomingSaturdays
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val pickDay = DateTimeFormatter.ofPattern("EEEE, d. MMMM yyyy", Locale.GERMAN)

/**
 * Auswahl des Anfangstags (immer Samstag) per Auswahlmenü oder Kalender; das Ende ist der Freitag danach.
 * Ist die gewählte Woche schon vergeben, erscheint eine Fehlermeldung.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeWeekPicker(
    themes: List<ThemeWithWeeks>,
    start: LocalDate?,
    onSelect: (LocalDate?) -> Unit,
    today: LocalDate,
    /** Bietet zusätzlich "Ohne Zeitraum" an. */
    optional: Boolean,
) {
    var menuOpen by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    val options = (upcomingSaturdays(today, 12) + listOfNotNull(start)).distinct().sorted()

    Column {
        Text(
            if (optional) "Anfangstag (Samstag, optional)" else "Anfangstag (Samstag)",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.outline,
        )
        Box {
            Row(
                Modifier.fillMaxWidth().clickable { menuOpen = true }.padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    start?.format(pickDay) ?: if (optional) "Ohne Zeitraum" else "Bitte wählen",
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Icon(Icons.Filled.ArrowDropDown, contentDescription = "Anfangstag wählen")
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                if (optional) {
                    DropdownMenuItem(
                        text = { Text("Ohne Zeitraum", fontWeight = if (start == null) FontWeight.Bold else null) },
                        onClick = { onSelect(null); menuOpen = false },
                    )
                }
                DropdownMenuItem(
                    text = { Text("Im Kalender wählen …") },
                    leadingIcon = { Icon(Icons.Outlined.CalendarMonth, contentDescription = null) },
                    onClick = { menuOpen = false; picking = true },
                )
                HorizontalDivider()
                options.forEach { sat ->
                    DropdownMenuItem(
                        text = { Text(sat.format(pickDay), fontWeight = if (sat == start) FontWeight.Bold else null) },
                        onClick = { onSelect(sat); menuOpen = false },
                    )
                }
            }
        }
        if (start != null) {
            val owner = themeAt(themes, start)
            Text(
                if (owner == null) "Endet am ${themeEnd(start).format(pickDay)}"
                else "Dieser Zeitraum ist schon mit dem Thema „${owner.title}“ belegt. Bitte wähle einen anderen.",
                style = MaterialTheme.typography.bodyMedium,
                color = if (owner == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
            )
        }
    }

    if (picking) {
        // DatePicker rechnet in UTC-Mitternacht; nur Samstage sind wählbar.
        val state = rememberDatePickerState(
            initialSelectedDateMillis = (start ?: themeWeekStart(today)).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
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
                        onSelect(themeWeekStart(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()))
                    }
                    picking = false
                }) { Text("Übernehmen") }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text("Abbrechen") } },
        ) { DatePicker(state, title = { Text("Anfangstag (Samstag)", Modifier.padding(start = 24.dp, top = 16.dp)) }) }
    }
}
