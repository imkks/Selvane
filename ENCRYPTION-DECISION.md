# At-rest encryption decision (Wave F)

Status: **implemented for sensitive preferences; Room database deferred with
a plan.** Written 27 Dec 2026 alongside `data/AtRest.kt`.

## 1. What exists today

- Room database `cycle-offline.db`, schema **v2**, 14 tables, plaintext
  SQLite in app-private storage. Migration 1→2 exists; there is
  deliberately **no destructive fallback** — a schema bump without a
  migration fails loudly rather than wiping a health record.
- SharedPreferences files (`settings`, `reminder_plan`,
  `selvane_pregnancy`, `vault`, …), plaintext XML in app-private storage.
- PIN: salted PBKDF2 hash in DataStore (`selvane_pin`). The PIN is a UI
  gate, not an encryption key.
- Backup export: AES-256-GCM + PBKDF2 (210k) over a *logical* codec
  (`SELVANE-DATA-2` payload). It is not a copy of the database file, so
  at-rest changes do not affect backup compatibility in either direction.
- `allowBackup="false"` in the manifest; no cloud backup, no account.
- SQLCipher 4.6.1 is in the version catalog (`sqlcipher-android`) but is
  **not** a dependency of the app module and is not used anywhere.

Threat model, honestly: app-private storage already stops other apps on a
non-rooted phone. At-rest encryption adds protection against a pulled
device image / forensic extraction / a rooted or unlocked-and-seized phone
where the attacker can read files but not use the app. It does **not**
protect against someone holding the unlocked phone and opening Selvane
(the PIN/biometric gate is the layer for that), and in-app copy must never
claim otherwise.

## 2. What Wave F implemented (preferences)

`data/AtRest.kt`, platform APIs only, **no new dependency**:

- Random AES-256 key generated inside the Android Keystore
  (`selvane_at_rest_v1`, hardware-backed where available, non-exportable).
- AES/GCM/NoPadding, fresh 12-byte IV per value, envelope
  `enc1:<base64 iv>:<base64 ciphertext+tag>`. Same shape as the deprecated
  Jetpack Security `EncryptedSharedPreferences`, without that library.
- Key is **not** bound to biometric/PIN authentication: reminders must
  read hints while the phone is locked, and auth-bound keys are
  invalidated by lock-screen changes, which would silently orphan data.
- First adopter: personalization answers
  (`selvane_personalization` prefs, via `PersonalizationStore`). The same
  helper can adopt PIN-adjacent flags later without format changes.
- Migration: `AtRest.migratePlaintextValues(prefs, keys)` upgrades legacy
  plaintext (or `plain:` fallback) values in place; no-op when already
  encrypted or when the Keystore is unavailable. Safe on every launch.
- Fallback: if the Keystore cannot produce a key at write time, the value
  is stored with a visible `plain:` prefix rather than lost, and migrated
  on a later launch. Availability beats bricking; the prefix keeps the
  fallback honest and greppable instead of silent.
- Failure semantics mirror `PinStore`: corrupt/tampered/key-invalidated
  values decrypt to null and are treated as absent. Nothing here can
  crash cold start or lock her out of her record.
- Pure crypto core (`AtRestCrypto`, key passed in) is JVM-unit-tested
  (round-trip, tamper, wrong key). The Keystore wrapper itself is
  instrumented/device-only — AndroidKeyStore does not exist on the JVM or
  under Robolectric — and needs a device check before release claims.

## 3. Why Room/SQLCipher was NOT forced in this wave

Encrypting the database is the bigger prize (the health record itself),
but doing it safely is a migration project, not a dependency flip:

1. **New native dependency.** SQLCipher ships native `.so` per ABI
   (~several MB), needs `SupportFactory` wiring in `AppDatabase.get()`,
   and changes the APK/CI surface (the push cannot carry binaries; CI
   resolves from Maven, which is fine, but size and 16 KB page-size
   alignment on newer Android must be verified on device).
2. **Plaintext→encrypted migration is one-way and destructive if wrong.**
   Existing installs hold a v2 plaintext DB. The standard path
   (`sqlcipher_export` into a new encrypted DB, verify row counts, swap
   files, keep the plaintext as a timed fallback) must survive process
   death mid-migration, low storage, and OEM SQLite quirks. A bug here
   loses the exact record the feature exists to protect. This needs its
   own wave with device testing on a real v2 install, not a parallel
   stream that cannot build.
3. **Passphrase management is a product decision.** Options:
   (a) random passphrase wrapped by a Keystore key (transparent, no UX
   change, protects file extraction only);
   (b) passphrase derived from her PIN (real lock, but forgotten PIN =
   unrecoverable record, reminders/widgets can't read while locked, and
   PIN change becomes a re-key operation).
   Selvane's settled posture — never brick her out of her own record
   (see PinStore fail-open rationale) — points to (a), but that is
   Keshav's call, and it caps what marketing may claim.
4. **Schema/version interplay.** Room schema v2 + SQLCipher must compose
   with future migrations (postpartum/baby tables are coming). Doing
   encryption and a schema bump in the same release multiplies risk;
   sequence them separately.
5. **Backup is unaffected** (logical codec), so there is no compatibility
   deadline forcing this now. Old backups restore into an encrypted DB
   exactly as they restore into a plaintext one.

## 4. Migration plan when the Room wave is scheduled

1. Decide passphrase model (recommendation: (a) Keystore-wrapped random
   passphrase, stored via `AtRest`; PIN stays a UI gate).
2. Add `sqlcipher-android` dependency; load native libs; open Room with
   `SupportFactory`. Fresh installs create an encrypted DB directly.
3. Existing plaintext DB: on first launch, export to encrypted copy in a
   temp file, verify (integrity check + per-table row counts vs source),
   atomically rename, keep plaintext renamed as `*.pre-encryption.bak`
   for one release, delete it on the next successful launch. Any failure
   leaves the plaintext DB untouched and retries next launch; the app
   must open either way.
4. No schema version change for the encryption step itself. Ship it alone.
5. Device-verify: upgrade from a real v2 install with data, cold start,
   reminders firing while locked, backup export/restore round-trip,
   delete-everything, APK size, and a pulled `cycle-offline.db` that is
   unreadable without the key.
6. Only then update privacy copy — claims follow implementation, line
   for line (audit Wave F exit criterion).

## 5. Integrator checklist for what Wave F already shipped

- Add `selvane_personalization` to the prefs list cleared by
  `Repository.wipeAllData` (Data.kt) so delete-everything erases answers.
  The Keystore key may remain; with no ciphertext it protects nothing.
- Call `PersonalizationStore.migrateIfNeeded(context)` once at startup
  (cheap no-op after migration) alongside existing prefs reads.
- Personalization answers are **not** in the backup codec. Adding them is
  a payload-v3 decision; until then a restore simply re-asks the
  questions, and old backups stay byte-compatible.
- Privacy centre copy may now say answers are encrypted on this phone.
  It may **not** yet say the whole record/database is encrypted — that
  waits for §4.
