# All on App test plan (device: Galaxy S25)

Build first: `./gradlew assembleDebug`, install, grant mic + notification permissions. Paste any compile error or crash report back to Claude (Settings > Share last crash report).

## 1. Fonts, theme, navigation
- [ ] Poppins font shows everywhere; cards/buttons rounded
- [ ] Bottom bar: Today, Todo, Habits, Workout, Voice; drawer lists all incl. Progress, Alarm, Facts, Settings
- [ ] Bottom bar hidden on My plan and Workout session
- [ ] Screen switch fades smoothly; light/dark toggle works

## 2. Personal plan
- [ ] Settings or Workout > Create my plan: all 7 steps, Back works, time pickers work
- [ ] Review page lists a plan matching chosen days; knee/back/shoulder limits remove risky moves
- [ ] After Create: habits appear (Habits tab) with reminders; workout to-dos exist for next 14 days
- [ ] Today shows workout card; Settings > edit answers rebuilds plan without duplicate habits
- [ ] Daily briefing notification arrives at chosen time (set it 2 min ahead to test)

## 3. Workout screen
- [ ] Screen scrolls; history visible; edit/delete entry works
- [ ] Today's plan cards animate; YouTube button opens search
- [ ] Log button adds entry, starts rest timer, ticks today's workout to-do
- [ ] Rest timer: +15s, Reset, Skip; survives switching tabs; vibrates at 0

## 4. Guided session
- [ ] Start from Workout tab and Today
- [ ] Set counter, reps/weight fields, Done set starts rest
- [ ] Timed move (plank) counts down and completes by itself
- [ ] Skip exercise, End, summary screen, entries logged
- [ ] Screen stays awake; next session pre-fills suggested weight

## 5. Progression and Progress tab
- [ ] After hitting target reps, suggestion says +2.5 kg (+5 for squat/deadlift)
- [ ] Charts, PRs, weekly bars render; body weight log saves and charts after 2 entries

## 6. Voice
- [ ] Say "add task buy milk" - task appears, reply shown
- [ ] "add habit read", "done read", "log workout squats 3 sets 10 reps 40 kg"
- [ ] "rest 60 seconds" starts rest timer; works 10 times in a row without getting stuck
- [ ] Tapping while "Thinking" cancels; no mic permission shows a clear message
- [ ] Settings > Speak replies reads confirmations aloud

## 7. Todo and Habits
- [ ] High priority sorts first; repeat daily/weekly creates next task on completion
- [ ] Notification shows Done and Snooze buttons for tasks and habits and they work
- [ ] Heatmap fills as habits are completed
- [ ] Skip a day on a habit with a streak: card offers streak freeze (2/month); Today shows at-risk card

## 8. Backup, widget, shortcuts
- [ ] Settings > Export backup, wipe data (or reinstall), Restore: tasks, habits, workouts, plan, weight all return; reminders re-armed
- [ ] Add widget: shows workout, tasks left, habits; Voice and Workout buttons open the right screens
- [ ] Long-press app icon: Voice command and Start workout shortcuts work

## 9. Reliability
- [ ] Reboot phone: reminders and daily briefing still fire
- [ ] Upgrade install over old version keeps data (DB migration 8 to 9)
- [ ] Deny exact-alarm / notification permission: app doesn't crash

## 10. Security and release checks (added v16)
- [ ] Fact Checker: save an NVIDIA key, kill and reopen app - key still works (now stored encrypted)
- [ ] Export a backup, open the JSON in a text editor - it contains no API key
- [ ] Restore a backup file edited to include a junk pref key - app ignores it, no crash
- [ ] `adb shell am start -n com.allonapp.planner/.MainActivity --es route garbage` - app opens normally, no crash
- [ ] Reboot with a to-do reminder pending - reminder still fires
- [ ] Release build (`assembleRelease`, minified): open every screen, add a task/habit/workout, run voice, create plan, restore a backup. Minify is untested, so if anything crashes only in release, set `isMinifyEnabled = false` and tell Claude.
- [ ] With target SDK 36 (edge-to-edge): top bar and bottom bar don't overlap the status/navigation bars on every screen, including the alarm ring screen

## 11. Missed-workout rescheduling (v17)
- [ ] Skip a planned workout day (or set the phone date forward 1 day): Today and Workout show a "Missed workout" card
- [ ] "Move it" picks the next rest day at your workout time; toast shows the date; the to-do's reminder date changes
- [ ] On the new day, Today/Workout/session show the moved session (e.g. "Push #1"), not "Rest day"
- [ ] "Skip it" removes the card and the to-do
- [ ] Missed workouts older than 7 days disappear on their own

## 12. Water and protein log (v19)
- [ ] Today shows a "Water and protein" card (after creating a plan) with targets from your weight/goal
- [ ] +250 / +500 ml and +10 / +25 g update the bars; the minus buttons undo and never go below 0
- [ ] Reaching the water target ticks the "Drink enough water" habit (Habits tab)
- [ ] Totals reset the next day; included in backup/restore

## 13. Weekly review (v20)
- [ ] Drawer > Weekly review opens: workouts X of Y, sets, habit %, weight change, water/protein averages (only those you logged)
- [ ] Tips make sense for your week (e.g. few sessions -> "lighter plan" tip)
- [ ] "Lower my plan by one day" removes your last training day, rebuilds the plan, reschedules reminders (check Workout tab + to-dos)
- [ ] On Sunday and Monday, Today shows "Your weekly review is ready"; Sunday's daily briefing mentions it

## 14. Privacy (v21)
- [ ] Settings > Privacy > "Hide details on lock screen" ON: lock the phone, trigger a task reminder - lock screen shows "Task reminder / Tap to open" (needs Android's own lock-screen setting on "Hide sensitive content"); unlocked shade still shows the real text
- [ ] Same for habit reminders and the daily briefing
- [ ] "Require unlock" ON: asks for fingerprint/face/PIN first; then leaving the app 30+ seconds and returning asks again; under 30 s does not
- [ ] While locked-feature is on: recents thumbnail is blank and screenshots are blocked
- [ ] An alarm still rings and can be dismissed with the app locked
- [ ] Turning it off works; restoring a backup never turns the lock on
- [ ] Device with no screen lock: toggle is disabled with an explanation

## 15. Reliability check (v22)
- [ ] Drawer > Reliability check lists notifications, exact alarms, lock-screen alarm, battery, Do Not Disturb with green/warning icons; "Armed" line shows counts
- [ ] Turn off notifications for the app in Android settings, return: screen shows a warning, Today shows "Reminders may not fire", fix button opens the right settings page, returning updates the status
- [ ] "Test reminder (10 s)" with phone locked: notification arrives
- [ ] "Test alarm (2 min)" with phone locked: alarm screen rings at the shown time; "Cancel test alarm" stops a pending one
- [ ] Samsung tip card shows on your S25; follow it (Never auto sleeping apps) and re-test

## 16. Gap fixes (v23)
- [ ] First launch after upgrading from v22: data intact (migration 9 to 10 adds habit schedules)
- [ ] Habits: tap the M T W T F S S letters on a habit; unselected days don't count toward the ring, streak, reminders or "at risk" (e.g. a Mon/Wed/Fri habit isn't marked missed on Tuesday)
- [ ] Drawer > Exercise library: search, group filters, "show all equipment" switch; YouTube button works
- [ ] Workout > Swap on a plan card: pick a replacement, plan day updates
- [ ] Library: "+ Routine" on 3 exercises, name it, Save; Start runs a guided session with those exercises and logs them
- [ ] Todo: type "call mom tomorrow at 5pm" - reminder is set automatically, title becomes "Call mom"; also "pay rent in 2 days", "gym at 6", "meeting on monday"
- [ ] Voice: "add task dentist friday at 9:30" does the same
- [ ] Settings > Automatic backup: choose a folder (e.g. in Drive), "Back up now" writes autopilot-backup-DATE.json; after a week only 7 files remain; restoring one works
- [ ] Backup file restores habit schedules and routines

## 17. Numeric habits and Health Connect (v24)
- [ ] Upgrade from v23 keeps data (migration 10 to 11)
- [ ] Add a habit named "Read 30 min": card shows "0 / 30 min" with -5 / +5 buttons; reaching 30 marks it done, dropping below un-marks it; tapping the check on Today sets it fully done or back to 0
- [ ] "Drink 8 glasses of water" shows glasses with +1; voice "add habit meditate 10 minutes" and "done meditate" work
- [ ] After creating a plan, Stretch/Meditate/Read/Journal habits have minute targets and Walk has 8,000 steps
- [ ] Settings > Health Connect > Connect step count: permission dialog appears; after allowing, Today shows "N steps today" and the Walk habit fills from steps (needs steps recorded by your phone/watch in Health Connect)
- [ ] If the Health Connect build fails: delete HealthSteps.kt, the dependency line, its manifest bits, and the 3 call sites (Settings, Today)

## 18. Hindi and Marathi (v25)
- [ ] Settings > Language: System / English / हिन्दी / मराठी; picking one recreates the app and menus, buttons, headings, plan questionnaire and Settings switch language
- [ ] Devanagari text renders correctly (Poppins has no Devanagari, so Android's default font is used) and nothing is cut off in buttons or the bottom bar; check long labels like "साप्ताहिक समीक्षा"
- [ ] Android 13+ per-app language (Settings > Apps > All on App > Language) lists English, Hindi, Marathi and works the same
- [ ] Still English by design: exercise names and cues, notifications, voice command phrases, messages that include numbers or names (about 55 strings), Fact Checker details
- [ ] Ask a native Hindi and Marathi speaker to read through; fix wording in `Translations.kt` (keys are the English text)

## 19. OpenWeather (v26)
- [ ] With OPENWEATHER_API_KEY set (or a key pasted in Settings > Weather), Settings says "Weather data: OpenWeather"; alarm city lookup and forecast work
- [ ] With an invalid key, the app still works (falls back to Open-Meteo) and "Weather data" shows the fallback after restart
- [ ] No key at all: "Open-Meteo", everything still works

## 20. Health app (v26)
- [ ] Settings > Connect health app shows ONE permission dialog for steps, active calories, sleep, weight; allow all, then Today shows "From your health app"
- [ ] Data appears only for types you allowed; denying sleep hides sleep
- [ ] A weight recorded in Samsung Health (shared to Health Connect) shows up in Progress > Body weight within a day
- [ ] "Manage data sources" opens Health Connect; if Health Connect is missing, Play Store opens

## 21. Ads (v26)
- [ ] First launch: consent form appears only where required; banner shows on Today and Progress (test ads labelled "Test Ad") and nowhere else
- [ ] No ads during guided sessions, alarm ring screen, Settings
- [ ] Settings > Ads shows "Ad privacy choices" only when the consent form is required (e.g. VPN to EEA)
- [ ] Offline: no crash, no empty gap
- [ ] Release build with real ids: first run shows real ads after a short delay (new ad units can take hours)

## 22. Consent, data deletion, free distribution (v28)
- [ ] Fresh install (or Settings > Delete all my data): the "Before you start" screen appears first; Agree is disabled until the 18+ box is ticked; Exit closes the app; text switches language with the language setting
- [ ] Accepting goes to the normal app and is not shown again; with PRIVACY_POLICY_URL set, the policy buttons open it
- [ ] Settings > About > Delete all my data: confirm dialog; afterwards tasks, habits, workouts, alarms, keys and settings are gone, reminders no longer fire, and the consent screen returns
- [ ] Sideloaded release APK: no banners, no ad consent form, Settings says "This version shows no ads"; debug build shows test ads
- [ ] With UPDATE_REPO set: "Check for updates" says latest, or opens the newer release
- [ ] GitHub Actions: Build workflow goes green on push; tagging v1.0 produces a Release with the APK and .sha256

## 23. Accessibility (v31)
- [ ] Turn on TalkBack (Settings > Accessibility). Swipe through Today, Todo, Habits, Workout, Voice: every button, checkbox and chart is announced meaningfully; bottom-bar tabs are read once (label only, not the emoji)
- [ ] Habit check circles announce "Done" / "Not done"; habit day letters announce "Monday, scheduled" etc.; Today habit and task rows announce name and state
- [ ] Progress ring reads "3 of 5 done"; heatmap, bar chart and progress charts have a spoken summary; exercise animations and the voice orb are skipped (decorative); the voice button says what it does
- [ ] Settings > Display > Font size and Display size at maximum: nothing overlaps or is cut off on Today, Habits, Workout, Settings, Plan questionnaire; bottom-bar labels stay readable
- [ ] Touch targets: check/uncheck circles and day letters are easy to hit (at least 44-48 dp)
- [ ] Install Google's free "Accessibility Scanner" app and scan each main screen; fix anything marked as low contrast or small target (especially grey "outline" text)
- [ ] Play Console's pre-launch report will also flag accessibility issues; read it before promoting a release

## 24. Saathi mode (v32)
- [ ] Today shows "Talk to Saathi"; also drawer > Saathi and the long-press shortcut. The screen is full-screen (no bottom bar), the reactor animates, the HUD line shows tasks/habits/workout, screen stays on
- [ ] No key (built-in brain): tap the reactor and say "what's my day", "add task call mom tomorrow at 5pm", "log 500 ml water", "add 25 grams of protein", "I weigh 71.5", "done meditate", "start my workout", "open progress", "who is Marie Curie" - each is spoken back and actually changes the data (check Today/Habits/Progress)
- [ ] Hands-free switch: after a reply Saathi listens again; "that's all" or "thank you" ends the conversation; silence ends it after one try
- [ ] Tap the reactor while it speaks: it stops and listens; tap while thinking: cancels; typing in the box works with the keyboard and no microphone
- [ ] With an Anthropic key (Settings > Saathi): open questions get answered ("how am I doing this week?", "what should I do first today?"); actions still work ("add a task to call the dentist on Friday morning" creates it with a reminder); Fast vs Smart models both work; wrong key gives the "cloud brain is unreachable" fallback message, not a crash
- [ ] Removing the key returns to "Built-in (no key needed)"
- [ ] Mic permission denied: clear message, typing still works. Airplane mode: built-in commands still work
- [ ] Consent screen and privacy policy mention Saathi; the AI request never contains Health Connect data

## 25. New look, Phase A (v33)
- [ ] Today: hero card with a day-progress ring, then tiles for Workout, Habits, Tasks and Water; tiles spring slightly when pressed; numbers count up; water bar fills smoothly; +250/+500 on the Water tile updates instantly and ticks the water habit at target
- [ ] Tapping the Workout tile starts the session (or opens the plan questionnaire if no plan yet); Habits and Tasks tiles open their tabs; below the tiles the detailed Habits and Tasks cards, Protein card, health card and ads still work
- [ ] "+" button appears on Today, Todo, Habits, Workout (not on Progress, Voice, Saathi, Settings): Quick add dialog adds a task (try "call mom tomorrow 5pm"), a habit (try "Read 30 min"), water, or weight, and stays open for several entries
- [ ] Settings > Colours: Aurora, Ocean, Sunset, Black, Wallpaper (Android 12+) change the whole app instantly in both light and dark mode; Black is pure black in dark mode; text stays readable on every tile in every palette (check hero card and tiles)
- [ ] Hindi/Marathi text now uses the system font for body text; headings stay Poppins
- [ ] Large font size does not break the tiles (text wraps, tiles grow)

## 26. Confetti and focus timer (v34)
- [ ] Confetti bursts when you tick your last habit of the day (only on the change, not each time you open Today), when you log a new personal record, and when a guided session or a focus session finishes
- [ ] Drawer > Focus timer (also the Focus card on Today): presets 25/5, 50/10, 15/3; subject field with recent-subject chips; Start/Pause/Reset/Skip; ring counts down; screen stays on while running
- [ ] Leave the screen (or lock the phone) mid-session: timer keeps the right time; when it ends a notification arrives; opening the screen after it ended records the session once
- [ ] After a focus session: study minutes appear in Today/week totals, the 7-day bars, streak and recent sessions; every 4th focus session gives a long break
- [ ] A habit named like "Study 60 min" (unit min) fills up with each finished focus session
- [ ] Saathi: "start a pomodoro", "study maths for 40 minutes", "open focus" start/open the timer
- [ ] Study log is included in Export backup / Restore

## 27. Exams and exam-week mode (v35)
- [ ] Drawer > Exams: add an exam (subject + date picker); it shows "In N days", a progress bar and a daily aim once topics exist
- [ ] Paste topics separated by commas or new lines; tick them (haptic, bar moves, confetti when all are done); Remove a topic; Delete exam
- [ ] Today: exam card for the nearest exam; within 7 days it shows an "Exam-week mode" switch
- [ ] Exam-week mode ON: today's workout shows only 3 exercises (Today tile, session, widget); a "Sleep on time" habit with a reminder 30 min before bedtime exists; one high-priority "Revise: <subject> - <topics>" to-do appears for today (and yesterday's unfinished one disappears); OFF stops new revise to-dos and restores full workouts
- [ ] Saathi (with or without key): "when is my next exam" answers; with a key: "add an exam for chemistry on 12 November", "mark thermodynamics as done", "turn on exam mode"
- [ ] Exams and study log are included in Export backup / Restore
- [ ] minSdk is now 26 (Android 8.0): the app no longer installs on Android 7.x

## 28. Rewards and share card (v36)
- [ ] Today shows a "Level N - title" card with an XP bar; Drawer > Rewards shows level, XP to next level, and 10 badges (locked ones greyed with a lock)
- [ ] Complete a task / tick a habit / log a workout, reopen Today or Rewards: XP goes up (tasks +10, habit check-ins +8, workout days +30, study minutes, exam topics +10); deleting old items never lowers your XP
- [ ] First time a badge unlocks: confetti and a "Badge unlocked" message once; it stays unlocked
- [ ] "Share my week" opens the share sheet with a 1080x1350 picture (workout days, habits %, study hours, best streak, level); try sending it to WhatsApp or saving it; numbers match Weekly review
- [ ] XP and badges are included in Export backup / Restore

## 29. Flashcards and Saathi card maker (v37)
- [ ] Drawer > Flashcards: create a deck, Add cards with lines like "Capital of France :: Paris"; lines without :: are reported as skipped; duplicate questions in the same deck are ignored
- [ ] Review: shows the question, "Show answer", then Again / Hard / Good / Easy with next-interval hints ("now", "1d", "3d"); Again puts the card back at the end of the session; finishing shows confetti; reviewed cards disappear until due
- [ ] Next day (or change the phone date): Good cards come back on schedule (1 day, then 3, then longer); Today shows "N cards due today" and the Review button opens straight into a session
- [ ] Saathi, no key: "quiz me" or "review my flashcards" opens the session (or says none are due)
- [ ] Saathi with an AI key: "make flashcards about photosynthesis" adds a deck of 5-12 cards and says how many; "quiz me on biology" opens that deck
- [ ] 100 reviews unlock "Card shark"; reviews add XP; cards are included in Export backup / Restore

## 30. Water widget (v38)
- [ ] Long-press the home screen > Widgets > All on App: two widgets are listed (Today summary and Water)
- [ ] Water widget shows "x of y L today" and a bar; tapping +250 ml or +500 ml updates it instantly without opening the app; the Today tile and the water habit (at target) agree after you open the app
- [ ] Tapping the title opens All on App; widget still works after a phone restart

## 31. Smoother charts (v39)
- [ ] Progress > Body weight and exercise weight charts are smooth curves with a gradient fill that animates in; tapping or dragging shows the exact value and date above the chart; Low/High labels shown
- [ ] Workout screen's exercise chart looks the same; charts with a flat line (same weight each time) still draw sensibly
- [ ] TalkBack reads a short description of each chart

## 32. Student mode in briefings and reviews (v40)
- [ ] Daily briefing notification adds "Maths exam in 6 days (12/30 topics)" and "N flashcards due" when they apply
- [ ] Weekly review shows exam tips (topics left, daily aim), a nudge when focused study is under 3 hours in the last 2 weeks before an exam, and a flashcard backlog tip when over 20 are due
- [ ] Saathi "good morning" mentions the exam and due flashcards

## 33. Subtasks (v41)
- [ ] Upgrading from v40 keeps all tasks (database migration 11 to 12)
- [ ] Todo: each task has "+ Subtask"; add steps, tick them (haptic, strike-through), remove them; the line "2/4 subtasks" updates; the header "N tasks left" and the Today tile count only top-level tasks
- [ ] Swiping a parent task away deletes its subtasks too; completing a parent does not complete its subtasks (by design)
- [ ] Export backup then Restore: subtasks stay attached to the right parents
- [ ] Saathi with a key: "add a subtask 'ask professor' to my lab record task"

## 34. Timetable and attendance (v42)
- [ ] Drawer > Timetable: Mon-Sun buttons; "+ Add class" (subject, room, repeat days, start/end time) creates one class per chosen day; "No classes this day" empty state otherwise
- [ ] 15 minutes before a class a notification "Class in 15 min: Maths (Room 204)" arrives, every week, also after a phone restart; tapping opens the Timetable (lock-screen privacy setting hides the subject if enabled)
- [ ] Present / Absent buttons on classes (today and earlier days of this week) record attendance; marking again replaces it
- [ ] Attendance section: per-subject "18/22 - 81%" with bar; "You can miss N more" or "Attend the next M classes in a row"; minimum 65/75/80% selector changes the advice
- [ ] Today shows "Classes today" with Present/Absent pills for classes that have started; Saathi: "when is my next class" and (with key) "mark maths present"
- [ ] Timetable and attendance are included in Export backup / Restore


## Extra / custom workouts (v80)
- Workout tab: tap "+  Log an extra workout" and the round + button: both open Quick add on the Workout tab.
- Strength: type a new exercise name (e.g. "Farmers walk"), 3 sets, 12 reps, 20 kg, Today > Save. It appears in the history list.
- Cardio: choose Cardio / timed, tap "Running", 30 minutes, 5 km, Yesterday > Save. History shows "30 min · 5.0 km" and an estimated kcal, dated yesterday.
- Tap a cardio entry in the history, change the name, save: it must still save (no sets/reps needed).
- Backup then restore: the cardio entry keeps minutes, km and note.
- Library > "+ Create my own exercise": add one, name a routine, save, Start: the session shows your exercise with a generic icon instead of a squat animation.
- Upgrade from v79: existing workout history is kept (database migration 14 to 15).


## Level-up celebration (v83)
- Fresh install or first launch of this version: no celebration appears (existing users get no backlog).
- Earn enough XP for the next level (100 XP for level 2: e.g. 10 tasks), then open Today: a full-screen level-up appears with a medal, your name, your title, what you did, rewards and a challenge. Awesome! closes it; it does not repeat. Share opens the share sheet.
- Level 2, 4, 6, 8, 10, 15, 20: Habits/Today show one more streak freeze than before (2 per month + bonus). Using freezes spends the monthly ones first.
- Rewards screen: "Level rewards" list shows medals for your level and the next 5; locked ones are grey.
- Title changes with what you do most (workouts = Iron, study = Scholar, habits = Streaker, tasks = Finisher).


## Background picture, notification Done, Google name (v84)
- Settings > Background picture > Choose a picture: pick a photo (also a rotated phone photo): it fills the app background, text stays readable; the slider changes the dimming; Remove goes back to the plain background. High contrast palette ignores the picture on purpose.
- The old "Wallpaper" palette is now called "System colors" (Android 12+ dynamic colours).
- Create a task with a reminder 1 minute ahead. When the notification appears tap Done: the notification disappears, and the task shows as done in Todo and Today (open the app before AND after, and also with the app closed). Home-screen task widgets update too. Try a repeating task (a new occurrence appears) and a habit reminder (one check-in only, even if you tap Done twice).
- Sign in with Google with an empty profile name: the name field in your profile becomes your Google first name (an existing name is never overwritten).


## Hindi and Marathi (v87)
- Settings > language: switch to Hindi, then Marathi. Open Today, Settings (scroll all of it), Workout, Rewards, Sleep, Calendar, About and licenses, Quick add (+), Google backup card (only if a Google client id is set), Tutorial (Settings > Show the tutorial again).
- Look for English sentences that should be translated, text cut off or overlapping (Hindi and Marathi are longer than English), and wrong meanings. Send a screenshot of anything odd.
- Known still English: sentences that contain numbers or names built at run time (for example "Signed in as ...", "Last night: 7h 30m", level-up story and challenge lines, weekly review figures), and the store listing. All new text is machine-assisted and needs review by a native speaker before release.


## Plan my day (v89)
- Today screen: tap "Plan my day" (or menu > Daily > Plan my day). A timeline appears: calendar events (if allowed), workout at its time, timed tasks and habit reminders as fixed items; other open tasks and habits like "Stretch 10 min" get suggested slots (green boxes) in free time, high priority and overdue first; a "Wind down" block before bedtime.
- Add an event 2 hours from now in your calendar, add 3 tasks without a time (one high priority), refresh: no suggested slot overlaps the event; the high priority task is first.
- Habits with no minutes in the name (for example "Drink enough water") are listed under "Anytime habits".
- Fill the evening with tasks until nothing fits: they appear under "Could not fit today".
- Voice: open Saathi and say "plan my day": the reply lists the next three things and the plan screen opens.
- Switch to Hindi and Marathi and check the new texts.


## Daily quests (v90)
- Today screen shows "Daily quests": 3 goals for today (finish tasks, check off habits, focus/study minutes, or log a workout). With a fitness goal (muscle, strength, fat loss, endurance) one quest is always the workout. Progress bars follow what you really do (complete a task: the bar moves).
- When a quest is complete a "Claim +N XP" button appears. Tap it once: XP is added (the Today level tile and Rewards screen show it), the button becomes "Claimed", and tapping again does nothing. Claiming the third quest adds +25 bonus XP; crossing a level shows the level-up celebration.
- Close and reopen the app: claimed quests stay claimed. After midnight you get new quests and a fresh claim state.
- Switch to Hindi and Marathi and check the quest texts.


## Import tasks from CSV (v91)
- Settings > backup area: "Export tasks as CSV" first, then change a title, delete a line, add a new line in a spreadsheet, save as CSV, and tap "Import tasks from CSV" and pick it. Result line: "Imported N tasks, M already existed...". Open Todo: new tasks appear with their project and priority; future due dates get reminders; tasks already in the app are not duplicated (same title and due time).
- A subtask row (subtask_of = parent title) lands under that parent.
- Try a file with only a header named "title", a file with no title column (clear message, nothing imported), a file with a bad date (counted, task still imported), and a very large file over 2 MB (refused).
- Titles that start with = + - @ come back unchanged after export then import.


## Accessibility (v94): turn on TalkBack and check
- Top bar: the sun/moon button says "Change theme. Now: light/dark/follow system".
- Today: the four cards (Saathi, reminders warning, weekly review, streaks) are announced as buttons; habit and task rows are still announced as checkboxes with "done / not done".
- Saathi voice list in Settings: each voice is announced as a radio button, selected or not.
- Workout history rows say "Edit this entry"; the weather credit link on the Alarm screen says "Open the weather provider website".


## Workout and Streak widgets (v95)
- Long-press the home screen > Widgets > All on App: add "Workout" and "Streak" cards.
- Workout widget: on a workout day it shows the workout name and time ("Today at 18:00. 2 workout days this week"); on a rest day "Rest day"; after you finish it "Workout done". Tap opens the Workout tab. Log a workout entry: the week count goes up after the next refresh (open the app, or wait up to 30 minutes).
- Streak widget: longest current habit streak, "Level N <title>" and "3 of 5 habits done today". Tap opens Habits. Check a habit off, open the app once: the widget updates.
- Resize both widgets; text must stay readable on a small phone and with large font size.

## v96
1. Set an alarm 2 minutes ahead, let it ring, dismiss: it must be armed for tomorrow (Android's next-alarm indicator).
2. Edit a backup file to break one task entry, restore: an error shows and all current data stays.
3. Restore a good backup: data and reminders come back.
4. Complete a repeating task in the app, then tap Done on its old notification: only one next occurrence exists.

## v97
1. Alarm with media volume at 0: still audible, keeps looping; Back does not skip the math challenge; vibration and notification stop on dismiss.
2. Change an enabled alarm's label or math setting, let it ring: new setting applies.
3. Complete then un-complete a task with a future reminder: it still fires.
4. Delete everything: no class or bedtime reminder afterwards.

## v98
Test each alarm with: screen locked; phone in use; app closed from recents; after a reboot (unlocked); custom sound; math dismiss; notification permission off (opening the app must show the dismiss screen). Alarm stops by itself after 10 minutes. A done habit sends no reminder.

## v99
1. Tick, untick, tick a task: XP rises once.
2. Math alarm: volume keys are overridden, no timeout; a second plain alarm keeps the math screen; volume returns afterwards.
3. App lock on: widgets show "Locked"; turning lock off asks for fingerprint or PIN.
