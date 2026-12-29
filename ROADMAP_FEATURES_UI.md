# Autopilot: next features and UI (planning while the launch is on hold)

Status: launch paperwork (Play Console, policies, AdMob, closed test) is **paused** until the owner is back from exams. Nothing here needs action from the owner. When ready, pick a phase and say "go".

## 1. Student mode (biggest opportunity)
The owner is a student; students are a large, loyal audience and most "student planners" are weak at habits, fitness and voice. Autopilot already has tasks, habits, workouts, alarms and Jarvis, so a study layer makes it unique.

| # | Feature | What it does | Size |
|---|---|---|---|
| S1 | Focus timer (Pomodoro) | 25/5 cycles, strict mode, ambient sounds, logs study minutes per subject, counts toward a habit | M |
| S2 | Exam countdown and syllabus tracker | Add exams with dates, break a subject into topics, tick them off, daily "topics to cover" computed from days left, progress bars on Today | M |
| S3 | Study log and weekly report | Hours per subject chart, streak of study days, best focus time of day | S |
| S4 | Exam-week mode | One switch: shorter workouts, protects sleep (bedtime reminder), pauses non-essential reminders, adds a daily "revise" block | S |
| S5 | Flashcards with spaced repetition | Make decks (or ask Jarvis to make them from your notes), review schedule (SM-2), streaks | M |
| S6 | Jarvis as study buddy | "Quiz me on chapter 3", "plan my week before the exam", spoken revision summaries (needs the AI key) | M |
| S7 | Timetable and attendance | Weekly class timetable, reminders before class, attendance percentage | M |

## 2. General features (from the gap analysis and user needs)
| # | Feature | Notes | Size |
|---|---|---|---|
| G1 | Quick-add button (+) with a bottom sheet | Add task, habit, water, note in two taps from any screen | S |
| G2 | Subtasks, projects and tags | The biggest missing task feature vs Todoist/TickTick | M |
| G3 | More widgets | Tasks list, habit quick-tick, water +250 button, focus timer; resizable | M |
| G4 | Google Calendar read | Show today's events inside Today and let Jarvis plan around them | M |
| G5 | Gamification | XP, levels, badges, weekly challenge, confetti on PRs and streak milestones | M |
| G6 | Shareable progress card | One image of your week (workouts, streaks, study hours) to post anywhere; free marketing | S |
| G7 | Sleep tools | Bedtime reminder, wind-down, sleep debt from Health Connect sleep | S |
| G8 | Meals and calories | Simple meal templates and calorie tally; no food database yet | M |
| G9 | Jarvis upgrades | Spoken morning briefing at wake-up time, proactive nudges, voice notes become tasks | M |
| G10 | Optional cloud sync | Real multi-device sync (largest item; do last) | L |

## 3. UI and design upgrades
Material 3 Expressive is only fully usable in material3 1.5.0 alpha builds (the stable 1.4.0 hides most of it), so I recommend **not upgrading the library** and recreating the look with stable APIs: bigger corner radii, spring animations, bolder type, colour-blocked tiles.

| # | Upgrade | Detail |
|---|---|---|
| U1 | Today as a tile grid | See the concept mock-up: greeting card with day ring, 2x2 tiles (workout, habits, water, tasks), exam countdown, Jarvis bar. Each tile is tappable and animated |
| U2 | Theme engine | Dynamic colour from wallpaper (Android 12+), plus 4 palettes: Aurora violet (default), Ocean, Sunset, true-black AMOLED |
| U3 | Motion | Spring press feedback on cards and buttons, count-up numbers, animated tile fills (water wave), confetti for streaks and PRs, smoother screen transitions |
| U4 | Charts | Smooth gradient area charts, tap to see a value, week/month/year toggle |
| U5 | Illustrated empty states and onboarding | 3-slide animated intro before the consent screen; friendly drawings instead of emoji |
| U6 | Navigation polish | Centre "+" button in the bottom bar, scroll-aware bar that hides while reading, predictive back animation |
| U7 | Typography | Poppins for headings, a system font for body text (fixes Hindi/Marathi look), tabular figures for numbers |
| U8 | Jarvis HUD 2.0 | Real audio-level waveform, subtle haptics, a "pinned conversation" history sheet |
| U9 | Light theme pass | Check contrast and surfaces in light mode; only the dark theme has been looked at closely |
| U10 | Micro-animations | Optional Lottie animations for checkmarks, trophy and loading (small library, free) |

## Progress
Phase A started (v33): U1 tile-grid Today, U2 theme engine (palettes + wallpaper colours), U3 spring/count-up motion on tiles, U7 body font, G1 quick-add. Added in v34: confetti (habits, PRs, sessions) and the Focus timer + study log (S1, S3 basics). Added in v35: exam countdown + syllabus tracker (S2) and exam-week mode (S4). Added in v36: XP, levels and badges (G5) and the shareable week card (G6). Added in v37: flashcards with spaced repetition (S5) and Jarvis card maker + quiz launcher (S6). Added in v38-v39: water widget and smooth interactive charts. Added in v41-v42: subtasks (G2, part) and timetable + attendance (S7). Still open: projects/tags, more widgets (tasks, habit tick), motion on more screens, shared transitions, flashcards (S5), Jarvis quizzing (S6), timetable (S7), Phase C.

## 4. Suggested build order (about 1-2 sessions each)
1. **Phase A, look and feel:** U2 theme engine, U1 tile-grid Today, U3 motion, U7 typography, G1 quick-add. Most visible change for least risk.
2. **Phase B, student mode:** S1 focus timer, S2 exam countdown and syllabus, S3 study report, S4 exam-week mode.
3. **Phase C, stickiness:** G5 gamification, G6 share card, G3 widgets, U4 charts.
4. **Phase D, depth:** S5 flashcards, S6 Jarvis study buddy, G2 subtasks and projects, G4 calendar, G7 sleep tools.
5. **Phase E, later:** S7 timetable, G8 meals, G9 Jarvis proactive, G10 cloud sync.

## 5. What is on hold
Play Console forms and account, AdMob and OpenWeather account setup, hosting the privacy page, closed-test recruitment, screenshots, trademark and copyright filing. Everything needed for them is already in the project (`PLAY_CONSOLE_ANSWERS.md`, `privacy_policy.html`, `COPYRIGHT_FILING.md`, `TEST_PLAN.md`). Resume any time.
