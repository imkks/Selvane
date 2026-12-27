package app.cycleoffline.data

import java.time.LocalDate

/**
 * Wave C daily layer: one distinct note for every pregnancy day (1–294),
 * phase notes for period/TTC days, and a 41-day postpartum recovery arc.
 *
 * All writing here is original to Selvane. It is general, gentle
 * information only — no diagnoses, no promises about how a body will
 * behave, and clinician copy wherever a symptom could matter. Nothing in
 * this file leaves the phone; it is plain bundled data.
 *
 * Data-pack shape: the notes live in structured lists ([pregnancyWeeks],
 * [pregnancyDayFocuses], [phaseNotes], [ttcOverlays], [postpartumNotes])
 * so a replacement pack can be swapped in by replacing those lists while
 * keeping the [DailyContent] contract and counts honest.
 */
data class DailyNote(val title: String, val body: String, val tip: String)

object DailyContent {

    /** 42 week themes × 7 day focuses = 294 distinct pregnancy notes. */
    val pregnancyCount: Int get() = pregnancyWeeks.size * pregnancyDayFocuses.size

    /** 8 phase sets (4 base + 4 TTC variants) × 28 notes each = 224. */
    val phaseCount: Int get() = phaseNotes.values.sumOf { it.size } * 2

    /** One hand-written note per postpartum day, 1–41. */
    val postpartumCount: Int get() = postpartumNotes.size

    /** Canonical phase keys accepted by [phaseNote], base then TTC. */
    val phaseKeys: List<String> = listOf(
        "menstrual", "follicular", "ovulation", "luteal",
        "ttc_menstrual", "ttc_follicular", "ttc_ovulation", "ttc_luteal",
    )

    /**
     * Note for pregnancy [day] counted from the first day of the last
     * period (day 1) to the end of week 42 (day 294). Out-of-range days
     * clamp to the nearest end rather than crashing a home screen.
     * Composed from the week's theme plus a day-of-week focus, so every
     * one of the 294 notes is distinct text.
     */
    fun pregnancyDay(day: Int): DailyNote {
        val clamped = day.coerceIn(1, pregnancyCount)
        val week = pregnancyWeeks[(clamped - 1) / 7]
        val focus = pregnancyDayFocuses[(clamped - 1) % 7]
        val weekNumber = (clamped - 1) / 7 + 1
        return DailyNote(
            title = "Week $weekNumber · ${focus.name}",
            body = week.body + " " + focus.body
                .replace("{day}", clamped.toString())
                .replace("{week}", weekNumber.toString()),
            tip = focus.tip,
        )
    }

    /**
     * Note for a cycle [phase] on [dayInCycle] (1-based; any value wraps
     * safely). Phases: menstrual, follicular, ovulation, luteal, plus
     * ttc_ variants of each. Aliases from the cycle engine are accepted
     * (PERIOD, FERTILE, LATE, any case, ttc- / ttc: prefixes). Unknown
     * phases fall back to follicular. Rotation is by day in cycle, so a
     * 28-day span never repeats within a phase.
     */
    fun phaseNote(phase: String, dayInCycle: Int): DailyNote {
        val key = normalizePhase(phase)
        val base = phaseNotes.getValue(key.removePrefix("ttc_"))
        val index = Math.floorMod(dayInCycle - 1, base.size)
        val note = base[index]
        if (!key.startsWith("ttc_")) return note
        val overlay = ttcOverlays.getValue(key.removePrefix("ttc_"))
        return note.copy(
            body = note.body + " " + overlay[index % overlay.size].first,
            tip = overlay[index % overlay.size].second,
        )
    }

    /** Note for postpartum [day] 1–41, clamped at both ends. */
    fun postpartumDay(day: Int): DailyNote =
        postpartumNotes[day.coerceIn(1, postpartumNotes.size) - 1]

    private fun normalizePhase(phase: String): String {
        var key = phase.trim().lowercase()
            .replace('-', '_').replace(':', '_').replace(' ', '_')
        val ttc = key.startsWith("ttc_")
        if (ttc) key = key.removePrefix("ttc_")
        val base = when (key) {
            "menstrual", "period", "bleeding" -> "menstrual"
            "follicular", "building" -> "follicular"
            "ovulation", "fertile", "peak" -> "ovulation"
            "luteal", "late", "pms" -> "luteal"
            else -> "follicular"
        }
        return if (ttc) "ttc_$base" else base
    }

    // ------------------------------------------------------ pregnancy pack

    private data class WeekTheme(val title: String, val body: String)
    private data class DayFocus(val name: String, val body: String, val tip: String)

    /**
     * Seven day-of-week focuses. {day} and {week} are substituted, so the
     * focus sentence is never word-identical two weeks running.
     */
    private val pregnancyDayFocuses: List<DayFocus> = listOf(
        DayFocus(
            "settle in",
            "Day {day} of the count, and week {week} is under way. Let today be ordinary where it can be; ordinary is underrated.",
            "Drink a glass of water before you check your phone.",
        ),
        DayFocus(
            "notice quietly",
            "On day {day}, take one slow minute to notice how your body actually feels, without grading it.",
            "Name three sensations, kindly, the way you would describe weather.",
        ),
        DayFocus(
            "move a little",
            "Day {day} suits a small amount of movement if you feel up to it — a short walk, gentle stretching, fresh air.",
            "Stop and rest if you feel dizzy, sore or simply done; that is information, not failure.",
        ),
        DayFocus(
            "eat kindly",
            "Week {week} is hungry work in its own way. On day {day}, small regular meals often sit better than heroic ones.",
            "Keep a snack where you will actually find it, not where it looks tidy.",
        ),
        DayFocus(
            "rest on purpose",
            "Rest is part of week {week}, not a reward for finishing it. Day {day} can hold a proper pause.",
            "Lie down or sit with your feet up for ten minutes, phone in another room.",
        ),
        DayFocus(
            "lean on people",
            "Day {day} is a good day to accept one offer of help, or to ask for a specific small thing.",
            "Specific asks work best: a lift, a meal, company at an appointment.",
        ),
        DayFocus(
            "look back gently",
            "Week {week} is nearly complete. On day {day}, notice one thing that is easier, or simply different, than a week ago.",
            "Write one line about this week somewhere you will find it later.",
        ),
    )

    /** 42 original week themes, counted from the last period. */
    private val pregnancyWeeks: List<WeekTheme> = listOf(
        WeekTheme("The counting begins",
            "Pregnancy weeks are counted from the first day of your last period, so this week is mostly preparation: an egg maturing and the womb lining renewing itself."),
        WeekTheme("A fertile window",
            "Ovulation often happens near the end of this week, and conception, if it happens, is most likely around now. There is nothing you can feel that confirms it either way."),
        WeekTheme("Too small to see",
            "If an egg was fertilised, it is dividing as it travels, a cluster of cells with a great deal of organising to do. Most people feel nothing at all this week."),
        WeekTheme("Settling in",
            "Around now a fertilised egg may implant in the womb lining. A test may only just begin to turn positive, and a negative one is not the final word yet."),
        WeekTheme("Early signals",
            "Hormones are rising and some people notice tender breasts, tiredness or a keener sense of smell. Others notice nothing, and that can be perfectly ordinary too."),
        WeekTheme("The queasy weeks",
            "Nausea often shows up around now, at any hour despite the name. Small, frequent, plain food tends to be easier than waiting until you are properly hungry."),
        WeekTheme("A heartbeat begins",
            "The heart is forming and beginning to beat in these early weeks. If you have bleeding or strong one-sided pain, contact a clinician promptly rather than waiting it out."),
        WeekTheme("First appointments",
            "Booking appointments and first scans often happen in the coming weeks. Writing your questions down beforehand means you do not have to remember them in the room."),
        WeekTheme("Tired to the bone",
            "Early-pregnancy tiredness can be unlike ordinary tiredness. It usually eases later, but for now earlier nights are a reasonable plan, not laziness."),
        WeekTheme("Small features forming",
            "Fingers, toes and facial features are taking shape in miniature. Your body is doing intricate work while you get on with your day."),
        WeekTheme("The placenta takes over",
            "The placenta is developing to take over much of the hormone work, which is why nausea often starts to lift around this stretch for many people."),
        WeekTheme("End of the first trimester",
            "You are nearing the end of the first trimester. Screening tests, if you choose them, are usually discussed around now — a clinician can talk through what each one can and cannot tell you."),
        WeekTheme("A little more energy",
            "Many people feel steadier in the second trimester. Appetite and energy may return in patches; enjoy the good patches without spending them all at once."),
        WeekTheme("Showing, maybe",
            "A bump may start to show, or may not — timing varies a lot with body shape and whether this is a first pregnancy. Both are ordinary."),
        WeekTheme("Flutters, perhaps",
            "First movements can feel like bubbles or a goldfish turning over, and they may not arrive for a few weeks yet. There is no deadline your body has missed."),
        WeekTheme("The anatomy scan window",
            "A detailed scan is often offered around the middle of pregnancy. It checks growth and development; ask the sonographer to explain what you are seeing as they go."),
        WeekTheme("Skin and stretch",
            "Skin can feel itchier as it stretches, and pigmentation may deepen in places. Moisturiser and loose layers help comfort; mention severe itching, especially on palms and soles, to a clinician."),
        WeekTheme("Halfway there",
            "You are around the halfway point of the count. It is a natural moment to think about who you want around you for the birth and the first weeks after."),
        WeekTheme("Movements with pattern",
            "Movements often become more recognisable now. Learning your baby's usual pattern matters more than counting to any particular number."),
        WeekTheme("Room to breathe, mostly",
            "The womb is rising towards your ribs. Heartburn and breathlessness on stairs are common companions; smaller meals and a slower pace can soften both."),
        WeekTheme("Listening in",
            "Your baby can hear muffled sounds from outside now — your voice most of all. Talking, reading or humming is company, not homework."),
        WeekTheme("Growing steadily",
            "Growth is steady in these weeks and your centre of gravity is shifting. Supportive shoes and a hand on the rail are unglamorous, sensible friends."),
        WeekTheme("Braxton Hicks rehearsals",
            "Practice tightenings can come and go without meaning labour is near. If tightenings become regular, painful or come with bleeding or fluid loss, contact your care team the same day."),
        WeekTheme("The glucose test window",
            "Some people are offered a glucose tolerance test around now. It is a long, sugary morning; bring a book and a snack for afterwards."),
        WeekTheme("Eyes opening",
            "Eyelids that were fused are opening, and your baby is practising blinking in the dark. You, meanwhile, may be practising sleeping in new positions."),
        WeekTheme("Kicks with opinions",
            "Kicks can be strong enough to move a book resting on your bump. If movements slow down or change from the usual pattern, contact your care team promptly — never wait until morning to see."),
        WeekTheme("Into the third trimester",
            "The final trimester begins. Tiredness often returns in a different key, and planning rest into the week stops being optional."),
        WeekTheme("Sleep gets inventive",
            "Pillows become architecture. Side-sleeping with a pillow between the knees suits many people; find the arrangement you can actually sleep in."),
        WeekTheme("Blood volume rising",
            "Your blood volume has risen a lot by now, which can bring dizziness if you stand up fast. Rising slowly and keeping fluids nearby helps."),
        WeekTheme("The birth plan conversation",
            "It is worth talking through birth preferences with your clinician or midwife around now — preferences, not a contract, since babies edit plans."),
        WeekTheme("Nesting energy",
            "An urge to sort, wash and prepare is common now. Spend it in short bursts and let some of it go; a rested parent beats a perfect nursery."),
        WeekTheme("Baby settling lower",
            "Your baby may start settling head-down in these weeks. A clinician can check position at appointments; there is little you need to do to help it along."),
        WeekTheme("Swelling and aches",
            "Puffy ankles by evening are common. Sudden swelling of face or hands, a severe headache or vision changes need same-day medical advice."),
        WeekTheme("Packing the bag",
            "A hospital or birth-centre bag packed now is one less thing to think about later. Snacks, a charger and something comfortable to wear home all earn their place."),
        WeekTheme("Practising breathing",
            "Slow breathing is a skill you can rehearse in calm moments so it is there in intense ones. A few minutes in the evening is plenty."),
        WeekTheme("Nearly full term",
            "Your baby is putting on the finishing layers and practising breathing movements. Appointments usually become more frequent from here."),
        WeekTheme("Full term begins",
            "From around now, birth is considered full term. Every extra day is still useful growing time, even when you feel thoroughly done."),
        WeekTheme("The waiting room of weeks",
            "Waiting can feel like the whole job now. Gentle plans, short walks and low expectations of each day keep the wait bearable."),
        WeekTheme("The due date approaches",
            "The estimated due date is an estimate — most babies arrive either side of it. Your care team will talk through options if you go past it."),
        WeekTheme("Around the due date",
            "You have reached the date on the calendar. Rest, eat, and keep your care team's number handy; signs of labour can start quietly."),
        WeekTheme("Past the date",
            "Going past the due date is common and usually monitored closely. Keep every check-up, and call promptly if movements change or you feel unwell."),
        WeekTheme("The final stretch",
            "This is the last week of the count. However your baby arrives, you have done the long work of growing them; let your care team guide the final steps."),
    )

    // ---------------------------------------------------------- phase pack

    /**
     * 28 original notes per base phase. TTC variants layer a phase-specific
     * trying-to-conceive sentence and tip over the same rotation (see
     * [ttcOverlays]), so each TTC set is also 28 distinct notes.
     */
    private val phaseNotes: Map<String, List<DailyNote>> = mapOf(
        "menstrual" to listOf(
            DailyNote("A slower start", "The first days of bleeding often ask for a lower gear. Energy spent resting now is not energy wasted.", "Warmth on your lower back or belly can ease the ache."),
            DailyNote("Comfort first", "Cramps tend to peak early and ease as the days pass. Comfortable clothes are a legitimate strategy.", "Choose the soft waistband; nobody awards points for suffering in denim."),
            DailyNote("Iron and appetite", "Appetite can swing during a period. Iron-rich foods like lentils, beans or leafy greens are a kind addition if they appeal.", "Pair plant iron with something vitamin C-rich, like citrus or peppers."),
            DailyNote("Move gently, or not", "Light movement helps some people with cramps and does nothing for others. Both responses are normal.", "A short walk counts. So does the sofa."),
            DailyNote("Mood weather", "Hormones are at a low point and mood can dip with them. It is weather, not character.", "Tell one person today is a tender day, if that helps."),
            DailyNote("Sleep is medicine-ish", "Broken sleep makes cramps feel louder. An earlier night is a practical kindness to tomorrow's you.", "Dim screens an hour before bed, or at least lower the brightness."),
            DailyNote("Know your normal", "Flow varies a lot between people and between cycles. What matters is change from your own usual pattern.", "Note flow roughly in the app; patterns are easier to see than to remember."),
            DailyNote("When to ask", "Soaking through protection every hour, large clots, or pain that stops your day are reasons to talk to a clinician, not things to push through.", "You do not need to prove it is bad enough before asking."),
            DailyNote("Plan lightly", "If your calendar allows, keep today lighter than a peak-energy day. Future you rarely regrets the margin.", "Move one non-urgent thing to next week without apologising."),
            DailyNote("Hydration helps", "Fluids can soften headaches and bloating that tag along with bleeding days.", "Keep water where you sit, not where you intend to sit."),
            DailyNote("Skin in flux", "Skin can be oilier or more sensitive around a period. Gentle cleansing beats a new ten-step routine.", "Change one thing at a time so you know what helped."),
            DailyNote("Back ache days", "Lower-back ache is a common period companion as the uterus contracts.", "A cushion behind your back and regular position changes help."),
            DailyNote("Headache watch", "Hormonal shifts can trigger headaches for some people in the first days of bleeding.", "Regular meals and fluids are boring, effective prevention."),
            DailyNote("Eat enough", "Undereating makes cramps, mood and headaches worse. Today is not a day for skipping lunch.", "Add a snack you actually like, not one you think you should."),
            DailyNote("Boundaries are allowed", "Saying no to one plan this week is body literacy, not flakiness.", "A short, warm no needs no medical footnote."),
            DailyNote("Work pacing", "Concentration can be thinner on heavy days. Batch the demanding tasks where you can.", "Ten-minute breaks between efforts beat one long push."),
            DailyNote("Warm water", "A warm shower or bath relaxes muscles and mood alike for many people.", "Keep it comfortably warm rather than hot if you feel faint."),
            DailyNote("Stretch it out", "Gentle hip and lower-back stretches can take the edge off cramping days.", "Move slowly and stop at the first hint of sharp pain."),
            DailyNote("Write it down", "A line or two about how today felt becomes useful pattern data in a few cycles.", "Log symptoms now while they are fresh; thirty seconds is enough."),
            DailyNote("Supplies check", "Running out of period supplies mid-cycle is a small, avoidable stress.", "Restock one spare for your bag while you think of it."),
            DailyNote("Cycle day one matters", "The first day of full bleeding is cycle day one, and every prediction counts from it.", "Log the start date today so the calendar stays honest."),
            DailyNote("Energy dip is real", "Fatigue during bleeding is physiological, not a motivation problem.", "A twenty-minute rest beats pushing through and crashing."),
            DailyNote("Speak kindly inward", "Self-criticism often spikes when hormones dip. Notice it, and answer like a friend would.", "Try: this is a hard day in a body doing its job."),
            DailyNote("Early night energy", "Progesterone has fallen and sleep can feel lighter. Protect the evening wind-down.", "Same wake time, earlier lights-out; consistency helps."),
            DailyNote("Fresh air, briefly", "Daylight and a short walk can lift mood even when energy is low.", "Ten minutes outside is a complete achievement today."),
            DailyNote("Comfort clothes", "Bloating makes waistbands feel personal. It is fluid and hormones, not a verdict on your body.", "Wear the forgiving outfit and move on with your day."),
            DailyNote("Pain relief questions", "If usual pain relief is not touching cramps, a pharmacist or clinician can talk through options.", "Note what you took and whether it helped; that detail matters."),
            DailyNote("Turning the corner", "As bleeding eases, energy often starts returning before you notice. The building phase is next.", "Plan one thing you are looking forward to this week."),
        ),
        "follicular" to listOf(
            DailyNote("Energy returning", "Oestrogen is rising and many people feel energy and mood lift in this phase.", "Use the lift for one thing that matters, not everything at once."),
            DailyNote("Planning weather", "The follicular phase often suits planning and starting things. Your brain may feel clearer now.", "Write the list while the clarity is here."),
            DailyNote("Stronger days", "Training often feels easier as oestrogen rises. Enjoy it without needing to prove anything.", "Add a little challenge if it feels good, and keep form first."),
            DailyNote("Social battery", "Sociability tends to rise in this phase. It is a fine window for the people you like.", "Book the coffee you keep postponing."),
            DailyNote("Creative sparks", "Ideas may come faster now. Capture them loosely; editing can wait for a quieter phase.", "Keep a notes page open today."),
            DailyNote("Appetite steadies", "Appetite often feels more predictable after a period. Regular meals keep energy even.", "Protein at breakfast steadies the whole morning for many people."),
            DailyNote("Skin clearing", "Skin often calms in this phase as hormones balance out.", "Sun protection still earns its place every day."),
            DailyNote("Discharge changes", "Discharge may increase and turn clearer as ovulation approaches. That shift is a useful fertility sign.", "Log what you notice; the pattern teaches you your cycle."),
            DailyNote("Sleep improves", "Sleep often deepens in the follicular phase. Guard the routine that is working.", "Keep the wake time steady even on the weekend."),
            DailyNote("Build the base", "This is a good phase for building habits, because follow-through feels easier.", "Make the habit tiny and attach it to something you already do."),
            DailyNote("New project energy", "Starting things feels more inviting now. Begin small enough to survive a luteal week.", "Define the smallest version that still counts."),
            DailyNote("Mood lift, noted", "If today feels lighter, that is data too. Patterns include the good days.", "Log mood quickly so the app can show you the rhythm."),
            DailyNote("Hydration habit", "Thirst cues can lag behind needs on busy, energetic days.", "A bottle on the desk beats good intentions."),
            DailyNote("Learn something", "Focus and memory often feel sharper in this phase. It suits study and tricky reading.", "Twenty focused minutes now beats an hour of skimming later."),
            DailyNote("Get outside", "Daylight anchors your body clock and mood in every phase, and it is easier to get now.", "Walk somewhere green if you can."),
            DailyNote("Desire varies", "Libido often rises towards ovulation and varies a lot between people. There is no correct amount.", "Notice your own pattern without comparing it to anyone's."),
            DailyNote("Deep work window", "Sustained attention may come easier this week. Protect a block of it.", "One clear priority, phone in another room."),
            DailyNote("Meal prep lightly", "Cooking ahead is easier when energy is up, and it pays luteal-phase you back.", "Double one dinner and freeze half."),
            DailyNote("Mobility work", "Joints can feel looser as oestrogen rises. Gentle mobility work suits this phase.", "Warm up a little longer before stretching deeply."),
            DailyNote("Confidence window", "Many people feel more confident and outward-facing now. Schedule the brave thing here.", "Send the message, ask the question, book the slot."),
            DailyNote("Routine reset", "Routines set in this phase tend to stick better. Choose one anchor for the day.", "Same time, same place, same small action."),
            DailyNote("Friendships first", "Energy for people is a resource; spend some on the friendships that refill you.", "A voice note counts as keeping in touch."),
            DailyNote("Work sprints", "Short, focused sprints fit this phase's energy better than marathon sessions.", "Twenty-five minutes on, five off, repeat twice."),
            DailyNote("Play counts", "Play is not a reward for finished work. It is part of a functioning life.", "Do one thing today purely because it is fun."),
            DailyNote("Trust the build", "Your body is maturing an egg and rebuilding the womb lining. Quiet, competent work.", "You do not need to optimise what is already working."),
            DailyNote("Track the signs", "Temperature, discharge and mood together tell a fuller story than any one sign.", "Log two signs consistently rather than five occasionally."),
            DailyNote("Patience with pace", "Cycles vary, and a longer follicular phase is often just your body's timing.", "If cycles are regularly very long or absent, a clinician can help explore why."),
            DailyNote("Approaching the window", "Ovulation is getting closer. Energy and discharge changes may both pick up.", "Check the calendar so the fertile window does not surprise you."),
        ),
        "ovulation" to listOf(
            DailyNote("The fertile window", "The days around ovulation are when pregnancy is most likely, because sperm can survive several days while an egg survives about one.", "Estimates are estimates; your logged signs sharpen them."),
            DailyNote("Egg-white sign", "Clear, stretchy discharge often signals peak fertility. It is one of the most useful signs you can log.", "Note it today; the pattern matters more than any single day."),
            DailyNote("Energy peak", "Energy and sociability often peak around ovulation. Enjoy the lift without overscheduling it.", "Leave one evening unscheduled this week."),
            DailyNote("Mood high point", "Many people feel their best around now. Let the good day be good without auditing it.", "Log the good mood; patterns include highs."),
            DailyNote("Desire and timing", "Libido often rises near ovulation, which is your body's scheduling being helpful.", "There is still no correct amount of desire to feel."),
            DailyNote("A mild twinge", "Some people feel a brief one-sided twinge around ovulation. Severe or lasting pain is different — get that checked.", "Note which side and how long; details help a clinician."),
            DailyNote("Track to learn", "Logging signs around ovulation teaches you your own pattern within a few cycles.", "Discharge plus temperature beats either alone."),
            DailyNote("Social ease", "Conversation may flow easier this week. It is a kind window for difficult chats too.", "Say the thing clearly and kindly."),
            DailyNote("Move with energy", "Training often feels strong around ovulation. Warm up well; joints can feel looser.", "Good form matters more than extra weight today."),
            DailyNote("Hydration and heat", "Body temperature rises slightly after ovulation. Fluids help if you feel warmer than usual.", "Keep water within reach during exercise."),
            DailyNote("Sleep shifts", "Sleep can feel lighter around ovulation for some people. The wind-down still helps.", "Cool room, dim lights, same wake time."),
            DailyNote("Appetite changes", "Appetite may dip briefly around ovulation, then rise in the luteal phase.", "Eat regularly even if hunger is quieter today."),
            DailyNote("Skin at its calmest", "Skin often looks its clearest around now, before luteal oiliness arrives.", "Enjoy it; no new products needed to celebrate."),
            DailyNote("Confidence window", "Presentations, photos and brave asks often feel easier in this phase.", "Schedule one visible thing while it feels natural."),
            DailyNote("Communication ease", "Words may come more readily now. Use them for clarity, not just volume.", "Ask for what you need in one plain sentence."),
            DailyNote("Rest balances peaks", "Peak energy still needs sleep underneath it. Protect tonight.", "An early night after a big day is strategy, not surrender."),
            DailyNote("Temperature tells", "A sustained temperature rise usually confirms ovulation has happened, looking backwards.", "Same time each morning, before getting up, for clean data."),
            DailyNote("Cervical clues", "Discharge drying up after stretchy days often means the fertile window is closing.", "Log the change; it anchors the luteal count."),
            DailyNote("Cycle awareness", "Knowing roughly where ovulation falls makes the whole calendar make sense.", "Check your predicted window against what you logged."),
            DailyNote("Boundaries still count", "High energy is not an obligation to say yes to everything.", "Keep one no in reserve for this week."),
            DailyNote("Joy is data", "Noticing what delights you in this phase tells you what to protect in harder ones.", "Write down one good moment today."),
            DailyNote("Strength feels available", "Many people feel physically capable around ovulation. Channel it kindly.", "Stop one rep before form falls apart."),
            DailyNote("Plan the landing", "The luteal phase follows, with lower energy. A little planning now softens it.", "Freeze a meal or clear one evening next week."),
            DailyNote("Intuition, lightly held", "You may feel sure about where you are in your cycle. Signs plus data beat either alone.", "Log first, interpret second."),
            DailyNote("Comfort in your skin", "Body confidence often peaks now. Let it be information, not a standard other phases must meet.", "Wear something you like today."),
            DailyNote("When pain is not normal", "Pain that doubles you over, fever, or pain with bleeding around ovulation needs prompt medical advice.", "You are not overreacting by getting checked."),
            DailyNote("Window closing", "After ovulation the fertile window closes within about a day. The luteal phase begins.", "Note the shift; it helps predict your period."),
            DailyNote("Halfway through the cycle", "You are around the cycle's midpoint. Whatever this cycle holds, you are learning your pattern.", "Review the month so far for one clear pattern."),
        ),
        "luteal" to listOf(
            DailyNote("The slowing phase", "Progesterone rises after ovulation and energy often turns inward. Slower is a phase, not a flaw.", "Plan one quieter evening this week."),
            DailyNote("Cravings are chemistry", "Appetite and cravings often rise in the luteal phase as your body spends more energy.", "Eat enough at meals; cravings shout loudest when underfed."),
            DailyNote("Sensitive days", "Mood can be more reactive before a period. Sensitivity is information about load, not weakness.", "Reduce inputs: fewer tabs, fewer opinions, earlier night."),
            DailyNote("Sleep gets lighter", "Progesterone can make sleep warmer and more broken in this phase.", "Cool the room and keep the wake time steady."),
            DailyNote("Bloating comfort", "Fluid retention can make clothes feel tight for a few days. It passes with your period.", "Loose layers and gentle movement help most people."),
            DailyNote("Tender breasts", "Breast tenderness is common as progesterone rises, and usually eases once bleeding starts.", "A supportive, comfortable bra is practical kindness."),
            DailyNote("PMS, plainly", "Irritability, low mood and physical symptoms before a period are common. If they regularly disrupt your life, that deserves medical support.", "Tracking two cycles of symptoms helps a clinician help you."),
            DailyNote("Plan lighter", "This phase rarely rewards a packed calendar. Margin is the plan.", "Move one thing; the world will keep turning."),
            DailyNote("Warmth helps", "Warm drinks, warm layers and warm baths soothe luteal aches for many people.", "Keep a heat pack where you sit in the evening."),
            DailyNote("Gentle movement", "Walking and stretching often suit this phase better than punishing workouts.", "Move for mood, not for penance."),
            DailyNote("Eat regularly", "Blood sugar dips amplify irritability and cravings. Regular meals are mood care.", "Add protein and fibre to keep energy even."),
            DailyNote("Skin changes", "Oilier skin and breakouts are common before a period. Gentle care beats harsh scrubs.", "Hands off your face as much as you can manage."),
            DailyNote("Irritability, kindly", "Snapping more easily is a known luteal pattern. Repair quickly and move on.", "A short apology and a snack fix a surprising amount."),
            DailyNote("Early night energy", "Tiredness rises in this phase. An earlier bedtime is physiology, not laziness.", "Lights down an hour before sleep if you can."),
            DailyNote("Nesting urge", "Tidying and organising urges are common now. Small bursts, then stop.", "One drawer, not the whole home."),
            DailyNote("Smaller social circle", "Wanting fewer people around is a luteal hallmark for many. Choose the restful ones.", "A short visit beats a long performance."),
            DailyNote("Fluids and fibre", "Constipation is common as progesterone slows digestion. Fluids and fibre are the foundation.", "A walk after meals helps things move."),
            DailyNote("Headache watch", "Hormonal headaches often gather in the late luteal days.", "Regular meals, fluids and sleep are the boring prevention."),
            DailyNote("Back and pelvis", "Aching in the lower back or pelvis can build before bleeding starts.", "Heat and position changes through the day help."),
            DailyNote("The waiting stretch", "If you are waiting to see whether a period arrives, the days can feel very long. That is human.", "One day at a time; testing too early rarely settles anything."),
            DailyNote("Self-compassion practice", "This phase is when self-criticism spikes for many people. Answer it like a friend.", "Try: my body is in a hard week, and I am doing enough."),
            DailyNote("Track the pattern", "Luteal symptoms logged over two cycles become a clear picture, for you and any clinician.", "Log mood and symptoms in thirty seconds tonight."),
            DailyNote("Rest is productive", "Recovery now makes the next follicular phase feel like a lift instead of a rescue.", "Schedule rest the way you schedule meetings."),
            DailyNote("When mood is severe", "If pre-period mood symptoms regularly derail work or relationships, that has a name and treatments. Talk to a clinician.", "You do not have to white-knuckle every month."),
            DailyNote("Prepare supplies", "A period is likely within days. Supplies in your bag remove one small dread.", "Check your bag and bathroom shelf today."),
            DailyNote("Comfort food, kindly", "Wanting richer food now is chemistry. Enjoy it without a side of guilt.", "Sit down and taste it; that is the whole assignment."),
            DailyNote("Almost there", "Symptoms usually lift within a day or two of bleeding starting. The turn is coming.", "Keep tomorrow's plan light if you can."),
            DailyNote("Closing the cycle", "This cycle taught you something about your pattern, even if it was only what a hard week feels like.", "Note one thing to protect next luteal phase."),
        ),
    )

    /** Seven TTC overlays per phase: (extra sentence, replacement tip). */
    private val ttcOverlays: Map<String, List<Pair<String, String>>> = mapOf(
        "menstrual" to listOf(
            "A period while trying can carry real disappointment. Let it be sad without making it a verdict." to "Be extra gentle today; planning can wait a day.",
            "This cycle is information, not a grade. One cycle rarely tells the whole story." to "Note cycle length and symptoms; patterns help later.",
            "If trying has stretched on, you are allowed to ask a clinician about next steps at any point." to "Write down how long you have been trying and your cycle pattern.",
            "Rest this week is part of trying too. A depleted body is not a strategy." to "Protect sleep before you optimise anything else.",
            "Hope and grief can share a day. Neither cancels the other." to "Tell your partner or a friend what today actually feels like.",
            "Your worth is not measured in cycle outcomes. That stays true on hard days." to "Do one kind, ordinary thing for yourself today.",
            "A new cycle is a new window, whenever you feel ready to look at it that way." to "Check the predicted fertile window when you are ready, not before.",
        ),
        "follicular" to listOf(
            "The fertile window is approaching; timing matters more than perfection." to "Note discharge changes as the window nears.",
            "Every other day across the fertile window covers the bases for most couples." to "Keep it connected, not clinical, where you can.",
            "Sleep, regular meals and moderate movement support the whole process quietly." to "Pick one support habit for this cycle, not five.",
            "If cycles are very irregular, ovulation signs matter more than calendar dates." to "Log discharge and temperature to find your real window.",
            "Folic acid is commonly recommended while trying; a clinician or pharmacist can advise on dose." to "Keep supplements where you will actually take them.",
            "Trying can strain even strong relationships. Talking early beats enduring silently." to "Agree together how you will handle test day this cycle.",
            "You cannot will an egg to mature faster. The waiting is not your failure." to "Plan something enjoyable that has nothing to do with trying.",
        ),
        "ovulation" to listOf(
            "These are the most fertile days of the cycle. Timing helps; pressure does not." to "Today and tomorrow are the key days if you are timing.",
            "Stretchy discharge is your clearest at-home sign that the window is open." to "Log it, then put the app away for the evening.",
            "Sperm survive several days, so the days just before ovulation count fully." to "You have more margin than the calendar suggests.",
            "If ovulation tests help you, use them; if they stress you, signs alone are enough." to "Choose the tracking level you can sustain kindly.",
            "Intimacy scheduled to the hour can drain joy. Protect some unplanned closeness too." to "Keep one evening this week agenda-free.",
            "A temperature rise tomorrow would confirm ovulation happened. Either way, you did your part." to "Log temperature at the same time each morning.",
            "Whatever this cycle holds, you are learning your pattern more precisely each month." to "Review your signs after the window closes.",
        ),
        "luteal" to listOf(
            "The two-week wait is famously long. Symptom-spotting rarely settles anything either way." to "Decide now which day you will test, then live the days between.",
            "Early pregnancy and pre-period symptoms overlap almost completely. That ambiguity is not your fault." to "Log symptoms if it helps; stop if it feeds the spiral.",
            "Testing very early often gives unclear answers. Waiting is hard and usually kinder." to "Keep tests out of easy reach until your chosen day.",
            "Progesterone symptoms happen whether or not conception occurred. Your body is not sending coded messages." to "Treat tender breasts and tiredness as phase, not prophecy.",
            "If this cycle does not work, it is one cycle. Grief is allowed; conclusions can wait." to "Plan something gentle for test day, either outcome.",
            "Support matters in the wait. One person who knows can carry a lot of the weight." to "Tell one trusted person where you are in the cycle.",
            "You have done what can be done this cycle. The rest is not effort-shaped." to "Rest without negotiating with yourself about it.",
        ),
    )

    // ---------------------------------------------------- postpartum pack

    /** 41 original recovery notes, day 1 to day 41. */
    private val postpartumNotes: List<DailyNote> = listOf(
        DailyNote("Day one, both of you", "However your baby arrived, today is for rest, fluids, food and being looked after. Recovery is the job now.", "Accept every offer of help; you can be gracious later."),
        DailyNote("Bleeding is expected", "Bleeding after birth is normal and usually heaviest in the first days. Soaking a pad in under an hour, large clots or feeling faint need urgent medical advice.", "Use pads rather than tampons so you can see how much you are bleeding."),
        DailyNote("Feeding is learning", "Feeding, however you do it, is a skill you and your baby learn together. Support early beats struggling silently.", "Ask a midwife, nurse or feeding supporter to watch a whole feed."),
        DailyNote("Sleep in fragments", "Sleep now comes in pieces. Resting with your eyes closed still counts when sleep will not come.", "Sleep or rest when the baby does, if you possibly can."),
        DailyNote("Tears can be ordinary", "Weepiness in the first days is very common as hormones shift. If low mood deepens or you feel unable to cope, tell a clinician promptly — help works.", "Name how you feel to one person today."),
        DailyNote("Soreness and stitches", "Perineal soreness or a caesarean wound needs gentle care and time. Increasing pain, redness, oozing or fever should be checked the same day.", "Pour warm water over the area when you wee if it stings."),
        DailyNote("One week of you two", "You have done a week of round-the-clock care on broken sleep. That is an enormous amount of work.", "Eat a proper meal sitting down today, even a small one."),
        DailyNote("Visitors on your terms", "Visitors should bring food, wash up and leave when you are tired. You set the terms now.", "It is fine to say: not today, we are resting."),
        DailyNote("Feeding rhythm forming", "Feeds may cluster in the evenings; that pattern is common and does not automatically mean low supply.", "Keep water and a snack where you feed."),
        DailyNote("Check-ups matter", "Postnatal checks are for you as much as the baby. Bring every question, including the embarrassing ones.", "Write questions down as they occur to you at 3 a.m."),
        DailyNote("Bleeding easing", "Bleeding usually lightens and changes colour over the second week. A sudden return to heavy bleeding deserves a call to your care team.", "Note the trend, not every hour."),
        DailyNote("Short walks", "A short, slow walk can lift mood and help circulation when you feel ready. Ready is the key word.", "Ten minutes counts. So does the garden."),
        DailyNote("Appetite returns", "Hunger can be fierce, especially if you are breastfeeding. Eating enough is recovery work.", "Keep one-handed food within reach of your feeding chair."),
        DailyNote("Two weeks in", "Two weeks of learning a whole new person. Competence is building even on the days it does not feel like it.", "Notice one thing that is easier than week one."),
        DailyNote("Mood check, honestly", "If sadness, anxiety or numbness is settling in rather than lifting, that is a health issue with support available, not a parenting failure.", "Tell your clinician exactly how the days feel."),
        DailyNote("Pelvic floor, gently", "Gentle pelvic floor squeezes can begin when comfortable, unless your clinician advised otherwise. No heroics.", "A few slow squeezes while feeding is a fine start."),
        DailyNote("Scar and stitches review", "Stitches dissolve and scars knit over weeks. Pulling, opening or new pain should be looked at.", "Look with a mirror if you want to; knowledge calms most people."),
        DailyNote("Sleep shifts help", "If you have a partner or supporter, shifts of protected sleep help more than both of you being half-awake all night.", "Agree the shift plan before the evening, not at midnight."),
        DailyNote("Identity weather", "Feeling like yourself and not yourself in the same hour is ordinary in these weeks.", "One small familiar thing — music, a shower, a chapter — anchors the day."),
        DailyNote("Feeding changes", "Growth spurts can make feeding feel constant for a day or two. It usually settles.", "If feeding hurts persistently, get skilled help rather than enduring."),
        DailyNote("Three weeks of recovery", "Three weeks in, your body is still healing inside even if you look recovered outside.", "Keep lifting light and resting daily."),
        DailyNote("Contraception chat", "Fertility can return before your first period. If avoiding pregnancy matters, raise contraception at your check-up.", "Ask before you need the answer."),
        DailyNote("Movement, gradually", "Gentle movement can build slowly now if you feel well. Pain or heaviness is a signal to ease off and ask a clinician.", "Walk a little further, not faster."),
        DailyNote("Hair and skin shifts", "Hair shedding and skin changes often show up in these weeks as hormones settle. They are usually temporary.", "Mention anything that worries you at your check."),
        DailyNote("Social, in small doses", "Short visits with restful people can refill you. Long performances of coping drain you.", "Choose the friend who makes tea, not the one who needs hosting."),
        DailyNote("Partner and support", "Support people get tired too. Naming who does what prevents the 2 a.m. resentment spiral.", "Say thank you and ask clearly; both matter."),
        DailyNote("Four weeks in", "A month of you and your baby. Routines are still forming and that is exactly on schedule.", "Look at a photo from day one; you have both changed."),
        DailyNote("Energy is uneven", "Good days followed by flat days are the pattern of recovery, not a setback.", "Spend good-day energy at half rate."),
        DailyNote("Body image weather", "Your body grew and delivered a person. It does not owe anyone a quick return to a previous shape.", "Clothes that fit the body you have now are the right clothes."),
        DailyNote("Feeding confidence", "However feeding is going, fed and loved is the goal. Support exists for every path.", "If you are unhappy with how feeding feels, ask for help this week."),
        DailyNote("Sleep still fragments", "Broken sleep at a month is still normal for most families. It improves in its own time.", "Protect one longer stretch for each adult where possible."),
        DailyNote("Mood, again honestly", "Postnatal depression and anxiety can start any time in the first year. Seeking help early makes treatment easier.", "If joy feels absent most days, tell a clinician this week."),
        DailyNote("Gentle strength", "Walking, posture and pelvic floor work are the foundation now. Formal exercise can wait for clinician guidance.", "Stand tall for one minute; notice how it feels."),
        DailyNote("Five weeks in", "Five weeks of recovery and care. The six-week check is approaching; start your question list.", "Include mood, bleeding, contraception and exercise on the list."),
        DailyNote("Bleeding winding down", "Bleeding has usually stopped or nearly stopped by now. Fresh heavy bleeding should be checked.", "Mention any ongoing bleeding at your check-up."),
        DailyNote("Cycles may return", "Periods return at very different times, especially with breastfeeding. Irregular first cycles are common.", "Log the first bleed so patterns can emerge."),
        DailyNote("Work and leave thoughts", "Thoughts about work may start visiting. You do not have to solve them this week.", "Note questions for later; today is still recovery."),
        DailyNote("Intimacy, when ready", "There is no deadline for sex after birth. Comfort, desire and clinician guidance set the pace.", "Talk honestly with your partner; closeness has many forms."),
        DailyNote("Support continues", "Support should not expire at six weeks. Keep asking for what you need.", "Name one ongoing help you will keep accepting."),
        DailyNote("The six-week check", "The postnatal check is your appointment: healing, mood, feeding, contraception, exercise. Raise everything, even small things.", "Take your list and do not apologise for its length."),
        DailyNote("Day forty-one", "Six weeks of recovery, feeding, soothing and learning. Whatever comes next, you have carried your baby through the most intense beginning.", "Write one line about these weeks while they are fresh."),
    )
}

/**
 * Gentle affirmation streak maths — pure functions, no guilt mechanics.
 * A missed day never erases the total, the current count survives until
 * the end of the following day (today not yet done does not break it),
 * and the copy never talks about loss, failure or broken chains.
 * Days are epoch days so callers can persist a simple set of longs.
 */
object AffirmationStreak {

    /** Consecutive days ending today, or yesterday if today is pending. */
    fun current(seenDays: Set<Long>, today: LocalDate): Int {
        val todayEpoch = today.toEpochDay()
        var cursor = when {
            todayEpoch in seenDays -> todayEpoch
            todayEpoch - 1 in seenDays -> todayEpoch - 1
            else -> return 0
        }
        var count = 0
        while (cursor in seenDays) {
            count++
            cursor--
        }
        return count
    }

    /** Longest run ever recorded; gaps lower nothing. */
    fun longest(seenDays: Set<Long>): Int {
        var best = 0
        for (day in seenDays) {
            if (day - 1 !in seenDays) {
                var length = 0
                var cursor = day
                while (cursor in seenDays) {
                    length++
                    cursor++
                }
                if (length > best) best = length
            }
        }
        return best
    }

    /** Total distinct days an affirmation was seen. */
    fun total(seenDays: Set<Long>): Int = seenDays.size

    /** Seen set with [day] added; returns a new set, input untouched. */
    fun withDay(seenDays: Set<Long>, day: LocalDate): Set<Long> =
        seenDays + day.toEpochDay()

    /** Kind one-line summary for streak UI. No guilt words, ever. */
    fun message(seenDays: Set<Long>, today: LocalDate): String {
        val current = current(seenDays, today)
        val total = total(seenDays)
        return when {
            total == 0 -> "A kind sentence is waiting whenever you are ready."
            current >= 2 -> "$current days of small kindnesses, $total in all."
            current == 1 -> "One kind sentence today, $total in all."
            else -> "$total kind sentences so far. The next one is here when you want it."
        }
    }
}
