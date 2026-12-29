# Autopilot - Architecture Overview

The codebase has grown to 40 files. This maps every one of them to what it
does, grouped by feature, so you can actually find your way around your own
app rather than just receiving zips. Read this before making your own
changes - it'll save you a lot of searching.

## The shape every feature follows

Every feature in this app is built the same way, three layers:

1. **Entity + DAO** (e.g. `Todo.kt`) - defines the database table (`@Entity`)
   and the queries allowed on it (`@Dao` interface: insert/update/delete/get).
   This is the only place that talks to the database directly.
2. **ViewModel** (e.g. `TodoViewModel.kt`) - holds the screen's state as a
   `StateFlow`, and exposes functions the UI calls (`add()`, `remove()`...).
   Talks to the DAO, never to the UI directly.
3. **Screen** (e.g. `TodoScreen.kt`) - the actual UI (`@Composable` function).
   Reads the ViewModel's StateFlow with `collectAsState()`, calls its
   functions on button taps. Never touches the database directly.

Once you understand this pattern in one feature, you understand it in all
of them - they're deliberately repetitive.

## Database (shared foundation)

| File | What it is |
|---|---|
| `AppDatabase.kt` | The Room database itself - lists every table (`@Database` entities list) and hands out each DAO. **Every time an entity's fields change, the `version` number here goes up**, which is why local data has wiped several times during development. |

## Todo

| File | Role |
|---|---|
| `Todo.kt` | Entity (`Todo`) + DAO (`TodoDao`) |
| `TodoViewModel.kt` | Add/toggle/remove, schedules reminders via `TodoReminderScheduler` |
| `TodoScreen.kt` | UI: hero "N tasks left" header, swipe-to-delete list |
| `TodoReminderScheduler.kt` | Wraps `AlarmManager` to fire a one-time reminder at a chosen time |
| `TodoReminderReceiver.kt` | Runs when that alarm fires - posts the actual notification |

## Habits

| File | Role |
|---|---|
| `Habit.kt` | Entities (`Habit`, `HabitLog`) + DAO + the streak-counting math (`currentStreak`, `bestStreak`) |
| `HabitViewModel.kt` | Add/toggle-today/remove, daily reminder scheduling |
| `HabitScreen.kt` | UI: hero progress ring (`ProgressRing.kt`), per-habit reminder editor |
| `HabitReminderScheduler.kt` / `HabitReminderReceiver.kt` | Same pattern as Todo's, but a **repeating daily** alarm instead of one-time |

## Workout

| File | Role |
|---|---|
| `Workout.kt` | Entity + DAO + the calorie-estimate formula + rep-range labels |
| `WorkoutViewModel.kt` | Add/edit/remove, "last time" lookup, personal-record detection |
| `WorkoutScreen.kt` | UI: form with autofill, weekly stats, PR badges, chart |
| `ProgressChart.kt` | The animated bar chart of weight over time |
| `RestTimer.kt` | The countdown card shown after logging a set |
| `UserProfile.kt` | Stores your body weight (used only for the calorie estimate) |

## Reverse Alarm

| File | Role |
|---|---|
| `ReverseAlarm.kt` | Entity (now a list, not a singleton) + DAO + the "should it ring earlier" decision logic |
| `AlarmViewModel.kt` | CRUD for the list of alarms, custom sound file handling |
| `AlarmScreen.kt` | UI: one card per alarm, each expandable to edit |
| `AlarmScheduler.kt` | Wraps `AlarmManager.setAlarmClock` - the actual exact-time scheduling |
| `AlarmReceiver.kt` | Runs when an alarm's time arrives - posts the full-screen notification |
| `AlarmRingActivity.kt` | The full-screen ringing UI itself (plays sound, vibrates, Dismiss button) |
| `AlarmWorker.kt` | Runs hourly in the background (`WorkManager`) - checks weather, decides whether to move any alarm earlier |
| `WeatherApi.kt` | Talks to Open-Meteo (geocoding + forecast), no API key |
| `BootReceiver.kt` | Re-arms every enabled alarm after the phone reboots (`AlarmManager` forgets them otherwise) |

## Voice

| File | Role |
|---|---|
| `VoiceParser.kt` | Pure text-in, action-out logic - no Android APIs, just string matching. This is the easiest file to read first if you want to understand how a sentence becomes "add a task." |
| `VoiceViewModel.kt` | Runs the parser, writes to whichever table the action points at, remembers what to say back |
| `VoiceScreen.kt` | UI: the pulsing mic button + history list |

## Fact Checker

| File | Role |
|---|---|
| `Chat.kt` | Entity (`ChatMessage`) + DAO - shared by both backends below |
| `FactCheckerClient.kt` | Wikipedia lookups (the free, default backend) |
| `NvidiaClient.kt` | NVIDIA NIM API calls (the optional, key-required backend) |
| `FactProvider.kt` | Picks which of the two backends to use, stores your NVIDIA key/model choice |
| `FactCheckerViewModel.kt` | Sends a question, saves the answer |
| `FactCheckerScreen.kt` | UI: provider toggle, suggestion chips, chat bubbles |

## App shell (navigation, theming, shared bits)

| File | Role |
|---|---|
| `MainActivity.kt` | The entry point. Sets up the drawer, top bar, and which screen each drawer item opens. Also requests the three permissions (notifications, exact alarms, battery) on first launch. |
| `Theme.kt` | Color definitions (light/dark), the `ThemeMode` enum, `ThemeViewModel` |
| `SettingsScreen.kt` | Theme picker, the permission-troubleshooting buttons, the About card |
| `LogoHeader.kt` | The logo image, theme-aware (swaps light/dark variant) |
| `AnimatedIcons.kt` | All the tap-triggered animated icons (checkmark, gear, bell, trophy, pulsing mic) |
| `ProgressRing.kt` | The reusable animated ring (used by Habits) |
| `QuoteBanner.kt` | The rotating motivation strip at the bottom of every screen |
| `NetUtil.kt` | One shared `httpGet()` function, used by Wikipedia/NVIDIA/Open-Meteo |

## A good way to actually learn this

Don't try to read all 40 files at once. Instead:
1. Pick **one** feature (Todo is the simplest - start there).
2. Read its three files in order: entity/DAO → ViewModel → Screen.
3. Make one small change yourself (e.g. change the "No tasks yet" text, or
   add a 4th suggestion chip in Fact Checker) and get it running.
4. Once Todo makes sense, Habits and Workout will look very familiar - same
   shape, more fields.
5. The Alarm/Voice/FactChecker features add one more layer each (scheduling,
   parsing, external APIs) - read those once the basic shape clicks.

## Personal plan (added)

| File | Role |
|---|---|
| `UserProfile.kt` | `PlanProfile` (all questionnaire answers) + SharedPreferences load/save + stored plan JSON |
| `PlanGenerator.kt` | Exercise library, weekly plan generator (goal/level/equipment/limits/days/time), calorie-protein-water targets |
| `PlanSetupScreen.kt` | 7-step questionnaire; "Create my plan" saves profile, builds plan, applies it |
| `PlanApplier.kt` | Creates habits + reminders, 14 days of workout to-dos with reminders, daily briefing alarm/receiver; auto-ticks today's workout to-do when a set is logged |
| `ExerciseAnimation.kt` | Animated stick-figure demos (15 movement patterns) + "YouTube" button (opens a form-video search) |
| `RestTimer.kt` | App-wide timestamp-based rest timer (survives tab switches; started by workout, plan, or voice) |

## Phases 1-5 (added after v1)
- P1: `Backup.kt` (JSON export/import), `TodayScreen.kt` (start screen)
- P2: `SessionScreen.kt` (guided workout, auto rest, logs + ticks to-do)
- P3: `Progression.kt` (overload/deload suggestions), `StatsScreen.kt` (charts, PRs)
- P4: Todo priority + repeat (DB v9, real migration), `NotificationActions.kt` (Done/Snooze), `Heatmap.kt`
- P5: `Speaker.kt` (spoken voice replies + `CrashLogger`), launcher shortcuts (`res/xml/shortcuts.xml`: Voice, Start workout)
- Widget: `TodayWidget.kt` (RemoteViews home-screen widget; refreshed on app stop)
- Missed-workout flow: `MissedWorkout.kt` (banner), `PlanApplier.moveMissed/skipMissed`, `todaysWorkout()` in PlanGenerator.kt (prefs key `moved_<epochDay>`)
- Brand: new in-app header logos (`drawable/logo_dark|light.png`), `store_assets/make_logo.py`, `make_header_logo.py`, `make_screenshots.py`
- Intake: `IntakeLog.kt` (prefs keys water_<day>, protein_<day>), card in TodayScreen
- Weekly review: `WeeklyReview.kt` (stats, tips, lowerPlanByOneDay), drawer item + Today card (Sun/Mon)
- Privacy: `Privacy.kt` (lock-screen notification privacy, `LockGate` app lock via framework BiometricPrompt, API 30+; prefs priv_hide_lock/app_lock excluded from backup)
- Reliability: `Reliability.kt` (checks, screen, test reminder/alarm; warning card on Today)
- v23: habit schedules (Habit.scheduleMask, DB v10), `Library.kt` (library, routines, swap, SessionOverride), 70 exercises, `QuickDate.kt` (natural-language dates, logic unit-tested), `AutoBackup.kt` (daily SAF folder backup via WorkManager)
- v24: numeric habits (Habit.targetAmount/unit, DB v11, `HabitProgress.kt`), optional Health Connect steps (`HealthSteps.kt`, isolated; dependency androidx.health.connect:connect-client:1.1.0-alpha10), privacy policy rewritten
- i18n: `Strings.kt` (L.t), `Translations.kt` (Hindi/Marathi map keyed by English text), Settings > Language, `res/xml/locales_config.xml`, `values-hi|mr`. To add a string: wrap Text(L.t("...")) and add the key to both maps.
- v26: OpenWeather (key via local.properties or Settings; Open-Meteo fallback), Health Connect x4 (steps, calories, sleep, weight), AdMob banners (`Ads.kt`, UMP consent), `AutopilotApplication`
- tools/: `rename_package.py` (one-command package rename, tested), `make_privacy_page.py` (PRIVACY_POLICY.md -> privacy_policy.html)
- v28: first-run `Consent.kt` (notice + 18+), `DataTools.kt` (delete-all-data, GitHub update check), ads only for Play installs (`Ads.allowed`), CI (`.github/workflows`), `tools/make_site.py`, `DISTRIBUTION_FREE.md`, .gitignore
- v31 accessibility: semantics (roles, states, descriptions) on checks, day chips, rows, voice button, charts, ring; 44-48 dp targets; decorative canvases hidden from TalkBack
- v32 Jarvis: `Jarvis.kt` (JarvisBrain: Claude/NVIDIA JSON-reply brain, JarvisLocal: no-key brain, JarvisActions: executes actions on app data, JarvisContext snapshot), `JarvisScreen.kt` (reactor HUD, speech loop, typed input), Speaker.speakWithCallback. Inspired by the open-source J.A.R.V.I.S. web project (MIT); no code copied.
- v33 Phase A: `PaletteStore` + palettes in Theme.kt, `Motion.kt` (bouncyClickable, CountUpText), `TodayTiles.kt` (hero + tile grid), `QuickAdd.kt` (+ button dialog), body text uses system font
- v34: `Confetti.kt` (Confetti.fire + overlay), `Focus.kt` (StudyLog prefs, FocusTimer Pomodoro object), `FocusScreen.kt`; Jarvis start_focus; Today focus card
- v35: `Exams.kt` (Exam/Topic prefs store + ExamMode: trims workouts, bedtime habit, daily Revise to-do), `ExamsScreen.kt`; Jarvis add_exam/complete_topic/exam_mode; minSdk 26
- v36: `Gamification.kt` (derived XP, levels, 10 badges, monotonic total), `RewardsScreen.kt`, `ShareCard.kt` (PNG via FileProvider + share sheet), Today level card
- v37: `Flashcards.kt` (Flashcard, Sm2 scheduler [tested], Flash store in prefs, FlashRequest), `FlashcardsScreen.kt` (decks, bulk add, review session); Jarvis add_cards/start_review; Today flashcards card; Card shark badge
- v38: `WaterWidget.kt` (second home-screen widget: +250/+500 ml, progress bar, refreshed with the Today widget)
- v39: `ProgressChart.kt` rewritten as smooth interactive area chart (tap/drag to inspect), date labels on Progress charts
- v41: subtasks (Todo.parentId, DB v12, `Subtasks.kt`), backup remaps parent ids, counts exclude subtasks, Jarvis add_subtask
- v42: `Timetable.kt` (ClassSlot, attendance, weekly class reminders via setRepeating + ClassReminderReceiver, attendance math [tested]), `TimetableScreen.kt`; Today classes card; Jarvis next-class + mark_attendance
