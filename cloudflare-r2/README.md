# Selvane Cloudflare R2 Asset Bundle

This directory stages the optional, heavy/updatable English asset packs for **Selvane** (ambient soundscapes, OTA English content packs, celebration animations, persona avatar loops, and backgrounds) so they can be served globally from **Cloudflare R2** with \$0 egress.

## Layout (`dist/v1/`)
- `v1/manifest.json` — SHA-256-verified catalog (`Cache-Control: public, max-age=300`)
- `v1/audio/*.ogg` — 7 Ogg Vorbis soundscapes (transcoded from 40 MB raw WAV/MP3)
- `v1/content/*.json` — 7 English-only content packs (`affirmations`, `stories`, `mom_todos`, `week_references`, `pregnancy_cards`, `ai_chat`, `yoga`)
- `v1/animations/*.json` — 9 non-paywall celebration & wellbeing Lottie animations
- `v1/avatars/*.mp4` — 5 short persona avatar loops
- `v1/backgrounds/*.webp` — 6 mode backgrounds

## Live Bucket
- **Bucket:** `selvane-media`
- **Public URL:** `https://pub-066ab315802745a4878ae35640ec96ae.r2.dev`
- **Manifest:** `https://pub-066ab315802745a4878ae35640ec96ae.r2.dev/v1/manifest.json`

## Publishing updates to Cloudflare R2
1. Re-stage updated assets if needed:
   ```bash
   python3 scripts/prepare_resources.py --source <extracted_dir>
   ```
2. Upload the staged bundle:
   ```bash
   ./cloudflare-r2/publish.sh selvane-media
   ```
3. `gradle.properties` already defaults `cdnBaseUrl` to the live `r2.dev` URL; override with a custom domain anytime via:
   ```bash
   gradle :app:assembleRelease -PcdnBaseUrl=https://cdn.selvane.app
   ```
