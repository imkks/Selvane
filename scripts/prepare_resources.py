#!/usr/bin/env python3
"""
Selvane English Resource Builder & Cloudflare R2 Packager.

Reads an unpacked Femin resources directory (containing res/raw and res/drawable)
and produces:
  1. Lean, cleaned, English-only bundled assets directly inside the Android app:
       - app/src/main/assets/content/affirmations_en.json
       - app/src/main/assets/content/stories_en.json
       - app/src/main/assets/content/mom_todos_en.json
       - app/src/main/assets/content/week_references_en.json
       - app/src/main/res/raw/sfx_*.ogg  (8 short Ogg Vorbis UI/breath/heartbeat SFX)
  2. Complete, SHA-256-verified Cloudflare R2 publish bundle:
       - cloudflare-r2/dist/v1/manifest.json
       - cloudflare-r2/dist/v1/audio/*.ogg        (7 ambient & calm music soundscapes)
       - cloudflare-r2/dist/v1/content/*.json     (7 English content packs for OTA updates)
       - cloudflare-r2/dist/v1/animations/*.json  (9 clean wellbeing/celebration Lotties)
       - cloudflare-r2/dist/v1/avatars/*.mp4      (5 persona avatar loops)
       - cloudflare-r2/dist/v1/backgrounds/*.webp (6 mode backgrounds)

Audio is encoded with Ogg Vorbis (libvorbis) for 100% native MediaPlayer/SoundPool
compatibility down to minSdk 26 (Android 8.0) and gapless looping.
"""

from __future__ import annotations

import argparse
import gzip
import hashlib
import json
import os
import re
import shutil
import subprocess
import sys
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parent.parent
APP_ASSETS_DIR = REPO_ROOT / "app/src/main/assets/content"
APP_RAW_DIR = REPO_ROOT / "app/src/main/res/raw"
R2_DIST_DIR = REPO_ROOT / "cloudflare-r2/dist"
R2_V1_DIR = R2_DIST_DIR / "v1"

# Short UI/breath/heartbeat SFX bundled directly inside the APK (~250 KB total).
BUNDLED_SFX = [
    ("inhale.mp3", "sfx_inhale.ogg"),
    ("exhale.mp3", "sfx_exhale.ogg"),
    ("breath_beep.wav", "sfx_breath_beep.ogg"),
    ("heartbeat_slow.mp3", "sfx_heartbeat_slow.ogg"),
    ("heartbeat_medium.mp3", "sfx_heartbeat_medium.ogg"),
    ("heartbeat_fast.mp3", "sfx_heartbeat_fast.ogg"),
    ("habit_all_complete_sound.mp3", "sfx_habit_complete.ogg"),
    ("small_success.mp3", "sfx_small_success.ogg"),
]

# Full-length ambient soundscapes & calm music hosted on Cloudflare R2 (user opt-in download).
R2_SOUNDSCAPES = [
    {
        "id": "rain",
        "source": "wellbeing_rain.wav",
        "dest": "wellbeing_rain.ogg",
        "title": "Gentle Rain",
        "subtitle": "Steady rain on a quiet roof",
        "category": "Nature",
        "loop": True,
    },
    {
        "id": "waterfall",
        "source": "wellbeing_waterfall.wav",
        "dest": "wellbeing_waterfall.ogg",
        "title": "Waterfall",
        "subtitle": "Soft rushing water to drown out noise",
        "category": "Nature",
        "loop": True,
    },
    {
        "id": "fire",
        "source": "wellbeing_fire.wav",
        "dest": "wellbeing_fire.ogg",
        "title": "Warm Hearth",
        "subtitle": "Crackling embers for slow evenings",
        "category": "Cozy",
        "loop": True,
    },
    {
        "id": "wind",
        "source": "wellbeing_wind.mp3",
        "dest": "wellbeing_wind.ogg",
        "title": "Night Wind",
        "subtitle": "Low evening breeze through leaves",
        "category": "Nature",
        "loop": True,
    },
    {
        "id": "birds",
        "source": "wellbeing_nature_birds.mp3",
        "dest": "wellbeing_nature_birds.ogg",
        "title": "Morning Garden",
        "subtitle": "Gentle birdsong at dawn",
        "category": "Nature",
        "loop": True,
    },
    {
        "id": "calm_horizon",
        "source": "onboarding_music.mp3",
        "dest": "onboarding_music.ogg",
        "title": "Calm Horizon",
        "subtitle": "Slow ambient melody for winding down",
        "category": "Music",
        "loop": True,
    },
    {
        "id": "evening_drift",
        "source": "demo_music.mp3",
        "dest": "demo_music.ogg",
        "title": "Evening Drift",
        "subtitle": "Soft instrumental rest loop",
        "category": "Music",
        "loop": True,
    },
]

# Non-paywall celebration & wellbeing Lottie animations staged for Cloudflare R2.
R2_ANIMATIONS = [
    "habits_checked.json",
    "baby_born.json",
    "confetti_animation.json",
    "congrats_confetti.json",
    "breath_success_face.json",
    "breath_success_lotus.json",
    "heart_beat_animation.json",
    "bump_heart_beat.json",
    "helpful_tips.json",
]

R2_AVATARS = [
    "vid_sienna.mp4",
    "vid_lauren.mp4",
    "vid_lumia.mp4",
    "vid_hazel.mp4",
    "vid_livia.mp4",
]

R2_BACKGROUNDS = [
    "bg_period1.webp",
    "bg_period2.webp",
    "bg_period3.webp",
    "bg_get_pregnant1.webp",
    "bg_get_pregnant2.webp",
    "bg_get_pregnant3.webp",
]

TODO_CATEGORY_MAP = {
    "FirstTrimester": "First trimester",
    "SecondTrimester": "Second trimester",
    "ThirdTrimester": "Third trimester",
    "HospitalBag": "Hospital bag",
    "BringingBabyHome": "Bringing baby home",
}

TODO_FIXES = [
    ("DecserverIde ", "Decide "),
    ("(serverId,", "(ID,"),
    ("gowni socks", "gown, socks"),
    ("bosy wash", "body wash"),
    ("Recieve ", "Receive "),
    ("laptop..", "laptop)"),
    ("high caffeine intake", "high caffeine intake)"),
    ("HCG blood test", "HCG blood test)"),
]

CATEGORY_NORMALIZE = {
    "Emational Wellness": "Emotional Wellness",
    "Sexlife": "Intimacy & Relationships",
    "Vagina Health": "Body & Intimate Health",
    "Dietary And Weight Tracking": "Nutrition & Balance",
    "Dietary & Weight Tracking": "Nutrition & Balance",
}

# Prioritized affirmation category order so Selvane surfaces cycle/pregnancy/calm first.
PRIORITY_AFFIRMATION_IDS = [
    "find_calm",
    "self_care",
    "enjoy_your_pregnancy",
    "manifest_fertility",
    "navigate_postpartum",
    "reclaim_inner_peace",
    "focus_on_your_health",
    "loving_kindness_meditation",
    "start_healing_journey",
    "handle_panic_attacks",
    "stop_overthinking",
    "overcome_hard_times",
    "life_with_chronic_pain",
    "grow_as_a_couple",
    "general",
]


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(65536), b""):
            h.update(chunk)
    return h.hexdigest()


def probe_duration_sec(path: Path) -> float:
    out = subprocess.check_output(
        [
            "ffprobe",
            "-v",
            "error",
            "-show_entries",
            "format=duration",
            "-of",
            "default=noprint_wrappers=1:nokey=1",
            str(path),
        ],
        text=True,
    ).strip()
    return round(float(out), 1) if out else 0.0


def transcode_ogg(src: Path, dst: Path, quality: str = "3", mono: bool = False) -> None:
    dst.parent.mkdir(parents=True, exist_ok=True)
    cmd = [
        "ffmpeg",
        "-y",
        "-v",
        "error",
        "-i",
        str(src),
        "-vn",
        "-c:a",
        "libvorbis",
        "-q:a",
        quality,
    ]
    if mono:
        cmd += ["-ac", "1"]
    cmd.append(str(dst))
    subprocess.run(cmd, check=True)


def write_json(path: Path, data: object) -> tuple[int, int]:
    path.parent.mkdir(parents=True, exist_ok=True)
    raw = json.dumps(data, ensure_ascii=False, separators=(",", ":")).encode("utf-8")
    path.write_bytes(raw)
    gz = gzip.compress(raw, compresslevel=9)
    return len(raw), len(gz)


def strip_lang_maps(obj: object) -> object:
    if isinstance(obj, dict):
        return {k: strip_lang_maps(v) for k, v in obj.items() if not k.endswith("_map")}
    if isinstance(obj, list):
        return [strip_lang_maps(x) for x in obj]
    return obj


def clean_todo_text(text: str) -> str:
    s = text.strip()
    for old, new in TODO_FIXES:
        if old in s and not (new.endswith(")") and s.endswith(")")):
            s = s.replace(old, new)
    # Fix any double closing parens from replacement
    s = s.replace("))", ")")
    # Fix missing closing paren if one '(' and zero ')'
    if s.count("(") == 1 and s.count(")") == 0:
        s += ")"
    # Remove trailing stray period only if short label without sentence punctuation
    return re.sub(r"\s+", " ", s).strip()


def build_affirmations(raw_dir: Path) -> list[dict]:
    src = json.loads((raw_dir / "wellbeing_affirmations_json.json").read_text("utf-8"))
    seen_ids = set()
    cleaned_cats = []
    for cat in src:
        cid = str(cat.get("id", "")).strip()
        if not cid or cid.endswith(".1") or cid in seen_ids:
            continue
        seen_ids.add(cid)
        title = str(cat.get("category", "")).strip()
        seen_texts = set()
        items = []
        for idx, item in enumerate(cat.get("affirmations") or []):
            text = re.sub(r"\s+", " ", str(item.get("text", "")).strip())
            if not text or text.lower() in seen_texts:
                continue
            seen_texts.add(text.lower())
            items.append({"id": str(item.get("id") or f"{cid}_{idx}"), "text": text})
        if items:
            cleaned_cats.append({"id": cid, "category": title, "items": items})

    priority_rank = {cid: i for i, cid in enumerate(PRIORITY_AFFIRMATION_IDS)}
    cleaned_cats.sort(key=lambda c: (priority_rank.get(c["id"], 999), c["category"]))
    return cleaned_cats


def build_mom_todos(raw_dir: Path) -> list[dict]:
    src = json.loads((raw_dir / "momtodolist_json.json").read_text("utf-8"))
    out = []
    seen = set()
    for idx, item in enumerate(src):
        cat_raw = str(item.get("category", "")).strip()
        cat = TODO_CATEGORY_MAP.get(cat_raw, cat_raw or "Mine")
        title = clean_todo_text(str(item.get("todo", "")))
        if not title or title.lower() in seen:
            continue
        seen.add(title.lower())
        out.append({"id": f"todo_{item.get('serverId', idx + 1)}", "category": cat, "title": title})
    return out


def build_stories(raw_dir: Path) -> list[dict]:
    src = json.loads((raw_dir / "articles_json.json").read_text("utf-8"))
    out = []
    seen_ids = set()
    for art in src:
        aid = str(art.get("id", "")).strip()
        if not aid or aid in seen_ids:
            continue
        seen_ids.add(aid)
        title = re.sub(r"\s+", " ", str(art.get("title", "")).strip())
        cat_raw = str(art.get("category", "Wellbeing")).strip()
        category = CATEGORY_NORMALIZE.get(cat_raw, cat_raw)

        modes = []
        if art.get("canSeeNotPregnant"):
            modes.append("period")
        if art.get("canSeeWantPregnant"):
            modes.append("ttc")
        if art.get("canSeePregnant"):
            modes.append("pregnancy")
        if not modes:
            modes = ["period", "ttc", "pregnancy"]

        slides = []
        for s in art.get("stories") or []:
            st = re.sub(r"\s+", " ", str(s.get("title", "")).strip())
            tx = re.sub(r"\s+", " ", str(s.get("text", "")).strip())
            if st or tx:
                slides.append({"title": st or title, "text": tx})

        refs = []
        for r in art.get("references") or []:
            rt = re.sub(r"\s+", " ", str(r.get("title", "")).strip())
            ru = str(r.get("url", "")).strip()
            if rt:
                refs.append({"title": rt, "url": ru})

        if not title or not slides:
            continue

        dur_sec = int(art.get("reading_duration") or 120)
        minutes = max(1, round(dur_sec / 60))
        out.append(
            {
                "id": f"st_{aid}",
                "title": title,
                "category": category,
                "modes": modes,
                "minutes": minutes,
                "popular": bool(art.get("isPopular")),
                "slides": slides,
                "references": refs[:6],
            }
        )
    # Popular items first, then stable title order
    out.sort(key=lambda x: (0 if x["popular"] else 1, x["category"], x["title"]))
    return out


def build_week_references(raw_dir: Path) -> dict[str, list[dict]]:
    src = json.loads((raw_dir / "pregnancy_cards_json.json").read_text("utf-8"))
    out: dict[str, list[dict]] = {}
    for card in src:
        week = str(card.get("week", "")).strip()
        if not week.isdigit():
            continue
        refs = []
        for r in card.get("references") or []:
            rt = re.sub(r"\s+", " ", str(r.get("title", "")).strip())
            ru = str(r.get("url", "")).strip()
            if rt:
                refs.append({"title": rt, "url": ru})
        if refs:
            out[week] = refs
    return out


def main() -> None:
    parser = argparse.ArgumentParser(description="Build Selvane English bundled assets + Cloudflare R2 bundle.")
    parser.add_argument("--source", required=True, help="Path to extracted Femin resources root (containing res/)")
    args = parser.parse_args()

    source_root = Path(args.source).resolve()
    raw_dir = source_root / "res/raw"
    draw_dir = source_root / "res/drawable"
    if not raw_dir.is_dir():
        sys.exit(f"ERROR: {raw_dir} not found")

    APP_ASSETS_DIR.mkdir(parents=True, exist_ok=True)
    APP_RAW_DIR.mkdir(parents=True, exist_ok=True)
    if R2_V1_DIR.exists():
        shutil.rmtree(R2_V1_DIR)
    R2_V1_DIR.mkdir(parents=True, exist_ok=True)

    print("=== 1. Building cleaned English JSON packs ===")
    affirmations = build_affirmations(raw_dir)
    aff_total = sum(len(c["items"]) for c in affirmations)
    mom_todos = build_mom_todos(raw_dir)
    stories = build_stories(raw_dir)
    slide_total = sum(len(s["slides"]) for s in stories)
    week_refs = build_week_references(raw_dir)

    # Extra EN-only packs for Cloudflare R2 OTA catalog
    pregnancy_cards_en = strip_lang_maps(json.loads((raw_dir / "pregnancy_cards_json.json").read_text("utf-8")))
    ai_chat_en = strip_lang_maps(json.loads((raw_dir / "ai_chat_json.json").read_text("utf-8")))
    yoga_en = json.loads((raw_dir / "yoga_json.json").read_text("utf-8"))

    bundled_json_specs = [
        ("affirmations_en.json", affirmations, f"{len(affirmations)} categories, {aff_total} affirmations"),
        ("stories_en.json", stories, f"{len(stories)} topics, {slide_total} story cards"),
        ("mom_todos_en.json", mom_todos, f"{len(mom_todos)} checklist items"),
        ("week_references_en.json", week_refs, f"{len(week_refs)} weeks, {sum(len(v) for v in week_refs.values())} refs"),
    ]

    r2_content_manifest = []
    for fname, payload, desc in bundled_json_specs:
        raw_sz, gz_sz = write_json(APP_ASSETS_DIR / fname, payload)
        r2_path = R2_V1_DIR / "content" / fname
        write_json(r2_path, payload)
        r2_content_manifest.append(
            {
                "id": fname.replace("_en.json", ""),
                "path": f"v1/content/{fname}",
                "bytes": raw_sz,
                "sha256": sha256_file(r2_path),
                "description": desc,
                "bundledInApk": True,
            }
        )
        print(f"  [APK + R2] {fname:26s} {raw_sz/1024:6.1f} KB (gz {gz_sz/1024:5.1f} KB) — {desc}")

    r2_only_json_specs = [
        ("pregnancy_cards_en.json", pregnancy_cards_en, "46 markdown pregnancy week cards (EN)"),
        ("ai_chat_en.json", ai_chat_en, f"{len(ai_chat_en)} guided branching Q&A trees (EN)"),
        ("yoga_en.json", yoga_en, f"{len(yoga_en)} trimester yoga metadata entries"),
    ]
    for fname, payload, desc in r2_only_json_specs:
        r2_path = R2_V1_DIR / "content" / fname
        raw_sz, gz_sz = write_json(r2_path, payload)
        r2_content_manifest.append(
            {
                "id": fname.replace("_en.json", ""),
                "path": f"v1/content/{fname}",
                "bytes": raw_sz,
                "sha256": sha256_file(r2_path),
                "description": desc,
                "bundledInApk": False,
            }
        )
        print(f"  [R2 only ] {fname:26s} {raw_sz/1024:6.1f} KB (gz {gz_sz/1024:5.1f} KB) — {desc}")

    print("\n=== 2. Transcoding short bundled SFX to Ogg Vorbis (app/src/main/res/raw) ===")
    sfx_total = 0
    for src_name, dst_name in BUNDLED_SFX:
        src = raw_dir / src_name
        dst = APP_RAW_DIR / dst_name
        transcode_ogg(src, dst, quality="2", mono=True)
        sz = dst.stat().st_size
        sfx_total += sz
        print(f"  [APK raw ] {dst_name:28s} {sz/1024:6.1f} KB (from {src.stat().st_size/1024:6.1f} KB {src_name})")
    print(f"  Total bundled SFX: {sfx_total/1024:.1f} KB")

    print("\n=== 3. Transcoding Cloudflare R2 ambient soundscapes (Ogg Vorbis q3) ===")
    r2_audio_manifest = []
    audio_total = 0
    for item in R2_SOUNDSCAPES:
        src = raw_dir / item["source"]
        dst = R2_V1_DIR / "audio" / item["dest"]
        transcode_ogg(src, dst, quality="3", mono=False)
        sz = dst.stat().st_size
        dur = probe_duration_sec(dst)
        audio_total += sz
        r2_audio_manifest.append(
            {
                "id": item["id"],
                "title": item["title"],
                "subtitle": item["subtitle"],
                "category": item["category"],
                "loop": item["loop"],
                "durationSec": dur,
                "path": f"v1/audio/{item['dest']}",
                "bytes": sz,
                "sha256": sha256_file(dst),
            }
        )
        print(
            f"  [R2 audio] {item['dest']:28s} {sz/1024/1024:5.2f} MB ({dur:5.1f}s) "
            f"← {src.stat().st_size/1024/1024:5.2f} MB {item['source']}"
        )
    print(f"  Total R2 soundscapes: {audio_total/1024/1024:.2f} MB")

    print("\n=== 4. Staging optional R2 animations, avatars & backgrounds ===")
    r2_anim_manifest = []
    for fn in R2_ANIMATIONS:
        src = raw_dir / fn
        if src.is_file():
            dst = R2_V1_DIR / "animations" / fn
            dst.parent.mkdir(parents=True, exist_ok=True)
            shutil.copy2(src, dst)
            r2_anim_manifest.append(
                {
                    "id": fn.replace(".json", ""),
                    "path": f"v1/animations/{fn}",
                    "bytes": dst.stat().st_size,
                    "sha256": sha256_file(dst),
                }
            )

    r2_avatar_manifest = []
    for fn in R2_AVATARS:
        src = raw_dir / fn
        if src.is_file():
            dst = R2_V1_DIR / "avatars" / fn
            dst.parent.mkdir(parents=True, exist_ok=True)
            shutil.copy2(src, dst)
            r2_avatar_manifest.append(
                {
                    "id": fn.replace("vid_", "").replace(".mp4", ""),
                    "path": f"v1/avatars/{fn}",
                    "bytes": dst.stat().st_size,
                    "sha256": sha256_file(dst),
                }
            )

    r2_bg_manifest = []
    for fn in R2_BACKGROUNDS:
        src = draw_dir / fn
        if src.is_file():
            dst = R2_V1_DIR / "backgrounds" / fn
            dst.parent.mkdir(parents=True, exist_ok=True)
            shutil.copy2(src, dst)
            r2_bg_manifest.append(
                {
                    "id": fn.replace(".webp", ""),
                    "path": f"v1/backgrounds/{fn}",
                    "bytes": dst.stat().st_size,
                    "sha256": sha256_file(dst),
                }
            )

    manifest = {
        "schemaVersion": 1,
        "locale": "en",
        "generatedBy": "scripts/prepare_resources.py",
        "soundscapes": r2_audio_manifest,
        "contentPacks": r2_content_manifest,
        "animations": r2_anim_manifest,
        "avatars": r2_avatar_manifest,
        "backgrounds": r2_bg_manifest,
    }
    manifest_path = R2_V1_DIR / "manifest.json"
    manifest_path.write_text(json.dumps(manifest, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")

    total_r2 = sum(p.stat().st_size for p in R2_V1_DIR.rglob("*") if p.is_file())
    print(f"\n=== DONE ===")
    print(f"Manifest written: {manifest_path}")
    print(f"Total Cloudflare R2 bundle size: {total_r2/1024/1024:.2f} MB across {sum(1 for p in R2_V1_DIR.rglob('*') if p.is_file())} files")


if __name__ == "__main__":
    main()
