package de.kleinski.greek4geeks.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

private data class WizardPage(
    val icon: ImageVector,
    val title: String,
    val body: String,
    val tip: String
)

private val WizardPages = listOf(
    WizardPage(
        icon = Icons.Rounded.School,
        title = "Willkommen bei greek4geeks",
        body = "Hier vertiefst du systematisch die neugriechische Grammatik – Verb-Aspekt, Passiv, Fälle und kurze Pronomen. Alle Module sind sofort frei zugänglich.",
        tip = "Kein Zwang, keine Sperren: Starte einfach beim Thema, das dich gerade bremst."
    ),
    WizardPage(
        icon = Icons.Rounded.AutoAwesome,
        title = "Kompakt, Vertiefung & Glossar",
        body = "Jedes Kapitel startet kompakt mit klaren Faustregeln. Über den Schalter «Vertiefung» blendest du sprachwissenschaftliche Details ein.",
        tip = "Unbekannter Fachbegriff wie «Aorist»? Das ?-Symbol oben öffnet jederzeit das Kurz-Glossar."
    ),
    WizardPage(
        icon = Icons.Rounded.MenuBook,
        title = "Tabellen auf Deutsch & Alphabet",
        body = "In allen Grammatik-Tabellen kannst du deutsche Entsprechungen direkt einblenden oder als Übersicht öffnen. Unter «Nachschlagen» findest du auch alle 24 griechischen Buchstaben mit Lautbeispielen.",
        tip = "Tippe in Tabellen auf beliebige Wörter oder Buchstaben, um sie dir vorlesen zu lassen."
    ),
    WizardPage(
        icon = Icons.AutoMirrored.Rounded.VolumeUp,
        title = "Smart wiederholen (FSRS)",
        body = "Nach jeder Aufgabe plant FSRS automatisch den optimalen Wiederholungszeitpunkt. Hast du nur geraten, tippe nach einer richtigen Antwort auf «War unsicher».",
        tip = "Farbschema (Ägäis oder Material You) und Sprechtempo stellst du oben im Zahnrad ein."
    )
)

@Composable
fun OnboardingWizardDialog(
    onFinish: () -> Unit
) {
    var pageIndex by remember { mutableIntStateOf(0) }
    val page = WizardPages[pageIndex]
    val isLast = pageIndex == WizardPages.lastIndex

    AlertDialog(
        onDismissRequest = onFinish,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = page.icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    text = page.title,
                    style = MaterialTheme.typography.titleLarge
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = page.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = page.tip,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WizardPages.indices.forEach { idx ->
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .size(if (idx == pageIndex) 10.dp else 7.dp)
                                .clip(CircleShape)
                                .background(
                                    if (idx == pageIndex) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant
                                )
                        )
                    }
                }
            }
        },
        dismissButton = {
            if (pageIndex == 0) {
                TextButton(onClick = onFinish) {
                    Text("Überspringen")
                }
            } else {
                TextButton(onClick = { pageIndex-- }) {
                    Text("Zurück")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isLast) onFinish() else pageIndex++
                },
                shape = RoundedCornerShape(999.dp)
            ) {
                Text(if (isLast) "Los geht’s" else "Weiter")
            }
        }
    )
}
