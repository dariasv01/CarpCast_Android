package com.david.carpcast.journal

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.res.stringResource
import com.david.carpcast.R
import com.david.carpcast.ui.FieldCard
import java.util.Locale

@Composable
fun JournalStatisticsCard(sessions: List<FishingSession>) {
    val stats = remember(sessions) { journalStatistics(sessions) }
    var expanded by remember { mutableStateOf(false) }
    FieldCard {
        Text(stringResource(R.string.v3_statistics), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.v3_statistics_summary, stats.sessions, stats.catches, stats.sessionsWithoutCatches))
        if (stats.weighedCatches > 0) {
            Text(stringResource(R.string.v3_recorded_weight, stats.recordedWeightKg, stats.weighedCatches))
            Text(stringResource(R.string.v3_largest_catch, stats.largestCatchKg!!))
        }
        if (stats.catches > 0) {
            TextButton(onClick = { expanded = !expanded }) {
                Text(stringResource(if (expanded) R.string.v3_hide_statistics else R.string.v3_show_statistics))
            }
            if (expanded) {
                Text(stringResource(R.string.v3_statistics_hint), style = MaterialTheme.typography.bodySmall)
                Text(stringResource(R.string.v3_by_species), style = MaterialTheme.typography.titleSmall)
                stats.bySpecies.forEach { (id, count) -> Text("${speciesName(id)}: $count") }
                Text(stringResource(R.string.v3_by_month), style = MaterialTheme.typography.titleSmall)
                stats.byMonth.forEach { (month, count) -> Text("$month: $count") }
                Text(stringResource(R.string.v3_by_hour), style = MaterialTheme.typography.titleSmall)
                stats.byHour.forEach { (hour, count) -> Text(String.format(Locale.getDefault(), "%02d:00–%02d:59: %d", hour, hour, count)) }
                if (stats.byBait.isNotEmpty()) {
                    Text(stringResource(R.string.v3_by_bait), style = MaterialTheme.typography.titleSmall)
                    stats.byBait.forEach { (bait, count) -> Text("$bait: $count") }
                }
                if (stats.byTechnique.isNotEmpty()) {
                    Text(stringResource(R.string.v3_by_technique), style = MaterialTheme.typography.titleSmall)
                    stats.byTechnique.forEach { (technique, count) -> Text("$technique: $count") }
                }
            }
        }
    }
}
