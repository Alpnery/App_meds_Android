package pt.appmeds.medicacao.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import pt.appmeds.medicacao.data.Medication
import pt.appmeds.medicacao.domain.ScheduleRules
import pt.appmeds.medicacao.domain.Severity

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier.padding(top = 16.dp, bottom = 8.dp),
    )
}

@Composable
fun severityColor(severity: Severity): Color = when (severity) {
    Severity.SEVERE -> MaterialTheme.colorScheme.error
    Severity.MODERATE -> Color(0xFFB26A00)
    Severity.CAUTION -> MaterialTheme.colorScheme.tertiary
}

/** Cartão de aviso com cor conforme a gravidade. */
@Composable
fun AlertCard(severity: Severity, title: String, body: String?, modifier: Modifier = Modifier) {
    val color = severityColor(severity)
    Card(
        modifier = modifier.fillMaxWidth().padding(vertical = 4.dp),
        colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.10f)),
    ) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Filled.Warning, contentDescription = severity.label, tint = color)
            Column {
                Text(title, fontWeight = FontWeight.SemiBold, color = color)
                if (!body.isNullOrBlank()) Text(body, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** "1 comprimido", "2 cápsulas", "0,5 comprimido". */
fun unitsText(units: Double, form: String): String {
    val n = ScheduleRules.formatNumber(units)
    val f = form.ifBlank { "unidade" }
    if (units <= 1.0) return "$n $f"
    val plural = when {
        f.endsWith("ão") -> f.dropLast(2) + "ões"
        f.endsWith("l") -> f.dropLast(1) + "is"
        f.endsWith("s") -> f
        f.contains(' ') -> f.substringBefore(' ') + "s " + f.substringAfter(' ')
        else -> f + "s"
    }
    return "$n $plural"
}

fun medTitle(med: Medication): String =
    listOf(med.name, med.strength).filter { it.isNotBlank() }.joinToString(" ")

@Composable
fun EmptyState(text: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
