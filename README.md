# Daily Punch

A single-user, fully offline multi-habit punch-in app for Android 14/15.

- Kotlin + Jetpack Compose + Material 3
- Target / compile SDK 35, min SDK 26
- Room-backed multi-task punch history with per-task colors and order
- Optional Google Drive / SAF document sync with an ultra-compact CSV
- True-black edge-to-edge UI optimized for tall OLED phones
- No login, onboarding, settings, analytics, network access, or bottom navigation

## Build

Requirements: JDK 17 and Android SDK Platform 35.

```powershell
.\gradlew.bat assembleDebug
```

The installable APK is written to:

```text
app/build/outputs/apk/debug/app-debug.apk
```

Install it with:

```powershell
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

A local convenience copy may also sit at the repository root as `DailyPunch-debug.apk`.
It is ignored by Git and is never committed.

## Behavior

- Each task owns an independent start date, punch history, active streak and accent
  color. The home screen shows only the selected task, its name above the button and its
  streak at the top right.
- A punch is keyed by task and the device's local calendar date (`LocalDate`), so only
  one entry can exist per task per day.
- The exact punch time is stored as epoch milliseconds and rendered with a tabular
  monospace clock (`hh:mm a`).
- A task's start date is the day it was created. Missed days are derived per task from
  that date and its punch set; they have no mutable record. Deleting a task is the only
  way to erase its history, and that is explicit and confirmed.
- The active streak ends today if today is punched, otherwise it ends yesterday. A
  missing yesterday therefore reduces that task's active streak to zero.
- The date is re-evaluated on every `ON_RESUME` and via a coroutine scheduled for the
  next local midnight, so a continuously open app rolls over correctly.
- Room is the only persistence layer. The manifest declares no network permissions.
- Database v1 (single implicit history) migrates automatically into a default `DAILY`
  task with the Safety Orange accent, preserving every existing punch and its date.

## Tasks

`MENU → TASKS` opens the management screen:

- The full-width `+ NEW TASK` bar is pinned directly below the top bar.
- Creation asks for an uppercase monospace name and one of ten OLED-safe accent colors.
- Rows show the accent dot, name, total punched days (not the streak), `▲`/`▼` reorder
  controls and a delete `×`. Order persists through the Room `sortOrder` column.
- Tapping a row selects the task for home and navigates back.
- Deleting shows `DELETE TASK & ALL HISTORY?`, then removes the task, its entries and
  rewrites the linked sync file. The last remaining task cannot be deleted.

## Calendar

The monthly grid stays clean: one small marker for days with any activity, muted text
otherwise, an orange dot for an unpunched today, and a crisp selection border. Tapping
a day opens the detail card below the grid: every task that existed on that date with
either its exact `PUNCHED` timestamp, a crimson `MISSED` badge (past dates only) or a
muted `OPEN` badge for today.

## Sync

Sync lives in `MENU → SYNC`. The dialog shows `STATUS // OFF`, `LINKED`, `PENDING` or
`ERROR` and two actions; the menu keeps a one-line `SYNC // ...` status at its bottom.

- `NEW SYNC FILE` opens `CreateDocument("text/csv")` pre-named `punchin_log.csv` and
  writes the current history immediately.
- `LINK EXISTING FILE` opens `OpenDocument` with `text/csv`,
  `text/comma-separated-values`, `text/plain` and a wildcard fallback so Google Drive
  never greys out the file. The parsed history is merged into Room and the UI updates
  from the normal Room flow.
- The document URI and dirty flag live in `SharedPreferences`. Persistable read/write
  permission is requested on link, so the link survives reboots.
- Writes happen after a punch, task creation, reorder or deletion, and on launch,
  `ON_RESUME` or midnight rollover when the payload changed. Failures mark
  `PENDING` and retry automatically.

### File format (v2)

LF-separated, whitespace-free CSV. Ten years of one daily task stays below 100 KB.

```csv
V2
T,1,0,#FF4D00,2026-12-12,DAILY
T,2,1,#22D3EE,2026-12-14,STUDY
E,1,2026-12-12,P,08:31:05
E,1,2026-12-13,M,
E,1,2026-12-14,P,07:05:59
E,2,2026-12-14,M,
```

- `T` rows carry task id, sort order, RGB hex, start date and an escaped name
  (`,` → `\c`, `\` → `\\`).
- `E` rows carry task id, date, `P` + `HH:mm:ss` or `M` with an empty time.
- The current day is only written when punched. An open, unpunched today is never
  recorded as missed.
- Writes use `openOutputStream(uri, "wt")` so Google Drive replaces the contents
  instead of appending.
- Restore is additive: existing local punches keep their exact timestamps, tasks match
  by id + name then by name, and the earliest start date wins.
- Legacy v1 files starting with `START,YYYY-MM-DD` are imported into the `DAILY` task
  and rewritten as v2 on the next sync write.

## Structure

```text
app/src/main/java/com/daily/punch/
├── MainActivity.kt            Edge-to-edge host, SAF launchers, screen navigation
├── data/
│   ├── PunchDatabase.kt       Room v2 entities, DAO, migration, database singleton
│   ├── PunchRepository.kt     Task CRUD, reorder, punch insert, sync merge
│   ├── PunchCsvCodec.kt       Compact v2 CSV encode/decode + legacy v1 import
│   ├── PunchSyncManager.kt    SAF permissions, overwrite writes, retry, status
│   ├── SyncStore.kt           Persisted document URI and dirty flag
│   └── TaskSelectionStore.kt  Persisted active task id
└── ui/
    ├── PunchViewModel.kt      Multi-task state, midnight ticker, sync triggers
    ├── HomeScreen.kt          Punch button, active task, streak, menu
    ├── CalendarScreen.kt      Clean month grid, summary, date detail card
    ├── TaskScreen.kt          Pinned create bar, task rows, dialogs
    ├── Dialogs.kt             Matte dialog shell, sync dialog, buttons
    ├── Glyphs.kt              Shared back/month chevrons
    ├── Theme.kt               OLED palette, accent swatches, typography
    └── Formatters.kt          Monospace date/time labels
```

## Typography

Bundled fonts are licensed under the SIL Open Font License:

- Inter — see `licenses/OFL-Inter.txt`
- JetBrains Mono — see `licenses/OFL-JetBrainsMono.txt`

## Notes

The activity is portrait-locked because the layout is tuned for a 20:9 phone viewport
and must fit without scrolling. The system navigation bar remains edge-to-edge and is
drawn over the true-black app background.
