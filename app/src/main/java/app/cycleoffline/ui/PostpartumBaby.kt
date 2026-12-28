package app.cycleoffline.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.cycleoffline.data.BabyDayLog
import app.cycleoffline.data.BabyMath
import app.cycleoffline.data.BabyState
import app.cycleoffline.data.BleedingLevel
import app.cycleoffline.data.DailyContent
import app.cycleoffline.data.MilestoneCatalog
import app.cycleoffline.data.PostpartumDayLog
import app.cycleoffline.data.PostpartumMath
import app.cycleoffline.data.PostpartumMood
import app.cycleoffline.data.PostpartumState
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

/**
 * Wave D — postpartum + baby home screens. State is hoisted: these
 * composables render what they are given and report changes through
 * callbacks; the integrator owns navigation, persistence
 * (PostpartumBabyStore) and the birth-date / profile / growth dialogs.
 *
 * House rules honoured: Theme tokens only (no raw fontSize), 24dp page /
 * 20dp card padding, the one SelvaneChip, SelvaneIcons, 48dp targets,
 * TalkBack labels and state descriptions, sentence case, no exclamation.
 * Click handlers are the last parameter of every composable here, and
 * call sites inside this file use named arguments where a component's
 * handler is not last (StepperRow) — the trailing-lambda trap that
 * crashed Profile in v0.4.2 stays closed.
 *
 * Hero art: drawn moon fallback (NightGarden + MoonDots) until the
 * postpartum/baby art batch lands in the media manifest; swap the hero
 * Box content for the generated art then, keeping the same text layout.
 */

// ---------------------------------------------------------------------------
// Postpartum
// ---------------------------------------------------------------------------

/**
 * Postpartum home: day hero, the day's note, today's log, check-in
 * suggestions, and a gentle route onward to baby mode.
 *
 * @param onLogToday called with the full updated log for [today] on every
 *   chip/stepper change (autosave, like the rest of Selvane).
 * @param onChooseBirthDate integrator shows its date picker; also used to
 *   correct the date later.
 * @param onOpenBaby integrator switches mode/tab to baby. Last parameter,
 *   so a trailing lambda binds here — prefer named arguments regardless.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PostpartumHome(
    state: PostpartumState,
    today: LocalDate = LocalDate.now(),
    modifier: Modifier = Modifier,
    onLogToday: (PostpartumDayLog) -> Unit,
    onChooseBirthDate: () -> Unit,
    onOpenBaby: () -> Unit,
) {
    val birthDate = state.birthEpochDay?.let { LocalDate.ofEpochDay(it) }
    val day = birthDate?.let { PostpartumMath.dayNumber(it, today) }
    var noteExpanded by remember { mutableStateOf(false) }
    var moodExpanded by remember { mutableStateOf(false) }
    var checkinsExpanded by remember { mutableStateOf(false) }
    val todayLog = state.logFor(today) ?: PostpartumDayLog(dateEpochDay = today.toEpochDay())

    Column(
        modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Space.Page, vertical = Space.Lg),
        verticalArrangement = Arrangement.spacedBy(Space.Md),
    ) {
        // Hero: drawn moon fallback until the postpartum art batch lands.
        Box(
            Modifier.fillMaxWidth().clip(Radius.Panel)
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            NightGarden(
                modifier = Modifier.fillMaxWidth(),
                litCount = 8,
                bloomCount = day?.let { (it / 4).coerceIn(0, 9) } ?: 0,
                phaseProgress = day?.let { PostpartumMath.arcProgress(it) },
            ) {
                Column(Modifier.padding(Space.Card)) {
                    MoonDots(
                        phaseProgress = day?.let { PostpartumMath.arcProgress(it) },
                        contentDescription = day?.let {
                            "Moon phase for postpartum day $it"
                        },
                    )
                    Spacer(Modifier.height(Space.Md))
                    Text(
                        text = when {
                            day == null -> "Your recovery, day by day"
                            PostpartumMath.isWithinArc(day) -> "Day $day"
                            else -> "Day $day"
                        },
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(Space.Xs))
                    Text(
                        text = when {
                            birthDate == null ->
                                "Add the birth date when you are ready. No hurry."
                            day == null ->
                                "The birth date is still ahead."
                            PostpartumMath.isWithinArc(day) ->
                                "Of the first ${PostpartumMath.ARC_DAYS} days. Rest is the work."
                            else ->
                                "Beyond the first ${PostpartumMath.ARC_DAYS} days, still recovering."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (birthDate != null) {
                        Spacer(Modifier.height(Space.Sm))
                        Text(
                            text = "Birth date ${birthDate.format(dateFmt)}",
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (birthDate == null || day == null) {
            EmptyState(
                title = "Begin when you are ready",
                body = "The birth date starts the day count. Nothing is deleted.",
                actionLabel = "Choose the birth date",
                onAction = onChooseBirthDate,
            )
        } else {
            // Daily note for this day of the arc (clamped past day 41).
            // Three lines until tapped open — a note carrying a safety
            // clause is shown in full, never ellipsised mid-sentence.
            val note = DailyContent.postpartumDay(day.coerceIn(1, PostpartumMath.ARC_DAYS))
            val noteHasSafetyClause = listOf(
                "seek care", "seek help", "urgent", "promptly",
                "heavy bleeding", "fever", "severe pain",
                "clinician sooner", "contact your clinician",
                "call your clinician", "emergency",
            ).any { it in (note.body + " " + note.tip).lowercase() }
            Column(
                Modifier.fillMaxWidth().clip(Radius.Card)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, Radius.Card)
                    .clickable { noteExpanded = !noteExpanded }
                    .padding(Space.Card)
                    .semantics(mergeDescendants = true) {
                        contentDescription = note.title +
                            if (noteExpanded) ". Read less" else ". Read more"
                        role = Role.Button
                    },
            ) {
                Text(
                    note.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(Space.Xs))
                Text(
                    note.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = if (noteExpanded || noteHasSafetyClause) {
                        Int.MAX_VALUE
                    } else {
                        3
                    },
                    overflow = TextOverflow.Ellipsis,
                )
                if (noteExpanded || noteHasSafetyClause) {
                Spacer(Modifier.height(Space.Sm))
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(Space.Sm),
                ) {
                    Icon(
                        SelvaneIcons.Leaf, contentDescription = null,
                        tint = Brand.RoseSoft, modifier = Modifier.size(SelvaneIcons.IconSize),
                    )
                    Text(
                        note.tip,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                }
                }
                Spacer(Modifier.height(Space.Sm))
                Text(
                    if (noteExpanded) "Read less" else "Read more",
                    color = Brand.RoseSoft,
                    style = MaterialTheme.typography.labelLarge,
                )
            }

            SectionTitle("How today feels")
            Column(
                Modifier.fillMaxWidth().clip(Radius.Card)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, Radius.Card)
                    .padding(Space.Card),
                verticalArrangement = Arrangement.spacedBy(Space.Sm),
            ) {
                Text(
                    "Bleeding",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Space.Xs),
                    verticalArrangement = Arrangement.spacedBy(Space.Xs),
                ) {
                    BleedingLevel.values().forEach { level ->
                        SelvaneChip(
                            label = level.label,
                            selected = todayLog.bleeding == level,
                        ) {
                            onLogToday(
                                todayLog.copy(
                                    bleeding = if (todayLog.bleeding == level) null else level,
                                ),
                            )
                        }
                    }
                }
                Text(
                    "If bleeding is heavy, or you feel unwell, " +
                        "contact your clinician promptly.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Brand.Apricot,
                )
                ExpandRow(
                    label = "Mood" + (todayLog.mood?.let { " · ${it.label}" } ?: ""),
                    expanded = moodExpanded,
                    onToggle = { moodExpanded = !moodExpanded },
                )
                if (moodExpanded) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Space.Xs),
                    verticalArrangement = Arrangement.spacedBy(Space.Xs),
                ) {
                    PostpartumMood.values().forEach { mood ->
                        SelvaneChip(
                            label = mood.label,
                            selected = todayLog.mood == mood,
                        ) {
                            onLogToday(
                                todayLog.copy(
                                    mood = if (todayLog.mood == mood) null else mood,
                                ),
                            )
                        }
                    }
                }
                }
                Text(
                    "Diary, not an assessment.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(
                Modifier.fillMaxWidth().clip(Radius.Card)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, Radius.Card)
                    .padding(vertical = Space.Xs),
            ) {
            StepperRow(
                label = "Sleep, in stretches",
                valueText = todayLog.sleepHours?.let { "${formatDecimal(it.toDouble())} hours" }
                    ?: "Not logged",
                onMinus = {
                    onLogToday(
                        todayLog.copy(
                            sleepHours = stepHours(todayLog.sleepHours, -0.5f),
                        ),
                    )
                },
                onPlus = {
                    onLogToday(
                        todayLog.copy(
                            sleepHours = stepHours(todayLog.sleepHours, 0.5f),
                        ),
                    )
                },
                minusEnabled = (todayLog.sleepHours ?: 0f) > 0f,
                plusEnabled = (todayLog.sleepHours ?: 0f) < 24f,
            )
            StepperRow(
                label = "Feedings today",
                valueText = todayLog.feedingCount?.toString() ?: "Not logged",
                onMinus = {
                    onLogToday(
                        todayLog.copy(
                            feedingCount = stepCount(todayLog.feedingCount, -1, max = 40),
                        ),
                    )
                },
                onPlus = {
                    onLogToday(
                        todayLog.copy(
                            feedingCount = stepCount(todayLog.feedingCount, 1, max = 40),
                        ),
                    )
                },
                minusEnabled = (todayLog.feedingCount ?: 0) > 0,
                plusEnabled = (todayLog.feedingCount ?: 0) < 40,
            )
            }

            SectionTitle("Check-ins to plan")
            Column(
                Modifier.fillMaxWidth().clip(Radius.Card)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, Radius.Card)
                    .padding(Space.Card),
                verticalArrangement = Arrangement.spacedBy(Space.Md),
            ) {
                val checkups = PostpartumMath.checkups(birthDate)
                val nextCheckup = checkups.firstOrNull { !it.date.isBefore(today) }
                    ?: checkups.lastOrNull()
                val shown = if (checkinsExpanded) checkups
                    else listOfNotNull(nextCheckup)
                shown.forEach { checkup ->
                    val past = checkup.date.isBefore(today)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(Space.Sm),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            SelvaneIcons.Calendar, contentDescription = null,
                            tint = if (past) Brand.IconDim else Brand.RoseSoft,
                            modifier = Modifier.size(SelvaneIcons.IconSize),
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                checkup.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (past) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                checkup.date.format(shortFmt) +
                                    if (past) " · passed" else "",
                                style = MaterialTheme.typography.bodySmall.tabular(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (checkinsExpanded || checkup == nextCheckup) {
                                Spacer(Modifier.height(Space.Xxs))
                                Text(
                                    checkup.body,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                if (checkups.size > 1) {
                    ExpandRow(
                        label = "All check-ins",
                        expanded = checkinsExpanded,
                        onToggle = { checkinsExpanded = !checkinsExpanded },
                    )
                }
                Text(
                    "Suggestions for your clinician, who knows your situation. " +
                        "If anything feels wrong, contact your clinician sooner.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            RouteRow(
                icon = SelvaneIcons.HeartOutline,
                title = "Open baby mode",
                onClick = onOpenBaby,
            )
            RouteRow(
                icon = SelvaneIcons.Calendar,
                title = "Change the birth date",
                onClick = onChooseBirthDate,
            )
        }

        Spacer(Modifier.height(Space.Sm))
    }
}

// ---------------------------------------------------------------------------
// Baby
// ---------------------------------------------------------------------------

/**
 * Baby home: age hero, today's feeding/sleep/diaper counts, growth
 * entries, and the milestones checklist.
 *
 * @param onLogToday called with the full updated log for [today] on every
 *   stepper change (autosave).
 * @param onToggleMilestone (milestoneId, marked) — integrator persists via
 *   BabyState.withMilestone, stamping [today] when marking.
 * @param onAddGrowth integrator shows its measurement dialog.
 * @param onEditBabyProfile integrator shows name + birth-date editing.
 * @param onOpenPostpartum integrator switches mode/tab back to postpartum.
 *   Last parameter, so a trailing lambda binds here — prefer named
 *   arguments regardless.
 */
@Composable
fun BabyHome(
    state: BabyState,
    today: LocalDate = LocalDate.now(),
    modifier: Modifier = Modifier,
    onLogToday: (BabyDayLog) -> Unit,
    onToggleMilestone: (milestoneId: String, marked: Boolean) -> Unit,
    onAddGrowth: () -> Unit,
    onEditBabyProfile: () -> Unit,
    onOpenPostpartum: () -> Unit,
) {
    val birthDate = state.birthEpochDay?.let { LocalDate.ofEpochDay(it) }
    val ageLabel = birthDate?.let { BabyMath.ageLabel(it, today) }
    val todayLog = state.logFor(today) ?: BabyDayLog(dateEpochDay = today.toEpochDay())
    val displayName = state.name.trim().takeIf { it.isNotEmpty() } ?: "Your baby"
    var growthExpanded by remember { mutableStateOf(false) }
    var milestonesExpanded by remember { mutableStateOf(false) }

    Column(
        modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Space.Page, vertical = Space.Lg),
        verticalArrangement = Arrangement.spacedBy(Space.Md),
    ) {
        // Hero: drawn moon fallback until the baby art batch lands.
        Box(
            Modifier.fillMaxWidth().clip(Radius.Panel)
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            NightGarden(
                modifier = Modifier.fillMaxWidth(),
                litCount = 8,
                bloomCount = 3,
                phaseProgress = birthDate?.let {
                    BabyMath.ageDays(it, today)?.let { days ->
                        (days % 28) / 28f
                    }
                },
            ) {
                Column(Modifier.padding(Space.Card)) {
                    MoonDots(
                        contentDescription = ageLabel?.let { "$displayName, $it" },
                    )
                    Spacer(Modifier.height(Space.Md))
                    Text(
                        displayName,
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(Space.Xs))
                    Text(
                        text = ageLabel ?: "Add a name and birth date when you are ready.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (birthDate != null) {
                        Spacer(Modifier.height(Space.Sm))
                        Text(
                            text = "Born ${birthDate.format(dateFmt)}",
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        SectionTitle("Today so far")
        Column(
            Modifier.fillMaxWidth().clip(Radius.Card)
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, Radius.Card)
                .padding(vertical = Space.Xs),
        ) {
        StepperRow(
            label = "Feedings",
            valueText = todayLog.feedingCount?.toString() ?: "Not logged",
            onMinus = {
                onLogToday(
                    todayLog.copy(
                        feedingCount = stepCount(todayLog.feedingCount, -1, max = 40),
                    ),
                )
            },
            onPlus = {
                onLogToday(
                    todayLog.copy(
                        feedingCount = stepCount(todayLog.feedingCount, 1, max = 40),
                    ),
                )
            },
            minusEnabled = (todayLog.feedingCount ?: 0) > 0,
            plusEnabled = (todayLog.feedingCount ?: 0) < 40,
        )
        StepperRow(
            label = "Sleep, in stretches",
            valueText = todayLog.sleepHours?.let { "${formatDecimal(it.toDouble())} hours" }
                ?: "Not logged",
            onMinus = {
                onLogToday(todayLog.copy(sleepHours = stepHours(todayLog.sleepHours, -0.5f)))
            },
            onPlus = {
                onLogToday(todayLog.copy(sleepHours = stepHours(todayLog.sleepHours, 0.5f)))
            },
            minusEnabled = (todayLog.sleepHours ?: 0f) > 0f,
            plusEnabled = (todayLog.sleepHours ?: 0f) < 24f,
        )
        StepperRow(
            label = "Wet diapers",
            valueText = todayLog.wetDiapers?.toString() ?: "Not logged",
            onMinus = {
                onLogToday(
                    todayLog.copy(wetDiapers = stepCount(todayLog.wetDiapers, -1, max = 30)),
                )
            },
            onPlus = {
                onLogToday(
                    todayLog.copy(wetDiapers = stepCount(todayLog.wetDiapers, 1, max = 30)),
                )
            },
            minusEnabled = (todayLog.wetDiapers ?: 0) > 0,
            plusEnabled = (todayLog.wetDiapers ?: 0) < 30,
        )
        StepperRow(
            label = "Dirty diapers",
            valueText = todayLog.dirtyDiapers?.toString() ?: "Not logged",
            onMinus = {
                onLogToday(
                    todayLog.copy(dirtyDiapers = stepCount(todayLog.dirtyDiapers, -1, max = 30)),
                )
            },
            onPlus = {
                onLogToday(
                    todayLog.copy(dirtyDiapers = stepCount(todayLog.dirtyDiapers, 1, max = 30)),
                )
            },
            minusEnabled = (todayLog.dirtyDiapers ?: 0) > 0,
            plusEnabled = (todayLog.dirtyDiapers ?: 0) < 30,
        )
        }

        SectionTitle("Growth")
        Column(
            Modifier.fillMaxWidth().clip(Radius.Card)
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, Radius.Card)
                .padding(Space.Card),
            verticalArrangement = Arrangement.spacedBy(Space.Sm),
        ) {
            val recent = state.growth.sortedByDescending { it.dateEpochDay }
            if (recent.isEmpty()) {
                Text(
                    "No measurements yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                val shown = if (growthExpanded) recent else recent.take(1)
                shown.forEach { entry ->
                    val date = LocalDate.ofEpochDay(entry.dateEpochDay)
                    val parts = listOfNotNull(
                        entry.weightKg?.let { "${formatDecimal(it)} kg" },
                        entry.lengthCm?.let { "${formatDecimal(it)} cm" },
                    ).joinToString(" · ")
                    Row(
                        Modifier.fillMaxWidth()
                            .semantics(mergeDescendants = true) {
                                contentDescription = "${date.format(dateFmt)}, $parts"
                            },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            date.format(shortFmt),
                            style = MaterialTheme.typography.bodyMedium.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            parts,
                            style = MaterialTheme.typography.bodyLarge.tabular(),
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                if (recent.size > 1) {
                    ExpandRow(
                        label = "History (${recent.size})",
                        expanded = growthExpanded,
                        onToggle = { growthExpanded = !growthExpanded },
                    )
                }
            }
            TextButton(
                onClick = onAddGrowth,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(
                    "Add measurement",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        SectionTitle("Milestones to notice")
        Column(
            Modifier.fillMaxWidth().clip(Radius.Card)
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, Radius.Card)
                .padding(Space.Card),
            verticalArrangement = Arrangement.spacedBy(Space.Xs),
        ) {
            if (birthDate == null && !milestonesExpanded) {
                Text(
                    "Add the birth date to see milestones for this age — " +
                        "these are the earliest to notice.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val shownMilestones = if (milestonesExpanded) {
                MilestoneCatalog.all
            } else {
                // Next three for her age: unmarked milestones whose window
                // opens around now (not the newborn list at nine months).
                val ageMonths = birthDate?.let {
                    ChronoUnit.MONTHS.between(it, today).toInt().coerceAtLeast(0)
                }
                val unmarked = MilestoneCatalog.all
                    .filter { !state.isMilestoneMarked(it.id) }
                    .sortedBy { milestoneStartMonth(it.id) }
                if (ageMonths == null) {
                    unmarked.take(3)
                } else {
                    val aroundNow = unmarked.filter {
                        milestoneStartMonth(it.id) >= ageMonths - 3
                    }
                    (aroundNow + unmarked).distinctBy { it.id }.take(3)
                }
            }
            shownMilestones.forEach { milestone ->
                val marked = state.isMilestoneMarked(milestone.id)
                val markDate = state.milestones
                    .firstOrNull { it.milestoneId == milestone.id }
                    ?.dateEpochDay
                    ?.let { LocalDate.ofEpochDay(it) }
                Row(
                    Modifier.fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(Radius.Control)
                        .clickable { onToggleMilestone(milestone.id, !marked) }
                        .padding(vertical = Space.Sm)
                        .semantics(mergeDescendants = true) {
                            contentDescription = buildString {
                                append(milestone.label)
                                append(". ")
                                append(milestone.gentleRange)
                                if (marked && markDate != null) {
                                    append(". Noticed ")
                                    append(markDate.format(dateFmt))
                                }
                            }
                            role = Role.Button
                            stateDescription = if (marked) "Noticed" else "Not yet noticed"
                        },
                    horizontalArrangement = Arrangement.spacedBy(Space.Sm),
                    verticalAlignment = Alignment.Top,
                ) {
                    Box(
                        Modifier.size(28.dp).clip(CircleShape)
                            .background(
                                if (marked) Brand.PlumDeep
                                else MaterialTheme.colorScheme.surfaceVariant,
                            )
                            .border(
                                1.dp,
                                if (marked) Brand.RoseSoft.copy(alpha = 0.7f)
                                else MaterialTheme.colorScheme.outlineVariant,
                                CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (marked) {
                            Icon(
                                SelvaneIcons.Check, contentDescription = null,
                                tint = Brand.RoseSoft,
                                modifier = Modifier.size(SelvaneIcons.IconSize),
                            )
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            milestone.label,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = if (marked) FontWeight.Medium else FontWeight.Normal,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            milestone.gentleRange +
                                if (marked && markDate != null) {
                                    " · noticed ${markDate.format(shortFmt)}"
                                } else {
                                    ""
                                },
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (milestonesExpanded) {
                            Text(
                                milestone.note,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            ExpandRow(
                label = "All milestones",
                expanded = milestonesExpanded,
                onToggle = { milestonesExpanded = !milestonesExpanded },
            )
            Text(
                "Every baby keeps their own pace. " +
                    "Ask your clinician about anything you wonder about.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        RouteRow(
            icon = SelvaneIcons.Moon,
            title = "Open postpartum",
            onClick = onOpenPostpartum,
        )
        RouteRow(
            icon = SelvaneIcons.Person,
            title = "Name and birth date",
            onClick = onEditBabyProfile,
        )

        Spacer(Modifier.height(Space.Sm))
    }
}

// ---------------------------------------------------------------------------
// Shared small pieces (this file only; Components.kt stays untouched)
// ---------------------------------------------------------------------------

/** Quiet one-line expander: label + See all / Show less, 48dp target. */
@Composable
private fun ExpandRow(label: String, expanded: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(Radius.Control)
            .clickable(onClick = onToggle)
            .semantics(mergeDescendants = true) {
                contentDescription = label + if (expanded) ". Hide" else ". Show"
                role = Role.Button
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            if (expanded) "Hide" else "Show",
            color = Brand.RoseSoft,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Icon(
            SelvaneIcons.ChevronDown,
            contentDescription = null,
            tint = Brand.IconDim,
            modifier = Modifier.size(SelvaneIcons.IconSize)
                .rotate(if (expanded) 180f else 0f),
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(top = Space.Sm),
    )
}

/** Quiet row that routes onward — no card chrome. 48dp minimum target. */
@Composable
private fun RouteRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(Radius.Control)
            .clickable(onClick = onClick)
            .padding(horizontal = Space.Xs, vertical = Space.Sm)
            .semantics(mergeDescendants = true) {
                contentDescription = title
                role = Role.Button
            },
        horizontalArrangement = Arrangement.spacedBy(Space.Sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon, contentDescription = null,
            tint = Brand.RoseSoft, modifier = Modifier.size(SelvaneIcons.IconSize),
        )
        Text(
            title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Icon(
            SelvaneIcons.ArrowForward, contentDescription = null,
            tint = Brand.IconDim, modifier = Modifier.size(SelvaneIcons.IconSize),
        )
    }
}

/** Month each milestone window roughly opens (mirrors the catalog ranges). */
private fun milestoneStartMonth(id: String): Int = when (id) {
    "first_smile" -> 0
    "head_steady", "cooing" -> 2
    "rolls_over", "reaches_grasps" -> 3
    "sits_supported" -> 4
    "sits_alone" -> 5
    "first_foods", "crawls_moves" -> 6
    "first_word_sounds" -> 7
    "pulls_to_stand" -> 8
    "first_steps" -> 11
    else -> 0
}

/** Step a count, treating "not logged" as 0; stepping back to 0 clears to not-logged. */
private fun stepCount(current: Int?, delta: Int, max: Int): Int? {
    val next = ((current ?: 0) + delta).coerceIn(0, max)
    return next.takeIf { it > 0 }
}

/** Step sleep by half hours; stepping back to 0 clears to not-logged. */
private fun stepHours(current: Float?, delta: Float): Float? {
    val next = ((current ?: 0f) + delta).coerceIn(0f, 24f)
    val rounded = (next * 2f).roundToInt() / 2f
    return rounded.takeIf { it > 0f }
}

/** "3.5" stays "3.5", "4.0" becomes "4" — calm numbers, tabular style does the rest. */
private fun formatDecimal(value: Double): String {
    val rounded = (value * 10).roundToInt() / 10.0
    return if (rounded == rounded.roundToInt().toDouble()) {
        rounded.roundToInt().toString()
    } else {
        rounded.toString()
    }
}
