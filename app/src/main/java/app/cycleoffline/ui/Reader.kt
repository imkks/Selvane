package app.cycleoffline.ui

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.cycleoffline.data.Blog
import app.cycleoffline.data.BlogCategory
import app.cycleoffline.data.ConsultContent
import app.cycleoffline.data.ConsultGroup
import app.cycleoffline.data.ConsultNode
import app.cycleoffline.data.GuideCard
import app.cycleoffline.data.LongArticle
import app.cycleoffline.data.ReadingStatePrefs
import app.cycleoffline.data.StatusCard
import app.cycleoffline.data.StatusDecks
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * Wave E reader surfaces: article reader, guide cards, and consult
 * group/node views for the branching content in ConsultContent.kt and
 * Articles.kt.
 *
 * State is hoisted: these composables render what they are given and
 * report taps through callbacks; navigation, saved state, expansion and
 * search live with the caller (Discover / Home / Consult integration).
 *
 * Distilled: slim rows, plain sections, collapsed references, one
 * meta line, 48dp minimum touch targets, sentence case throughout.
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

/** One slim article row: title, then a single meta line. No section, no arrow. */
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
            .padding(vertical = Space.Sm)
            .semantics(mergeDescendants = true) {
                contentDescription = "Read article: ${article.title}"
                role = Role.Button
            },
    ) {
        Text(
            article.title,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(Space.Xxs))
        Text(
            "${article.minutes} min · ${article.category}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
    HairlineDivider()
}

/** 48dp icon button used by the reader top bar. */
@Composable
internal fun ReaderIconButton(
    description: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(
        Modifier.size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = description
                role = Role.Button
            },
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** Bookmark glyph drawn, not borrowed from the heart/book set. */
@Composable
private fun BookmarkIcon(saved: Boolean) {
    val color = if (saved) Brand.RoseGold else MaterialTheme.colorScheme.onSurfaceVariant
    Canvas(Modifier.size(SelvaneIcons.IconSize)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.22f, h * 0.08f)
            lineTo(w * 0.78f, h * 0.08f)
            lineTo(w * 0.78f, h * 0.92f)
            lineTo(w * 0.50f, h * 0.68f)
            lineTo(w * 0.22f, h * 0.92f)
            close()
        }
        if (saved) drawPath(path, color)
        else drawPath(path, color, style = Stroke(width = 1.6.dp.toPx()))
    }
}

/** Chevron pointing right, from the one chevron in the icon set. */
@Composable
internal fun ChevronRight() {
    Icon(
        SelvaneIcons.ChevronLeft,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(SelvaneIcons.IconSize).rotate(180f),
    )
}

/** The one-line disclaimer that replaces every disclaimer card. */
@Composable
internal fun DisclaimerLine() {
    Text(
        "General information, not medical advice. If something feels wrong, seek care promptly.",
        style = MaterialTheme.typography.bodySmall,
        color = Brand.Apricot,
    )
}

/** Bundled hero art for a blog category — one visual family per deck. */
internal fun blogArtId(category: BlogCategory): String = when (category) {
    BlogCategory.PERIOD -> "hero_menstrual"
    BlogCategory.TTC -> "hero_ovulation"
    BlogCategory.PREGNANCY -> "hero_trimester2"
    BlogCategory.POSTPARTUM -> "hero_trimester3"
    BlogCategory.WELLBEING -> "onboarding_welcome"
    BlogCategory.NUTRITION -> "hero_follicular"
    BlogCategory.MYTHS -> "hero_luteal"
    BlogCategory.RELATIONSHIPS -> "hero_follicular"
}

internal fun articleArtId(article: LongArticle): String =
    blogArtId(Blog.categoryOf(article))

/** Share title + dek through the system sheet; nothing else leaves. */
internal fun shareArticle(context: Context, article: LongArticle) {
    runCatching {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, article.title)
            putExtra(
                Intent.EXTRA_TEXT,
                article.title + "\n\n" + Blog.dek(article) + "\n\nShared from Selvane",
            )
        }
        context.startActivity(Intent.createChooser(send, "Share article"))
    }
}

/**
 * Status-card reader: the primary way an article is read. Short cards
 * over the category art, story-style progress segments, tap left third
 * for the previous card and the right two-thirds for the next, swipe
 * either way, swipe down / close / back to leave. User-paced only —
 * nothing auto-advances. The end card leads to the full one-pane
 * article and a related deck. Progress persists as a fraction so
 * reopening resumes at the nearest card.
 */
@Composable
fun StatusCardReader(
    article: LongArticle,
    related: List<LongArticle> = emptyList(),
    saved: Boolean = false,
    onToggleSaved: (() -> Unit)? = null,
    onOpenRelated: (LongArticle) -> Unit = {},
    onReadFull: () -> Unit = {},
    onBack: () -> Unit,
    initialProgress: Float = 0f,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val reducedMotion = rememberReducedMotion()
    val deck = remember(article.id) { StatusDecks.deckFor(article) }
    val startPage = remember(article.id) {
        if (initialProgress > 0f && initialProgress < 0.95f && deck.size > 1) {
            // Nearest card, but never straight onto the end card:
            // finishing is something she does, not a resume artefact.
            (initialProgress * (deck.size - 1)).roundToInt()
                .coerceIn(0, (deck.size - 2).coerceAtLeast(0))
        } else {
            0
        }
    }
    val pagerState = rememberPagerState(initialPage = startPage) { deck.size }
    val page = pagerState.currentPage.coerceIn(0, (deck.size - 1).coerceAtLeast(0))
    val art = rememberArtBitmap(articleArtId(article))

    LaunchedEffect(article.id) { ReadingStatePrefs.recordOpened(context, article.id) }
    LaunchedEffect(article.id, page) {
        if (deck.size > 1 && page > 0) {
            ReadingStatePrefs.saveProgress(
                context, article.id, page.toFloat() / (deck.size - 1),
            )
        }
        if (page == deck.lastIndex && deck.size > 1) {
            ReadingStatePrefs.recordFinished(context)
        }
    }
    BackHandler { onBack() }

    fun goTo(target: Int) {
        val clamped = target.coerceIn(0, deck.lastIndex)
        if (clamped == page) return
        scope.launch {
            if (reducedMotion) pagerState.scrollToPage(clamped)
            else pagerState.animateScrollToPage(clamped)
        }
    }

    var dragDown by remember(article.id) { mutableStateOf(0f) }
    Column(
        Modifier.fillMaxSize()
            .background(Brand.PlumInk)
            .pointerInput(article.id) {
                detectVerticalDragGestures(
                    onDragStart = { dragDown = 0f },
                    onDragEnd = { if (dragDown > 140.dp.toPx()) onBack() },
                    onDragCancel = { dragDown = 0f },
                ) { _, amount -> if (amount > 0f) dragDown += amount }
            },
    ) {
        Spacer(Modifier.height(Space.Md))
        // Story-style segments: filled up to the card she is on.
        Row(
            Modifier.fillMaxWidth().padding(horizontal = Space.Page)
                .semantics {
                    contentDescription = "Card ${page + 1} of ${deck.size}"
                    progressBarRangeInfo = ProgressBarRangeInfo(
                        if (deck.size <= 1) 1f else page.toFloat() / (deck.size - 1),
                        0f..1f,
                    )
                },
            horizontalArrangement = Arrangement.spacedBy(Space.Xs),
        ) {
            deck.indices.forEach { index ->
                Box(
                    Modifier.weight(1f).height(Space.Xxs).clip(Radius.Pill)
                        .background(
                            if (index <= page) Brand.RoseGold
                            else Brand.Ivory.copy(alpha = 0.25f),
                        ),
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = Space.Sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ReaderIconButton("Close article", onBack) {
                Icon(
                    SelvaneIcons.Close,
                    contentDescription = null,
                    tint = Brand.Ivory,
                    modifier = Modifier.size(SelvaneIcons.IconSize),
                )
            }
            Text(
                "Card ${page + 1} of ${deck.size}",
                style = MaterialTheme.typography.bodySmall.tabular(),
                color = Brand.IvoryDim,
                modifier = Modifier.weight(1f)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
            Box(
                Modifier.heightIn(min = 48.dp)
                    .clip(Radius.Pill)
                    .clickable { shareArticle(context, article) }
                    .padding(horizontal = Space.Sm)
                    .semantics(mergeDescendants = true) {
                        contentDescription = "Share article"
                        role = Role.Button
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "Share",
                    style = MaterialTheme.typography.labelLarge,
                    color = Brand.IvoryDim,
                )
            }
            if (onToggleSaved != null) {
                ReaderIconButton(
                    if (saved) "Saved. Tap to remove" else "Save article",
                    onClick = onToggleSaved,
                ) { BookmarkIcon(saved) }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                beyondViewportPageCount = 1,
            ) { index ->
                StatusCardPage(
                    card = deck[index],
                    article = article,
                    related = related,
                    art = art,
                    onReadFull = onReadFull,
                    onOpenRelated = onOpenRelated,
                )
            }
            // Tap zones over the card only (never the bars): left
            // third back, right two-thirds forward, like a status.
            // The end card keeps its buttons, so no zones there.
            if (page < deck.lastIndex) {
                Row(Modifier.fillMaxSize()) {
                    if (page > 0) {
                        Box(
                            Modifier.weight(1f).fillMaxSize()
                                .clickable(
                                    interactionSource = remember {
                                        MutableInteractionSource()
                                    },
                                    indication = null,
                                ) { goTo(page - 1) }
                                .semantics {
                                    contentDescription = "Previous card"
                                    role = Role.Button
                                },
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    Box(
                        Modifier.weight(2f).fillMaxSize()
                            .clickable(
                                interactionSource = remember {
                                    MutableInteractionSource()
                                },
                                indication = null,
                            ) { goTo(page + 1) }
                            .semantics {
                                contentDescription = "Next card"
                                role = Role.Button
                            },
                    )
                }
            }
        }
        Row(
            Modifier.fillMaxWidth()
                .padding(horizontal = Space.Page, vertical = Space.Sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusBarButton(
                label = "Previous",
                enabled = page > 0,
                modifier = Modifier.weight(1f),
            ) { goTo(page - 1) }
            StatusBarButton(
                label = "Read in full",
                enabled = true,
                modifier = Modifier.weight(1f),
            ) { onReadFull() }
            StatusBarButton(
                label = if (page >= deck.lastIndex) "Done" else "Next",
                enabled = true,
                modifier = Modifier.weight(1f),
            ) { if (page >= deck.lastIndex) onBack() else goTo(page + 1) }
        }
        Spacer(Modifier.height(Space.Sm))
    }
}

/** Quiet 48dp text button for the status reader's bottom bar. */
@Composable
private fun StatusBarButton(
    label: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier.heightIn(min = 48.dp)
            .clip(Radius.Pill)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = label
                role = Role.Button
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = if (enabled) Brand.RoseSoft else Brand.IvoryDim.copy(alpha = 0.4f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** One status card: category art under a plum scrim, words on calm space. */
@Composable
private fun StatusCardPage(
    card: StatusCard,
    article: LongArticle,
    related: List<LongArticle>,
    art: androidx.compose.ui.graphics.ImageBitmap?,
    onReadFull: () -> Unit,
    onOpenRelated: (LongArticle) -> Unit,
) {
    val category = Blog.categoryOf(article)
    Box(
        Modifier.fillMaxSize()
            .padding(horizontal = Space.Md, vertical = Space.Xs)
            .clip(Radius.Panel)
            .background(Brand.PlumDeep),
    ) {
        if (art != null) {
            Image(
                bitmap = art,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        // Hook lets the art breathe at the top; reading cards sit
        // deeper in the plum so the words stay calm and legible.
        val topAlpha = if (card.kind == StatusCard.Kind.HOOK) 0.30f else 0.72f
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    listOf(
                        Brand.PlumInk.copy(alpha = topAlpha),
                        Brand.PlumInk.copy(alpha = 0.94f),
                    ),
                ),
            ),
        )
        Column(
            Modifier.fillMaxSize().padding(Space.Card),
            verticalArrangement = Arrangement.Bottom,
        ) {
            val eyebrow = when (card.kind) {
                StatusCard.Kind.HOOK, StatusCard.Kind.SECTION -> category.label
                StatusCard.Kind.PRACTICAL -> "In practice"
                StatusCard.Kind.CLINICIAN -> "When to get care"
                StatusCard.Kind.END -> "The short version"
            }
            Text(
                eyebrow,
                style = MaterialTheme.typography.labelMedium,
                color = if (card.kind == StatusCard.Kind.CLINICIAN) {
                    Brand.Apricot
                } else {
                    Brand.RoseSoft
                },
            )
            Spacer(Modifier.height(Space.Sm))
            Text(
                card.heading,
                style = if (card.kind == StatusCard.Kind.HOOK) {
                    MaterialTheme.typography.headlineLarge
                } else {
                    MaterialTheme.typography.headlineMedium
                },
                color = Brand.Ivory,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(Modifier.height(Space.Sm))
            Text(
                card.text,
                style = MaterialTheme.typography.bodyLarge,
                color = Brand.IvoryDim,
            )
            Spacer(Modifier.height(Space.Md))
            when (card.kind) {
                StatusCard.Kind.HOOK -> Text(
                    "${article.minutes} min in full · tap or swipe through the short version",
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = Brand.IvoryDim,
                )
                StatusCard.Kind.CLINICIAN -> DisclaimerLine()
                StatusCard.Kind.END -> {
                    RosePillButton("Read in full") { onReadFull() }
                    if (related.isNotEmpty()) {
                        Spacer(Modifier.height(Space.Lg))
                        Text(
                            "Keep reading",
                            style = MaterialTheme.typography.titleMedium,
                            color = Brand.Ivory,
                        )
                        Spacer(Modifier.height(Space.Sm))
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(Space.Sm),
                        ) {
                            items(related.take(4), key = { it.id }) { next ->
                                Column(
                                    Modifier.width(176.dp)
                                        .clip(Radius.Card)
                                        .background(Brand.Ivory.copy(alpha = 0.10f))
                                        .clickable { onOpenRelated(next) }
                                        .padding(Space.Md)
                                        .semantics(mergeDescendants = true) {
                                            contentDescription =
                                                "Read article: ${next.title}"
                                            role = Role.Button
                                        },
                                ) {
                                    Text(
                                        next.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Brand.Ivory,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(Modifier.height(Space.Xs))
                                    Text(
                                        "${next.minutes} min · " +
                                            Blog.categoryOf(next).label,
                                        style = MaterialTheme.typography.bodySmall
                                            .tabular(),
                                        color = Brand.IvoryDim,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
                else -> Unit
            }
        }
    }
}

/**
 * One-pane article reader: Back / Aa / bookmark icon buttons, title,
 * one meta line, continuous body, one phase link, collapsed About,
 * at most two related rows. Caller hides the bottom tab bar.
 */
@Composable
fun ArticleReader(
    article: LongArticle,
    related: List<LongArticle> = emptyList(),
    saved: Boolean = false,
    onToggleSaved: (() -> Unit)? = null,
    onOpenRelated: (LongArticle) -> Unit = {},
    onPhaseTag: ((String) -> Unit)? = null,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var textStep by remember(article.id) {
        mutableStateOf(SavedArticlesPrefs.loadTextStep(context))
    }
    var aboutOpen by remember(article.id) { mutableStateOf(false) }
    val paragraphs = remember(article.id) {
        article.body.split("\n\n").map { it.trim() }.filter { it.isNotEmpty() }
    }
    // Keyed by article: opening a related article starts at its top,
    // never at the previous article's scroll position.
    val listState = remember(article.id) {
        androidx.compose.foundation.lazy.LazyListState()
    }
    val progress by remember(article.id, listState) {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount
            if (total <= 1) 0f
            else (listState.firstVisibleItemIndex.toFloat() / (total - 1)).coerceIn(0f, 1f)
        }
    }
    // Persist reading progress (throttled to 5% steps) so Discover's
    // continue deck and the card reader resume where she left off.
    var finishedRecorded by remember(article.id) { mutableStateOf(false) }
    LaunchedEffect(article.id) { ReadingStatePrefs.recordOpened(context, article.id) }
    LaunchedEffect(article.id, (progress * 20).roundToInt()) {
        if (progress > 0.02f) {
            ReadingStatePrefs.saveProgress(context, article.id, progress)
        }
        if (progress >= 0.95f && !finishedRecorded) {
            finishedRecorded = true
            ReadingStatePrefs.recordFinished(context)
        }
    }
    // System back is the top-bar back: the caller decides whether
    // that pops a related-article trail or closes the reader.
    BackHandler { onBack() }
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
            Modifier.fillMaxWidth().padding(horizontal = Space.Sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ReaderIconButton("Back", onBack) {
                Icon(
                    SelvaneIcons.ChevronLeft,
                    contentDescription = null,
                    tint = Brand.RoseSoft,
                    modifier = Modifier.size(SelvaneIcons.IconSize),
                )
            }
            Spacer(Modifier.weight(1f))
            Box(
                Modifier.heightIn(min = 48.dp)
                    .clip(Radius.Pill)
                    .clickable { shareArticle(context, article) }
                    .padding(horizontal = Space.Sm)
                    .semantics(mergeDescendants = true) {
                        contentDescription = "Share article"
                        role = Role.Button
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "Share",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            ReaderIconButton(
                "Text size: " + when (textStep) {
                    0 -> "small"; 2 -> "large"; else -> "medium"
                },
                onClick = {
                    textStep = (textStep + 1) % 3
                    SavedArticlesPrefs.saveTextStep(context, textStep)
                },
            ) {
                Text(
                    "Aa",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (onToggleSaved != null) {
                ReaderIconButton(
                    if (saved) "Saved. Tap to remove" else "Save article",
                    onClick = onToggleSaved,
                ) { BookmarkIcon(saved) }
            }
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(horizontal = Space.Page),
        ) {
            item {
                Spacer(Modifier.height(Space.Md))
                Text(
                    article.title,
                    style = MaterialTheme.typography.headlineLarge,
                    modifier = Modifier.semantics { heading() },
                )
                Spacer(Modifier.height(Space.Sm))
                Text(
                    "${article.minutes} min · ${article.category}",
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
                // Only when the caller can actually take her somewhere.
                val phaseTagHandler = onPhaseTag
                // Prefer a true phase tag: "wellbeing" is the generic
                // bucket, so it only leads when it is the sole tag.
                val phaseTag = article.phaseTags.firstOrNull { it != "wellbeing" }
                    ?: article.phaseTags.firstOrNull()
                if (phaseTagHandler != null) phaseTag?.let { tag ->
                    Row(
                        Modifier.fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { phaseTagHandler(tag) }
                            .semantics(mergeDescendants = true) {
                                contentDescription = "More on ${phaseTagLabel(tag)}"
                                role = Role.Button
                            },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "More on ${phaseTagLabel(tag).lowercase()}",
                            style = MaterialTheme.typography.bodyLarge,
                            color = Brand.RoseSoft,
                            modifier = Modifier.weight(1f),
                        )
                        ChevronRight()
                    }
                    HairlineDivider()
                }
                Row(
                    Modifier.fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { aboutOpen = !aboutOpen }
                        .semantics(mergeDescendants = true) {
                            contentDescription =
                                if (aboutOpen) "Collapse about this article"
                                else "About this article"
                            role = Role.Button
                        },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "About this article",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        SelvaneIcons.ChevronDown,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(SelvaneIcons.IconSize)
                            .rotate(if (aboutOpen) 180f else 0f),
                    )
                }
                if (aboutOpen) {
                    Text(
                        article.referencesNote,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(Space.Md))
                }
                HairlineDivider()
                // Always visible at the end of the article — never
                // hidden inside the collapsed About section.
                Spacer(Modifier.height(Space.Md))
                DisclaimerLine()
                Spacer(Modifier.height(Space.Lg))
            }
            if (related.isNotEmpty()) {
                item {
                    Text(
                        "Keep reading",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(Space.Xs))
                }
                items(related.take(2), key = { it.id }) { next ->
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
    val listState = remember(guide.id) {
        androidx.compose.foundation.lazy.LazyListState()
    }
    val progress by remember(guide.id, listState) {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount
            if (total <= 1) 0f
            else (listState.firstVisibleItemIndex.toFloat() / (total - 1)).coerceIn(0f, 1f)
        }
    }
    BackHandler { onBack() }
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
            item {
                DisclaimerLine()
                Spacer(Modifier.height(Space.Section))
            }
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
// Guide rows
// ---------------------------------------------------------------------

/**
 * One slim guide row. Expansion is hoisted: the caller owns [expanded]
 * and flips it in [onToggle]. Collapsed it is title + one meta line +
 * chevron-right; expanded, the steps sit plainly under the row.
 */
@Composable
fun GuideCardView(
    guide: GuideCard,
    expanded: Boolean,
    modifier: Modifier = Modifier,
    onToggle: () -> Unit,
) {
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable { onToggle() }
                .padding(vertical = Space.Sm)
                .semantics(mergeDescendants = true) {
                    contentDescription =
                        if (expanded) "Collapse guide: ${guide.title}"
                        else "Open guide: ${guide.title}"
                    role = Role.Button
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    guide.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(Space.Xxs))
                Text(
                    guide.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.size(Space.Sm))
            if (expanded) {
                Icon(
                    SelvaneIcons.ChevronDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(SelvaneIcons.IconSize).rotate(180f),
                )
            } else {
                ChevronRight()
            }
        }
        if (expanded) {
            guide.steps.forEachIndexed { index, step ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = Space.Xs),
                ) {
                    Text(
                        "${index + 1}",
                        style = MaterialTheme.typography.titleMedium,
                        color = Brand.RoseGold,
                        modifier = Modifier.padding(end = Space.Md),
                    )
                    Text(
                        step,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(Modifier.height(Space.Sm))
        }
    }
    HairlineDivider()
}

// ---------------------------------------------------------------------
// Consult groups and nodes
// ---------------------------------------------------------------------

/** One topic row: title and count only. */
@Composable
fun ConsultGroupRow(
    group: ConsultGroup,
    nodeCount: Int,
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
                contentDescription = "Open topic: ${group.title}, $nodeCount answers"
                role = Role.Button
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            group.title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.size(Space.Sm))
        Text(
            "$nodeCount",
            style = MaterialTheme.typography.bodyMedium.tabular(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.size(Space.Xs))
        ChevronRight()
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

/**
 * The one question row style, shared by starters, search and follow-ups.
 * Search passes [topic] so merged results say which shelf they came from.
 */
@Composable
internal fun QuestionRow(question: String, topic: String? = null, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable { onClick() }
            .padding(vertical = Space.Sm)
            .semantics(mergeDescendants = true) {
                contentDescription =
                    "Read answer: $question" + (topic?.let { ". Topic: $it" } ?: "")
                role = Role.Button
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                question,
                style = MaterialTheme.typography.titleMedium,
            )
            if (!topic.isNullOrBlank()) {
                Spacer(Modifier.height(Space.Xxs))
                Text(
                    topic,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
    HairlineDivider()
}

/** One question row, used for starters, search results and follow-ups. */
@Composable
fun ConsultQuestionRow(
    node: ConsultNode,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(modifier) { QuestionRow(node.question, onClick = onClick) }
}

/** Starter questions for a group, as a plainly headed block. */
@Composable
fun ConsultStarters(
    group: ConsultGroup,
    starters: List<ConsultNode>,
    modifier: Modifier = Modifier,
    onOpenNode: (ConsultNode) -> Unit,
) {
    Column(modifier.fillMaxWidth()) {
        Text("Start here", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(Space.Xs))
        starters.forEach { node ->
            ConsultQuestionRow(node = node, onClick = { onOpenNode(node) })
        }
    }
}

/**
 * The three answer sections, plain — no cards. When to see a clinician
 * comes second, straight after the answer, and stays the loudest
 * heading on the screen.
 */
@Composable
internal fun ConsultAnswerSections(
    whatToLog: String,
    commonlyNormal: String,
    seeClinician: String,
) {
    PlainAnswerSection("When to see a clinician", seeClinician, prominent = true)
    Spacer(Modifier.height(Space.Lg))
    PlainAnswerSection("What to log", whatToLog, prominent = false)
    Spacer(Modifier.height(Space.Lg))
    PlainAnswerSection("What's commonly normal", commonlyNormal, prominent = false)
}

@Composable
private fun PlainAnswerSection(title: String, body: String, prominent: Boolean) {
    Text(
        title,
        style = MaterialTheme.typography.titleMedium,
        color = if (prominent) Brand.Apricot else MaterialTheme.colorScheme.onSurface,
    )
    Spacer(Modifier.height(Space.Xs))
    Text(body, style = MaterialTheme.typography.bodyLarge)
}

/**
 * Full consult node: answer, clinician section second, the rest plain,
 * one-line disclaimer, then at most three follow-ups.
 */
@Composable
fun ConsultNodeView(
    node: ConsultNode,
    group: ConsultGroup?,
    nextNodes: List<ConsultNode> = ConsultContent.nextNodes(node),
    onOpenNode: (ConsultNode) -> Unit = {},
    onBack: () -> Unit,
) {
    // Keyed by node: opening a follow-up starts at its top, never at
    // the previous node's scroll position (same call site, so an
    // unkeyed list state would carry over).
    val listState = remember(node.id) {
        androidx.compose.foundation.lazy.LazyListState()
    }
    LazyColumn(
        state = listState,
        modifier = Modifier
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
            Text(node.question, style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(Space.Md))
            Text(node.answer, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(Space.Lg))
            ConsultAnswerSections(node.whatToLog, node.commonlyNormal, node.seeClinician)
            Spacer(Modifier.height(Space.Lg))
            DisclaimerLine()
            Spacer(Modifier.height(Space.Lg))
        }
        if (nextNodes.isNotEmpty()) {
            item {
                Text("Keep asking", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(Space.Xs))
            }
            items(nextNodes.take(3), key = { it.id }) { next ->
                ConsultQuestionRow(node = next, onClick = { onOpenNode(next) })
            }
        }
        item { Spacer(Modifier.height(Space.Section)) }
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
