package io.github.figlerg.echo.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.figlerg.echo.data.Category
import io.github.figlerg.echo.data.Exercise
import io.github.figlerg.echo.data.Score

@Composable
fun HomeScreen(
    scores: Map<Exercise, Score>,
    onOpen: (Category) -> Unit,
    onKnowledge: () -> Unit,
    onStrudel: () -> Unit,
    onSettings: () -> Unit,
) {
    ScreenScaffold(title = "Echo", onBack = null) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Spacer(Modifier.height(4.dp))
            for (category in Category.entries) {
                val score = Exercise.of(category).fold(Score()) { sum, exercise -> sum + (scores[exercise] ?: Score()) }
                ScoreCard(
                    title = category.title,
                    subtitle = if (score.total == 0) category.hint else "${score.correct} von ${score.total} richtig",
                    score = score,
                    onClick = { onOpen(category) },
                )
                Spacer(Modifier.height(10.dp))
            }
            LinkCard("Grundwissen", "Blockflöte, Klavier, Gitarre zum Nachlesen", onKnowledge)
            Spacer(Modifier.height(10.dp))
            LinkCard("Strudel", "Musik als Code: Grundlagen, Techno, Drum and Bass, Industrial", onStrudel)
        }
        OutlinedButton(onClick = onSettings, modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp).height(56.dp)) {
            Text("Einstellungen und Statistik")
        }
    }
}

/** Card leading to a page without a score: a title and one line of context. */
@Composable
private fun LinkCard(title: String, subtitle: String, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(horizontal = 20.dp, vertical = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Card with a title, one line of context and the hit rate on the right. */
@Composable
fun ScoreCard(title: String, subtitle: String, score: Score, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 88.dp).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleLarge)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                score.percent?.let { "$it %" } ?: "–",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}
