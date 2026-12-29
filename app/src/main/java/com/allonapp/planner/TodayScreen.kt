package com.allonapp.planner

import androidx.compose.foundation.layout.fillMaxHeight

import androidx.compose.foundation.layout.height

import androidx.compose.foundation.layout.IntrinsicSize

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.foundation.layout.heightIn

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
private fun SectionCard(title: String, action: String, onAction: () -> Unit, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                if (action.isNotBlank()) TextButton(onClick = onAction) { Text(action) }
            }
            content()
        }
    }
}

@Composable
fun TodayScreen(
    onNavigate: (String) -> Unit,
    todoVm: TodoViewModel = viewModel(),
    habitVm: HabitViewModel = viewModel(),
    alarmVm: AlarmViewModel = viewModel()
) {
    val context = LocalContext.current
    val todos by todoVm.todos.collectAsState()
    val habits by habitVm.habits.collectAsState()
    val alarms by alarmVm.alarms.collectAsState()

    val pf = UserProfile.load(context)
    val setupDone = UserProfile.isSetupDone(context)
    val plan = planFromJson(UserProfile.getPlanJson(context))
    val cal = Calendar.getInstance()
    val todayPlan = todaysWorkout(context, plan)
    val hello = when (cal.get(Calendar.HOUR_OF_DAY)) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        else -> "Good evening"
    }
    val openTasks = todos.filter { !it.done && !it.title.startsWith(PlanApplier.WORKOUT_PREFIX) && it.parentId == 0 }
    val schedToday = habits.filter { it.scheduledToday }
    val habitsDone = schedToday.count { it.doneToday }
    val nextAlarm = alarms.filter { it.enabled }.minByOrNull { it.wakeHour * 60 + it.wakeMinute }

    val allDone = schedToday.isNotEmpty() && habitsDone == schedToday.size
    var prevAll by remember { mutableStateOf(allDone) }
    androidx.compose.runtime.LaunchedEffect(allDone) { if (allDone && !prevAll) Confetti.fire(); prevAll = allDone }
    val targets = computeTargets(pf)
    val targetMl = (targets.waterL * 1000).toInt().coerceAtLeast(1)
    val scope = rememberCoroutineScope()
    val haptic = rememberHaptic()
    var water by remember { mutableIntStateOf(IntakeLog.water(context)) }
    var protein by remember { mutableIntStateOf(IntakeLog.protein(context)) }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TodayHero(
            title = if (pf.name.isBlank()) hello else "$hello, ${pf.name}",
            date = SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date()),
            subtitle = if (schedToday.isEmpty()) "${openTasks.size} tasks left" else "$habitsDone of ${schedToday.size} habits done",
            fraction = if (schedToday.isEmpty()) 0f else habitsDone.toFloat() / schedToday.size
        )

        Card(Modifier.fillMaxWidth().clickable(role = Role.Button) { onNavigate("jarvis") }, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(L.t("Talk to Saathi"), fontWeight = FontWeight.SemiBold)
                    Text(L.t("Ask about your day, add tasks, log workouts and water, hands-free."), style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        val relIssues = remember { Reliability.criticalIssues(context) }
        if (relIssues.isNotEmpty()) {
            Card(Modifier.fillMaxWidth().clickable(role = Role.Button) { onNavigate("reliability") }, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Column(Modifier.padding(12.dp)) {
                    Text(L.t("Reminders may not fire"), fontWeight = FontWeight.SemiBold)
                    Text(relIssues.first().title + (if (relIssues.size > 1) " and ${relIssues.size - 1} more" else "") + ". Tap to fix.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        if (setupDone) MissedWorkoutBanner()

        if (setupDone && cal.get(Calendar.DAY_OF_WEEK) in listOf(Calendar.SUNDAY, Calendar.MONDAY)) {
            Card(Modifier.fillMaxWidth().clickable(role = Role.Button) { onNavigate("review") }, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                Column(Modifier.padding(12.dp)) {
                    Text(L.t("Your weekly review is ready"), fontWeight = FontWeight.SemiBold)
                    Text(L.t("See last week's results and adjust next week."), style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        val atRisk = habits.filter { it.atRisk }
        if (atRisk.isNotEmpty()) {
            Card(Modifier.fillMaxWidth().clickable(role = Role.Button) { onNavigate("habits") }, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Column(Modifier.padding(12.dp)) {
                    Text(L.t("Streaks at risk"), fontWeight = FontWeight.SemiBold)
                    Text("Missed yesterday: " + atRisk.joinToString(", ") { it.habit.name } + ". Do it today or use a freeze.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        if (!setupDone) {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(L.t("Make All on App yours"), style = MaterialTheme.typography.titleMedium)
                    Text(L.t("Answer a few questions for a personal workout plan, habits and reminders at your times."), style = MaterialTheme.typography.bodySmall)
                    Button(onClick = { onNavigate("plan") }) { Text(L.t("Get started")) }
                }
            }
        }

        TodayCalendarCard()
        androidx.compose.material3.OutlinedButton(onClick = { NavRequest.flow.value = "dayplan" }, modifier = Modifier.fillMaxWidth()) { Text(L.t("Plan my day")) }
        DailyQuestsCard()

        val scheme = MaterialTheme.colorScheme
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            // Workout tile
            Tile(Modifier.weight(1f).fillMaxHeight(), scheme.primaryContainer, scheme.onPrimaryContainer, "\uD83C\uDFCB", "Workout",
                onClick = { onNavigate(if (!setupDone) "plan" else if (todayPlan != null) "session" else "workout") }) {
                val c = scheme.onPrimaryContainer
                if (!setupDone) {
                    Text(L.t("Create your plan"), style = MaterialTheme.typography.titleMedium, color = c)
                    Text(L.t("2 minutes"), style = MaterialTheme.typography.bodySmall, color = c.copy(alpha = 0.8f))
                } else if (todayPlan != null) {
                    Text(todayPlan.title, style = MaterialTheme.typography.titleMedium, color = c, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    Text("%02d:%02d \u00b7 ~${todayPlan.approxMinutes} min".format(pf.workoutHour, pf.workoutMinute), style = MaterialTheme.typography.bodySmall, color = c.copy(alpha = 0.8f))
                    Gap(4)
                    SmallPill("Start session", c) { onNavigate("session") }
                } else {
                    val next = plan.minByOrNull { (it.dayOfWeek - cal.get(Calendar.DAY_OF_WEEK) + 7) % 7 }
                    Text("Rest day", style = MaterialTheme.typography.titleMedium, color = c)
                    if (next != null) Text("Next: ${dayName(next.dayOfWeek)}", style = MaterialTheme.typography.bodySmall, color = c.copy(alpha = 0.8f))
                }
            }
            // Habits tile
            Tile(Modifier.weight(1f).fillMaxHeight(), scheme.secondaryContainer, scheme.onSecondaryContainer, "\uD83D\uDD25", "Habits", onClick = { onNavigate("habits") }) {
                val c = scheme.onSecondaryContainer
                Row(verticalAlignment = Alignment.Bottom) {
                    CountUpText(habitsDone, MaterialTheme.typography.headlineMedium, c)
                    Text(" of ${schedToday.size}", style = MaterialTheme.typography.bodyMedium, color = c.copy(alpha = 0.8f), modifier = Modifier.padding(bottom = 4.dp))
                }
                TileBar(if (schedToday.isEmpty()) 0f else habitsDone.toFloat() / schedToday.size, c, c.copy(alpha = 0.2f))
                val best = habits.maxOfOrNull { it.streak } ?: 0
                if (best > 0) Text("Best streak: $best days", style = MaterialTheme.typography.bodySmall, color = c.copy(alpha = 0.8f))
            }
        }
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            // Tasks tile
            Tile(Modifier.weight(1f).fillMaxHeight(), scheme.surfaceVariant, scheme.onSurfaceVariant, "\u2705", "Tasks", onClick = { onNavigate("todo") }) {
                val c = scheme.onSurfaceVariant
                Row(verticalAlignment = Alignment.Bottom) {
                    CountUpText(openTasks.size, MaterialTheme.typography.headlineMedium, c)
                    Text(" left", style = MaterialTheme.typography.bodyMedium, color = c.copy(alpha = 0.8f), modifier = Modifier.padding(bottom = 4.dp))
                }
                val top = openTasks.firstOrNull()
                Text(top?.title ?: "All clear", style = MaterialTheme.typography.bodySmall, color = c.copy(alpha = 0.8f), maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
            // Water tile
            Tile(Modifier.weight(1f).fillMaxHeight(), scheme.surfaceVariant, scheme.onSurfaceVariant, "\uD83D\uDCA7", "Water", onClick = null) {
                val c = scheme.onSurfaceVariant
                Text("%.1f of %.1f L".format(water / 1000f, targets.waterL), style = MaterialTheme.typography.titleMedium, color = c)
                TileBar(water.toFloat() / targetMl, scheme.tertiary, c.copy(alpha = 0.15f))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SmallPill("+250", scheme.tertiary) { haptic(); water = IntakeLog.addWater(context, 250); scope.launch { IntakeLog.syncWaterHabit(context, targetMl) } }
                    SmallPill("+500", scheme.tertiary) { haptic(); water = IntakeLog.addWater(context, 500); scope.launch { IntakeLog.syncWaterHabit(context, targetMl) } }
                }
            }
        }

        run {
            var xp by remember { mutableStateOf<XpState?>(null) }
            androidx.compose.runtime.LaunchedEffect(Unit) {
                val s = Gamification.refresh(context)
                xp = s
                if (s.newBadges.isNotEmpty()) {
                    Confetti.fire()
                    android.widget.Toast.makeText(context, "Badge unlocked: " + s.newBadges.joinToString { it.title }, android.widget.Toast.LENGTH_LONG).show()
                }
            }
            xp?.let { s ->
                SectionCard("Level ${s.level} \u00b7 ${s.title}", "Rewards", { onNavigate("rewards") }) {
                    TileBar(s.xpInLevel.toFloat() / s.levelSpan, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                    Text("${s.xpInLevel} / ${s.levelSpan} XP \u00b7 ${s.badges.count { it.unlocked }} of ${s.badges.size} badges", style = MaterialTheme.typography.bodySmall)
                }
            }
            val todayClasses = remember { Timetable.classesOn(context, cal.get(Calendar.DAY_OF_WEEK)) }
            if (todayClasses.isNotEmpty()) {
                var recs by remember { mutableStateOf(Timetable.attendance(context)) }
                val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
                SectionCard("Classes today", "Timetable", { onNavigate("timetable") }) {
                    todayClasses.take(4).forEach { slot ->
                        val st = Timetable.statusOn(recs, slot.subject, todayEpochDay())
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(fmtMin(slot.startMin) + "  " + slot.subject + (if (slot.room.isNotBlank()) "  (${slot.room})" else ""), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            when {
                                st == true -> Text(L.t("Present"), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                                st == false -> Text(L.t("Absent"), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelLarge)
                                nowMin >= slot.startMin -> Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    SmallPill("Present", MaterialTheme.colorScheme.primary) { haptic(); Timetable.mark(context, slot.subject, todayEpochDay(), true); recs = Timetable.attendance(context) }
                                    SmallPill("Absent", MaterialTheme.colorScheme.error) { haptic(); Timetable.mark(context, slot.subject, todayEpochDay(), false); recs = Timetable.attendance(context) }
                                }
                            }
                        }
                    }
                }
            }
            val flashAll = remember { Flash.all(context) }
            if (flashAll.isNotEmpty()) {
                val dueN = flashAll.count { it.due <= todayEpochDay() }
                SectionCard("Flashcards", if (dueN > 0) "Review" else "Open", { FlashRequest.autoStart = dueN > 0; onNavigate("cards") }) {
                    Text(if (dueN > 0) "$dueN cards due today" else "All caught up", style = MaterialTheme.typography.bodyMedium)
                }
            }
            val exam = remember { Exams.next(context) }
            var examMode by remember { mutableStateOf(ExamMode.enabled(context)) }
            androidx.compose.runtime.LaunchedEffect(examMode) { ExamMode.syncRevision(context) }
            if (exam != null) {
                val d = exam.daysLeft()
                SectionCard(
                    exam.subject + " " + (when (d) { 0L -> "exam is today"; 1L -> "exam is tomorrow"; else -> "exam in $d days" }),
                    "Open", { onNavigate("exams") }
                ) {
                    if (exam.topics.isNotEmpty()) {
                        TileBar(exam.fraction, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        Text("${exam.doneCount} of ${exam.topics.size} topics done" + (if (exam.topicsPerDay() > 0) " \u00b7 aim for ${exam.topicsPerDay()} a day" else ""), style = MaterialTheme.typography.bodySmall)
                    } else Text(L.t("Add your syllabus topics to get a daily target."), style = MaterialTheme.typography.bodySmall)
                    if (d <= 7) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            androidx.compose.material3.Switch(checked = examMode, onCheckedChange = { on -> examMode = on; scope.launch { ExamMode.set(context, on) } })
                            Text(L.t("Exam-week mode"), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            val study = remember { StudyLog.all(context) }
            SectionCard("Focus timer", "Open", { onNavigate("focus") }) {
                Text("${StudyLog.minutesOn(study, todayEpochDay())} min studied today \u00b7 ${StudyLog.weekMinutes(study)} min this week", style = MaterialTheme.typography.bodyMedium)
            }
        }

        SectionCard("Habits  $habitsDone/${schedToday.size}", "All", { onNavigate("habits") }) {
            if (habits.isEmpty()) Text(L.t("No habits yet."), style = MaterialTheme.typography.bodySmall)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                if (schedToday.isNotEmpty()) DailyProgressRing(done = habitsDone, total = schedToday.size, ringSize = 72.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    schedToday.take(5).forEach { h ->
                        Text(
                            (if (h.doneToday) "\u2713 " else "\u25CB ") + h.habit.name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (h.doneToday) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.fillMaxWidth()
                                .semantics { contentDescription = h.habit.name + if (h.doneToday) ", done" else ", not done"; role = Role.Checkbox }
                                .clickable { habitVm.toggleToday(h) }.heightIn(min = 44.dp).padding(vertical = 10.dp)
                        )
                    }
                }
            }
        }

        SectionCard("Tasks  ${openTasks.size} left", "All", { onNavigate("todo") }) {
            if (openTasks.isEmpty()) Text(L.t("All clear"), style = MaterialTheme.typography.bodyMedium)
            openTasks.take(4).forEach { t ->
                Text(
                    "\u25CB " + t.title,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.fillMaxWidth()
                        .semantics { contentDescription = t.title + ", not done"; role = Role.Checkbox }
                        .clickable { todoVm.toggle(t) }.heightIn(min = 44.dp).padding(vertical = 10.dp)
                )
            }
        }

        if (setupDone) {
            SectionCard("Protein", "", {}) {
                Text("$protein / ${targets.proteinG} g", style = MaterialTheme.typography.bodyMedium)
                LinearProgressIndicator(progress = { (protein.toFloat() / targets.proteinG.coerceAtLeast(1)).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { haptic(); protein = IntakeLog.addProtein(context, -10) }) { Text("-10") }
                    Button(onClick = { haptic(); protein = IntakeLog.addProtein(context, 10) }) { Text(L.t("+10 g")) }
                    Button(onClick = { haptic(); protein = IntakeLog.addProtein(context, 25) }) { Text(L.t("+25 g")) }
                }
            }
        }

        var health by remember { mutableStateOf<HealthToday?>(null) }
        androidx.compose.runtime.LaunchedEffect(Unit) {
            val perms = HealthSteps.grantedSet(context)
            if (perms.isNotEmpty()) {
                val s = if (HealthSteps.STEPS in perms) HealthSteps.today(context) else null
                val k = if (HealthSteps.CALORIES in perms) HealthSteps.activeKcalToday(context) else null
                val sl = if (HealthSteps.SLEEP in perms) HealthSteps.sleepMinutes(context) else null
                if (HealthSteps.WEIGHT in perms) HealthSteps.recentWeightKg(context)?.let { w ->
                    val last = WeightLog.all(context).lastOrNull()
                    if (last == null || last.first < todayEpochDay() || kotlin.math.abs(last.second - w) > 0.05) WeightLog.add(context, w)
                }
                if (s != null) HealthSteps.syncWalkHabit(context, s)
                health = HealthToday(s, k, sl)
            }
        }
        health?.let { h ->
            if (h.steps != null || h.kcal != null || h.sleepMin != null) {
                SectionCard("From your health app", "", {}) {
                    h.steps?.let { Text("%,d steps".format(it), fontWeight = FontWeight.SemiBold) }
                    h.kcal?.let { Text("$it active kcal burned", style = MaterialTheme.typography.bodyMedium) }
                    h.sleepMin?.let { Text("Sleep: %dh %02dm".format(it / 60, it % 60), style = MaterialTheme.typography.bodyMedium) }
                }
            }
        }

        if (nextAlarm != null) {
            SectionCard("Next alarm", "Edit", { onNavigate("alarm") }) {
                Text("%02d:%02d \u00b7 ${nextAlarm.label}".format(nextAlarm.wakeHour, nextAlarm.wakeMinute), fontWeight = FontWeight.SemiBold)
            }
        }

        if (setupDone) {
            val t = computeTargets(pf)
            Text("Today's aim: ${t.waterL} L water \u00b7 ${t.proteinG} g protein \u00b7 ~${t.calories} kcal", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
        }

        BannerAd()
        androidx.compose.foundation.layout.Spacer(Modifier.height(72.dp))
    }
}
