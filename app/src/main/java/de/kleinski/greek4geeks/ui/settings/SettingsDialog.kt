package de.kleinski.greek4geeks.ui.settings

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.kleinski.greek4geeks.BuildConfig
import de.kleinski.greek4geeks.core.audio.TtsAvailability
import de.kleinski.greek4geeks.domain.model.AppSettings
import de.kleinski.greek4geeks.domain.model.DarkModePreference
import de.kleinski.greek4geeks.domain.model.ThemeSource

@Composable
fun SettingsDialog(
    settings: AppSettings,
    ttsAvailability: TtsAvailability,
    contentVersion: String,
    schemaVersion: String,
    isUsingCachedContent: Boolean,
    isSyncingContent: Boolean,
    syncStatusMessage: String?,
    isProcessingBackup: Boolean,
    backupStatusMessage: String?,
    onSetThemeSource: (ThemeSource) -> Unit,
    onSetDarkMode: (DarkModePreference) -> Unit,
    onSetDeepDiveDefault: (Boolean) -> Unit,
    onSetTtsRate: (Float) -> Unit,
    onSetSfxEnabled: (Boolean) -> Unit,
    onTestTts: () -> Unit,
    onSyncContent: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onReplayOnboarding: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Einstellungen") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Farbschema", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = settings.themeSource == ThemeSource.AEGEAN,
                        onClick = { onSetThemeSource(ThemeSource.AEGEAN) },
                        label = { Text("Ägäis") }
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        FilterChip(
                            selected = settings.themeSource == ThemeSource.DYNAMIC,
                            onClick = { onSetThemeSource(ThemeSource.DYNAMIC) },
                            label = { Text("Material You") }
                        )
                    }
                }

                Text("Helligkeit", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        DarkModePreference.SYSTEM to "System",
                        DarkModePreference.LIGHT to "Hell",
                        DarkModePreference.DARK to "Dunkel"
                    ).forEach { (pref, label) ->
                        FilterChip(
                            selected = settings.darkMode == pref,
                            onClick = { onSetDarkMode(pref) },
                            label = { Text(label) }
                        )
                    }
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Vertiefung standardmäßig zeigen", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Linguistische Details & Terminologie direkt aufklappen",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.deepDiveByDefault,
                        onCheckedChange = onSetDeepDiveDefault
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Feedback-Töne", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Dezente Töne bei richtig / falsch",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.sfxEnabled,
                        onCheckedChange = onSetSfxEnabled
                    )
                }

                HorizontalDivider()

                Text("Aussprache (Android TTS el-GR)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                val ttsStatusText = when (ttsAvailability) {
                    TtsAvailability.READY -> "Griechische TTS-Stimme bereit"
                    TtsAvailability.INITIALIZING -> "Initialisiere Sprachausgabe…"
                    TtsAvailability.GREEK_VOICE_MISSING -> "Griechische Stimme fehlt – bitte in Android-TTS-Einstellungen nachladen."
                    TtsAvailability.UNAVAILABLE -> "Text-to-Speech auf diesem Gerät nicht verfügbar."
                }
                Text(
                    text = ttsStatusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0.75f to "0.75×", 0.92f to "Normal", 1.05f to "1.05×").forEach { (rate, label) ->
                        FilterChip(
                            selected = kotlin.math.abs(settings.ttsSpeechRate - rate) < 0.05f,
                            onClick = { onSetTtsRate(rate) },
                            label = { Text(label) }
                        )
                    }
                }

                OutlinedButton(
                    onClick = onTestTts,
                    enabled = ttsAvailability == TtsAvailability.READY,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null)
                    Spacer(Modifier.padding(horizontal = 4.dp))
                    Text("Test: Καλημέρα!")
                }

                HorizontalDivider()
                Text(
                    text = "Lerninhalte (GitHub-Update)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Aktiver Stand: Content v$contentVersion (${if (isUsingCachedContent) "Online-Update" else "App-Paket"})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = onSyncContent,
                    enabled = !isSyncingContent,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    if (isSyncingContent) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(Icons.Rounded.CloudDownload, contentDescription = null)
                    }
                    Spacer(Modifier.padding(horizontal = 4.dp))
                    Text(if (isSyncingContent) "Prüfe GitHub…" else "Nach neuen Inhalten suchen")
                }
                if (!syncStatusMessage.isNullOrBlank()) {
                    Text(
                        text = syncStatusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                HorizontalDivider()
                Text(
                    text = "Lernstand sichern (JSON-Backup)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Sichert SRS-Karten, Lernverlauf, gelesene Module und Einstellungen als JSON-Datei.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onExportBackup,
                        enabled = !isProcessingBackup,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        if (isProcessingBackup) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Rounded.FileUpload, contentDescription = null)
                        }
                        Spacer(Modifier.padding(horizontal = 4.dp))
                        Text("Exportieren")
                    }
                    OutlinedButton(
                        onClick = onImportBackup,
                        enabled = !isProcessingBackup,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Icon(Icons.Rounded.FileDownload, contentDescription = null)
                        Spacer(Modifier.padding(horizontal = 4.dp))
                        Text("Importieren")
                    }
                }
                if (!backupStatusMessage.isNullOrBlank()) {
                    Text(
                        text = backupStatusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                HorizontalDivider()
                OutlinedButton(
                    onClick = onReplayOnboarding,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text("Einführung erneut anzeigen")
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "greek4geeks v${BuildConfig.VERSION_NAME} · Content v$contentVersion · Schema v$schemaVersion",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Schließen")
            }
        }
    )
}
