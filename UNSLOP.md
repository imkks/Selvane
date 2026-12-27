# Selvane — Unslop full pass (v0.4.1, 26 Dec 2026)

> Superseded (v0.4.5, 27 Dec 2026): Keshav chose system fonts only —
> Fraunces/Inter and the font fetch are removed; `SelvaneFonts` now maps
> to the platform serif/sans. The audit below is the historical record.


Method: `unslop` skill by Damir Sokolovsky (@heydamir), CC BY 4.0 — nine
passes in order, adapted to Compose/dp. Keshav approved the audit +
direction, then "full pass and keep the apk ready". Features, content and
screen order unchanged; no invented features or data.

## Direction
- **Product:** a private cycle, TTC and pregnancy companion that never
  leaves her phone.
- **Character:** quiet, exact, tender.
- **World:** a night garden — plum dark, moonlight, one rose in bloom.
- **Moments:** the orbital moonphase ring (Home) and the evening check-in
  moon filling. Everything else is quiet chrome.
- **Signature:** the moon-phase dot marking today, only where it belongs.

## Audit signs found (before)
Spacing off the 4dp grid (10dp×71, 14dp×48, 18dp×35, 22dp×30, 26dp×9 —
358 off-grid values in total); pill monotony (`RoundedCornerShape(50)`×31,
28dp radius×22, CircleShape×47); three decorative gradients + glow halos
on every ring; uppercase tracked eyebrows (`letterSpacing = 2.sp`),
"BREATHE IN / HOLD" caps; 27 distinct font sizes despite a declared
6-step scale; stock filled Material icons plus dingbat glyphs
(✿ ☾ ♥ ⚡ ◉ ▣) as icons; counts/streaks/evidence in filled pills; two
selected-state languages; M3 default card shadows; fake MoonDots
decoration in headers; Discover featured art out-shouting the ring.
Already clean and protected: no emoji, no exclamation marks, no hype
copy, Moonphase Plum palette, Fraunces + Inter, orbital ring, discreet
identity, shape-encoded phases.

## The nine passes
1. **Spacing** — every dp value snapped to the 4dp grid; `Space` tokens in
   `Theme.kt` (page 24, card 20, group 16, related 8, section 32).
   Screen padding is 24 everywhere; card padding is `Space.Card` (20);
   spacers now only 4/8/12/16/20/24/32. Remaining off-grid values are
   Canvas drawing geometry (petal/moon radii 6/9/10dp) and 1–2dp
   hairlines/nudges, which the skill allows.
2. **Colour** — all three gradients deleted (Discover art, affirmation
   hero, profile identity) → flat surface steps; glow halos removed from
   Home/pregnancy rings and the filling moon; hairline borders are ivory
   at 8% (`Brand.HairlineDark`, wired as `outlineVariant`); card shadows
   off (`elevation = 0`) everywhere; accent-coloured card borders →
   neutral hairline; delete actions use `Brand.Danger`, not CTA rose.
3. **Icons** — new `ui/Icons.kt`: Selvane's own thin-line set (1.5 stroke
   on a 24 grid, round caps, no fill except the heart, where fill is the
   state), one size (`SelvaneIcons.IconSize` = 20dp; the moon mark at
   28/40dp is the signature moment), text-role tints. All stock filled
   Material icons and every dingbat glyph (symptom glyphs, tool glyphs,
   ♥/♡, ☾, ⌄, ‹›, ✦) replaced; the material-icons dependency is removed.
4. **Copy** — sentence case everywhere: eyebrows lose uppercase +
   tracking (now a moon dot + quiet label), breath phases read
   "Breathe in / Hold / Breathe out", streak/evidence/export counts are
   quiet text instead of pills. Voice stays quiet and tender; medical
   safety wording in consult untouched.
5. **Type** — ad-hoc sizes mapped onto the 6-step scale
   (12/14/16/21/28/40/56); weights capped at 600 (Bold removed from the
   font families and call sites); line heights on rhythm; tabular
   numerals kept; `displaySmall` now actually uses Fraunces instead of
   falling back to the M3 default sans.
6. **Layout** — Discover featured art 240dp → 120dp so the ring owns
   richness again; fake header MoonDots removed (kept on onboarding as a
   new moon and in loading/empty states); onboarding stars removed
   (first run = new moon, no invented data); dead `CycleRing` deleted.
7. **Details** — `Radius` tokens: control 12, card 16, panel 20, sheet
   top 20; pill is deliberate only for the primary CTA and chips
   (`Radius.Pill`); secondary buttons, search and text fields use
   `Radius.Control`; month selector and mode cards are cards, not
   lozenges; one selected-state language (plum-deep fill + rose hairline
   + ivory text) across hand-rolled chips, symptom pills, check-in chips
   and M3 FilterChips; habit progress is one bar + "x of y" (percent and
   streak pill deleted); CircleShape remains only for genuine circles
   (dots, radios, avatars, calendar cells, icon discs).
8. **Visuals** — night-garden art simplified (3 stems, no buds, smaller
   moon, dimmer petals); garden stars/blooms dimmed; tool tiles lost
   their glyph discs (icon inline with title); no generated imagery —
   the moments are the product itself.
9. **Motion** — one easing `cubic-bezier(0.22, 1, 0.36, 1)`, durations
   160/320/480ms; the two moments now move: today-moon travels the ring
   (`rememberRingSweep`) and the check-in moon fills smoothly; breath
   ring is one ring + disc, gentler swing (0.96–1.08), same easing,
   respects reduced motion; week-reveal uses motion tokens; save bloom
   is a single ring. No loops, no bounce, nothing pulses.

## Checklist evidence (grep, after)
- Off-grid dp (>2dp, excluding Canvas geometry): **358 → 4**
  (petal/moon radii in drawn art).
- Gradients / `Brush.` in UI: **3 → 0**. Glow halos: **3 → 0**.
- Font sizes in UI: **20 distinct → 7** (12/14/16/21/28/40/56, the scale).
- Font weights: Normal/Medium/SemiBold only; Bold **3 → 0**.
- Uppercase labels / 2sp tracking: **→ 0** (only sentence-case
  capitalisation and the avatar initial remain).
- Icons: one drawn set, one size, one stroke; stock Material icons
  **24 call sites → 0**; dingbat glyphs **→ 0**; emoji **0** (was 0).
- Radii: `Radius.Card`×27, `Radius.Pill` only on CTA/chips,
  `Radius.Control` on secondary controls/fields; 28dp card radius **22 → 0**.
- Exclamation marks / hype words: **0** (was 0, protected).
- Template check: swap the name and the moonphase ring, filling moon,
  night garden and "kept only by you" copy still only fit Selvane.

## Crash safety + version
Cold-start path re-verified: settings load is `runCatching` with coerced
ranges, database creation guarded with a retry screen, seeding and PIN
check are coroutines (4s timeout → unlocked, never a blank window),
biometric falls back to PIN, privacy-window flags guarded. First frame
is branded loading, not risky init. Version **0.4.1 (versionCode 5)**,
shown in the Profile footer from `BuildConfig.VERSION_NAME` so the new
build is confirmable on device.

## Honest remaining gaps
- Visual check is still on-device (no screenshot renderer); highest risk:
  selected-chip contrast in light theme, ring moon travel, featured art
  at 120dp, breath ring.
- Light theme remains token-coherent, not design-approved; some
  `PlumDeep` fills are dark-first (selected chips, breath disc).
- Equal tool-tile pairs and the pregnancy screen's long card stack were
  quietened, not restructured — features/order were frozen for this pass.
- M3 platform motion (sheets, dialogs, switches) is accepted as-is.
- Package-id rename, trademark check, release signing still pending.
