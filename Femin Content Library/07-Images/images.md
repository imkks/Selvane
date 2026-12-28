# Image Library

**116 local images** copied or extracted into this folder, plus an inventory of **1,024 remote content image references** (1,023 unique paths) whose files are not inside the app bundle.

| Collection | Files | Where | Source |
|---|---:|---|---|
| Period & Get Pregnant backgrounds | 6 | `app-backgrounds/` | `res/drawable/bg_*.webp` |
| Illustrations extracted from Lottie animations | 89 (59 unique) | `illustrations/<animation>/` | `res/raw/*.json` (embedded PNG data URIs) |
| Branding: launcher icons + notification icon | 21 | `branding/` | `res/mipmap-*/`, `res/drawable/notificon_femin.png` |

## What is not here

- **132 local images** in the app bundle are UI chrome, ad-SDK graphics (TikTok/Pangle `tt_*`, InMobi `ia_*`, Amazon `amt_*`, AppLovin/AdMob `ad_*`, `applovin_*` etc.) and tiny app icons; they are not content images and were left out.
- **Content images are remote.** Every article thumbnail, article image, story-card image, pregnancy week image and AI Coach image message is referenced by a `storage/women_health/...` path. No image files for those paths exist in the bundle. `remote-content-images.csv` lists each reference with its owner.
- See `remote-content-images.csv` for the full inventory and `images-index.csv` for every extracted/copied file.

## Illustrations by animation

| Animation | Context (inferred from name) | Files |
|---|---|---:|
| `breath_success_face` | Breathing exercise — success screen (face artwork) | 1 |
| `breath_success_lotus` | Breathing exercise — success screen (lotus artwork) | 3 |
| `bump_heart_beat` | Bump / baby heartbeat animation artwork | 1 |
| `habit_onb1_anim` | Habit onboarding animation 1 artwork | 5 |
| `habit_onb3_anim` | Habit onboarding animation 3 artwork | 5 |
| `habits_checked` | Habits completed animation artwork | 2 |
| `helpful_tips` | Helpful tips animation artwork | 4 |
| `onb2_generate2` | Onboarding 2 — plan generation artwork | 1 |
| `onb2_start` | Onboarding 2 — start screen artwork | 8 |
| `onb3_generate1` | Onboarding 3 — generation artwork | 3 |
| `onb3_start` | Onboarding 3 — start screen artwork | 8 |
| `pro_banner_get_pregnant` | Pro paywall banner — Get Pregnant artwork | 10 |
| `pro_banner_period` | Pro paywall banner — Period artwork | 10 |
| `pro_banner_track_pregnancy` | Pro paywall banner — Track Pregnancy artwork | 11 |
| `pro_get_pregnant` | Pro feature artwork — Get Pregnant | 6 |
| `pro_period` | Pro feature artwork — Period | 3 |
| `pro_pregnancy_track` | Pro feature artwork — Pregnancy tracking | 6 |
| `splash_1_lottie` | Splash screen artwork | 2 |
