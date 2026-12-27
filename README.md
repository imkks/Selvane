# Selvane — Moonphase Plum · offline period / TTC / pregnancy tracker

Native Android app built from the Femin offline feature structure
(`~/workspace/your_files/femin-offline-full-feature-list.md`). App code and
design are original; the resource packs (affirmations, stories,
checklist, week references, SFX/soundscapes) were prepared from extracted
Femin resources by `scripts/prepare_resources.py` — rights/licensing for
that content must be settled before any public release.
Name + design picked by Keshav 26 Dec 2026 from the Stitch directions in
`~/workspace/femin-offline-design/` (project 418814856470205613).

**Offline means nothing of yours leaves the phone** (Keshav's definition):
health data, predictions and PIN never leave the device. Inbound downloads
are fine and automatic: on launch (after unlock + onboarding, toggle in
Profile, default on) Selvane auto-downloads content packs, backgrounds,
studio soundscapes and avatar loops from a static Cloudflare R2 CDN —
anonymous GETs, SHA-256 verified, no user IDs/cookies/telemetry/health
data sent (Cloudflare, like any download host, sees the phone's IP and
the file requested). Big files (soundscapes ~6 MB, avatars ~0.5 MB) wait
for Wi-Fi/unmetered; content + backgrounds (~0.7 MB) use any connection.
Total auto-download ≈ 7.3 MB, once, then kept offline. The manifest
declares `INTERNET` + `ACCESS_NETWORK_STATE` (Wi-Fi vs metered check)
plus `POST_NOTIFICATIONS`, `SCHEDULE_EXACT_ALARM`,
`RECEIVE_BOOT_COMPLETED`, `USE_BIOMETRIC`. No account, ads, analytics
or trackers. All data lives
in a local Room database; settings in SharedPreferences; the optional PIN hash
in DataStore.

## Build
System fonts only (Keshav's call, 27 Dec 2026): platform serif for
display, platform sans for UI — no bundled font binaries, no font fetch,
nothing for CI to miss. The exact look varies by phone/OEM.
```bash
./build.sh :core:health:test :app:testDebugUnitTest :app:assembleDebug
```
`build.sh` carries the Muse-VM Gradle recipe (IPv6 daemon IPC, proxy props,
egress-CA truststore) adapted from Homefolio. Toolchain: AGP 8.7.3, Kotlin 2.1.0,
Compose BOM 2025.01.00, Room 2.6.1, JDK 17, compileSdk/targetSdk 35, minSdk 26.

Debug APK: `~/workspace/your_files/Selvane-v0.5.0.apk` (v0.5.0, versionCode 12).
Package id is still `app.cycleoffline` (rename before release if desired);
the app label/wordmark is **Selvane**.

## Unslop full pass (v0.4.1, 26 Dec 2026)
Nine-pass unslop (skill by Damir Sokolovsky, CC BY 4.0) — see `UNSLOP.md`.
Quiet chrome, richness only in the orbital ring + check-in moon: 4dp
spacing grid (`Space` tokens), nested radii (`Radius` tokens, pill only
for primary CTA/chips), gradients/glow/card shadows deleted, hairline
borders, sentence-case labels, type enforced to the 6-step scale,
Selvane's own thin-line icon set (`ui/Icons.kt`, material-icons
dependency removed), one selected-state language, one easing
(160/320/480ms) with the ring moon and filling moon animated.
Version shown in Profile footer.

## English Resource Packs & Cloudflare R2
- **Bundled offline (`app/src/main/assets/content/` + `res/raw/sfx_*.ogg`, ~515 KB compressed):**
  44 affirmation categories (2,373 items), 221 quick stories (441 slides + clinical references),
  53 cleaned pregnancy checklist items, 348 pregnancy week references, and 8 Ogg Vorbis breath/habit/heartbeat SFX.
- **Cloudflare R2 optional media (`cloudflare-r2/dist/v1/`, ~9.5 MB):**
  7 Ogg Vorbis studio soundscapes (5.8 MB, down from 40 MB raw WAV/MP3), OTA English content packs,
  9 celebration/wellbeing Lottie animations, 5 persona avatar loops, and 6 mode backgrounds, indexed by `v1/manifest.json` with SHA-256 checksums.
  (Generated original Selvane hero art — phase/trimester heroes + onboarding
  welcome, Moonphase Plum — is the primary Home hero under a plum scrim,
  bundled in APK assets; original backgrounds are the fallback layer and
  avatar loops head Ask Selvane. Art binaries ship via
  `selvane-art-pack.zip` / R2 `v1/art/` + manifest `art` entries, since
  binaries cannot be pushed through Muse. Lottie animations are hosted
  but not yet wired.)
- Rebuild packs: `python3 scripts/prepare_resources.py --source <extracted_dir>`
- Publish to R2: `./cloudflare-r2/publish.sh <r2-bucket-name>`
- Point APK at your R2 URL: `gradle :app:assembleRelease -PcdnBaseUrl=https://<your-r2-domain>`

## Wave A+B (v0.5.0, 27 Dec 2026)
- No demo contamination: fresh installs seed nothing; "look around
  first" explore mode seeds flagged demo rows shown only via
  demo-inclusive flows, and real onboarding clears demo before seeding
  starter to-dos/habits. Predictions/patterns/backup read real rows only.
- Smart period length wired from logged history (prediction + calendar);
  period backfill/edit/delete with overlap validation; due/LMP date
  pickers in onboarding, Home and Profile; safe mode switching
  (loss-sensitive end-of-pregnancy flow, due date required to enter).
- Pregnancy: weekly/daily/vitamin/appointment local reminders (weekly on
  at 9:00, rest opt-in, discreet wording), calendar week/appointment
  markers, heartbeat-like soothing sound (honestly labelled), kick
  sessions with real start/end/duration + history, weight curve with
  BMI gain band only from entered height/pre-pregnancy weight
  (`body_profile`, null = not entered), 120 baby names with filters,
  week-by-week timeline, letters with edit + photos in app storage.
- Backup/delete completeness: encrypted backup carries body profile and
  letter photos (<=10 MB each) and restores them transactionally;
  type-DELETE wipe clears all tables, PIN, every prefs file, packs,
  letter photos, caches and reminder alarms 4101-4107, returning to
  first-run with auto-download off. Schema v2 with a real migration
  (no destructive fallback).
- Honest gaps: appointment time is set via date + 9:00 default (no time
  picker yet); pregnancy reminder times are fixed at 9:00 (no per-type
  time UI yet); letter photos over 10 MB stay on-device only; demo rows
  seeded by pre-v0.5 builds are not retroactively flagged.

## v0.4.5 fix branch (27 Dec 2026)
On top of the resource-packs/CDN commit: CI font fix — bundled
Fraunces/Inter dropped for system fonts (clean checkouts previously
failed `compileDebugKotlin` with unresolved `R.font` because the TTFs
were gitignored and CI never fetched them; now there is nothing to
fetch), unslop pass, persistent
debug signing (workspace keystore when present, default fallback in CI),
Profile crash fix (SettingsRow trailing-lambda trap + Robolectric
regression test), CDN hardening (https-only, manifest path sanitization,
size caps, content-pack sync wired into Refresh), system fonts,
auto-download of content/backgrounds/soundscapes/avatars (Wi-Fi guard
for big files, Profile off-switch).

## UX Wave 1 + 2 (v0.4.0, 26 Dec 2026)
Roadmap/audits: `~/workspace/femin-offline-design/UX-ROADMAP.md`.
- Trust+loop: real late-period state (predictions never roll forward),
  prediction ranges + basis, Period-started primary CTA (Undo/Yesterday/flow),
  autosave logging (frequent-first, same-as-yesterday, no invented defaults),
  one-glance Home, mode-aware tabs, TTC two-week-wait + negative-month care,
  end-of-pregnancy/loss flow (nothing deleted).
- Craft: bundled Fraunces + Inter (OFL; superseded in v0.4.5 by system fonts), 6-step type scale,
  motion+haptics language with reduced-motion respect, semantic one-job
  colours + shape-encoded phases, living garden from real logs, contrast
  fixes, 48dp targets, TalkBack semantics.
- Your body said: pattern engine with honest sample thresholds (n>=5/group,
  >=3 cycles) + cold-start progress, cycle recap; 60-second evening
  check-in ritual with forgiving streak + tomorrow forecast.
- Pregnancy+consult: 46 original week cards, week-turning reveal, daily
  one-liners, partner share card, letters keepsake (text), offline consult
  "Ask Selvane" — 150 original Q&A, every answer ends what-to-log / commonly
  normal / when to see a clinician. General info only, no diagnosis.
- Privacy she can feel: biometric unlock (PIN fallback), discreet mode
  (neutral notifications), hide-from-recents/FLAG_SECURE, monthly vault
  report from real data, export-as-care prompt. Cold-start crash-safety
  audit: guarded seed/settings/PIN/receivers, branded loading/retry.
- Evidence: tests 42/42 (HealthMath 14, Patterns 23, Backup 5), APK 12.2 MB
  v0.4.0, fonts inside APK, still no INTERNET permission.
- Honest gaps: visual check on-device; letters keepsake is text not PDF;
  partner share is text card; no postpartum mode; demo seed still creates
  sample cycles on first run; Profile mode chips bypass loss-flow intercept;
  light theme token-coherent, not design-approved; package id rename,
  trademark check, release signing still pending. (Demo-seed and
  Profile mode-chip gaps closed in v0.5.0.)

## Native parity (v0.3.0)
All 8 approved Stitch screens rebuilt natively (first-run, Home, Calendar,
Log symptoms, Pregnancy Home, Discover, Wellbeing, Profile & Privacy).
Per-screen gap report: [PARITY.md](PARITY.md). Shared parity components in
`ui/Components.kt`; sleep/weight logging, ambient noise, delete-everything,
name + units settings added in this pass.

## Design — Selvane Moonphase Plum
Plum-ink `#17101F`, raised plum `#241830`, rose-gold `#C98A7D`, muted violet
`#9B7EB8`, apricot `#E8C4A0`, ivory `#F3EBE3`. Serif headlines, pill shapes,
orbital moon-phase ring (rose period arc, violet fertile arc, apricot today
moon + phase dots, legend). Dark plum is the primary look; light mode is a
coherent ivory variant. Tokens live in `ui/Theme.kt`; Home in `ui/Home.kt`.
Adaptive icon: crescent moon + orbit ring/dot on plum
(`res/drawable/ic_launcher_foreground.xml`).

## Architecture
- `:core:health` — pure-Kotlin, unit-tested (9 tests): cycle prediction
  (next period, ovulation = next period − luteal length, fertile window, phases,
  conception level, smart-calculate with irregular-cycle exclusion, calendar
  day classification), pregnancy maths (due date from LMP / weeks, gestational
  age, trimester, size comparisons), BMI + healthy weight-gain bands.
- `:app` — Compose Material3 shell, Room database (13 entities: period logs/cycles,
  symptom logs, weight, kick sessions, letters, mom to-dos, habits + history,
  affirmation/article state, baby-name favourites, saved stories), repository
  with demo seed, original bundled content (`data/Content.kt`).
- `reminders/` — local exact-alarm reminders + boot reschedule.
- `data/Backup.kt` — encrypted backup codec/crypto + PIN hashing (unit-tested).
- `data/PinStore.kt` — DataStore-backed PIN hash storage.

## Implemented
- Onboarding (mode choice, last-period offset, sample-data path), Selvane wordmark
- Bottom nav: Home / Calendar / Discover / Profile; mode switch
  Period ⇄ Trying to conceive ⇄ Pregnancy
- Home (Selvane design): greeting, orbital moon-phase ring + legend,
  next-period / fertile-window cards, insight card, rose log CTA + Mood/Flow/Sleep
  chips, tool tiles (Calendar/Habits/Breath/Affirmations), privacy note,
  conception level in TTC mode, period-started
- Calendar: month grid with period/fertile/ovulation markers, symptom dots,
  day detail, My Cycles history, smart cycle length
- Symptom logging sheet: searchable, 6 original categories, water, note — persisted
- Pregnancy home: week/trimester, due-date countdown ring, size comparison,
  baby/mom/tip week card, kick counter, weight tracker with BMI gain band,
  to-do list (preset + custom), baby names with favourites, letters to baby
- Discover: original articles with category/mode filtering, read + save state
- Wellbeing: affirmations with likes, guided breath training (4-4-6),
  habit tracker with completions, yoga entry
- **Local reminders** (Profile toggles + reminder hour): period-ahead
  (2 days before), fertile-window start, daily insight. Exact alarms when
  granted (`SCHEDULE_EXACT_ALARM`), inexact fallback, notification-permission
  priming + exact-alarm settings shortcut, `AlarmReceiver` posts discreet
  notifications, `BootCompletedReceiver` reschedules after reboot/update.
  No FCM, no network.
- **PIN lock** (optional): set/change/remove in Profile, salted PBKDF2 hash in
  DataStore (PIN never stored), lock screen on cold start in Selvane style.
- **Encrypted export/import**: password-based (≥8 chars) AES-256-GCM with
  PBKDF2-HMAC-SHA256 (210k iterations, random salt/IV), via the system file
  picker (create/open document). Import replaces current data + settings.
  Round-trip, wrong-password and PIN-hash behaviour are unit-tested
  (`app/src/test/.../BackupTest.kt`, 5 tests).
- Explore-mode demo seed only on explicit "look around first"; state survives restart (Room + prefs)

### Backup file format (v1)
```
SELVANE-BACKUP-1
kdf=PBKDF2WithHmacSHA256 iterations=210000 salt=<base64> iv=<base64>
cipher=AES/GCM/NoPadding
<base64 ciphertext>
```
Plaintext payload: `SELVANE-DATA-1` header, then tab-separated records
(`setting`, `period_log`, `period_cycle`, `symptom_log`, `weight_log`, `kick`,
`letter`, `todo`, `habit`, `habit_history`, `affirmation`, `article`,
`baby_name`, `story`); free-text fields are Base64 so notes/letters survive
verbatim. Default filename `selvane-backup-<date>.selvane`. The password never
leaves the device; without it the file cannot be opened (GCM authentication
fails on a wrong password or tampering).

## Next
1. Full Stitch screen set parity (onboarding, calendar, log, pregnancy, discover,
   profile) + rename package id before release
2. Content packs: full article set, week cards 1–46, affirmations, baby-name
   dataset, illustrated yoga — all original/commissioned
3. Scripted consult decision-tree (original Q&A), stories viewer, baby-size viewer
4. Biometric unlock option, discreet notification wording options, widgets
5. Release signing, Play listing, privacy policy (easy: no data collected)
