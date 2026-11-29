package de.kleinski.greek4geeks.ui.stats

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.kleinski.greek4geeks.domain.usecase.CategoryStrength
import de.kleinski.greek4geeks.domain.usecase.ConceptStat
import de.kleinski.greek4geeks.domain.usecase.DailyActivity
import de.kleinski.greek4geeks.domain.usecase.LearningStatsSnapshot
import de.kleinski.greek4geeks.ui.theme.LocalExtendedColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(
    stats: LearningStatsSnapshot,
    onTrainModule: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onClose)
    val extended = LocalExtendedColors.current

    Scaffold(
        modifier = modifier.fillMaxSize().systemBarsPadding(),
        topBar = {
            TopAppBar(
                title = { Text("Lernprofil & Statistik") },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Zurück"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. KPI Summary Row
            item {
                Row(
                    modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiCard(
                        value = "${stats.totalReviews}",
                        label = "Antworten",
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        value = if (stats.totalReviews == 0) "–" else "${stats.accuracyPercent} %",
                        label = "Trefferquote",
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        value = "${stats.practicedConcepts}/${stats.totalConcepts}",
                        label = "Konzepte",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (stats.totalReviews == 0) {
                item {
                    Surface(
                        modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    ) {
                        Text(
                            text = "Absolviere deine erste Übungsrunde, um dein persönliches Stärken-Schwächen-Profil und deinen 14-Tage-Verlauf zu sehen.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                }
            }

            // 2. 5-Axis Radar Chart (Stärken-Schwächen-Profil)
            item {
                Surface(
                    modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Grammatik-Profil (5 Schwerpunkte)",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Kombiniert deine Trefferquote mit der aktuellen FSRS-Gedächtnisstärke.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        GrammarRadarChart(
                            categories = stats.categoryStrengths,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(250.dp)
                        )
                        // Compact legend row with exact % per pillar
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            stats.categoryStrengths.forEach { cat ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = cat.shortLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${(cat.score * 100).roundToInt()} %",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = scoreColor(cat.score, extended.correct, extended.unsure, extended.wrong)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. Top-3 Weaknesses (Actionable!)
            if (stats.topWeaknesses.isNotEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.TrendingDown,
                                    contentDescription = null,
                                    tint = extended.unsure,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Fokus-Bereiche (Schwachstellen)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            stats.topWeaknesses.forEach { stat ->
                                ConceptStatRow(
                                    stat = stat,
                                    accentColor = scoreColor(stat.strengthScore, extended.correct, extended.unsure, extended.wrong),
                                    showTrainButton = true,
                                    onTrain = { onTrainModule(stat.moduleId) }
                                )
                            }
                        }
                    }
                }
            }

            // 4. Top-3 Strengths
            if (stats.topStrengths.isNotEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.TrendingUp,
                                    contentDescription = null,
                                    tint = extended.correct,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Deine Stärken",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            stats.topStrengths.forEach { stat ->
                                ConceptStatRow(
                                    stat = stat,
                                    accentColor = extended.correct,
                                    showTrainButton = false,
                                    onTrain = {}
                                )
                            }
                        }
                    }
                }
            }

            // 5. 14-Day Activity Bar Chart
            item {
                Surface(
                    modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Letzte 14 Tage",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        DailyActivityChart(
                            days = stats.last14Days,
                            goodColor = extended.correct,
                            unsureColor = extended.unsure,
                            wrongColor = extended.wrong,
                            emptyColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LegendDot("Sicher", extended.correct)
                            LegendDot("Unsicher", extended.unsure)
                            LegendDot("Fehler", extended.wrong)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiCard(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 14.dp, horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun GrammarRadarChart(
    categories: List<CategoryStrength>,
    modifier: Modifier = Modifier
) {
    if (categories.size < 3) return
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val primaryColor = MaterialTheme.colorScheme.primary
    val fillColor = primaryColor.copy(alpha = 0.24f)

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(210.dp)) {
            val count = categories.size
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxRadius = size.minDimension / 2f * 0.86f
            val angleStep = (2.0 * PI / count).toFloat()
            val startAngle = (-PI / 2.0).toFloat()

            // Concentric guide rings (25%, 50%, 75%, 100%)
            listOf(0.25f, 0.5f, 0.75f, 1.0f).forEach { level ->
                val ringPath = Path()
                for (i in 0 until count) {
                    val angle = startAngle + i * angleStep
                    val pt = Offset(
                        center.x + maxRadius * level * cos(angle),
                        center.y + maxRadius * level * sin(angle)
                    )
                    if (i == 0) ringPath.moveTo(pt.x, pt.y) else ringPath.lineTo(pt.x, pt.y)
                }
                ringPath.close()
                drawPath(ringPath, color = gridColor, style = Stroke(width = 1.dp.toPx()))
            }

            // Spokes
            for (i in 0 until count) {
                val angle = startAngle + i * angleStep
                val end = Offset(
                    center.x + maxRadius * cos(angle),
                    center.y + maxRadius * sin(angle)
                )
                drawLine(color = gridColor, start = center, end = end, strokeWidth = 1.dp.toPx())
            }

            // Data polygon
            val dataPath = Path()
            val points = mutableListOf<Offset>()
            categories.forEachIndexed { i, cat ->
                val angle = startAngle + i * angleStep
                val r = maxRadius * cat.score.coerceIn(0.06f, 1.0f)
                val pt = Offset(center.x + r * cos(angle), center.y + r * sin(angle))
                points += pt
                if (i == 0) dataPath.moveTo(pt.x, pt.y) else dataPath.lineTo(pt.x, pt.y)
            }
            dataPath.close()
            drawPath(dataPath, color = fillColor)
            drawPath(dataPath, color = primaryColor, style = Stroke(width = 2.2.dp.toPx()))

            points.forEach { pt ->
                drawCircle(color = primaryColor, radius = 4.dp.toPx(), center = pt)
            }
        }
    }
}

@Composable
private fun ConceptStatRow(
    stat: ConceptStat,
    accentColor: Color,
    showTrainButton: Boolean,
    onTrain: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stat.conceptTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = buildString {
                        append("${stat.accuracyPercent} % Treffer")
                        if (stat.lapses > 0) append(" · ${stat.lapses}× Fehler")
                        if (stat.unsureCount > 0) append(" · ${stat.unsureCount}× unsicher")
                        if (!showTrainButton && stat.stabilityDays >= 1.0) {
                            append(" · Stabilität ${stat.stabilityDays.roundToInt()} T.")
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = accentColor
                )
            }
            if (showTrainButton) {
                Spacer(Modifier.width(8.dp))
                FilledTonalButton(
                    onClick = onTrain,
                    shape = RoundedCornerShape(999.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Rounded.FitnessCenter, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Üben", maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
private fun DailyActivityChart(
    days: List<DailyActivity>,
    goodColor: Color,
    unsureColor: Color,
    wrongColor: Color,
    emptyColor: Color
) {
    val maxDayTotal = max(1, days.maxOfOrNull { it.total } ?: 1)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            days.forEach { day ->
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    if (day.total == 0) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(emptyColor)
                        )
                    } else {
                        val barHeightDp = (96f * (day.total.toFloat() / maxDayTotal)).coerceAtLeast(10f)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(barHeightDp.dp)
                                .clip(RoundedCornerShape(4.dp))
                        ) {
                            if (day.wrongCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(day.wrongCount.toFloat())
                                        .background(wrongColor)
                                )
                            }
                            if (day.unsureCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(day.unsureCount.toFloat())
                                        .background(unsureColor)
                                )
                            }
                            if (day.goodCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(day.goodCount.toFloat())
                                        .background(goodColor)
                                )
                            }
                        }
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = days.firstOrNull()?.dayLabel.orEmpty(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Start
            )
            Text(
                text = "Heute",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End
            )
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun scoreColor(score: Float, good: Color, medium: Color, low: Color): Color = when {
    score >= 0.70f -> good
    score >= 0.35f -> medium
    else -> low
}
