# ARISE — build progress

Resume rule: if work stops midway, continue from the first unchecked item. Never start over.

## Decisions (defaults agreed 2026-12-04)
- Native Android, Kotlin + Jetpack Compose, minSdk 26, data in one JSON file on the phone
- APK built by GitHub Actions, published as release `latest`
- Excused skip reasons: "Tired / sick" and "Travel" protect the streak, max 2 a week
- Bedtime reason check at the bedtime set in registration
- Weekly quest assignment: Sunday 20:00 (editable)
- Monthly evaluation: every 30 days from start (day 30, 60, 90)
- Weekly quests not filled: reminder Mon 09:00; still empty at 12:00 → reuse last week's on Hard
- Reminder sound picked from the phone; no anime audio shipped

## Phase 1 — Core
- [x] Project setup, Gradle, GitHub Actions build + release, fixed signing key
- [x] Data model, JSON storage, XP / level / rank / stats
- [x] Reminders: exact alarms, notification with Done / Skip / Snooze, boot reschedule
- [x] Skip reason window (options + Other text box)
- [x] Sound picker from phone + ring-on-silent
- [x] Screens: awakening, registration (all user-filled), quest builder, permissions, home, settings
- [x] Build green on GitHub, APK in release (build #1, 2026-12-04)

## Phase 2 — Weekly
- [x] Data model + rules: week plans, judgement (Mon 00:01), penalty by difficulty, streaks with excused days
- [x] Alarms: Sun 20:00 assignment, Mon 09:00 reminder, Mon 12:00 auto-fill (last week on Hard), 21:00 warning, bedtime check, weekly quest reminders
- [x] Screens: weekly assignment (last-week review + miss patterns), Penalty Zone (full-screen), reason check, home weekly section + streak

## Phase 3 — Results
- [x] Rules: xp/level logs, 30-day periods, monthly grade
- [x] Screens: Status tab (stats + grades, rank ladder + pace, goals), check-in + photos + chart, calendar, monthly evaluation + records
- [x] Build green, APK in release (build #2, 2026-12-04)

## Phase 4 — Extras
- [x] Per-event sounds (reminder, warning, penalty, system): phone sound or own audio file / voice clip
- [x] Editable weekly assignment day + time
- [x] Backup: export/import file (with photos) + backup code
- [x] Widgets: quests widget (tick off, next quest, countdown) + small rank widget; quick-settings tile
- [x] Build green, APK in release (build #3, 2026-12-04)
