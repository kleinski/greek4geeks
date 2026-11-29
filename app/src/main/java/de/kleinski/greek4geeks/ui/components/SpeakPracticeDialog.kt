package de.kleinski.greek4geeks.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.kleinski.greek4geeks.core.audio.GreekSpeechRecognizer
import de.kleinski.greek4geeks.core.audio.SpeechListenState
import de.kleinski.greek4geeks.domain.usecase.SpeechEvaluation
import de.kleinski.greek4geeks.domain.usecase.SpeechMatchEvaluator
import de.kleinski.greek4geeks.ui.theme.GreekSentenceStyle
import de.kleinski.greek4geeks.ui.theme.LocalExtendedColors
import kotlin.math.roundToInt

data class SpeakPracticeRequest(
    val targetEl: String,
    val translationDe: String? = null
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpeakPracticeDialog(
    request: SpeakPracticeRequest,
    onSpeakTarget: (String) -> Unit,
    onPlayFeedbackSfx: (Boolean) -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val extended = LocalExtendedColors.current
    val recognizer = remember(context) { GreekSpeechRecognizer(context) }
    val listenState by recognizer.state.collectAsStateWithLifecycle()
    var permissionDenied by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionDenied = false
            recognizer.startListening()
        } else {
            permissionDenied = true
        }
    }

    DisposableEffect(recognizer) {
        onDispose { recognizer.destroy() }
    }

    val evaluation: SpeechEvaluation? = remember(listenState, request.targetEl) {
        (listenState as? SpeechListenState.Recognized)?.let { rec ->
            SpeechMatchEvaluator.evaluate(request.targetEl, rec.text)
        }
    }

    LaunchedEffect(listenState) {
        if (listenState is SpeechListenState.Recognized && evaluation != null) {
            onPlayFeedbackSfx(evaluation.passed)
        }
    }

    fun startMic() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            recognizer.startListening()
        } else {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    AlertDialog(
        onDismissRequest = {
            recognizer.destroy()
            onDismiss()
        },
        title = { Text("Laut nachsprechen") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = request.targetEl,
                            style = GreekSentenceStyle,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (!request.translationDe.isNullOrBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = request.translationDe,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onSpeakTarget(request.targetEl) },
                        shape = RoundedCornerShape(999.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Anhören", maxLines = 1, softWrap = false)
                    }

                    val isListening = listenState is SpeechListenState.Listening
                    Button(
                        onClick = { if (isListening) recognizer.stop() else startMic() },
                        shape = RoundedCornerShape(999.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        colors = if (isListening) {
                            ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary)
                        } else {
                            ButtonDefaults.buttonColors()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (isListening) "Stopp" else "Sprechen", maxLines = 1, softWrap = false)
                    }
                }

                if (permissionDenied) {
                    Text(
                        text = "Bitte erlaube den Mikrofon-Zugriff in den Android-Einstellungen, um nachzusprechen.",
                        style = MaterialTheme.typography.bodySmall,
                        color = extended.wrong
                    )
                }

                when (val s = listenState) {
                    is SpeechListenState.Idle -> {
                        Text(
                            text = "Tippe auf «Sprechen» und lies den griechischen Satz laut vor.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    is SpeechListenState.Listening -> {
                        Text(
                            text = "Ich höre zu… sprich jetzt deutlich auf Griechisch.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    is SpeechListenState.Error -> {
                        Text(
                            text = s.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = extended.wrong
                        )
                    }
                    is SpeechListenState.Recognized -> {
                        evaluation?.let { eval ->
                            val pct = (eval.score * 100).roundToInt()
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (eval.passed) extended.correctContainer else extended.wrongContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = if (eval.passed) "Super! ($pct % erkannt)" else "Fast ($pct % erkannt) – probier es nochmal",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (eval.passed) extended.onCorrectContainer else extended.onWrongContainer
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        eval.wordMatches.forEach { wm ->
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = if (wm.matched) {
                                                    extended.correct.copy(alpha = 0.2f)
                                                } else {
                                                    extended.wrong.copy(alpha = 0.2f)
                                                },
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (wm.matched) extended.correct else extended.wrong
                                                )
                                            ) {
                                                Text(
                                                    text = wm.expectedWord,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = "Erkannt: «${eval.recognizedText}»",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                recognizer.destroy()
                onDismiss()
            }) {
                Text("Schließen")
            }
        }
    )
}
