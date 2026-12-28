package app.cycleoffline.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import app.cycleoffline.R
import app.cycleoffline.data.ConsultContent
import app.cycleoffline.data.ConsultGroup
import app.cycleoffline.data.ConsultGuide
import app.cycleoffline.data.ConsultNode
import app.cycleoffline.data.ConsultQa

/**
 * Ask Selvane — written answers bundled in the app, not an AI and not
 * a clinician. Distilled to one line of header, search straight under
 * it, a one-line disclaimer, and topics: the suggested topic plus five,
 * the rest behind "All topics". Search merges the branching answers
 * and the earlier flat answers into one list, one row style, capped
 * at twenty. Inside a topic, starters are not repeated in the full
 * question list.
 */
@Composable
fun ConsultScreen(
    initialTopic: String = "All",
    onBack: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var group by remember { mutableStateOf<ConsultGroup?>(null) }
    var node by remember { mutableStateOf<ConsultNode?>(null) }
    // Follow-up trail: back from a follow-up returns to the node it
    // was opened from, not all the way to the list.
    var nodeHistory by remember { mutableStateOf<List<ConsultNode>>(emptyList()) }
    var legacy by remember { mutableStateOf<ConsultQa?>(null) }
    var allTopics by remember { mutableStateOf(false) }

    // Shelf order follows where she is: the groups most relevant to
    // her mode first (pregnancy trimesters together, postpartum and
    // feeding first after birth), everything else after in its
    // original order — demoted, never hidden.
    val groups = remember(initialTopic) {
        val priority = when (initialTopic) {
            "Pregnancy" -> listOf(
                "pregnancy-early", "pregnancy-mid", "pregnancy-late",
                "feeding-and-baby", "postpartum", "mood-and-mind",
                "sleep-and-energy", "food-and-nutrition",
                "movement-and-pelvic", "symptoms-and-body",
                "checks-and-medicines", "wellbeing-and-hard-days",
            )
            "Postpartum" -> listOf(
                "postpartum", "feeding-and-baby", "mood-and-mind",
                "sleep-and-energy", "wellbeing-and-hard-days",
                "movement-and-pelvic", "intimacy-and-contraception",
                "food-and-nutrition", "symptoms-and-body",
                "checks-and-medicines",
            )
            "Baby" -> listOf(
                "feeding-and-baby", "postpartum", "mood-and-mind",
                "sleep-and-energy", "wellbeing-and-hard-days",
                "movement-and-pelvic", "intimacy-and-contraception",
                "food-and-nutrition", "checks-and-medicines",
            )
            "Trying to conceive" -> listOf(
                "trying-and-waiting", "fertility-signs", "cycle-basics",
                "discharge-and-signs", "mood-and-mind",
                "intimacy-and-contraception", "wellbeing-and-hard-days",
                "checks-and-medicines", "food-and-nutrition",
                "sleep-and-energy",
            )
            "Wellbeing" -> listOf(
                "wellbeing-and-hard-days", "mood-and-mind",
                "sleep-and-energy", "movement-and-pelvic",
                "food-and-nutrition",
            )
            else -> listOf(
                "cycle-basics", "flow-and-pain", "discharge-and-signs",
                "symptoms-and-body", "mood-and-mind", "sleep-and-energy",
                "food-and-nutrition", "movement-and-pelvic",
                "intimacy-and-contraception", "checks-and-medicines",
                "wellbeing-and-hard-days", "fertility-signs",
            )
        }
        val rank = priority.withIndex().associate { it.value to it.index }
        ConsultContent.groups.sortedBy { rank[it.id] ?: (priority.size + 1) }
    }

    // Opening from a list (search/topic) starts a fresh trail;
    // opening a follow-up pushes the current node onto it.
    fun openNodeFromList(target: ConsultNode) {
        nodeHistory = emptyList()
        node = target
    }
    fun backFromNode() {
        node = nodeHistory.lastOrNull()
        nodeHistory = nodeHistory.dropLast(1)
    }

    // Always handled: inside a topic/answer back steps one level
    // toward the topic list, and at the top list it leaves Consult
    // via onBack (same as the header back link) instead of falling
    // through to the host screen.
    BackHandler {
        when {
            node != null -> backFromNode()
            legacy != null -> legacy = null
            group != null -> group = null
            else -> onBack()
        }
    }
    node?.let { current ->
        ConsultNodeView(
            node = current,
            group = ConsultContent.group(current.groupId),
            onOpenNode = { next ->
                if (next.id != current.id) nodeHistory = nodeHistory + current
                node = next
            },
            onBack = { backFromNode() },
        )
        return
    }
    legacy?.let { current ->
        ConsultAnswer(current, onBack = { legacy = null })
        return
    }

    val searching = query.isNotBlank()
    val openGroup = group
    // One merged, ranked result list: exact and title matches first
    // across BOTH the branching answers and the earlier flat answers
    // (a legacy exact-title hit outranks a branching answer-only hit),
    // same row, twenty at most.
    val results: List<ConsultResult> = if (searching) {
        val phrase = query.trim().lowercase()
        val tokens = phrase.split(Regex("\\s+")).filter { it.isNotEmpty() }
        fun rank(question: String, topic: String, keywords: String): Int {
            val q = question.lowercase()
            return when {
                q == phrase || q.trimEnd('?') == phrase -> 100
                q.startsWith(phrase) -> 80
                q.contains(phrase) -> 60
                tokens.isNotEmpty() && tokens.all { q.contains(it) } -> 40
                tokens.any { q.contains(it) } -> 30
                topic.lowercase().contains(phrase) ||
                    keywords.lowercase().contains(phrase) -> 20
                else -> 0
            }
        }
        val merged =
            ConsultContent.search(query).map { node ->
                ConsultResult.Node(node) to rank(
                    node.question,
                    ConsultContent.group(node.groupId)?.title ?: "",
                    node.keywords,
                )
            } + ConsultGuide.search(query).map { qa ->
                ConsultResult.Legacy(qa) to rank(qa.question, qa.topic, qa.keywords)
            }
        // Stable sort: equal ranks keep branching-before-legacy order.
        merged.sortedByDescending { it.second }.map { it.first }
    } else {
        emptyList()
    }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = Space.Page)) {
        item {
            Spacer(Modifier.height(Space.Lg))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                BackLink(onBack = {
                    if (openGroup != null && !searching) group = null else onBack()
                })
                Spacer(Modifier.size(Space.Sm))
                Text(
                    if (openGroup != null && !searching) openGroup.title
                    else stringResource(R.string.consult_title),
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(Space.Sm))
            SearchPill(query, { query = it }, "Search questions")
            Spacer(Modifier.height(Space.Sm))
            DisclaimerLine()
            Spacer(Modifier.height(Space.Lg))
        }

        when {
            searching -> {
                if (results.isEmpty()) {
                    item {
                        EmptyState(
                            "No answers match that yet",
                            "Try a shorter search, or browse a topic. " +
                                "If your question feels urgent, contact a clinician rather than searching.",
                        )
                        Spacer(Modifier.height(Space.Md))
                    }
                } else {
                    items(results.take(20), key = { it.key }) { result ->
                        when (result) {
                            is ConsultResult.Node -> QuestionRow(
                                result.node.question,
                                topic = ConsultContent.group(result.node.groupId)?.title,
                            ) { openNodeFromList(result.node) }
                            is ConsultResult.Legacy -> QuestionRow(
                                result.qa.question,
                                topic = result.qa.topic,
                            ) { legacy = result.qa }
                        }
                    }
                    if (results.size > 20) {
                        item {
                            Spacer(Modifier.height(Space.Sm))
                            Text(
                                "More matches — try a more specific search.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }
            openGroup != null -> {
                val starters = ConsultContent.starters(openGroup.id)
                val starterIds = starters.map { it.id }.toSet()
                val rest = ConsultContent.nodesInGroup(openGroup.id)
                    .filter { it.id !in starterIds }
                item {
                    ConsultStarters(
                        group = openGroup,
                        starters = starters,
                        onOpenNode = { openNodeFromList(it) },
                    )
                    Spacer(Modifier.height(Space.Lg))
                    Text(
                        "All questions",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(Space.Xs))
                }
                items(rest, key = { it.id }) { result ->
                    ConsultQuestionRow(node = result, onClick = { openNodeFromList(result) })
                }
            }
            else -> {
                val visibleGroups = if (allTopics) groups else groups.take(6)
                items(visibleGroups, key = { it.id }) { shelfGroup ->
                    ConsultGroupRow(
                        group = shelfGroup,
                        nodeCount = ConsultContent.nodesInGroup(shelfGroup.id).size,
                        onClick = { group = shelfGroup },
                    )
                }
                if (!allTopics && groups.size > 6) {
                    item {
                        Row(
                            Modifier.fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable { allTopics = true }
                                .padding(vertical = Space.Sm)
                                .semantics(mergeDescendants = true) {
                                    contentDescription = "Show all topics"
                                    role = Role.Button
                                },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "All topics",
                                style = MaterialTheme.typography.titleMedium,
                                color = Brand.RoseSoft,
                                modifier = Modifier.weight(1f),
                            )
                            ChevronRight()
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(Space.Section)) }
    }
}

private sealed interface ConsultResult {
    val key: String
    data class Node(val node: ConsultNode) : ConsultResult {
        override val key: String get() = "node-" + node.id
    }
    data class Legacy(val qa: ConsultQa) : ConsultResult {
        override val key: String get() = "legacy-" + qa.id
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
            Text(qa.question, style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(Space.Md))
            Text(qa.answer, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(Space.Lg))
            ConsultAnswerSections(qa.whatToLog, qa.commonlyNormal, qa.seeClinician)
            Spacer(Modifier.height(Space.Lg))
            DisclaimerLine()
            Spacer(Modifier.height(Space.Section))
        }
    }
}
