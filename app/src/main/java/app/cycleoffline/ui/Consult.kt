package app.cycleoffline.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cycleoffline.data.ConsultGuide
import app.cycleoffline.data.ConsultQa

/**
 * Ask Selvane — offline guide (UX Wave 2, roadmap #14).
 *
 * Deliberately honest: a written, searchable Q&A guide bundled in the app.
 * The header avatar is a decorative auto-downloaded loop, not a persona
 * and not AI; no typing theatre. Every
 * answer ends with what to log / what's commonly normal / when to see a
 * clinician, and the disclaimer stays visible.
 */
@Composable
fun ConsultScreen(
    initialTopic: String = "All",
    onBack: () -> Unit,
) {
    var topic by remember { mutableStateOf(initialTopic) }
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<ConsultQa?>(null) }
    val topics = listOf("All") + ConsultGuide.topics
    val visible = ConsultGuide.search(query, topic)

    val current = selected
    if (current != null) {
        ConsultAnswer(current, onBack = { selected = null })
        return
    }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
        item {
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                BackLink(onBack)
                Spacer(Modifier.weight(1f))
                            }
            Spacer(Modifier.height(8.dp))
            Eyebrow("Guide on this phone · ${ConsultGuide.all.size} answers")
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                AvatarLoop(Modifier.size(56.dp))
                Spacer(Modifier.size(16.dp))
                Text("Ask Selvane", style = MaterialTheme.typography.headlineLarge)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Written answers, kept on your phone. Not an AI, not a clinician — " +
                    "a calm guide for the questions that arrive at 2am.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(16.dp))
            DisclaimerCard()
            Spacer(Modifier.height(20.dp))
            SearchPill(query, { query = it }, "Search questions")
            Spacer(Modifier.height(16.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                topics.forEach { t ->
                    val sel = topic == t
                    Box(
                        Modifier.heightIn(min = 48.dp).clip(Radius.Pill)
                            .background(if (sel) Brand.PlumDeep else MaterialTheme.colorScheme.surface)
                            .border(1.dp, if (sel) Brand.RoseSoft.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant, Radius.Pill)
                            .clickable { topic = t }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            t, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium,
                            // Selected sits on PlumDeep: RoseSoft, not PlumInk (was dark-on-dark).
                            color = if (sel) Brand.RoseSoft else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                if (visible.size == 1) "1 answer" else "${visible.size} answers",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(8.dp))
        }
        if (visible.isEmpty()) {
            item {
                EmptyState(
                    "No answers match that yet",
                    "Try a shorter search, or browse a topic above. " +
                        "If your question feels urgent, contact a clinician rather than searching.",
                )
                Spacer(Modifier.height(16.dp))
            }
        } else {
            items(visible, key = { it.id }) { qa ->
                Column(
                    Modifier.fillMaxWidth().clickable { selected = qa }
                        .padding(vertical = 16.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Eyebrow(qa.topic)
                            Spacer(Modifier.height(8.dp))
                            Text(
                                qa.question, style = MaterialTheme.typography.titleLarge,
                            )
                        }
                        Spacer(Modifier.size(12.dp))
                        Icon(
                            SelvaneIcons.ArrowForward,
                            contentDescription = "Read answer",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
                Box(
                    Modifier.fillMaxWidth().height(1.dp)
                        .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.18f))
                )
            }
        }
        item {
            Spacer(Modifier.height(20.dp))
            Text(
                "Written answers, bundled in the app. Nothing here needs the internet.",
                color = Brand.RoseSoft, style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun DisclaimerCard() {
    PlumCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(12.dp).clip(CircleShape).background(Brand.Apricot)
            )
            Spacer(Modifier.size(12.dp))
            Eyebrow("Please read", color = Brand.Apricot)
        }
        Spacer(Modifier.height(12.dp))
        Text(
            ConsultGuide.DISCLAIMER,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ConsultAnswer(qa: ConsultQa, onBack: () -> Unit) {
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
        item {
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                BackLink(onBack)
                Spacer(Modifier.weight(1f))
                            }
            Spacer(Modifier.height(16.dp))
            Eyebrow(qa.topic)
            Spacer(Modifier.height(12.dp))
            Text(
                qa.question,                style = MaterialTheme.typography.headlineMedium,
            )
            Spacer(Modifier.height(16.dp))
            Text(qa.answer, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(24.dp))
            AnswerSection("What to log", qa.whatToLog, Brand.Violet)
            Spacer(Modifier.height(16.dp))
            AnswerSection("What's commonly normal", qa.commonlyNormal, Brand.RoseGold)
            Spacer(Modifier.height(16.dp))
            AnswerSection("When to see a clinician", qa.seeClinician, Brand.Apricot)
            Spacer(Modifier.height(24.dp))
            DisclaimerCard()
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun AnswerSection(
    title: String,
    body: String,
    accent: androidx.compose.ui.graphics.Color,
) {
    PlumCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(12.dp).clip(CircleShape).background(accent))
            Spacer(Modifier.size(12.dp))
            Eyebrow(title, color = accent)
        }
        Spacer(Modifier.height(12.dp))
        Text(body, style = MaterialTheme.typography.bodyLarge)
    }
}
