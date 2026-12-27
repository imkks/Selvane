package app.cycleoffline.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import app.cycleoffline.data.ConsultContent
import app.cycleoffline.data.ConsultGroup
import app.cycleoffline.data.ConsultNode
import app.cycleoffline.data.GuideCard
import android.content.Context
import app.cycleoffline.data.LongArticle

/**
 * Wave E reader surfaces: article reader, guide cards, and consult
 * group/node views for the branching content in ConsultContent.kt and
 * Articles.kt.
 *
 * State is hoisted: these composables render what they are given and
 * report taps through callbacks; navigation, saved state, expansion and
 * search live with the caller (Discover / Home / Consult integration).
 *
 * Design rules held here: theme typography only (no raw fontSize),
 * Space.Page (24) page edge, Space.Card (20) card padding via PlumCard,
 * the one chip ([SelvaneChip]), 48dp minimum touch targets, sentence
 * case throughout.
 */

/**
 * Saved long-article ids, simple prefs (Wave E integration). Kept apart
 * from the Room article_state table, which tracks the legacy short
 * guides; wiped by delete-everything (see Repository.wipeAllData).
 */
object SavedArticlesPrefs {
    const val PREFS_NAME = "selvane_saved_articles"
    private const val KEY = "saved_ids"

    fun load(context: Context): Set<String> = runCatching {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getStringSet(KEY, emptySet())?.toSet() ?: emptySet()
    }.getOrDefault(emptySet())

    /** Reader text-size step 0/1/2, persisted across articles. */
    fun loadTextStep(context: Context): Int = runCatching {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt("reader_text_step", 1).coerceIn(0, 2)
    }.getOrDefault(1)

    fun saveTextStep(context: Context, step: Int) {
        runCatching {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit().putInt("reader_text_step", step.coerceIn(0, 2)).apply()
        }
    }

    fun save(context: Context, ids: Set<String>) {
        runCatching {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit().putStringSet(KEY, ids).apply()
        }
    }
}

// ---------------------------------------------------------------------
// Articles
// ---------------------------------------------------------------------

/** One article row for Discover lists and symptom-surfaced reading. */
@Composable
fun ArticleRow(
    article: LongArticle,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable { onClick() }
            .padding(vertical = Space.Md)
            .semantics(mergeDescendants = true) {
                contentDescription = "Read article: ${article.title}"
                role = Role.Button
            },
    ) {
        Eyebrow("${article.category} · ${article.minutes} min read")
        Spacer(Modifier.height(Space.Xs))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                article.title,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.size(Space.Sm))
            Icon(
                SelvaneIcons.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(SelvaneIcons.IconSize),
            )
        }
        Spacer(Modifier.height(Space.Xs))
        Text(
            article.section,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    HairlineDivider()
}

/**
 * One-pane article reader (Keshav, v0.6.1): tapping an article opens
 * ONE dedicated full-screen reading pane — single column, continuous
 * scroll, article only. The caller hides the bottom tab bar while this
 * is open. Quiet top bar (back, truncated title, text size, bookmark),
 * thin reading-progress line, title/meta, continuous body with section
 * headings, related reading only at the very end after the closing.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ArticleReader(
    article: LongArticle,
    related: List<LongArticle> = emptyList(),
    saved: Boolean = false,
    onToggleSaved: (() -> Unit)? = null,
    onOpenRelated: (LongArticle) -> Unit = {},
    onPhaseTag: (String) -> Unit = {},
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var textStep by remember(article.id) {
        mutableStateOf(SavedArticlesPrefs.loadTextStep(context))
    }
    val paragraphs = remember(article.id) {
        article.body.split("\n\n").map { it.trim() }.filter { it.isNotEmpty() }
    }
    val listState = rememberLazyListState()
    val progress by remember(article.id) {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount
            if (total <= 1) 0f
            else (listState.firstVisibleItemIndex.toFloat() / (total - 1)).coerceIn(0f, 1f)
        }
    }
    Column(Modifier.fillMaxSize()) {
        // Thin reading-progress line, announced to TalkBack as progress.
        Box(
            Modifier.fillMaxWidth().height(Space.Xs / 2)
                .background(MaterialTheme.colorScheme.surface)
                .semantics {
                    contentDescription = "Reading progress"
                    progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f)
                },
        ) {
            Box(
                Modifier.fillMaxWidth(progress).height(Space.Xs / 2)
                    .background(Brand.RoseGold),
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = Space.Page),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BackLink(onBack)
            Text(
                article.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(horizontal = Space.Sm),
            )
            SelvaneChip(
                label = when (textStep) { 0 -> "Text · small"; 2 -> "Text · large"; else -> "Text · medium" },
                selected = false,
                onClick = {
                    textStep = (textStep + 1) % 3
                    SavedArticlesPrefs.saveTextStep(context, textStep)
                },
            )
            if (onToggleSaved != null) {
                Spacer(Modifier.size(Space.Sm))
                SelvaneChip(
                    label = if (saved) "Saved" else "Save",
                    selected = saved,
                    onClick = onToggleSaved,
                )
            }
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(horizontal = Space.Page),
        ) {
            item {
                Spacer(Modifier.height(Space.Md))
                Eyebrow("${article.category} · ${article.section}")
                Spacer(Modifier.height(Space.Sm))
                Text(
                    article.title,
                    style = MaterialTheme.typography.headlineLarge,
                    modifier = Modifier.semantics { heading() },
                )
                Spacer(Modifier.height(Space.Sm))
                Text(
                    "${article.minutes} min read · ${article.wordCount} words · written for Selvane, kept on your phone",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(Space.Lg))
            }
            items(paragraphs) { paragraph ->
                if (paragraph.startsWith("## ")) {
                    Spacer(Modifier.height(Space.Md))
                    Text(
                        paragraph.removePrefix("## ").trim(),
                        style = ReaderTextStyles.heading[textStep],
                        modifier = Modifier.semantics { heading() },
                    )
                    Spacer(Modifier.height(Space.Sm))
                } else {
                    Text(paragraph, style = ReaderTextStyles.body[textStep])
                    Spacer(Modifier.height(Space.Md))
                }
            }
            item {
                Spacer(Modifier.height(Space.Sm))
                if (article.phaseTags.isNotEmpty()) {
                    Eyebrow("Relevant to")
                    Spacer(Modifier.height(Space.Sm))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(Space.Xs),
                        verticalArrangement = Arrangement.spacedBy(Space.Xs),
                    ) {
                        article.phaseTags.forEach { tag ->
                            SelvaneChip(
                                label = phaseTagLabel(tag),
                                selected = false,
                                onClick = { onPhaseTag(tag) },
                            )
                        }
                    }
                    Spacer(Modifier.height(Space.Lg))
                }
                PlumCard {
                    Eyebrow("About this article")
                    Spacer(Modifier.height(Space.Sm))
                    Text(
                        article.referencesNote,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(Space.Xs))
                    Text(
                        ConsultContent.DISCLAIMER,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(Space.Lg))
            }
            if (related.isNotEmpty()) {
                item {
                    Eyebrow("Keep reading")
                    Spacer(Modifier.height(Space.Xs))
                }
                items(related, key = { it.id }) { next ->
                    ArticleRow(article = next, onClick = { onOpenRelated(next) })
                }
            }
            item { Spacer(Modifier.height(Space.Section)) }
        }
    }
}

/**
 * One-pane guide reader: same dedicated full-screen pattern as the
 * article reader — quiet top bar, progress line, numbered steps in one
 * continuous column. Caller hides the bottom tab bar while open.
 */
@Composable
fun GuideReader(guide: GuideCard, onBack: () -> Unit) {
    val listState = rememberLazyListState()
    val progress by remember(guide.id) {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount
            if (total <= 1) 0f
            else (listState.firstVisibleItemIndex.toFloat() / (total - 1)).coerceIn(0f, 1f)
        }
    }
    Column(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxWidth().height(Space.Xs / 2)
                .background(MaterialTheme.colorScheme.surface)
                .semantics {
                    contentDescription = "Reading progress"
                    progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f)
                },
        ) {
            Box(
                Modifier.fillMaxWidth(progress).height(Space.Xs / 2)
                    .background(Brand.RoseGold),
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = Space.Page),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BackLink(onBack)
            Text(
                guide.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(horizontal = Space.Sm),
            )
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(horizontal = Space.Page),
        ) {
            item {
                Spacer(Modifier.height(Space.Md))
                Eyebrow("Guide · ${guide.steps.size} steps")
                Spacer(Modifier.height(Space.Sm))
                Text(
                    guide.title,
                    style = MaterialTheme.typography.headlineLarge,
                    modifier = Modifier.semantics { heading() },
                )
                Spacer(Modifier.height(Space.Sm))
                Text(
                    guide.subtitle,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(Space.Lg))
            }
            items(guide.steps.indices.toList(), key = { it }) { index ->
                Row(Modifier.fillMaxWidth()) {
                    Text(
                        "${index + 1}",
                        style = MaterialTheme.typography.titleLarge,
                        color = Brand.RoseGold,
                        modifier = Modifier.padding(end = Space.Md),
                    )
                    Text(
                        guide.steps[index],
                        style = ReaderTextStyles.body[1],
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(Space.Md))
            }
            item { Spacer(Modifier.height(Space.Section)) }
        }
    }
}

/** Sentence-case display label for an article phase tag slug. */
fun phaseTagLabel(tag: String): String = when (tag) {
    "period" -> "Period"
    "follicular" -> "Follicular phase"
    "fertile" -> "Fertile window"
    "ovulation" -> "Ovulation"
    "luteal" -> "Luteal phase"
    "ttc" -> "Trying to conceive"
    "pregnancy" -> "Pregnancy"
    "trimester-1" -> "First trimester"
    "trimester-2" -> "Second trimester"
    "trimester-3" -> "Third trimester"
    "postpartum" -> "Postpartum"
    "perimenopause" -> "Perimenopause"
    "wellbeing" -> "Wellbeing"
    else -> tag.replace('-', ' ').replaceFirstChar { it.uppercase() }
}

// ---------------------------------------------------------------------
// Guide cards
// ---------------------------------------------------------------------

/**
 * One guide card. Expansion is hoisted: the caller owns [expanded] and
 * flips it in [onToggle], so lists can keep one-open behaviour.
 */
@Composable
fun GuideCardView(
    guide: GuideCard,
    expanded: Boolean,
    modifier: Modifier = Modifier,
    onToggle: () -> Unit,
) {
    PlumCard(modifier) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable { onToggle() }
                .semantics(mergeDescendants = true) {
                    contentDescription =
                        if (expanded) "Collapse guide: ${guide.title}"
                        else "Expand guide: ${guide.title}"
                    role = Role.Button
                },
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(guide.title, style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(Space.Xxs))
                    Text(
                        guide.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.size(Space.Sm))
                Icon(
                    SelvaneIcons.ChevronDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(SelvaneIcons.IconSize),
                )
            }
        }
        if (expanded) {
            Spacer(Modifier.height(Space.Md))
            guide.steps.forEachIndexed { index, step ->
                Row(Modifier.fillMaxWidth()) {
                    Box(
                        Modifier
                            .size(Space.Xl)
                            .clip(CircleShape)
                            .background(Brand.PlumDeep),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "${index + 1}",
                            style = MaterialTheme.typography.labelLarge,
                            color = Brand.RoseSoft,
                        )
                    }
                    Spacer(Modifier.size(Space.Sm))
                    Text(
                        step,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier
                            .weight(1f)
                            .padding(top = Space.Xxs),
                    )
                }
                if (index < guide.steps.lastIndex) {
                    Spacer(Modifier.height(Space.Sm))
                }
            }
        }
    }
}

// ---------------------------------------------------------------------
// Consult groups and nodes
// ---------------------------------------------------------------------

/** One topic shelf row: title, subtitle, tone and answer count. */
@Composable
fun ConsultGroupRow(
    group: ConsultGroup,
    nodeCount: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable { onClick() }
            .padding(vertical = Space.Md)
            .semantics(mergeDescendants = true) {
                contentDescription = "Open topic: ${group.title}"
                role = Role.Button
            },
    ) {
        Eyebrow("$nodeCount answers · ${group.toneLabel.lowercase()}")
        Spacer(Modifier.height(Space.Xs))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(group.title, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(Space.Xxs))
                Text(
                    group.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.size(Space.Sm))
            Icon(
                SelvaneIcons.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(SelvaneIcons.IconSize),
            )
        }
    }
    HairlineDivider()
}

/** Group shelf list. Caller supplies counts (or the defaults from data). */
@Composable
fun ConsultGroupList(
    groups: List<ConsultGroup>,
    modifier: Modifier = Modifier,
    nodeCount: (ConsultGroup) -> Int = { ConsultContent.nodesInGroup(it.id).size },
    onOpenGroup: (ConsultGroup) -> Unit,
) {
    Column(modifier.fillMaxWidth()) {
        groups.forEach { group ->
            ConsultGroupRow(
                group = group,
                nodeCount = nodeCount(group),
                onClick = { onOpenGroup(group) },
            )
        }
    }
}

/** One question row, used for starters, search results and follow-ups. */
@Composable
fun ConsultQuestionRow(
    node: ConsultNode,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable { onClick() }
            .padding(vertical = Space.Sm)
            .semantics(mergeDescendants = true) {
                contentDescription = "Read answer: ${node.question}"
                role = Role.Button
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            node.question,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.size(Space.Sm))
        Icon(
            SelvaneIcons.ArrowForward,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(SelvaneIcons.IconSize),
        )
    }
    HairlineDivider()
}

/**
 * Starter questions for a group, as a labelled block. This is the
 * 1-2-tap-from-Home surface: Home shows a group, one tap opens it,
 * starters are immediately tappable.
 */
@Composable
fun ConsultStarters(
    group: ConsultGroup,
    starters: List<ConsultNode>,
    modifier: Modifier = Modifier,
    onOpenNode: (ConsultNode) -> Unit,
) {
    Column(modifier.fillMaxWidth()) {
        Eyebrow(group.title)
        Spacer(Modifier.height(Space.Xs))
        Text(
            group.subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Space.Xs))
        starters.forEach { node ->
            ConsultQuestionRow(node = node, onClick = { onOpenNode(node) })
        }
    }
}

/**
 * Full consult node: answer, the three Selvane sections in order,
 * disclaimer, then branching follow-ups ([nextNodes]) so the reader can
 * keep walking the topic without returning to a list.
 */
@Composable
fun ConsultNodeView(
    node: ConsultNode,
    group: ConsultGroup?,
    nextNodes: List<ConsultNode> = ConsultContent.nextNodes(node),
    onOpenNode: (ConsultNode) -> Unit = {},
    onBack: () -> Unit,
) {
    LazyColumn(
        Modifier
            .fillMaxSize()
            .padding(horizontal = Space.Page),
    ) {
        item {
            Spacer(Modifier.height(Space.Lg))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                BackLink(onBack)
                Spacer(Modifier.weight(1f))
            }
            Spacer(Modifier.height(Space.Md))
            if (group != null) {
                Eyebrow(group.title)
                Spacer(Modifier.height(Space.Sm))
            }
            Text(node.question, style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(Space.Md))
            Text(node.answer, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(Space.Lg))
            ReaderAnswerSection("What to log", node.whatToLog, Brand.Violet)
            Spacer(Modifier.height(Space.Md))
            ReaderAnswerSection("What's commonly normal", node.commonlyNormal, Brand.RoseGold)
            Spacer(Modifier.height(Space.Md))
            ReaderAnswerSection("When to see a clinician", node.seeClinician, Brand.Apricot)
            Spacer(Modifier.height(Space.Lg))
            PlumCard {
                Eyebrow("Please read", color = Brand.Apricot)
                Spacer(Modifier.height(Space.Sm))
                Text(
                    ConsultContent.DISCLAIMER,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(Space.Lg))
        }
        if (nextNodes.isNotEmpty()) {
            item {
                Eyebrow("Keep asking")
                Spacer(Modifier.height(Space.Xs))
            }
            items(nextNodes, key = { it.id }) { next ->
                ConsultQuestionRow(node = next, onClick = { onOpenNode(next) })
            }
        }
        item { Spacer(Modifier.height(Space.Section)) }
    }
}

@Composable
private fun ReaderAnswerSection(
    title: String,
    body: String,
    accent: androidx.compose.ui.graphics.Color,
) {
    PlumCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(Space.Sm)
                    .clip(CircleShape)
                    .background(accent),
            )
            Spacer(Modifier.size(Space.Sm))
            Eyebrow(title, color = accent)
        }
        Spacer(Modifier.height(Space.Sm))
        Text(body, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun HairlineDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)),
    )
}
