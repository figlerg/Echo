package at.gigler.musictheorytrainer.ui

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import at.gigler.musictheorytrainer.data.BackupFiles
import at.gigler.musictheorytrainer.data.Options
import at.gigler.musictheorytrainer.data.Settings
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun SettingsScreen(
    settings: Settings,
    onChange: ((Settings) -> Settings) -> Unit,
    onStats: () -> Unit,
    backup: BackupFiles,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var importFrom by remember { mutableStateOf<Uri?>(null) }
    fun say(text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching { backup.write(uri) }.onSuccess { say("Daten gespeichert") }.onFailure { say(it.message ?: "Speichern fehlgeschlagen") }
            }
        }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> importFrom = uri }

    ScreenScaffold("Einstellungen", onBack) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Options.general.forEach { OptionRow(it, settings, onChange) }
            Text(
                "Alles Übungsspezifische stellst du in der Übung selbst unter Optionen ein.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 20.dp),
            )
            Spacer(Modifier.height(24.dp))
            OutlinedButton(onClick = onStats, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                Text("Statistik und Übungszeit")
            }
            Spacer(Modifier.height(24.dp))
            OutlinedButton(
                onClick = { exporter.launch("musiktheorie-${LocalDate.now()}.txt") },
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) { Text("Daten exportieren") }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { importer.launch(arrayOf("text/*", "application/octet-stream")) },
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) { Text("Daten importieren") }
            Text(
                "Einstellungen, Zähler, Bestwerte und das ganze Übungs-Log als Textdatei, zum Beispiel für ein neues Handy.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
            Spacer(Modifier.height(16.dp))
        }
    }
    importFrom?.let { uri ->
        AlertDialog(
            onDismissRequest = { importFrom = null },
            title = { Text("Daten importieren?") },
            text = { Text("Einstellungen, Zähler und Bestwerte werden durch die aus der Datei ersetzt. Das Übungs-Log wird ergänzt, doppelte Einträge kommen nicht dazu.") },
            confirmButton = {
                TextButton(onClick = {
                    importFrom = null
                    scope.launch {
                        runCatching { backup.read(uri) }
                            .onSuccess { say("Importiert, $it Antworten neu im Log") }
                            .onFailure { say(it.message ?: "Import fehlgeschlagen") }
                    }
                }) { Text("Importieren") }
            },
            dismissButton = { TextButton(onClick = { importFrom = null }) { Text("Abbrechen") } },
        )
    }
}
