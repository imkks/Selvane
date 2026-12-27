package app.cycleoffline.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.cycleoffline.R
import app.cycleoffline.data.ConsultContent
import app.cycleoffline.data.ConsultGroup
import app.cycleoffline.data.ConsultGuide
import app.cycleoffline.data.ConsultNode
import app.cycleoffline.data.ConsultQa

/**
 * Ask Selvane — offline guide (Waves E/F integration).
 *
 * Deliberately honest: written answers bundled in the app, not an AI and
 * not a clinician. The Wave E library (252 branching answers in 18 topic
 * groups) is the front door: group shelf, starter questions, then
 * follow-ups that branch without returning to a list. The original 150
 * answers stay reachable through search, labelled as earlier answers.
 * Every answer ends with what to log / what's commonly normal / when to
 * see a clinician, and the disclaimer stays visible.
 */
@Composable
fun ConsultScreen(
    initialTopic: String = "All",
    onBack: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var group by remember { mutableStateOf<ConsultGroup?>(null) }
    var node by remember { mutableStateOf<ConsultNode?>(null) }
    var legacy by remember { mutableStateOf<ConsultQa?>(null) }

    // The group that matches where she is comes first on the shelf.
    val suggestedGroupId = when (initialTopic) {
        "Trying to conceive" -> "trying-and-waiting"
        "Pregnancy" -> "pregnancy-early"
        "Wellbeing" -> "wellbeing-and-hard-days"
        "Postpartum" -> "postpartum"
        "Baby" -> "feeding-and-baby"
        else -> "cycle-basics"
    }
    val groups = remember(suggestedGroupId) {
        ConsultContent.groups.sortedByDescending { it.id == suggestedGroupId }
    }
    val totalAnswers = ConsultContent.nodes.size + ConsultGuide.all.size

    node?.let { current ->
        ConsultNodeView(
            node = current,
            group = ConsultContent.group(current.groupId),
            onOpenNode = { node = it },
            onBack = { node = null },
        )
        return
    }
    legacy?.let { current ->
        ConsultAnswer(current, onBack = { legacy = null })
        return
    }

    val searching = query.isNotBlank()
    val nodeResults = if (searching) ConsultContent.search(query) else emptyList()
    val legacyResults = if (searching) ConsultGuide.search(query) else emptyList()
    val openGroup = group

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = Space.Page)) {
        item {
            Spacer(Modifier.height(Space.Lg))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                BackLink(onBack = {
                    if (openGroup != null && !searching) group = null else onBack()
                })
                Spacer(Modifier.weight(1f))
            }
            Spacer(Modifier.height(Space.Xs))
            Eyebrow("Guide on this phone · $totalAnswers answers")
            Spacer(Modifier.height(Space.Sm))
            Row(verticalAlignment = Alignment.CenterVertically) {
                AvatarLoop(Modifier.size(56.dp))
                Spacer(Modifier.size(Space.Md))
                Text(
                    stringResource(R.string.consult_title),
                    style = MaterialTheme.typography.headlineLarge,
                )
            }
            Spacer(Modifier.height(Space.Xs))
            Text(
                "Written answers, kept on your phone. Not an AI, not a clinician — " +
                    "a calm guide for the questions that arrive at 2am.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(Space.Md))
            DisclaimerCard()
            Spacer(Modifier.height(Space.Lg))
            SearchPill(query, { query = it }, "Search questions")
            Spacer(Modifier.height(Space.Md))
        }

        when {
            searching -> {
                if (nodeResults.isEmpty() && legacyResults.isEmpty()) {
                    item {
                        EmptyState(
                            "No answers match that yet",
                            "Try a shorter search, or browse a topic below. " +
                                "If your question feels urgent, contact a clinician rather than searching.",
                        )
                        Spacer(Modifier.height(Space.Md))
                    }
                }
                if (nodeResults.isNotEmpty()) {
                    item {
                        Eyebrow(
                            if (nodeResults.size == 1) "1 answer"
                            else "${nodeResults.size} answers",
                        )
                    }
                    items(nodeResults, key = { it.id }) { result ->
                        ConsultQuestionRow(node = result, onClick = { node = result })
                    }
                }
                if (legacyResults.isNotEmpty()) {
                    item {
                        Spacer(Modifier.height(Space.Md))
                        Eyebrow("Earlier answers · ${legacyResults.size}")
                    }
                    items(legacyResults, key = { "legacy-" + it.id }) { qa ->
                        LegacyQuestionRow(qa = qa, onClick = { legacy = qa })
                    }
                }
            }
            openGroup != null -> {
                item {
                    ConsultStarters(
                        group = openGroup,
                        starters = ConsultContent.starters(openGroup.id),
                        onOpenNode = { node = it },
                    )
                    Spacer(Modifier.height(Space.Md))
                    Eyebrow("All questions in this topic")
                }
                items(
                    ConsultContent.nodesInGroup(openGroup.id),
                    key = { it.id },
                ) { result ->
                    ConsultQuestionRow(node = result, onClick = { node = result })
                }
            }
            else -> {
                item {
                    Eyebrow("Topics")
                    Spacer(Modifier.height(Space.Xs))
                    Text(
                        "Start with a topic, or search — the earlier " +
                            "${ConsultGuide.all.size} answers are in search too.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium.tabular(),
                    )
                }
                items(groups, key = { it.id }) { shelfGroup ->
                    ConsultGroupRow(
                        group = shelfGroup,
                        nodeCount = ConsultContent.nodesInGroup(shelfGroup.id).size,
                        onClick = { group = shelfGroup },
                    )
                }
            }
        }

        item {
            Spacer(Modifier.height(Space.Lg))
            Text(
                "Written answers, bundled in the app. Nothing here needs the internet.",
                color = Brand.RoseSoft, style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(Space.Section))
        }
    }
}

@Composable
private fun LegacyQuestionRow(qa: ConsultQa, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(vertical = Space.Md),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Eyebrow(qa.topic)
                Spacer(Modifier.height(Space.Xs))
                Text(qa.question, style = MaterialTheme.typography.titleLarge)
            }
            Spacer(Modifier.size(Space.Sm))
            Icon(
                SelvaneIcons.ArrowForward,
                contentDescription = "Read answer",
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(SelvaneIcons.IconSize),
            )
        }
    }
    Box(
        Modifier.fillMaxWidth().height(1.dp)
            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)),
    )
}

@Composable
private fun DisclaimerCard() {
    PlumCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(12.dp).background(Brand.Apricot, CircleShape))
            Spacer(Modifier.size(Space.Sm))
            Eyebrow("Please read", color = Brand.Apricot)
        }
        Spacer(Modifier.height(Space.Sm))
        Text(
            ConsultGuide.DISCLAIMER,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ConsultAnswer(qa: ConsultQa, onBack: () -> Unit) {
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = Space.Page)) {
        item {
            Spacer(Modifier.height(Space.Lg))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                BackLink(onBack)
                Spacer(Modifier.weight(1f))
            }
            Spacer(Modifier.height(Space.Md))
            Eyebrow(qa.topic)
            Spacer(Modifier.height(Space.Sm))
            Text(qa.question, style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(Space.Md))
            Text(qa.answer, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(Space.Lg))
            AnswerSection("What to log", qa.whatToLog, Brand.Violet)
            Spacer(Modifier.height(Space.Md))
            AnswerSection("What's commonly normal", qa.commonlyNormal, Brand.RoseGold)
            Spacer(Modifier.height(Space.Md))
            AnswerSection("When to see a clinician", qa.seeClinician, Brand.Apricot)
            Spacer(Modifier.height(Space.Lg))
            DisclaimerCard()
            Spacer(Modifier.height(Space.Section))
        }
    }
}

@Composable
private fun AnswerSection(title: String, body: String, accent: Color) {
    PlumCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(12.dp).background(accent, CircleShape))
            Spacer(Modifier.size(Space.Sm))
            Eyebrow(title, color = accent)
        }
        Spacer(Modifier.height(Space.Sm))
        Text(body, style = MaterialTheme.typography.bodyLarge)
    }
}
