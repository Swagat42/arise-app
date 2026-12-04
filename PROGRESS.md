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
- [ ] Weekly quest assignment screen (Sunday), weekly judgement, Penalty Zone full-screen
- [ ] 21:00 warning, bedtime reason check, streaks with excused days

## Phase 3 — Results
- [ ] Stats + grades screen, monthly evaluation, weekly check-in + photos, calendar, miss-reason patterns

## Phase 4 — Extras
- [ ] Widgets, quick-settings tile, backup export/import, custom audio files / voice pack
