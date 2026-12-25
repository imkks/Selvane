package app.cycleoffline.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cycleoffline.data.Content
import app.cycleoffline.data.Repository
import app.cycleoffline.health.CyclePhase
import app.cycleoffline.health.CyclePrediction
import app.cycleoffline.health.GestationalAge
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.cos
import kotlin.math.sin

/**
 * Selvane Home — matched to the Stitch Moonphase Plum design:
 * wordmark + mode pill, greeting, orbital moon-phase ring with legend,
 * next-period / fertile cards, insight card, rose log CTA + chips,
 * tool tiles, privacy note.
 */
@Composable
fun HomeScreen(
    settings: Settings,
    prediction: CyclePrediction,
    gestational: GestationalAge,
    dueDate: LocalDate,
    repo: Repository,
    onMode: (Mode) -> Unit,
    onLog: () -> Unit,
    onWellbeing: () -> Unit,
    onCalendar: () -> Unit,
    onProfile: () -> Unit,
    onPeriodStarted: () -> Unit,
) {
    val today = LocalDate.now()
    val greeting = when (LocalTime.now().hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..21 -> "Good evening"
        else -> "Good night"
    }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 22.dp)) {
        item {
            Spacer(Modifier.height(20.dp))
            SelvaneHeader(settings, onMode, onProfile)
            Spacer(Modifier.height(26.dp))
            if (settings.mode != Mode.PREGNANCY) {
                Text(
                    greeting + if (settings.userName.isNotBlank()) ", ${settings.userName}" else "",
                    style = MaterialTheme.typography.headlineLarge,
                )
                Text(
                    today.format(DateTimeFormatter.ofPattern("EEEE, d MMMM")),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            Spacer(Modifier.height(8.dp))
        }
        if (settings.mode == Mode.PREGNANCY) {
            item { PregnancyHome(settings, gestational, dueDate, repo, onProfile) }
        } else {
            item {
                OrbitalRing(settings, prediction)
                // Legend
                Row(
                    Modifier.fillMaxWidth().padding(top = 6.dp),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    LegendDot(Brand.RoseGold, "Period")
                    Spacer(Modifier.size(18.dp))
                    LegendDot(Brand.Violet, "Fertile window")
                    Spacer(Modifier.size(18.dp))
                    LegendDot(Brand.Apricot, "Today")
                }
                Spacer(Modifier.height(20.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    InfoCard(
                        title = "Next period",
                        value = prediction.nextPeriodStart.format(shortFmt),
                        sub = "in ${prediction.daysUntilNextPeriod} days",
                        subColor = Brand.RoseGold,
                        modifier = Modifier.weight(1f),
                    )
                    InfoCard(
                        title = "Fertile window",
                        value = "${prediction.fertileStart.format(shortFmt)} – ${prediction.fertileEnd.format(shortFmt)}",
                        valueSize = 22,
                        sub = "peak ${prediction.ovulationDay.format(shortFmt)}",
                        subColor = Brand.Violet,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (settings.mode == Mode.TTC) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Conception chance today: " +
                            listOf("Low", "Medium", "High", "Peak")[prediction.conceptionLevel] +
                            " (estimate only)",
                        color = Brand.Apricot,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
        item {
            Spacer(Modifier.height(14.dp))
            Card(
                Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(Modifier.padding(22.dp)) {
                    Text("Today's insight", color = Brand.Apricot, style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(10.dp))
                    Text(insightTitle(prediction.phase), style = MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.height(10.dp))
                    var insightExpanded by remember { mutableStateOf(false) }
                    Text(
                        Content.dailyInsight(prediction.phase.name, settings.mode.key),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = if (insightExpanded) Int.MAX_VALUE else 2,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        if (insightExpanded) "Read less" else "Read more",
                        color = Brand.RoseGold, fontWeight = FontWeight.Medium, fontSize = 15.sp,
                        modifier = Modifier.clickable { insightExpanded = !insightExpanded },
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = onLog,
                modifier = Modifier.fillMaxWidth().height(58.dp),
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Brand.RoseGold,
                    contentColor = Brand.PlumInk,
                ),
            ) { Text("+   Log today's symptoms", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
            ) {
                listOf("Mood", "Flow", "Sleep").forEach { chip ->
                    FilterChip(selected = false, onClick = onLog, label = { Text(chip) },
                        modifier = Modifier.padding(horizontal = 4.dp))
                }
            }
            if (settings.mode != Mode.PREGNANCY) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TextButton(onClick = onPeriodStarted) { Text("My period started today") }
                }
            }
            Spacer(Modifier.height(14.dp))
            Text("Your tools", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ToolTile(Icons.Filled.DateRange, "Calendar", Brand.RoseGold, Modifier.weight(1f), onCalendar)
                ToolTile(Icons.Filled.CheckCircle, "Habits", Brand.Violet, Modifier.weight(1f), onWellbeing)
                ToolTile(null, "Breath", Brand.Apricot, Modifier.weight(1f), onWellbeing)
                ToolTile(Icons.Filled.Star, "Affirmations", Brand.RoseSoft, Modifier.weight(1f), onWellbeing)
            }
            Spacer(Modifier.height(22.dp))
            PrivacyNote()
            Spacer(Modifier.height(28.dp))
        }
    }
}

private fun insightTitle(phase: CyclePhase): String = when (phase) {
    CyclePhase.PERIOD -> "Rest is productive too"
    CyclePhase.FOLLICULAR -> "Energy often rises before ovulation"
    CyclePhase.FERTILE -> "Your fertile window is open"
    CyclePhase.OVULATION -> "Ovulation is estimated today"
    CyclePhase.LUTEAL -> "A steadier, inward phase"
    CyclePhase.LATE -> "Your period may arrive any day"
}

@Composable
private fun LegendDot(color: androidx.compose.ui.graphics.Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(9.dp).clip(CircleShape).background(color))
        Spacer(Modifier.size(6.dp))
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun InfoCard(
    title: String, value: String, sub: String,
    subColor: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier,
    valueSize: Int = 27,
) {
    Card(
        modifier,
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(20.dp)) {
            Text(title, color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(26.dp))
            Text(value, fontFamily = FontFamily.Serif, fontSize = valueSize.sp, lineHeight = (valueSize + 5).sp, maxLines = 1, softWrap = false)
            Spacer(Modifier.height(6.dp))
            Text(sub, color = subColor, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun ToolTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector?, label: String, color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier, onClick: () -> Unit,
) {
    Card(
        modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 16.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = label, tint = color, modifier = Modifier.size(26.dp))
            } else {
                Text("≈", color = color, fontSize = 26.sp) // breath waves
            }
            Spacer(Modifier.height(8.dp))
            Text(label, fontSize = 12.sp, textAlign = TextAlign.Center, maxLines = 1)
        }
    }
}

/** Orbital cycle ring: thin track, rose period arc, violet fertile arc,
 *  apricot today moon with glow, moon-phase dots around the orbit. */
@Composable
fun OrbitalRing(settings: Settings, prediction: CyclePrediction) {
    val cycle = settings.cycleLength.coerceAtLeast(1)
    val cycleStart = prediction.nextPeriodStart.minusDays(cycle.toLong())
    val fertileOffset = ChronoUnit.DAYS.between(cycleStart, prediction.fertileStart).toFloat()
    val fertileSpan = (ChronoUnit.DAYS.between(prediction.fertileStart, prediction.fertileEnd) + 1).toFloat()
    val todayFrac = (prediction.cycleDay - 1).toFloat() / cycle
    val trackColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
    val dotColor = MaterialTheme.colorScheme.onSurfaceVariant
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(Modifier.size(308.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = 2.dp.toPx()
                val inset = 14.dp.toPx()
                val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
                val topLeft = Offset(inset, inset)
                // Track
                drawArc(trackColor, -90f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
                // Period arc (rose)
                drawArc(
                    Brand.RoseGold, -90f, 360f * settings.periodLength / cycle, false,
                    topLeft, arcSize, style = Stroke(5.dp.toPx(), cap = StrokeCap.Round),
                )
                // Fertile arc (violet)
                drawArc(
                    Brand.Violet, -90f + 360f * fertileOffset / cycle, 360f * fertileSpan / cycle,
                    false, topLeft, arcSize, style = Stroke(5.dp.toPx(), cap = StrokeCap.Round),
                )
                val center = Offset(size.width / 2, size.height / 2)
                val radius = arcSize.width / 2
                // Moon-phase dots at 8 orbit points
                for (i in 0 until 8) {
                    val angle = Math.toRadians(-90.0 + i * 45.0)
                    val pos = Offset(
                        center.x + (radius * cos(angle)).toFloat(),
                        center.y + (radius * sin(angle)).toFloat(),
                    )
                    drawCircle(dotColor.copy(alpha = 0.55f), radius = 3.dp.toPx(), center = pos)
                }
                // Today moon with glow
                val angle = Math.toRadians(-90.0 + todayFrac * 360.0)
                val todayPos = Offset(
                    center.x + (radius * cos(angle)).toFloat(),
                    center.y + (radius * sin(angle)).toFloat(),
                )
                drawCircle(Brand.Apricot.copy(alpha = 0.25f), radius = 16.dp.toPx(), center = todayPos)
                drawCircle(Brand.Apricot, radius = 7.dp.toPx(), center = todayPos)
                drawCircle(Brand.PlumInk.copy(alpha = 0.35f), radius = 5.dp.toPx(),
                    center = todayPos + Offset(3.dp.toPx(), -2.dp.toPx()))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Day ${prediction.cycleDay}", fontFamily = FontFamily.Serif, fontSize = 54.sp)
                Text(
                    phaseLabel(prediction.phase) + " phase",
                    color = Brand.RoseGold, fontSize = 17.sp, fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Ovulation estimated ${prediction.ovulationDay.format(shortFmt)}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}
