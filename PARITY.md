# Selvane — Native Parity Report (26 Dec 2026)

Approved design: 8 Stitch screens in `~/workspace/femin-offline-design/.stitch/designs/selvane-*.png`
(project 418814856470205613), audit notes in `SELVANE-SCREENS.md`.
Method: `approved_design_native_parity` skill. Creative direction:
**your cycle as a moonphase, kept in a private night garden** — orbital
moon-phase rings, moon dots, crescent/star motifs, serif headlines,
quiet plum chrome (pill only for primary CTA/chips since the v0.4.1 unslop pass — see `UNSLOP.md`). Tokens are named values in
`ui/Theme.kt` (`Brand.*`); shared shapes live in `ui/Components.kt`
(header + mode pill, MoonDots, NightGarden backdrop, RosePillButton,
SearchPill, StepperRow, Eyebrow, PrivacyNote, EmptyState, NightGardenArt).
No Stitch HTML was copied; everything is native Compose. All visuals are
driven by real stored data (Room/settings); empty states are designed,
nothing is filled with invented numbers.

**Visual proof status:** the project has no screenshot-rendering path
(no Robolectric/Paparazzi/Compose-preview renderer in dependencies, and
none was added just for this). Parity below is code-vs-screenshot
checked screen by screen; the visual check is **on-device**.
Highest-risk screens on device: Home (ring + card density on small
heights), Log symptoms sheet (2-column pills + steppers with keyboard),
Pregnancy Home (long scroll, ring centre text), Discover featured card
(drawn night-garden art vs photographic design), light theme everywhere
(design is dark; light is token-coherent, not design-approved).

## Per-screen parity

### 1. First-run trust (`selvane-first-run.png`) — parity, plus functional setup
- Moon dots + Selvane wordmark over night-garden orbit rings/stars/crescent,
  serif "Your cycle, kept only by you.", three trust rows, mode cards
  (My period / Trying to conceive / My pregnancy) with radio discs,
  rose Get started pill, "Works fully offline…" caption.
- Design background rendered browner-black — native enforces plum-ink `#17101F`.
- Deliberate additions (below the design fold, needed for real predictions):
  optional name field, last-period / weeks-pregnant setup card,
  "Explore with sample data" skip (visible decline path).

### 2. Home (`selvane-home.png`) — parity verified, flaws fixed
- Header now matches design: avatar initial disc + wordmark + mode pill
  (pill is a real mode-switcher dropdown, shows current mode).
- Greeting includes the user's real name when set ("Good evening, Asha"
  in design is sample data; native uses stored name, omits when blank).
- Orbital ring (period/fertile arcs, moon dots, today moon), legend,
  Next period / Fertile window cards, insight card, rose log CTA +
  Mood/Flow/Sleep chips, tool tiles (real icons), privacy note.
- Flaws fixed: fertile date range no longer wraps (smaller serif, single
  line); insight text is fully readable via Read more/less (no "…" truncation).

### 3. Calendar (`selvane-calendar.png`) — parity, flaw fixed
- Header, serif Calendar + Offline Private dot, month pill with arrows,
  plum grid card, legend (Period / Fertile dashed / Ovulation ring+star /
  Today ring), selected-day serif card with logged-symptom chips,
  rose Log symptoms pill, My cycles list.
- Flaw fixed: real Monday-first calendar maths (design sample had wrong
  weekday alignment and called 14 Dec a Sunday).
- Symptom dots on logged days; designed empty states (no cycles,
  nothing logged for selected day).

### 4. Log symptoms (`selvane-log-symptoms.png`) — parity
- Sheet: serif "Log today" (or "Log symptoms" for other days), real
  weekday/date · cycle day subtitle, close disc, raised-plum search pill,
  scrollable category chips (All + real catalog categories),
  two-column symptom pills with glyphs (selected = rose fill, plum text),
  Water / Sleep / Weight stepper cards, note field, rose Save today pill,
  "Saved only on this phone." caption.
- Sleep and weight now persist (Room `sleepHours`, `weight_logs`);
  weight respects kg/lb setting. Designed empty state for no search matches.
- Deviation: design categories were All/Mood/Body/Discharge/Sleep; native
  chips follow the real symptom catalog (Mood/Body/Discharge/Digestion/
  Activity/Intimacy) so every symptom is reachable; sleep is a stepper.

### 5. Pregnancy Home (`selvane-pregnancy-home.png`) — parity, flaw fixed
- Greeting, serif Week N, trimester · days-to-go in rose, orbital
  countdown ring with moon dots and serif centre ("24 weeks + 3 days",
  due date), size card, YOUR BABY / YOUR BODY / TODAY'S TIP eyebrow
  cards, Kick counter + Weight tracker tool tiles (real today's kicks /
  latest weight), privacy note.
- Flaw fixed: header mode pill shows Pregnancy (current mode), not "Period".
- Below the design fold, all pre-existing tools remain: kick sessions,
  weight tracker with BMI band, to-dos, baby names + favourites,
  letters — restyled, with designed empty states.
- Deviation: size card shows week/due-date instead of design's sample
  "30 cm · 600 g" (no invented measurements; size comparison is real
  week-based content).

### 6. Discover (`selvane-discover.png`) — parity, flaw fixed
- Header, serif Discover, "Guides that work offline", scrollable
  category chips (All / Saved / real categories), featured card with
  drawn night-garden botanical art + bookmark toggle, category eyebrow,
  serif title, read-time · saved-for-offline meta; editorial article
  rows (serif title, category · minutes, arrow), expandable body,
  save/read state persisted.
- Flaw fixed: search field is raised plum, not white. Saved section
  (dropped in design generation) is present as the Saved chip + states.
- Deviation: featured art is drawn Compose botanicals (plum/violet/rose,
  no green) instead of the design's photographic image — no copied imagery.
- Designed empty states (no results / nothing saved); Wellbeing entry card.

### 7. Wellbeing (`selvane-wellbeing.png`) — parity
- Serif Wellbeing + moon dots, "Small rituals, only for you",
  affirmation hero (gradient plum, heart like, New affirmation rotates
  real content), breath card ("Breathe with the moon", animated ring
  scaling with 4-4-6 phases, READY centre, Begin/Stop rose pill),
  habits card (real streak from history, real progress bar + %,
  circular checklist, add habit), Gentle yoga + Ambient sounds tiles.
- Ambient sounds actually play: on-device generated filtered noise
  (Rain / Night garden / Ocean, tap to cycle/stop) — no files, no network.
  Yoga tile expands the gentle sequence. Designed empty state for no habits.
- Nav: Wellbeing sits under Discover (Discover tab highlighted, as in
  design); system back returns to the tab that opened it.

### 8. Profile & Privacy (`selvane-profile-privacy.png`) — parity
- Header, serif Profile, identity card (avatar disc, real name editable
  via dialog, mode label, moon dots, "Offline vault active" pill),
  Cycle & preferences card with design rows (Tracking mode, Cycle length,
  Period length, Luteal phase, Reminders "On · 8:00 AM", Units kg, cm)
  expanding inline to the real controls (mode chips + due-date setters,
  sliders, smart-calculate, reminder toggles/time/permissions),
  Privacy centre card with shield + four check rows, data card
  (Export my data (encrypted file), Import data, PIN lock switch,
  Delete everything in rose), "Selvane · works fully offline" footer.
- Delete everything is real: confirm dialog → wipes all Room tables,
  clears PIN, returns to first-run. PIN switch opens set/change/remove
  flow. Units row toggles kg/cm ⇄ lb/in (persisted + in backup).
- Deviation: dark-theme switch row added under preferences (existing
  feature, no design row); About/version is a quiet footer line.

## Navigation audit (code-traced)
- Bottom nav: Home / Calendar / Discover / Profile, plum bar, rose
  selection pill. Wellbeing is a subpage over the current tab with
  Discover highlighted; BackHandler returns to the opening tab.
- Log symptoms is a modal sheet over any tab; dismiss/save returns to
  the exact screen that opened it. Mode pill dropdown switches mode
  in place on every screen. Profile identity/reminder/PIN/export/import/
  delete dialogs stack over Profile and dismiss back to it.
- No dead buttons: every tile/chip/row either navigates, toggles real
  state, or opens a working dialog/sheet (ambient audio, yoga expansion,
  insight expand, article expand/save all functional).

## Plainest screens (intentional)
- Profile settings rows and My cycles / to-do / letters lists are calm
  by design — the rich moments are Home ring, first-run night garden,
  pregnancy ring, Discover featured art, and Wellbeing breath ring.
- Light theme is the plainest surface overall: token-coherent ivory,
  not design-approved. Dark Moonphase Plum is the approved look.

## Build evidence
- `./build.sh :core:health:test :app:testDebugUnitTest :app:assembleDebug`
  — BUILD SUCCESSFUL; tests 14/14 (HealthMath 9, Backup 5).
- APK: `~/workspace/your_files/Selvane-debug.apk` (9.6 MB, v0.3.0).
- Permissions (aapt2): POST_NOTIFICATIONS, SCHEDULE_EXACT_ALARM,
  RECEIVE_BOOT_COMPLETED + dynamic-receiver — **no INTERNET**.

## UX Wave 1 + 2 (v0.4.0) — changelog
See README "UX Wave 1 + 2" for the full list. Build evidence:
`./build.sh :core:health:test :app:testDebugUnitTest :app:assembleDebug`
BUILD SUCCESSFUL, tests 42/42, APK 12.2 MB v0.4.0 (fraunces.ttf + inter.ttf
inside), permissions POST_NOTIFICATIONS / SCHEDULE_EXACT_ALARM /
RECEIVE_BOOT_COMPLETED / USE_BIOMETRIC (+USE_FINGERPRINT legacy from
biometric lib) — no INTERNET. Visual parity still on-device; highest risk:
Home density, check-in sheet with keyboard, Fraunces variable-font weights,
biometric prompt on real hardware.

## Waves C–F (v0.6.0, 27 Dec 2026) — beyond the 8 approved screens
Postpartum and baby homes are new screens with no Stitch counterpart;
they reuse the Moonphase Plum system (drawn NightGarden/MoonDots hero
fallback until a postpartum/baby art batch lands, Space.Page 24 /
Space.Card 20, one SelvaneChip, theme type tokens only, 48dp targets,
sentence case). Pregnancy now has six tabs (Baby and you beside
Wellbeing, never instead of it); postpartum/baby keep the standard five.
Home gained the daily-note card, setup checklist, story/insight rail,
symptom-based article rows and a one-tap Ask Selvane entry; Discover
gained long articles + guides shelves; Wellbeing gained yoga units with
pose timer/cautions, affirmation streak and habit edit/delete. Visual
check remains on-device; highest-risk new surfaces: six-tab bar label
fit, questionnaire dialog height on small screens, yoga panel density,
postpartum/baby hero text over drawn art.
