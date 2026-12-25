package de.planer.app.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.planer.app.data.ThemePeriod
import de.planer.app.data.themeEnd
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

val ThemeAmber = Color(0xFFFFB300)

private val themeDay = DateTimeFormatter.ofPattern("EE, d. MMM", Locale.GERMAN)
private val themeDayYear = DateTimeFormatter.ofPattern("EE, d. MMM yyyy", Locale.GERMAN)

/** "Sa., 26. Dez. – Fr., 1. Jan. 2027" (Jahr nur, wenn nicht das aktuelle). */
fun themeRange(start: LocalDate, today: LocalDate = LocalDate.now()): String {
    fun f(d: LocalDate) = d.format(if (d.year == today.year) themeDay else themeDayYear)
    return "${f(start)} – ${f(themeEnd(start))}"
}

/** Karte ganz oben in den Terminansichten mit dem Wochenthema bzw. den Themen der gezeigten Wochen. */
@Composable
fun ThemeCard(themes: List<ThemePeriod>) {
    if (themes.isEmpty()) return
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Column(Modifier.padding(vertical = 8.dp)) {
            themes.forEach { theme ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Lightbulb, contentDescription = null, tint = ThemeAmber, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (themes.size == 1) "Wochenthema" else "Wochenthema · ${themeRange(theme.start)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.outline,
                        )
                        Text(theme.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
