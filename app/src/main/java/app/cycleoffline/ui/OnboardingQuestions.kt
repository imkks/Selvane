package app.cycleoffline.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.cycleoffline.R
import app.cycleoffline.data.PersonalAnswers
import app.cycleoffline.data.PersonalizationQuestions
import app.cycleoffline.data.planSummary
import java.time.LocalDate

/**
 * Wave F personalization UI: the optional questionnaire, the Home setup
 * checklist, and the story/insight rail.
 *
 * Rules kept from the unslop/design-check passes: theme tokens only (no raw
 * fontSize), page edge 24 / card padding 20 via [Space], the one chip
 * ([SelvaneChip]), 48dp targets, sentence case, quiet progress. State is
 * hoisted: these composables own only transient step/selection state and
 * report through callbacks — persistence is the integrator's job
 * (PersonalizationStore).
 *
 * Integrator placement:
 * - Questionnaire: offer it AFTER first value — e.g. a Home checklist item
 *   or a gentle card once she lands on Home after Begin — never as a gate
 *   in front of onboarding. Full-screen route or sheet both fit; it scrolls
 *   internally. On [onFinish], save answers (completedEpochDay is already
 *   stamped) and show Home. On [onSkipAll], save the returned answers too
 *   (they carry the completed stamp, so she is never nagged again).
 * - Checklist + rail: Home, below the hero/ring and above Discover
 *   content; hide the checklist once every item is done or dismissed.
 */

// ---- Questionnaire ----------------------------------------------------------

/**
 * One question per step, every step skippable, ending on the "your plan"
 * summary. [modeKey] is Mode.key ("period" / "ttc" / "pregnancy").
 * [initial] pre-fills answers when she revisits from Profile.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PersonalizationQuestions(
    modeKey: String,
    initial: PersonalAnswers = PersonalAnswers(),
    onFinish: (PersonalAnswers) -> Unit,
    onSkipAll: (PersonalAnswers) -> Unit,
    modifier: Modifier = Modifier,
) {
    val questions = remember(modeKey) { PersonalizationQuestions.forMode(modeKey) }
    var answers by remember(initial) { mutableStateOf(initial) }
    // step == questions.size is the plan summary.
    var step by remember(modeKey) { mutableStateOf(0) }
    val today = remember { LocalDate.now().toEpochDay() }

    fun settled(): PersonalAnswers =
        answers.copy(completedEpochDay = answers.completedEpochDay ?: today, dismissed = false)

    Column(
        modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Space.Page, vertical = Space.Lg),
    ) {
        Eyebrow(stringResource(R.string.onboarding_eyebrow))
        Spacer(Modifier.height(Space.Md))

        if (step < questions.size) {
            val question = questions[step]
            val selected = PersonalizationQuestions.selectedKeys(answers, question.id)

            // Quiet progress: dots + plain words, no percentage pressure.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.Xs),
                modifier = Modifier.semantics {
                    contentDescription =
                        "Question ${step + 1} of ${questions.size}, optional"
                },
            ) {
                questions.indices.forEach { index ->
                    Box(
                        Modifier
                            .size(if (index == step) 8.dp else 6.dp)
                            .clip(CircleShape)
                            .background(
                                if (index <= step) Brand.RoseGold
                                else MaterialTheme.colorScheme.outlineVariant,
                            ),
                    )
                }
                Spacer(Modifier.width(Space.Xs))
                Text(
                    stringResource(
                        R.string.onboarding_progress, step + 1, questions.size,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(Space.Lg))

            Text(question.prompt, style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(Space.Xs))
            Text(
                question.helper,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(Space.Lg))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Space.Xs),
                verticalArrangement = Arrangement.spacedBy(Space.Xs),
            ) {
                question.options.forEach { option ->
                    val isSelected = option.key in selected
                    SelvaneChip(label = option.label, selected = isSelected) {
                        val next = when {
                            question.multiSelect && isSelected -> selected - option.key
                            question.multiSelect -> selected + option.key
                            isSelected -> emptySet() // tap again to un-answer
                            else -> setOf(option.key)
                        }
                        answers = PersonalizationQuestions.applyAnswer(
                            answers, question.id, next,
                        )
                    }
                }
            }
            Spacer(Modifier.height(Space.Section))

            RosePillButton(
                text = stringResource(
                    if (step == questions.lastIndex) {
                        R.string.onboarding_see_plan
                    } else {
                        R.string.action_continue
                    },
                ),
            ) { step++ }
            Spacer(Modifier.height(Space.Xs))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (step > 0) {
                    QuietTextButton(stringResource(R.string.action_back)) { step-- }
                } else {
                    Spacer(Modifier.width(Space.Xs))
                }
                QuietTextButton(stringResource(R.string.onboarding_skip_question)) {
                    // Skipping clears any half-made selection for this step.
                    answers = PersonalizationQuestions.applyAnswer(
                        answers, question.id, emptySet(),
                    )
                    step++
                }
            }
            Spacer(Modifier.height(Space.Md))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                QuietTextButton(stringResource(R.string.onboarding_skip_all)) {
                    onSkipAll(settled())
                }
            }
        } else {
            // The plan moment: her answers reflected back as what Selvane
            // will do. Works even if she skipped every question.
            Text(
                stringResource(R.string.onboarding_plan_title),
                style = MaterialTheme.typography.headlineMedium,
            )
            Spacer(Modifier.height(Space.Xs))
            Text(
                stringResource(R.string.onboarding_plan_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(Space.Lg))
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(Radius.Card)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, Radius.Card)
                    .padding(Space.Card),
                verticalArrangement = Arrangement.spacedBy(Space.Md),
            ) {
                planSummary(answers, modeKey).forEach { line ->
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.Sm)) {
                        Box(
                            Modifier
                                .padding(top = Space.Xs)
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(Brand.Apricot),
                        )
                        Text(line, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
            Spacer(Modifier.height(Space.Section))
            RosePillButton(text = stringResource(R.string.onboarding_start)) {
                onFinish(settled())
            }
            Spacer(Modifier.height(Space.Md))
            PrivacyNote(stringResource(R.string.privacy_only_on_this_phone))
        }
    }
}

/** Quiet 48dp text action — secondary to the rose pill, never competing. */
@Composable
private fun QuietTextButton(text: String, onClick: () -> Unit) {
    val haptic = rememberHapticTick()
    Box(
        Modifier
            .heightIn(min = 48.dp)
            .clip(Radius.Control)
            .clickable { haptic(); onClick() }
            .padding(horizontal = Space.Sm)
            .semantics(mergeDescendants = true) {
                contentDescription = text
                role = Role.Button
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = Brand.RoseSoft,
        )
    }
}

// ---- Home setup checklist ---------------------------------------------------

/** One setup step. [id] is stable ("personalize", "reminders", "backup"…). */
data class SetupChecklistItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val done: Boolean,
)

/**
 * Gentle first-week checklist for Home. Done items stay visible (quietly
 * checked) until the integrator hides the card; nothing is framed as
 * overdue or incomplete-in-a-bad-way, and dismissing is one tap.
 */
@Composable
fun HomeSetupChecklist(
    items: List<SetupChecklistItem>,
    onItemClick: (SetupChecklistItem) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    val haptic = rememberHapticTick()
    Column(
        modifier
            .fillMaxWidth()
            .clip(Radius.Card)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, Radius.Card)
            .padding(Space.Card),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.home_setup_title),
                style = MaterialTheme.typography.titleLarge,
            )
            Box(
                Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable { haptic(); onDismiss() }
                    .semantics {
                        contentDescription = "Dismiss setup checklist"
                        role = Role.Button
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    SelvaneIcons.Close,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(SelvaneIcons.IconSize),
                )
            }
        }
        Text(
            stringResource(R.string.home_setup_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Space.Md))
        items.forEachIndexed { index, item ->
            if (index > 0) Spacer(Modifier.height(Space.Xs))
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(Radius.Control)
                    .clickable(enabled = !item.done) { haptic(); onItemClick(item) }
                    .padding(vertical = Space.Xs)
                    .semantics(mergeDescendants = true) {
                        contentDescription =
                            if (item.done) "${item.title}, done" else item.title
                        role = Role.Button
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.Sm),
            ) {
                Icon(
                    if (item.done) SelvaneIcons.CheckCircle else SelvaneIcons.Moon,
                    contentDescription = null,
                    tint = if (item.done) Brand.Success else Brand.RoseGold,
                    modifier = Modifier.size(SelvaneIcons.IconSize),
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        item.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (item.done) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                    )
                    Text(
                        item.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (!item.done) {
                    Icon(
                        SelvaneIcons.ArrowForward,
                        contentDescription = null,
                        tint = Brand.IconDim,
                        modifier = Modifier.size(SelvaneIcons.IconSize),
                    )
                }
            }
        }
    }
}

// ---- Story / insight rail ---------------------------------------------------

/** One rail card: a story guide, an insight hint, or a reading suggestion. */
data class RailCard(
    val id: String,
    val eyebrow: String,
    val title: String,
    val subtitle: String = "",
)

/**
 * Horizontal story/insight rail for Home. Cards are quiet surfaces; the
 * integrator supplies content (story guides, insightHints lines, consult
 * starters) and handles navigation by [RailCard.id].
 */
@Composable
fun StoryInsightRail(
    title: String,
    cards: List<RailCard>,
    onCardClick: (RailCard) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (cards.isEmpty()) return
    val haptic = rememberHapticTick()
    Column(modifier.fillMaxWidth()) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(Space.Sm))
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(Space.Sm),
        ) {
            cards.forEach { card ->
                Column(
                    Modifier
                        .width(220.dp)
                        .heightIn(min = 120.dp)
                        .clip(Radius.Card)
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, Radius.Card)
                        .clickable { haptic(); onCardClick(card) }
                        .padding(Space.Card)
                        .semantics(mergeDescendants = true) {
                            contentDescription = card.title
                            role = Role.Button
                        },
                    verticalArrangement = Arrangement.spacedBy(Space.Xs),
                ) {
                    Eyebrow(card.eyebrow)
                    Text(card.title, style = MaterialTheme.typography.titleMedium)
                    if (card.subtitle.isNotBlank()) {
                        Text(
                            card.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
