package de.kleinski.greek4geeks.ui.drill

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.kleinski.greek4geeks.domain.usecase.QuickDrillCard
import de.kleinski.greek4geeks.ui.theme.GreekSentenceStyle
import de.kleinski.greek4geeks.ui.theme.LocalExtendedColors

@Composable
fun QuickDrillScreen(
    title: String,
    cards: List<QuickDrillCard>,
    onSpeak: (String) -> Unit,
    onPracticeSpeak: (String, String?) -> Unit,
    onPlayFeedbackSfx: (Boolean) -> Unit,
    onRestart: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onClose)

    val extended = LocalExtendedColors.current
    var currentIndex by remember(cards) { mutableIntStateOf(0) }
    var correctCount by remember(cards) { mutableIntStateOf(0) }
    var autoSpeak by remember { mutableStateOf(true) }
    var selectedOption by remember(cards, currentIndex) { mutableStateOf<String?>(null) }

    if (cards.isEmpty()) {
        Box(
            modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).systemBarsPadding(),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                Text("Keine Drill-Karten für diese Auswahl gefunden.")
                Spacer(Modifier.height(12.dp))
                Button(onClick = onClose) { Text("Zurück") }
            }
        }
        return
    }

    if (currentIndex >= cards.size) {
        val pct = (correctCount * 100) / cards.size.coerceAtLeast(1)
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .systemBarsPadding(),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .padding(20.dp),
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Bolt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Schnell-Drill fertig!",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = "$correctCount von ${cards.size} richtig ($pct %) · $title",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Kurze, gemischte Wiederholungen verankern Endungen direkt im Sprachgefühl.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = onClose,
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Fertig")
                        }
                        Button(
                            onClick = onRestart,
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Neue Runde")
                        }
                    }
                }
            }
        }
        return
    }

    val card = cards[currentIndex]
    val answered = selectedOption != null
    val isCorrect = selectedOption == card.correctAnswer

    LaunchedEffect(card.id) {
        val audioPrompt = card.audioPromptText
        if (!audioPrompt.isNullOrBlank()) {
            onSpeak(audioPrompt)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Beenden",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                LinearProgressIndicator(
                    progress = { (currentIndex.toFloat() / cards.size.coerceAtLeast(1)).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .weight(1f)
                        .height(7.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "${currentIndex + 1}/${cards.size}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                IconButton(onClick = { autoSpeak = !autoSpeak }) {
                    Icon(
                        imageVector = if (autoSpeak) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                        contentDescription = "Auto-Vorlesen umschalten",
                        tint = if (autoSpeak) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Prompt & Options
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Praxis · $title",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.tertiary
                )

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = card.lemmaHeader,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = card.promptLine,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center
                        )
                        if (!card.germanCue.isNullOrBlank()) {
                            Text(
                                text = "«${card.germanCue}»",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                        }
                        if (!card.audioPromptText.isNullOrBlank()) {
                            OutlinedButton(
                                onClick = { onSpeak(card.audioPromptText) },
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Anhören")
                            }
                        }
                    }
                }

                // 2x2 Options Grid
                val rows = card.options.chunked(2)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    rows.forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { option ->
                                val isSelected = selectedOption == option
                                val isRightOpt = option == card.correctAnswer
                                val bg = when {
                                    !answered -> MaterialTheme.colorScheme.surfaceContainerLow
                                    isRightOpt -> extended.correctContainer
                                    isSelected -> extended.wrongContainer
                                    else -> MaterialTheme.colorScheme.surfaceContainerLow
                                }
                                val border = when {
                                    !answered -> MaterialTheme.colorScheme.outlineVariant
                                    isRightOpt -> extended.correct
                                    isSelected -> extended.wrong
                                    else -> MaterialTheme.colorScheme.outlineVariant
                                }
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable(enabled = !answered) {
                                            selectedOption = option
                                            val ok = option == card.correctAnswer
                                            if (ok) correctCount++
                                            onPlayFeedbackSfx(ok)
                                            if (autoSpeak) onSpeak(card.speakText)
                                        },
                                    shape = RoundedCornerShape(14.dp),
                                    color = bg,
                                    border = BorderStroke(if (isSelected || (answered && isRightOpt)) 2.dp else 1.dp, border)
                                ) {
                                    Box(
                                        modifier = Modifier.padding(vertical = 18.dp, horizontal = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = option,
                                            style = GreekSentenceStyle.copy(fontWeight = FontWeight.Medium),
                                            textAlign = TextAlign.Center,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }

            // Instant Feedback Strip
            if (answered) {
                val bg = if (isCorrect) extended.correctContainer else extended.wrongContainer
                val fg = if (isCorrect) extended.onCorrectContainer else extended.onWrongContainer
                Surface(
                    color = bg,
                    shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (isCorrect) Icons.Rounded.Check else Icons.Rounded.Close,
                                contentDescription = null,
                                tint = fg
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (isCorrect) "Richtig: ${card.correctAnswer}" else "Richtig wäre: ${card.correctAnswer}",
                                style = MaterialTheme.typography.titleMedium,
                                color = fg,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { onSpeak(card.speakText) }) {
                                Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "Vorlesen", tint = fg)
                            }
                            IconButton(onClick = { onPracticeSpeak(card.speakText, card.germanCue) }) {
                                Icon(Icons.Rounded.Mic, contentDescription = "Nachsprechen", tint = fg)
                            }
                        }
                        if (!card.note.isNullOrBlank()) {
                            Text(
                                text = card.note,
                                style = MaterialTheme.typography.bodySmall,
                                color = fg.copy(alpha = 0.9f)
                            )
                        }
                        Button(
                            onClick = { currentIndex++ },
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Weiter")
                        }
                    }
                }
            }
        }
    }
}
