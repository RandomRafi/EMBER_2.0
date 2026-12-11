# EMBER: deadlines, study time and shopping in one Android app

Black theme, orange accents. Fully offline: nothing leaves the phone.

## Tabs
- **Reminders**: exams, quizzes, assignments, presentations and personal goals with an exact date and time, optional note and repeat (daily/weekly/monthly). Tap a card to edit; filter by type; share a line with classmates; Bulk add for a whole timetable.
- **Study**: countdown timer with presets or custom minutes. A notification with a live countdown stays on until the timer ends. Tracks today / last 7 days and recent sessions.
- **Shopping**: check-off list (Groceries, Household, Other).
- **Help (i icon)** explains everything inside the app. **Settings (gear)**: wake hours, Sunday "week ahead" summary, export/import backup.
- **Home-screen widget** shows the next 3 deadlines.

## Reminder rules (one-off objectives)
| Time left | Behaviour |
|---|---|
| 7 days or more | 2 notifications/day (wake start, wake end) |
| 3 to 7 days | 4 notifications/day across wake hours (default 07:00-21:00) |
| under 3 days | pinned (ongoing) notification with live countdown, re-posted if swiped away, cleared with Done |
| deadline | "Due now" alert |
Recurring objectives: one reminder 30 min before, one at the time, then they move to the next date. Notifications carry Done and Snooze 1h buttons. The title is always the objective's name.

## SDLC (iteration 2)
1. **Plan**: extend v1 for sharing with classmates. Needs: stable updates, safe data, more useful objects.
2. **Requirements**: edit objectives, recurring, notes, snooze, bulk add/share, backup/restore, widget, filters, progress count, weekly summary, study timer + log, shopping list, in-app help, stable signing key.
3. **Design**: Store (JSON in SharedPreferences) > Scheduler (one alarm per objective, recomputed after each fire) > Receivers > Notifier. Study and Shopping are separate modules over the same Store. UI = Compose, 3 tabs.
4. **Implement**: Kotlin + Jetpack Compose, no third-party libraries.
5. **Test**: checklist below.
6. **Deploy**: GitHub Actions builds a signed APK when the 4 signing secrets exist, otherwise a debug APK.
7. **Maintain**: Room database, cloud-shared class calendars (needs a backend), Play Store release.

## Signing (do this once so friends can update without uninstalling)
GitHub repo > Settings > Secrets and variables > Actions > New repository secret. Create `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` using the values in `EMBER-signing-secrets.txt` (kept OUT of the repo). Back that file up: losing it means future builds can't update installed copies.
The first signed build has a different signature from earlier debug builds, so uninstall the old copy once (export a backup first).

## Test checklist
- Add objective 10 days out: reminders at the two daily slots; 5 days out: four slots (07:00, 11:40, 16:20, 21:00 by default); 2 days out: pinned notification straight away.
- Swipe the pinned notification: it comes back. Done clears it.
- Add one 3 minutes out: pinned, then "due now" at the time.
- Weekly repeat: after the time passes the card moves one week on.
- Edit an objective's date: old alarm is replaced.
- Study 1-minute session: notification persists, then "Session complete"; Stop early logs elapsed time.
- Shopping: add, check, clear checked, delete.
- Export, uninstall/reinstall (or clear data), Import: everything returns.
- Reboot: pinned notifications, study session and alarms return.
- Widget shows the next 3 objectives and opens the app.

## Phone settings that matter
Allow notifications; allow "Alarms & reminders"; on Xiaomi/Oppo/Vivo/Samsung set battery usage to Unrestricted and allow autostart. Android 14+ lets users swipe away ongoing notifications; EMBER re-posts them, with a brief gap possible.
