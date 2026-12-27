package app.cycleoffline.data

/**
 * Wave C yoga catalog: short, original, gentle sequences tagged by
 * trimester or cycle phase, replacing the single text sequence.
 *
 * Safety posture, stated plainly in every unit: these are gentle
 * movement and breathing practices, not medical treatment. Every pose
 * carries a caution, pregnancy units avoid lying flat on the back for
 * long stretches, deep twists and abdominal compression, and the
 * postpartum unit is breath and awareness only until a clinician says
 * more is appropriate. Stop with pain, dizziness, bleeding, fluid loss
 * or reduced baby movements, and contact a clinician.
 *
 * Data-pack shape: [YogaUnits.all] is a plain list, so units can be
 * swapped or extended without touching callers. Tags are stable strings:
 * trimester1, trimester2, trimester3, menstrual, follicular, ovulation,
 * luteal, postpartum.
 */
data class YogaPose(
    val name: String,
    val seconds: Int,
    val instruction: String,
    val caution: String,
)

data class YogaUnit(
    val id: String,
    val title: String,
    val tag: String,
    val minutes: Int,
    val poses: List<YogaPose>,
)

object YogaUnits {

    /** All tags with at least one unit, in display order. */
    val tags: List<String> = listOf(
        "trimester1", "trimester2", "trimester3",
        "menstrual", "follicular", "ovulation", "luteal", "postpartum",
    )

    val all: List<YogaUnit> = listOf(
        YogaUnit(
            id = "yoga_trimester1_breath", title = "Early weeks, easy breath",
            tag = "trimester1", minutes = 8,
            poses = listOf(
                YogaPose("Seated breathing", 90,
                    "Sit tall on a cushion, one hand on your belly. Breathe in slowly through your nose and out a little longer.",
                    "If you feel light-headed, return to normal breathing and sit quietly."),
                YogaPose("Neck and shoulder rolls", 60,
                    "Roll your shoulders slowly backwards, then let your head tip gently ear to shoulder on each side.",
                    "Keep movements small; skip anything that pinches."),
                YogaPose("Cat and cow, seated", 90,
                    "Hands on knees. As you breathe in, lift your chest; as you breathe out, round your back gently.",
                    "Move within comfort; this is a ripple, not a stretch contest."),
                YogaPose("Seated side bend", 60,
                    "Reach one arm overhead and lean gently to the opposite side. Repeat on the other side.",
                    "Lean from the waist only as far as breathing stays easy."),
                YogaPose("Butterfly fold", 90,
                    "Soles of the feet together, knees wide. Sit tall first, then hinge forward a little if it feels good.",
                    "Support knees with cushions if hips or groin complain."),
                YogaPose("Side-lying rest", 90,
                    "Lie on your left side with a pillow between your knees and breathe slowly until the timer ends.",
                    "Roll to sitting slowly afterwards; standing up fast can bring dizziness."),
            ),
        ),
        YogaUnit(
            id = "yoga_trimester2_steady", title = "Steady and spacious",
            tag = "trimester2", minutes = 10,
            poses = listOf(
                YogaPose("Standing mountain breath", 60,
                    "Stand with feet hip-width apart, a wall or chair nearby. Breathe slowly and feel your feet on the floor.",
                    "Hold support if balance feels different from usual; it often does now."),
                YogaPose("Gentle standing side bend", 60,
                    "Reach one arm up and lean slightly sideways, making room along your ribs. Swap sides.",
                    "Keep both feet grounded; no twisting to look up."),
                YogaPose("Chair-supported warrior", 90,
                    "Hold a chair, step one foot back, bend the front knee a little and lift your chest. Repeat on the other side.",
                    "Keep the bend shallow and stop if hips or pelvis ache."),
                YogaPose("All-fours cat and cow", 90,
                    "On hands and knees, round and arch your back slowly with your breath, letting your belly hang soft.",
                    "Pad your knees; come out if wrists or back protest."),
                YogaPose("Wide-knee child's pose", 90,
                    "Knees wide, big toes touching, sit back towards your heels with arms stretched forward and forehead resting down.",
                    "Make room for your bump between your thighs; add pillows under your chest if needed."),
                YogaPose("Seated hip circles", 60,
                    "Sit on a cushion or exercise ball and circle your hips slowly in both directions.",
                    "Small circles are enough; stop with any pelvic pain."),
                YogaPose("Side-lying rest", 120,
                    "Rest on your left side, pillow between knees and under your bump if that feels better, breathing slowly.",
                    "Avoid long stretches flat on your back from this trimester on."),
            ),
        ),
        YogaUnit(
            id = "yoga_trimester3_slow", title = "Slow down, make room",
            tag = "trimester3", minutes = 9,
            poses = listOf(
                YogaPose("Seated breathing with long exhale", 90,
                    "Sit tall and supported. Breathe in for a count of four and out for a count of six, without forcing.",
                    "If counting stresses you, drop the numbers and just breathe out slowly."),
                YogaPose("Shoulder and chest opener", 60,
                    "Clasp hands behind your back or hold a strap, and gently open your chest as you breathe in.",
                    "Keep the stretch mild; shoulders should not pinch."),
                YogaPose("Supported squat hold", 60,
                    "Hold a door frame or heavy chair, feet wide, and lower into a shallow squat you can breathe in.",
                    "Only as low as knees, hips and pelvic floor feel happy; rise with support."),
                YogaPose("All-fours hip sway", 90,
                    "On hands and knees, sway your hips slowly side to side, like a slow pendulum.",
                    "Pad knees and wrists; stop with pelvic or back pain."),
                YogaPose("Wide-knee child's pose", 90,
                    "Knees wide to make room for your bump, arms forward, forehead down on stacked hands or a pillow.",
                    "Skip or raise your chest on pillows if breathing feels crowded."),
                YogaPose("Side-lying rest", 120,
                    "Lie on your left side with pillows between knees and under your head, and let your whole body be heavy.",
                    "Get up via your side, slowly, especially if you feel dizzy."),
            ),
        ),
        YogaUnit(
            id = "yoga_menstrual_rest", title = "Rest and release",
            tag = "menstrual", minutes = 8,
            poses = listOf(
                YogaPose("Reclined breathing", 90,
                    "Lie on your back with knees bent and feet flat, hands resting on your lower belly. Breathe slowly.",
                    "A cushion under your knees can ease lower-back ache."),
                YogaPose("Knees to chest, gently", 60,
                    "Draw one knee towards your chest, then the other, rocking very slightly if that soothes.",
                    "Keep it gentle; skip if it increases cramping."),
                YogaPose("Supine twist", 90,
                    "Knees bent, let both legs lower to one side while shoulders stay grounded. Repeat on the other side.",
                    "A pillow between the knees softens the twist."),
                YogaPose("Child's pose", 90,
                    "Knees wide or together, sit back towards your heels and rest your forehead down, arms wherever comfortable.",
                    "Padding under knees or forehead makes this kinder."),
                YogaPose("Seated forward fold", 60,
                    "Legs extended or crossed, hinge forward a little from the hips with a long back.",
                    "Fold only to the first easy stretch, never to pain."),
                YogaPose("Final rest", 90,
                    "Lie down however is most comfortable, perhaps with warmth on your belly, and breathe slowly.",
                    "If cramps are severe or unusual for you, rest and consider medical advice."),
            ),
        ),
        YogaUnit(
            id = "yoga_follicular_wake", title = "Wake up gently",
            tag = "follicular", minutes = 9,
            poses = listOf(
                YogaPose("Standing breath and reach", 60,
                    "Stand tall, breathe in and reach both arms overhead, breathe out and lower them slowly.",
                    "Keep ribs soft; reaching is not arching hard."),
                YogaPose("Gentle sun salutation", 120,
                    "Flow slowly between standing tall, folding forward with soft knees, and rising back up with your breath.",
                    "Move at a pace where breathing stays smooth throughout."),
                YogaPose("Warrior two", 90,
                    "Wide stance, front knee bent over the ankle, arms extended to the sides. Repeat on the other side.",
                    "Keep the knee tracking over the foot; shorten the stance if needed."),
                YogaPose("Standing balance", 60,
                    "Shift weight to one foot, other foot to ankle or calf, hands at your heart. Swap sides.",
                    "Use a wall for balance; wobbling is part of it."),
                YogaPose("Bridge pose", 60,
                    "Lie on your back, feet flat, lift hips on an inhale and lower slowly on the exhale. Repeat.",
                    "Keep knees hip-width; stop with lower-back pinching."),
                YogaPose("Seated twist", 60,
                    "Sit tall, cross one leg over, and rotate gently towards the bent knee. Repeat on the other side.",
                    "Twist from the ribs, not by wrenching with your arm."),
                YogaPose("Final rest", 90,
                    "Lie down, arms and legs relaxed, and let your breathing return to its own rhythm.",
                    "Rise slowly via your side."),
            ),
        ),
        YogaUnit(
            id = "yoga_ovulation_light", title = "Light and open",
            tag = "ovulation", minutes = 9,
            poses = listOf(
                YogaPose("Standing side bends", 60,
                    "Reach one arm overhead and lean gently sideways, breathing into the long side of your body. Swap sides.",
                    "Both feet stay grounded throughout."),
                YogaPose("Goddess pose", 90,
                    "Feet wide, toes turned out, bend knees over toes and sit hips down a little, chest lifted.",
                    "Only as low as knees and hips feel steady."),
                YogaPose("Standing forward fold", 60,
                    "Hinge from the hips with soft knees and let your head and arms hang heavy.",
                    "Rise slowly, rolling up, if you feel light-headed."),
                YogaPose("Low lunge, both sides", 90,
                    "Step one foot forward, back knee down on padding, and sink hips gently forward. Repeat on the other side.",
                    "Pad the back knee and keep the stretch mild."),
                YogaPose("Bridge with slow pulses", 60,
                    "Lift into bridge and lower halfway, then lift again, moving with your breath.",
                    "Keep movement small and controlled."),
                YogaPose("Butterfly fold", 90,
                    "Soles together, knees wide, sit tall then hinge forward a little.",
                    "Support knees if groin or hips complain."),
                YogaPose("Final rest", 90,
                    "Lie back and rest, noticing energy without needing to spend it.",
                    "A cushion under the knees eases the lower back."),
            ),
        ),
        YogaUnit(
            id = "yoga_luteal_unwind", title = "Evening unwinding",
            tag = "luteal", minutes = 9,
            poses = listOf(
                YogaPose("Seated breathing", 90,
                    "Sit comfortably and breathe out a little longer than you breathe in, letting shoulders drop.",
                    "Normal breathing is fine if counting feels like work."),
                YogaPose("Neck release", 60,
                    "Tip one ear towards its shoulder and rest the opposite hand lightly on your head. Swap sides.",
                    "Weight of the hand only; never pull."),
                YogaPose("Cat and cow, all fours", 90,
                    "Round and arch your back slowly with your breath, moving like a wave.",
                    "Pad your knees; keep the movement unhurried."),
                YogaPose("Pigeon preparation", 90,
                    "From all fours, bring one shin forward and extend the other leg back, resting on forearms or a pillow. Swap sides.",
                    "This should feel like a stretch, never a sharp hip pain; use pillows freely."),
                YogaPose("Legs up the wall", 120,
                    "Lie on your back with legs resting up a wall or on a chair seat, arms relaxed.",
                    "Come down slowly and roll to your side before sitting up."),
                YogaPose("Final rest", 90,
                    "Lie in whatever position feels most restful and let the day end on purpose.",
                    "Warmth and dim light help this land."),
            ),
        ),
        YogaUnit(
            id = "yoga_postpartum_breath", title = "First gentle movements",
            tag = "postpartum", minutes = 8,
            poses = listOf(
                YogaPose("Breathing with belly awareness", 90,
                    "Sit or lie supported, one hand on your belly. Breathe in and feel it rise; breathe out and feel it soften.",
                    "Breath only for now; core exercise waits for clinician guidance."),
                YogaPose("Pelvic floor awareness", 90,
                    "On an exhale, gently squeeze and lift the pelvic floor; on the inhale, fully release. Repeat slowly.",
                    "Gentle is the point; stop with pain, heaviness or increased bleeding."),
                YogaPose("Shoulder rolls and chest opener", 60,
                    "Roll shoulders backwards, then clasp hands behind you to open the chest that feeding rounds forward.",
                    "Keep it mild, especially after a caesarean birth."),
                YogaPose("Neck release", 60,
                    "Tip ear to shoulder on each side, breathing into the stretch along your neck.",
                    "No pulling; let gravity do the work."),
                YogaPose("Seated side bend", 60,
                    "Reach one arm overhead and lean gently sideways, making room to breathe. Swap sides.",
                    "Support yourself with the other hand on the seat."),
                YogaPose("Side-lying rest", 90,
                    "Rest on your side with pillows wherever they help, breathing slowly while someone else holds the baby if possible.",
                    "Rise via your side; dizziness deserves a slower pace and a mention to your clinician."),
            ),
        ),
    )

    /**
     * Units for [tag], accepting friendly aliases (t1, first trimester,
     * period, fertile, postnatal, any case or spacing). Unknown tags
     * return an empty list. "pregnancy" returns all trimester units.
     */
    fun forTag(tag: String): List<YogaUnit> {
        val key = tag.trim().lowercase()
            .replace('-', ' ').replace('_', ' ').replace(Regex("\\s+"), " ")
        val canonical = when (key) {
            "trimester1", "trimester 1", "t1", "first trimester" -> "trimester1"
            "trimester2", "trimester 2", "t2", "second trimester" -> "trimester2"
            "trimester3", "trimester 3", "t3", "third trimester" -> "trimester3"
            "menstrual", "period", "bleeding" -> "menstrual"
            "follicular", "building" -> "follicular"
            "ovulation", "fertile", "peak" -> "ovulation"
            "luteal", "late", "pms" -> "luteal"
            "postpartum", "postnatal", "after birth" -> "postpartum"
            "pregnancy", "pregnant" -> return all.filter { it.tag.startsWith("trimester") }
            else -> return emptyList()
        }
        return all.filter { it.tag == canonical }
    }
}
