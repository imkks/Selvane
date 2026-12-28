# Femin Content Library

A clean, single-folder copy of the content inside the Femin Android app resource bundle (`Femin resources zip`), re-organised by content type instead of by app folder.

- **App:** Femin 1.16.8 (build 45) · `life.femin.pregnancy.period`
- **Source:** extracted APK resources (`assets/`, `res/`, `AndroidManifest.xml`) — read-only, left untouched
- **Built:** 2026-12-27
- **Size:** 478 listed items across 9 sections · about 89 MB · 257 files

---

## Open this first

| File | Use it for |
|---|---|
| **[`index.html`](index.html)** | **Interactive catalog** — search and filter articles, pregnancy weeks, affirmations, audio, videos, images, AI Coach sessions, URLs and in-app guides. Works offline in any browser. |
| **[`CONTENT_LIST.md`](CONTENT_LIST.md)** | Readable master content list of all 478 items. |
| **[`CONTENT_LIST.csv`](CONTENT_LIST.csv)** | The master list as a spreadsheet (UTF-8 with BOM, opens cleanly in Excel/Numbers). |
| **[`CONTENT_LIST.json`](CONTENT_LIST.json)** | The master list as structured JSON. |
| **[`language-codes.csv`](language-codes.csv)** | Language code → language name for every translation column in the CSVs. |

`index.html` loads its data from `catalog-data.js`, so keep those two files together. Everything else opens on its own.

---

## Folder map

| Folder | Contents | Key files |
|---|---|---|
| **`01-Articles/`** | 221 articles: titles, categories, story cards, blurbs, reference lists, remote body/image paths | [`articles-by-category.md`](01-Articles/articles-by-category.md), [`articles-index.csv`](01-Articles/articles-index.csv), [`articles.json`](01-Articles/articles.json), [`article-stories.csv`](01-Articles/article-stories.csv), [`article-references.csv`](01-Articles/article-references.csv) |
| **`02-Pregnancy/`** | 46 pregnancy week cards in full (weeks 1–46), 53-item mom to-do checklist, 7-video yoga guide | [`pregnancy-guide.md`](02-Pregnancy/pregnancy-guide.md), [`weeks/`](02-Pregnancy/weeks/), [`pregnancy-weeks.csv`](02-Pregnancy/pregnancy-weeks.csv), [`pregnancy-weeks-all-languages.csv`](02-Pregnancy/pregnancy-weeks-all-languages.csv), [`pregnancy-weeks.json`](02-Pregnancy/pregnancy-weeks.json), [`pregnancy-references.csv`](02-Pregnancy/pregnancy-references.csv), [`mom-to-do-list.md`](02-Pregnancy/mom-to-do-list.md), [`mom-to-do-list-all-languages.csv`](02-Pregnancy/mom-to-do-list-all-languages.csv), [`yoga-guide.md`](02-Pregnancy/yoga-guide.md), [`yoga-videos.csv`](02-Pregnancy/yoga-videos.csv) |
| **`03-Wellbeing/`** | 45 affirmation categories with 2,775 affirmations in 55 languages (English + 54 translations) | [`affirmations-english.md`](03-Wellbeing/affirmations-english.md), [`affirmations-english.csv`](03-Wellbeing/affirmations-english.csv), [`affirmations-all-languages.csv`](03-Wellbeing/affirmations-all-languages.csv), [`affirmations-all-languages.json`](03-Wellbeing/affirmations-all-languages.json), [`affirmation-categories.csv`](03-Wellbeing/affirmation-categories.csv) |
| **`04-AI-Coach/`** | 20 scripted chat sessions from 5 AI companions (Hazel, Lauren, Livia, Lumia, Sienna): 1,108 messages, 498 reply options | [`ai-coach.md`](04-AI-Coach/ai-coach.md), [`sessions/`](04-AI-Coach/sessions/) (20 Markdown transcripts), [`ai-coach-index.csv`](04-AI-Coach/ai-coach-index.csv), [`ai-coach-messages.csv`](04-AI-Coach/ai-coach-messages.csv), [`ai-coach-all-languages.json`](04-AI-Coach/ai-coach-all-languages.json) |
| **`05-Audio/`** | 18 audio files: 13 MP3 + 5 WAV in 5 sub-folders | `wellbeing-sounds/` (5), `breathing/` (3), `heartbeat/` (4), `music/` (2), `ui-sounds/` (4), [`audio-index.csv`](05-Audio/audio-index.csv), [`audio.md`](05-Audio/audio.md) |
| **`06-Videos/`** | 5 bundled companion clips (with poster frames) + index of 7 remote yoga videos | [`companions/`](06-Videos/companions/), [`videos-index.csv`](06-Videos/videos-index.csv), [`videos.md`](06-Videos/videos.md) |
| **`07-Images/`** | 116 local images: 6 app backgrounds, 89 illustrations extracted from Lottie animations, 21 branding icons; plus inventory of 1,024 remote content image references | `app-backgrounds/`, `illustrations/`, `branding/`, [`images-index.csv`](07-Images/images-index.csv), [`remote-content-images.csv`](07-Images/remote-content-images.csv), [`images.md`](07-Images/images.md) |
| **`08-URLs/`** | 862 unique reference URLs (1,487 citations, 181 domains) + 3,020 remote storage paths | [`all-urls.csv`](08-URLs/all-urls.csv), [`urls-by-domain.md`](08-URLs/urls-by-domain.md), [`remote-media-paths.csv`](08-URLs/remote-media-paths.csv), [`urls.md`](08-URLs/urls.md) |
| **`09-In-App-Content/`** | Educational copy found in `strings.xml`: 8 guide modules (49 Q&As), 15 info cards, 772 daily/phase messages, complete 3,112-row string table | [`in-app-content.md`](09-In-App-Content/in-app-content.md), [`module-guides.csv`](09-In-App-Content/module-guides.csv), [`info-cards.csv`](09-In-App-Content/info-cards.csv), [`daily-messages.csv`](09-In-App-Content/daily-messages.csv), [`app-strings.csv`](09-In-App-Content/app-strings.csv) |

---

## What's inside — numbers at a glance

| Section | Items | Details |
|---|---|---|
| **Articles** | 221 | 18 categories · 441 story cards · 1,139 reference citations · 58 popular · published 2024-03-01 → 2025-04-18 · titles/story cards translated into 8 languages, body paths in 9 |
| **Pregnancy** | 46 week cards + 53 to-dos + 7 yoga videos | 28,167 English words across weeks 1–46 · 348 week references · 7 translations per week card · yoga videos are remote only |
| **Wellbeing** | 45 categories / 2,775 affirmations | 55 languages (English + 54 translations) · 149,850 translated strings · 5 ambient soundscapes |
| **AI Coach** | 20 sessions | 5 companions · 1,108 messages · 453 choice points with 498 reply options · 7 translation languages |
| **Audio** | 18 files | 13 MP3 + 5 WAV · 9 min 21 s total · 43.2 MB |
| **Videos** | 12 | 5 bundled companion clips (5.1 s, 256×256, silent) + 7 remote yoga videos |
| **Images** | 116 local + 1,024 remote references | 6 backgrounds · 89 extracted illustrations (59 unique) · 21 branding images · 132 UI/ad-SDK icons excluded |
| **URLs** | 862 unique URLs + 3,020 remote paths | 1,487 citations across 181 domains · 28 URLs cited by both articles and pregnancy weeks |
| **In-App Content** | 8 modules · 15 cards · 772 messages · 3,112 strings | 174 period · 174 trying-to-conceive · 301 pregnancy baby messages · 123 postpartum |

### Wellbeing affirmations by category

General (366), Think Positive (150), Start Your Day (144), Ending of Day (150), and 41 more categories of 35–150 affirmations each. Every affirmation exists in all 55 languages with no gaps.

### Audio folders

| Folder | Files | What they are |
|---|---|---|
| `wellbeing-sounds/` | `wellbeing_rain.wav` (2:00), `wellbeing_fire.wav` (0:15), `wellbeing_waterfall.wav` (0:43), `wellbeing_wind.mp3` (1:37), `wellbeing_nature_birds.mp3` (1:00) | Ambient soundscapes for the Wellbeing player |
| `breathing/` | `inhale.mp3`, `exhale.mp3`, `breath_beep.wav` | Breath Training cues |
| `heartbeat/` | `heartbeat_slow.mp3`, `heartbeat_medium.mp3`, `heartbeat_fast.mp3`, `heartbeat_fast_plus.mp3` | “Baby’s Heartbeat” feature loops |
| `music/` | `onboarding_music.mp3` (1:32), `demo_music.mp3` (0:21) | Onboarding background music and a short demo track |
| `ui-sounds/` | `confetti_success_sound.mp3`, `habit_all_complete_sound.mp3`, `small_success.mp3`, `stump.wav` | Success / habit-completion sound effects |

---

## Important notes (read before using)

1. **Article bodies are not in this bundle.** The app keeps article metadata, story cards, references and remote paths locally, but the article text itself is remote Markdown (`storage/women_health/articles/.../en.md` plus 8 translations). Every article is still listed here with its title, category, section, story blurbs, reading time, dates, references and remote paths.
2. **Content images are remote too.** All article thumbnails/images, story-card images (883 references), pregnancy week images (138) and 3 AI Coach image messages live at `storage/women_health/...` paths that are not inside the bundle. They are inventoried in `07-Images/remote-content-images.csv` and `08-URLs/remote-media-paths.csv`. The 116 local images in `07-Images/` are the app’s own backgrounds, branding and artwork embedded in Lottie animations.
3. **Remote files were not fetched.** `res/values/strings.xml` names the Firebase bucket `femin-28607.appspot.com`, but the `storage/...` values are relative object paths, not download URLs. Two standard public URL patterns returned HTTP 404, so nothing was downloaded or guessed; paths are recorded exactly as the app stores them.
4. **Pregnancy week 26 has a gap in English.** `baby` and `usefulAdvice` are empty in the English fields, while translations of both sections exist in all 7 other languages (`pregnancy-weeks-all-languages.csv`). Everything else in weeks 1–46 is complete.
5. **Language counts.** Wellbeing affirmations and the mom to-do list each have **54 translation columns + English = 55 languages**. Pregnancy week cards and AI Coach sessions have **7 translations + English = 8 languages**. Articles have title/story translations into 8 languages and body paths in 9 (English + 8). Use `language-codes.csv` to map codes (`in` is the legacy code for Indonesian; `iw` is Hebrew; `tl` and `fil` are both present).
6. **Typos and quirks were kept verbatim.** Examples: the source category “Emational Wellness”, mom to-do items with typos (“DecserverIde”, “Recieve”, “bosy wash”, unclosed brackets), the info-card key `prenancy_yoga_desc`, and some pregnancy baby-message emoji that were already `�` in the extracted resource file. Only category/section labels were normalised (see next section).
7. **AI Coach quirks.** Three entries in Hazel sessions are remote image paths, not text (`storage/women_health/ai/6.1.jpg` in Hazel_3 #69 and Hazel_1 #80; `6.2.jpg` in Hazel_1 #81). Three links point to message IDs that do not exist (`Hazel_2` #78 → #100, `Hazel_2` #90 → #102, `Sienna_2` #98 → #180). Session order in each transcript follows the app’s flow (each message’s `next` / reply links), not numeric ID order.
8. **No medical advice was added or changed.** All descriptions and labels written for the library are neutral and derived from the app’s own names and strings. Where a purpose could not be confirmed from the bundle (e.g. `stump.wav`), the index says so.

---

## How the data was cleaned

- **Articles:** source category/section labels had casing and spelling inconsistencies spread over 35 articles. Only labels were normalised; the original values are preserved in `articles.json` as `category_source` / `section_source`:
  - `Emational Wellness` → `Emotional Wellness` (1 article)
  - `Know your Body` → `Know Your Body` (13)
  - `Strength your Health` → `Strength Your Health` (11)
  - `Everything About Pregnancy` → `Everything about Pregnancy` (2)
  - `Dietary And Weight Tracking` → `Dietary & Weight Tracking` (2)
  - `Discover your Menstrual Health` → `Discover Your Menstrual Health` (6)
- **Pregnancy weeks:** trimester labels were added for grouping (First 1–13, Second 14–27, Third 28–42, Post-term 43–46); the app itself has no trimester field on week cards. Source order and text are unchanged.
- **Yoga:** pose titles, purposes, sets, trimester focus and the five FAQs were joined from `res/values/strings.xml` onto `yoga_json.json`.
- **Images:** 89 embedded PNGs were decoded from 38 Lottie animation JSON files (18 of them contain images). Exact duplicates across animations are flagged in `images-index.csv` (`notes`).
- **Videos:** the first frame of each companion clip was exported as a JPG poster (`06-Videos/companions/posters/`).
- **CSV format:** UTF-8 with BOM; one header row; newlines preserved inside quoted cells (pregnancy text, messages). Dates are UTC `YYYY-MM-DD`; `reading_duration_sec` is seconds as stored in the app.
- **URLs:** 1,139 article citations and 348 pregnancy citations were merged into 862 unique URLs; source lists and per-type counts are columns in `all-urls.csv`.

---

## What was excluded (left in the original folder)

The source archive is a full Android resource dump (1,491 files); only content was brought across.

| Excluded | Count / examples | Why |
|---|---|---|
| Android app resources | 1,219 XML files (layouts, styles, colours, dimens, `public.xml`, navigation, etc.) and `AndroidManifest.xml` | App code/design plumbing, not content |
| UI and ad-SDK graphics | 132 of the 159 local PNG/WebP images (TikTok/Pangle `tt_*`, InMobi `ia_*`, Amazon `amt_*`, AppLovin/AdMob `ad_*`, tiny app icons) | Not content images |
| Fonts | 19 files (Nunito, Figtree, Courgette) | Design assets |
| Lottie animation JSON | 38 files | UI animations — their embedded artwork was extracted into `07-Images/illustrations/` |
| Ad / SDK files | `assets/` ad templates & SDK JS, `aboutlibraries.json`, `applovin_consent_flow_unified_cmp.json`, billing files, `.DS_Store` | Third-party code and metadata |

The complete English UI string table is still available as `09-In-App-Content/app-strings.csv` (3,112 rows, with a `group` column separating content, app and library/SDK strings).

---

## Quick verification checklist

- 221 articles · 18 categories · 441 story rows in `article-stories.csv` · 1,139 rows in `article-references.csv`
- 46 files in `02-Pregnancy/weeks/` · 46 rows in `pregnancy-weeks.csv` · 348 rows in `pregnancy-references.csv` · 53 rows in `mom-to-do-list.csv` · 7 rows in `yoga-videos.csv`
- 45 rows in `affirmation-categories.csv` · 2,775 rows in `affirmations-english.csv` and `affirmations-all-languages.csv` (58 columns)
- 20 files in `04-AI-Coach/sessions/` · 1,108 rows in `ai-coach-messages.csv`
- 18 audio files (5 + 3 + 4 + 2 + 4) · 5 companion videos + 5 posters · 116 rows in `images-index.csv` · 1,024 rows in `remote-content-images.csv`
- 862 rows in `all-urls.csv` · 3,020 rows in `remote-media-paths.csv` · 49 rows in `module-guides.csv` · 15 rows in `info-cards.csv` · 772 rows in `daily-messages.csv` · 3,112 rows in `app-strings.csv`
