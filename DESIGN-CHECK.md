# Design check — v0.4.7

Checker: [ai-design-check](https://github.com/enmerasoftware/ai-design-check)
(MIT), run locally only:

```bash
node ~/workspace/ai-design-check-src/bin/ai-design-check.js app/src/main/java
```

No `npx`, no `redesign`/`story`/`scan` modes. Skill installed at
`~/workspace/custom-skills/ai_design_check/`.

## Before → after

| Rule | Before (v0.4.6) | After (v0.4.7) |
|---|---|---|
| `type-scale` (raw `fontSize` literals) | 71 errors | 0 |
| `sentence-case` | 7 errors | 0 |
| `tap-target` (`.size(44.dp)` clickable) | 2 warnings | 0 |
| **Total** | **78 errors, 2 warnings** | **0 errors, 0 warnings** |

Root cause of the 71: screens bypassed the theme with raw
`fontSize = N.sp` (56 sites outside `Theme.kt`, 15 token definitions inside
it; the computed avatar size was not flagged but is tokenised too). Every `Text` now takes
`style = MaterialTheme.typography.<role>`; two sites that carried both a raw
size and a style (stepper value, settings-row value — the raw size silently
overrode the token) now take the token alone. The avatar initial picks a
token by disc size instead of `(size * 0.42f).sp`.

Sentence case: soundscape titles are now "Gentle rain", "Warm hearth",
"Night wind", "Morning garden", "Calm horizon", "Evening drift"
(`data/ResourcePacks.kt`; the manifest-parsing test fixture keeps the
server's spelling). "Ask Selvane" stays — Selvane is the product name.

Tap targets: calendar `DayCell` touch box 44→48dp (visual disc stays 44dp,
centred; note the 7-column grid pitch is ~44dp on a 393dp-wide phone, so the
48dp boxes overlap neighbours by ~2dp a side) and the Discover save-heart
44→48dp.

## Config exceptions (`ai-design-check.json`)

Two, both narrow, neither weakens a rule elsewhere:

- `"allow": { "type-scale": ["**/ui/Theme.kt"] }` — `Theme.kt` *defines*
  the scale; its 15 `fontSize` literals are the tokens every other file must
  use. The rule still fires on any raw literal in any other file.
- `"properNouns": ["Selvane"]` — the product name keeps its capital in
  sentence-case labels ("Ask Selvane").

## Type scale (stepped down one notch, Keshav: "big fonts")

| Role | v0.4.6 | v0.4.7 | Family |
|---|---|---|---|
| displayLarge (week hero, wordmark screens) | 48/56 | **36/42** | serif |
| displayMedium (home day figure) | 36/44 | **30/36** | serif |
| displaySmall (onboarding line) | 36/44 | **28/34** | serif |
| headlineLarge (screen titles) | 36/44 | **28/34** | serif |
| headlineMedium (card/section titles, ex-28 raw) | 28/36 | **22/28** | serif |
| headlineSmall | 21/28 | **18/24** | serif |
| titleLarge (subtitles, ex-21 raw) | 21/28 | **18/24** | serif |
| titleMedium | 16/24 | 16/22 | sans SemiBold |
| titleSmall | 14/20 | 14/20 | sans SemiBold |
| bodyLarge | 16/24 | 16/23 | sans |
| bodyMedium | 14/20 | 14/20 | sans |
| bodySmall | 12/16 | 12/17 | sans |
| labelLarge | 14/20 | 14/20 | sans SemiBold |
| labelMedium / labelSmall | 12/16 | 12/16 | sans Medium |

Line-height ratios ≈1.17 display, ≈1.27 title, ≈1.45 body. Raw-size mapping:
40→displayLarge, 28→headlineMedium, 21→titleLarge, 16→bodyLarge,
14→bodyMedium (chip labels→labelLarge), 12→labelMedium. Hero rings shrank
with the type: home orbital 264→248dp, pregnancy ring 300→272dp; primary
CTA 64→56dp; lock/loading moon icon 56→48dp.

## Alignment fixes (manual audit — the checker cannot see rendering)

- **Chips, one system** (`App.kt`, `Consult.kt`, `PatternsUi.kt`,
  `Components.kt`): four hand-rolled chip boxes had padding 24/20/20/20dp,
  no 48dp minimum and top-aligned text. All now `heightIn(min = 48.dp)`,
  horizontal padding 16dp, content centred, `labelLarge` text — matching
  `SelvaneChip`. Consult topic chips also had selected text in PlumInk on
  PlumDeep (dark-on-dark); now RoseSoft.
- **Card left edge, one column**: card interiors that used 24dp now use
  `Space.Card` (20dp) — NextChoice/ModeCard (`App.kt`), StepperRow
  (`Components.kt`), RitualStepper + "Your body said" (`PatternsUi.kt`),
  story + affirmation cards (`Screens.kt`), pregnancy summary (`Home.kt`).
  Page edge stays 24dp; section headers sit on it.
- **Tab bar** (`App.kt`): labels were unstyled (inherited size); now
  `labelMedium`, single line, same icon size every tab.
- **Calendar** (`App.kt`): weekday header `bodyMedium`→`labelMedium`
  centred over its column; legend was `SpaceBetween` over alternating
  icon/text (uneven gaps) — now four icon+label groups, 8dp inside, 16dp
  between, centred, `CenterVertically`.
- **Equal-height siblings**: home InfoCards and both ToolCard rows use
  `IntrinsicSize.Max` + `fillMaxHeight`, so paired cards end together.
- **Numbers**: settings-row value right-aligned tabular; InfoCard value,
  kick count, weight/BMI lines and habits count tabular.
- **Hero optical centre** (`Home.kt`): ring text measure 36→40dp side
  padding inside the smaller ring; legend row centred vertically, gap
  20→16dp.
- **Header/search/rows** (`Components.kt`): mode pill padding 20→16dp;
  SearchPill padding 20→16dp, field centred on a 48dp row, placeholder
  `CenterStart` so it baselines with typed text; SettingsRow vertical
  padding 16→12dp; avatar disc initial centred, profile avatar 76→64dp
  with 16dp gap (`Profile.kt`).
- **Unstyled text** (`Screens.kt`): baby-name and letter titles
  `titleMedium`, letter body/kick/weight lines tokenised (were inheriting
  default size next to tokenised neighbours).
- **Lock/loading** (`MainActivity.kt`): page padding 32→24dp, wordmark
  `displayLarge` (36, was raw 40), icon 48dp, 16dp rhythm.
- Icon+text rows audited across `ui/`: all carry
  `verticalAlignment = CenterVertically` (legend and home hero legend were
  the gaps; fixed above). `centeredWordmark` header variant is unused by
  any caller, left as is.

Kept: Moonphase Plum, one bright element, all features/content,
auto-download, art, system fonts, persistent debug signing, Profile
trailing-lambda fix. No trailing-lambda parameter order changed.
