# Selvane Content & Editorial Guide

Selvane is built to be both a private, offline-first cycle/pregnancy/postpartum/baby tracker **and a trusted reading destination for women** — calm, honest, evidence-grounded, and free of ads, paywalls, or fear-based language.

This document is the starting point for **content writers and editors**. It maps every piece of content currently live in the app alongside the full reference archive in [`Femin Content Library/`](Femin%20Content%20Library/), explains what still needs to be written, rewritten, or fixed, and sets the editorial standards for publishing into Selvane.

> **Master topic spreadsheet:** Open **[`content-headings.csv`](content-headings.csv)** (1,164 rows, UTF-8 BOM) in Excel, Google Sheets, or Numbers to browse, filter, assign writers, and track **every** content heading/topic across both the live Selvane app and `Femin Content Library/`.

> **Interactive browser catalog:** Open [`Femin Content Library/index.html`](Femin%20Content%20Library/index.html) locally in any web browser (keep `catalog-data.js` in the same folder) to search and filter all articles, pregnancy weeks, affirmations, audio indexes, videos, images, guided chats, URLs, and in-app copy offline.

> **Rights & originality note:** Before any public release, content adapted from `Femin Content Library/` must either have settled rights/licensing or be rewritten in Selvane's original voice. Always remove `"Femin"` brand mentions and verify medical claims against primary clinical references.

---

## 1. Where all content lives

Selvane currently has **two content layers**:

### A. Live in the Android app (bundled offline)

| Content | Location | Count | Notes |
|---|---|---:|---|
| Long-form original articles | [`app/src/main/java/app/cycleoffline/data/Articles.kt`](app/src/main/java/app/cycleoffline/data/Articles.kt) | **64 articles** (`article-01`–`54` + `a1`–`a10`) + **15 guide cards** | ~820–1,000 words each (`## ` section headings). Reading time auto-calculated at 170 wpm. |
| Daily notes (Pregnancy / Cycle / Postpartum) | [`app/src/main/java/app/cycleoffline/data/DailyContent.kt`](app/src/main/java/app/cycleoffline/data/DailyContent.kt) | **294** pregnancy · **224** phase (incl. TTC) · **41** postpartum | Original short daily note + tip, no guilt copy. |
| Ask Selvane (branching Q&A) | [`app/src/main/java/app/cycleoffline/data/ConsultContent.kt`](app/src/main/java/app/cycleoffline/data/ConsultContent.kt) | **18 topic groups** · **252 branching nodes** | Every node ends with *What to log / Commonly normal / When to see a clinician*. |
| Original week cards, baby names, flat Q&A | [`app/src/main/java/app/cycleoffline/data/Content.kt`](app/src/main/java/app/cycleoffline/data/Content.kt) | **46 week cards** · **120 baby names** · original articles/Q&A | Qualitative size comparisons only (no rigid cm/g figures). |
| Gentle yoga sequences | [`app/src/main/java/app/cycleoffline/data/YogaUnits.kt`](app/src/main/java/app/cycleoffline/data/YogaUnits.kt) | **8 units** · **51 poses** | Tagged by trimester, cycle phase, or postpartum; each pose has instruction, caution, and timer. |
| Symptom catalog | [`app/src/main/java/app/cycleoffline/data/Symptoms67.kt`](app/src/main/java/app/cycleoffline/data/Symptoms67.kt) | **67 symptoms** | Legacy labels preserved verbatim for history compatibility. |
| Affirmations pack (English) | [`app/src/main/assets/content/affirmations_en.json`](app/src/main/assets/content/affirmations_en.json) | **44 categories** · **2,373 items** | Deduplicated from library; served offline + OTA via R2. |
| Quick stories pack (English) | [`app/src/main/assets/content/stories_en.json`](app/src/main/assets/content/stories_en.json) | **221 stories** · **441 slides** | Includes clinical refs; currently missing `section`, `last_reviewed_date`, and `cycle` tags from source. |
| Pregnancy to-do checklist | [`app/src/main/assets/content/mom_todos_en.json`](app/src/main/assets/content/mom_todos_en.json) | **53 items** | Cleaned typo fixes from source (`First trimester`, `Second trimester`, `Third trimester`, `Hospital bag`, `Bringing baby home`). |
| Pregnancy week references | [`app/src/main/assets/content/week_references_en.json`](app/src/main/assets/content/week_references_en.json) | **46 weeks** · **348 refs** | Verified clinical source links per week. |
| Bundled SFX audio | [`app/src/main/res/raw/`](app/src/main/res/raw/) | **8 `.ogg` files** (~428 KB) | Breath cues, habit completion, small success, heartbeat slow/medium/fast. |
| Hero artwork | [`app/src/main/assets/art/`](app/src/main/assets/art/) | **8 `.webp` files** (1.0 MB) | Original Moonphase Plum art (gitignored; shipped via art pack / R2). |

### B. Reference & editorial source library (`Femin Content Library/`)

| Folder | What's inside | Format (best for writers) | Status in Selvane | Delivery plan |
|---|---|---|---|---|
| [`01-Articles/`](Femin%20Content%20Library/01-Articles/) | **221 topics**, 18 categories, 26 sections, 441 story cards, 1,139 clinical refs, `last_reviewed_date` & `cycle` phase tags (full remote article bodies **not** in bundle) | `articles-by-category.md`, `articles-index.csv`, `article-stories.csv`, `article-references.csv`, `articles.json` | Stories live in `stories_en.json` — **metadata stripped** | Bundle enriched JSON in APK (~15–25 KB extra); write original full-length articles in Selvane style. |
| [`02-Pregnancy/`](Femin%20Content%20Library/02-Pregnancy/) | **46 full week cards** (28,167 English words + 7 translations), **53 mom to-do items** (55 langs), **7 yoga pose guides** (videos remote-only) | `weeks/week-01.md`–`week-46.md`, `pregnancy-guide.md`, `pregnancy-weeks.csv`, `mom-to-do-list.md`, `yoga-guide.md` | Refs & to-dos live. Full week text **not wired**. **Week 26 English gap** (`baby` & `useful_advice` empty in EN). | Keep concise original cards in APK; serve optional long-form week deep dives via R2. |
| [`03-Wellbeing/`](Femin%20Content%20Library/03-Wellbeing/) | **45 categories / 2,775 affirmations** in **55 languages** (`enjoy_your_pregnancy.1` is a 100% duplicate of `enjoy_your_pregnancy`) | `affirmations-english.md`, `affirmations-english.csv`, `affirmation-categories.csv`, `affirmations-all-languages.{csv,json}` | Deduplicated English (44 cats / 2,373 items) **live** in `affirmations_en.json`. | Keep EN in APK; split extra languages into per-locale R2 packs (~311 KB avg/lang raw) when localizing. |
| [`04-AI-Coach/`](Femin%20Content%20Library/04-AI-Coach/) | **20 scripted guided chat sessions** across 5 companions (**Hazel, Lauren, Livia, Lumia, Sienna**): 1,108 messages, 453 choice points, 498 replies (EN + 7 translations) | `sessions/*.md` (20 readable transcripts!), `ai-coach.md`, `ai-coach-index.csv`, `ai-coach-messages.csv`, `ai-coach-all-languages.json` | **Not wired yet** (new feature opportunity!). All 5 avatar `.mp4` loops already download via R2. | Serve cleaned English packs via R2; fix 3 missing image refs & 3 dangling IDs before shipping. |
| [`05-Audio/`](Femin%20Content%20Library/05-Audio/) | Catalog of 18 audio files (5 soundscapes, 3 breath cues, 4 heartbeat loops, 2 music tracks, 4 UI SFX) | `audio.md`, `audio-index.csv` *(raw `.wav`/`.mp3` excluded from git)* | 8 SFX bundled in APK; 7 soundscapes hosted on R2. **Unused:** `heartbeat_fast_plus`, `confetti_success_sound`, `stump`. | Add `heartbeat_fast_plus` + `confetti_success_sound` (~50–65 KB `.ogg`) to APK; skip `stump.wav`. |
| [`06-Videos/`](Femin%20Content%20Library/06-Videos/) | **5 companion avatar loops** (`.mp4`, silent 5.1s, 256×256) + **5 poster frames** (`.jpg`, 57 KB) + index of 7 missing remote yoga videos | `videos.md`, `videos-index.csv`, `companions/`, `companions/posters/` | `.mp4` loops hosted on R2 (not yet wired in UI). **Posters unused.** | Bundle 5 posters (~57 KB) in APK as instant preview; wire `AvatarLoop()` in Ask Selvane / Guided chats. |
| [`07-Images/`](Femin%20Content%20Library/07-Images/) | **6 app backgrounds** (`.webp`), **non-paywall Lottie illustrations** (`.png`), full image inventory + **1,024 remote image path refs** | `images.md`, `images-index.csv`, `remote-content-images.csv`, `app-backgrounds/`, `illustrations/` | 6 backgrounds hosted on R2 as fallbacks. Illustrations **unused**. | Prefer custom Moonphase Plum `.webp` art over mismatched Femin illustrations. |
| [`08-URLs/`](Femin%20Content%20Library/08-URLs/) | **862 unique external clinical URLs** (1,487 citations, 181 domains: Mayo Clinic, ACOG, NHS, Cleveland Clinic, CDC, March of Dimes, MedlinePlus, PMC) + 3,020 remote storage paths | `urls.md`, `urls-by-domain.md`, `all-urls.csv`, `remote-media-paths.csv` | Individual refs attached to stories/weeks; full directory useful for writer fact-checking. | Reference only (note `storage/women_health/...` Firebase paths return HTTP 404 anonymously). |
| [`09-In-App-Content/`](Femin%20Content%20Library/09-In-App-Content/) | **8 guide modules (49 Q&As)**, **15 info card blurbs**, **772 daily/phase messages** (174 period, 174 TTC, 301 baby daily, 123 postpartum), full 3,112-row string table | `in-app-content.md`, `module-guides.csv`, `info-cards.csv`, `daily-messages.csv`, `app-strings.csv` | Not directly imported — Selvane has original `ConsultContent.kt` & `DailyContent.kt`. | Cherry-pick gaps, rewrite in Selvane voice, strip `"Femin"` mentions & broken ``/`%1$d` tokens. |

---

## 2. Editorial backlog — what writers should work on first

| Priority | Task | Source file(s) | Target / Outcome | Status |
|---|---|---|---|---|
| **P0** | **Fill Pregnancy Week 26 English gap** | `02-Pregnancy/weeks/week-26.md` & `pregnancy-weeks-all-languages.csv` | Write original English `baby` and `useful_advice` sections for Week 26 (currently blank in EN; exists in 7 other languages). | `Needs writing` |
| **P1** | **Turn top 221 story topics into full Selvane articles** | `01-Articles/articles-by-category.md` + `08-URLs/urls-by-domain.md` | Expand high-demand topics (beyond the 64 already in `Articles.kt`) into 820–1,000 word original guides with `## ` headings, tagged by phase/week/symptom. | `Backlog` |
| **P1** | **Adapt the 20 Guided Companion Chats** | `04-AI-Coach/sessions/*.md` | Review & rewrite transcripts for Selvane's 5 guides (**Hazel**: fertility/period · **Livia**: nutrition/hydration · **Lumia**: mood/relationships · **Lauren**: intimacy · **Sienna**: skin/hair/home care). Fix 3 missing image messages (`Hazel_1` #80/#81, `Hazel_3` #69) and 3 broken reply links (`Hazel_2` #78→#100, #90→#102, `Sienna_2` #98→#180). Decide discreet/opt-in gating for `Lauren_1`–`5`. | `Needs review` |
| **P1** | **Preserve article metadata on export** | `01-Articles/articles.json` → `scripts/prepare_resources.py` | Keep `section` (26 shelves), `last_reviewed_date`, and `cycle` tags (`P`, `PP`, `O`, `E`, `PE`, `PO`, `IP`, `S`, `T1–T4`, `W12–W20`, `W34–W42`, `Y45+`) so writers can map articles straight to Discover rails & review dates. | `Ready (engineering)` |
| **P2** | **Rewrite & expand 46 long-form pregnancy week guides** | `02-Pregnancy/weeks/week-01.md`–`week-46.md` | Polish 28k-word reference drafts into Selvane's warm, non-alarmist voice for an optional "Deep dive" tab served via R2. | `Needs rewrite` |
| **P2** | **Audit & fill Q&A / daily-message gaps** | `09-In-App-Content/module-guides.csv`, `info-cards.csv`, `daily-messages.csv` | Compare against `ConsultContent.kt` and `DailyContent.kt`. Especially review the **301 baby daily messages**, **123 postpartum recovery lines**, and **78 phase notification templates** (keep notifications discreet!). | `Needs audit` |
| **P2** | **Expand Postpartum & Baby reading library** | `Articles.kt` + `DailyContent.kt` | Write dedicated original postpartum recovery & newborn-care long articles (most existing articles skew period/TTC/pregnancy). | `Backlog` |
| **P3** | **Localization prep (55 / 8 languages)** | `03-Wellbeing/affirmations-all-languages.*`, `02-Pregnancy/pregnancy-weeks-all-languages.csv`, `04-AI-Coach/ai-coach-all-languages.json` | Select initial launch languages (e.g. Hindi, Spanish, French, Arabic) for native review before splitting into per-locale R2 packs. | `Future` |

---

## 3. Selvane editorial voice & safety rules

Every piece of writing shipped in Selvane should follow these rules (matching `Articles.kt`, `DailyContent.kt`, `ConsultContent.kt`, and `YogaUnits.kt`):

1. **Calm, warm, plain-spoken:** Speak like a steady, knowledgeable friend — never clinical jargon without plain explanation, never cutesy hype, never shaming or guilt-tripping (no "you broke your streak" copy).
2. **Honest uncertainty:** Bodies vary. Never promise exact dates, exact baby measurements in cm/g inside general cards, or guaranteed outcomes ("will conceive", "fixes cramps").
3. **Structured medical Q&A:** Every Consult / Q&A entry ends with three clear sections:
   - **What to log** (concrete details to bring to an appointment)
   - **What is commonly normal** (reassurance without dismissing real concerns)
   - **When to see a clinician** (clear, calm red flags)
4. **Long-form article format** (to match `Articles.kt`):
   - Target **820–1,000 words** (~5–6 min read at 170 wpm)
   - Use `## ` headings for scannable sections
   - Include **"What you can do"** and **"When to talk to a clinician"** sections
   - Attach **phase tags** (`period`, `follicular`, `fertile`, `ovulation`, `luteal`, `ttc`, `pregnancy`, `trimester-1`, `trimester-2`, `trimester-3`, `postpartum`, `perimenopause`, `wellbeing`) and **symptom tags** where relevant
   - Cite authoritative sources (ACOG, NHS, Mayo Clinic, Cleveland Clinic, CDC, MedlinePlus, March of Dimes, PMC — see [`08-URLs/urls-by-domain.md`](Femin%20Content%20Library/08-URLs/urls-by-domain.md))
5. **No diagnoses, no brand leftovers, clean text:**
   - Replace every `"Femin"` mention with `"Selvane"` (or neutral phrasing like "the app").
   - Fix broken formatting artifacts found in the source (`` replacement glyphs, `%1$d` placeholders, typos like `"DecserverIde"`, `"bosy wash"`, `"Emational Wellness"`).
   - Keep **notification copy discreet** (no sensitive cycle/pregnancy terms leaking on a lock screen when discreet mode is on).
6. **Yoga & movement safety:** Every pose needs a clear **instruction**, a **caution**, and honest stop-signals (pain, dizziness, bleeding, fluid loss, reduced baby movements).

---

## 4. How content moves from writing → the app

1. **Browse & pick a topic:** Use [`Femin Content Library/index.html`](Femin%20Content%20Library/index.html) or the Markdown folders (`01-Articles/`, `02-Pregnancy/weeks/`, `04-AI-Coach/sessions/`, `09-In-App-Content/`).
2. **Draft & review in Markdown / CSV:**
   - Markdown (`.md`) files open nicely in Notion, Obsidian, VS Code, or GitHub.
   - CSV (`.csv`) files are UTF-8 with BOM so they open cleanly in Excel, Google Sheets, and Apple Numbers.
3. **Commit via branch / PR:** Writers can edit Markdown/CSV files directly on a branch and note the **last reviewed date** and **source URLs**.
4. **Ship into Selvane:**
   - **Small text updates** (metadata, Q&As, stories, affirmations, checklist) → bundled inside APK (`app/src/main/assets/content/`) or Kotlin data files (`Articles.kt`, `DailyContent.kt`, `ConsultContent.kt`, `YogaUnits.kt`).
   - **Large or optional updates** (long-form packs, extra languages, companion chat packs, audio/video/art) → staged with [`scripts/prepare_resources.py`](scripts/prepare_resources.py) and published to Cloudflare R2 (`selvane-media`) with [`cloudflare-r2/publish.sh`](cloudflare-r2/publish.sh).

---

## 5. Files intentionally excluded from git (kept locally / on R2)

To keep the repository fast and manageable, these non-editable binaries inside `Femin Content Library/` are listed in [`.gitignore`](.gitignore):

- `05-Audio/**/*.wav` and `05-Audio/**/*.mp3` (~41 MB raw audio — already transcoded to Ogg Vorbis in `app/src/main/res/raw/` and served from Cloudflare R2; `audio.md` and `audio-index.csv` **are** committed).
- `07-Images/branding/` (584 KB old Femin launcher & notification icons).
- `07-Images/illustrations/pro_*/` (~1.2 MB Femin paywall banner artwork — Selvane has no paywall/ads).
- `.DS_Store` OS metadata files.
