# Femin AI Coach — Guided Chat Sessions

**20 guided sessions** by **5 AI companions** (Hazel, Lauren, Livia, Lumia, Sienna), containing **1,108 messages** and **498 reply options** across **453 choice points**. Source: `res/raw/ai_chat_json.json`.

Each session is a scripted chat: a companion sends messages (some with reply buttons), and each reply leads to the next message. Full English transcripts are in [`sessions/`](sessions/); all 7 translation languages are in `ai-coach-all-languages.json`.

## Sessions

| Session | Companion | Topic | Messages | Choice points | Transcript |
|---|---|---|---:|---:|---|
| `Hazel_1` | Hazel | Getting pregnant: step-by-step | 54 | 19 | [open](sessions/Hazel_1.md) |
| `Hazel_2` | Hazel | Pregnancy journey & egg quality tips | 100 | 36 | [open](sessions/Hazel_2.md) |
| `Hazel_3` | Hazel | Getting pregnant: fertility window | 50 | 19 | [open](sessions/Hazel_3.md) |
| `Hazel_4` | Hazel | Period symptoms & support | 46 | 19 | [open](sessions/Hazel_4.md) |
| `Lauren_1` | Lauren | Sex toys during pregnancy | 40 | 15 | [open](sessions/Lauren_1.md) |
| `Lauren_2` | Lauren | Pleasure & orgasm during periods | 37 | 15 | [open](sessions/Lauren_2.md) |
| `Lauren_3` | Lauren | Libido & sexual desire | 36 | 16 | [open](sessions/Lauren_3.md) |
| `Lauren_4` | Lauren | Pleasure & orgasm during pregnancy | 38 | 15 | [open](sessions/Lauren_4.md) |
| `Lauren_5` | Lauren | Sex toys during periods | 40 | 15 | [open](sessions/Lauren_5.md) |
| `Livia_1` | Livia | Cycle-synced nutrition | 42 | 20 | [open](sessions/Livia_1.md) |
| `Livia_2` | Livia | Healthy eating & hormonal balance | 62 | 28 | [open](sessions/Livia_2.md) |
| `Livia_3` | Livia | Hydration | 43 | 19 | [open](sessions/Livia_3.md) |
| `Livia_4` | Livia | Pregnancy nutrition | 54 | 24 | [open](sessions/Livia_4.md) |
| `Lumia_1` | Lumia | Relationships & emotional connection | 52 | 22 | [open](sessions/Lumia_1.md) |
| `Lumia_2` | Lumia | Healthy conflict resolution | 47 | 20 | [open](sessions/Lumia_2.md) |
| `Lumia_3` | Lumia | Period wellbeing & affirmations | 83 | 34 | [open](sessions/Lumia_3.md) |
| `Lumia_4` | Lumia | Pregnancy emotional journey | 45 | 25 | [open](sessions/Lumia_4.md) |
| `Sienna_1` | Sienna | Skin care | 112 | 42 | [open](sessions/Sienna_1.md) |
| `Sienna_2` | Sienna | Hair care | 70 | 23 | [open](sessions/Sienna_2.md) |
| `Sienna_3` | Sienna | Natural home care: face, hair, hands & feet | 57 | 27 | [open](sessions/Sienna_3.md) |

## Source notes

- Three entries in Hazel sessions are not text but remote image paths (`storage/women_health/ai/6.1.jpg` in Hazel_3 #69 and Hazel_1 #80, `6.2.jpg` in Hazel_1 #81). They are shown as image messages and have no translations.
- Three answer/next links point to message IDs that do not exist in the bundle (`Hazel_2` #78 → #100, `Hazel_2` #90 → #102, `Sienna_2` #98 → #180).
- `Lauren_1`/`Lauren_5` (sex toys) and `Lauren_2`/`Lauren_4` (pleasure & orgasm) are related variants: one set focuses on pregnancy and the other on periods.
- The `vid_<companion>.mp4` clips for these five companions are in `06-Videos/companions/`.
