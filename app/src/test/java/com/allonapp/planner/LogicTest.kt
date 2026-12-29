package com.allonapp.planner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProjectsTest {
    @Test fun extractsTagAndCleansTitle() {
        assertEquals("Finish report" to "college", Projects.parse("Finish report #college"))
    }

    @Test fun tagInTheMiddle() {
        assertEquals("Buy milk today" to "home", Projects.parse("Buy #home milk today"))
    }

    @Test fun tagIsLowercased() {
        assertEquals("Call Sam" to "work", Projects.parse("Call Sam #Work"))
    }

    @Test fun noTagLeavesTitleAlone() {
        assertEquals("Plain task" to "", Projects.parse("  Plain task "))
    }

    @Test fun hashInsideWordIsNotATag() {
        assertEquals("Learn C# basics" to "", Projects.parse("Learn C# basics"))
    }

    @Test fun onlyFirstTagIsUsed() {
        val (title, tag) = Projects.parse("Plan #trip #fun")
        assertEquals("trip", tag)
        assertTrue(title.startsWith("Plan"))
    }

    @Test fun tagOnlyGivesEmptyTitle() {
        assertEquals("" to "solo", Projects.parse("#solo"))
    }
}

class Sm2Test {
    private val card = Flashcard(id = 1, deck = "d", front = "f", back = "b")

    @Test fun againResetsRepsAndAddsLapse() {
        val c = Sm2.next(card.copy(reps = 4, intervalDays = 10), Rating.AGAIN, today = 100)
        assertEquals(0, c.reps)
        assertEquals(1, c.lapses)
        assertEquals(0, c.intervalDays)
        assertEquals(100L, c.due)
    }

    @Test fun goodProgressesOneThreeThenGrows() {
        val c1 = Sm2.next(card, Rating.GOOD, 0)
        assertEquals(1, c1.intervalDays)
        val c2 = Sm2.next(c1, Rating.GOOD, 1)
        assertEquals(3, c2.intervalDays)
        val c3 = Sm2.next(c2, Rating.GOOD, 4)
        assertTrue(c3.intervalDays > 3)
    }

    @Test fun easeNeverDropsBelowFloor() {
        var c = card
        repeat(20) { c = Sm2.next(c, Rating.AGAIN, 0) }
        assertTrue(c.ease >= 1.3)
    }

    @Test fun easyBeatsGood() {
        val g = Sm2.next(card, Rating.GOOD, 0).intervalDays
        val e = Sm2.next(card, Rating.EASY, 0).intervalDays
        assertTrue(e > g)
    }

    @Test fun dueIsTodayPlusInterval() {
        val c = Sm2.next(card, Rating.GOOD, 50)
        assertEquals(50L + c.intervalDays, c.due)
    }
}

class ScheduleTest {
    @Test fun epochDayZeroIsThursday() {
        assertTrue(isScheduled(1 shl 4, 0))
        assertFalse(isScheduled(1 shl 0, 0))
    }

    @Test fun nextDayIsFriday() {
        assertTrue(isScheduled(1 shl 5, 1))
    }

    @Test fun everyDayMaskMatchesAllDays() {
        for (d in 0L..20L) assertTrue(isScheduled(127, d))
    }

    @Test fun emptyMaskMatchesNothing() {
        for (d in 0L..20L) assertFalse(isScheduled(0, d))
    }

    @Test fun weeklyPatternRepeats() {
        val mask = (1 shl 1) or (1 shl 3)
        for (d in 0L..30L) assertEquals(isScheduled(mask, d), isScheduled(mask, d + 7))
    }
}

class FormatTest {
    @Test fun fmtMinPadsAndWraps() {
        assertEquals("00:00", fmtMin(0))
        assertEquals("07:05", fmtMin(7 * 60 + 5))
        assertEquals("23:59", fmtMin(23 * 60 + 59))
    }
}

class BackupCryptoTest {
    private val plain = """{"v":1,"todos":[]}"""

    @org.junit.Test fun roundTrip() {
        val enc = BackupCrypto.encrypt(plain, "correct horse")
        assertTrue(BackupCrypto.isEncrypted(enc))
        assertEquals(plain, BackupCrypto.decrypt(enc, "correct horse"))
    }

    @org.junit.Test fun wrongPassphraseFails() {
        val enc = BackupCrypto.encrypt(plain, "correct horse")
        try {
            BackupCrypto.decrypt(enc, "battery staple")
            org.junit.Assert.fail("should not decrypt")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("Wrong passphrase"))
        }
    }

    @org.junit.Test fun plainBackupIsNotEncrypted() {
        assertFalse(BackupCrypto.isEncrypted(plain))
    }

    @org.junit.Test fun ciphertextDiffersEachTime() {
        assertFalse(BackupCrypto.encrypt(plain, "pass1234") == BackupCrypto.encrypt(plain, "pass1234"))
    }

    @org.junit.Test fun envelopeHidesContent() {
        assertFalse(BackupCrypto.encrypt(plain, "pass1234").contains("todos"))
    }
}

class CsvTest {
    @Test fun plainCellUntouched() = assertEquals("hello", Csv.cell("hello"))

    @Test fun commaAndQuoteAreQuoted() {
        assertEquals("\"a,b\"", Csv.cell("a,b"))
        assertEquals("\"say \"\"hi\"\"\"", Csv.cell("say \"hi\""))
    }

    @Test fun newlinesBecomeSpaces() = assertEquals("a b", Csv.cell("a\nb"))

    @Test fun formulaCellsAreDefused() {
        assertEquals("'=SUM(A1)", Csv.cell("=SUM(A1)"))
        assertEquals("'@cmd", Csv.cell("@cmd"))
        assertEquals("'-1", Csv.cell("-1"))
    }

    @Test fun rowJoinsWithCommas() = assertEquals("a,\"b,c\",d", Csv.row("a", "b,c", "d"))
}

class GoogleWeatherParseTest {
    private fun hourJson(hours: Int, deg: Double, unit: String = "CELSIUS", pct: Int? = 0, text: String? = "Sunny"): String {
        val precip = if (pct == null) "" else ""","precipitation":{"probability":{"percent":$pct,"type":"RAIN"}}"""
        val cond = if (text == null) "" else ""","weatherCondition":{"description":{"text":"$text","languageCode":"en"},"type":"CLEAR"}"""
        return """{"interval":{"startTime":"2025-02-06T23:00:00Z","endTime":"2025-02-07T00:00:00Z"},"displayDateTime":{"year":2025,"month":2,"day":6,"hours":$hours,"utcOffset":"-28800s"},"isDaytime":true$cond,"temperature":{"degrees":$deg,"unit":"$unit"}$precip}"""
    }

    private fun body(vararg h: String) = """{"forecastHours":[${h.joinToString(",")}],"timeZone":{"id":"America/Los_Angeles"}}"""

    @Test fun picksTheRequestedHour() {
        val f = parseGoogleHourly(body(hourJson(15, 12.7), hourJson(16, 13.1), hourJson(17, 14.3)), 16)!!
        assertEquals(13.1, f.tempC, 0.001)
        assertEquals(0, f.precipProbPercent)
        assertEquals("Sunny", f.description)
    }

    @Test fun heavyRainWording() = assertEquals("Heavy rain likely", parseGoogleHourly(body(hourJson(6, 20.0, pct = 80)), 6)!!.description)

    @Test fun possibleRainWording() = assertEquals("Rain possible", parseGoogleHourly(body(hourJson(6, 20.0, pct = 45)), 6)!!.description)

    @Test fun hourNotInListGivesNull() = assertEquals(null, parseGoogleHourly(body(hourJson(15, 12.0)), 3))

    @Test fun fahrenheitIsConverted() = assertEquals(10.0, parseGoogleHourly(body(hourJson(7, 50.0, unit = "FAHRENHEIT")), 7)!!.tempC, 0.001)

    @Test fun missingPrecipitationMeansZero() = assertEquals(0, parseGoogleHourly(body(hourJson(7, 20.0, pct = null)), 7)!!.precipProbPercent)

    @Test fun missingConditionTextFallsBack() = assertEquals("Clear enough", parseGoogleHourly(body(hourJson(7, 20.0, text = null)), 7)!!.description)

    @Test fun missingTemperatureGivesNull() {
        val noTemp = """{"displayDateTime":{"hours":7},"precipitation":{"probability":{"percent":10}}}"""
        assertEquals(null, parseGoogleHourly(body(noTemp), 7))
    }

    @Test fun errorBodyGivesNull() = assertEquals(null, parseGoogleHourly("""{"error":{"code":403,"message":"denied"}}""", 7))
}


class WorkoutMusicLinkTest {
    @Test fun acceptsSpotifyLinks() {
        assertTrue(WorkoutMusic.isValid(""))
        assertTrue(WorkoutMusic.isValid("https://open.spotify.com/playlist/37i9dQZF1DX70RN3TfWWJh?si=abc"))
        assertTrue(WorkoutMusic.isValid("  https://open.spotify.com/playlist/abc  "))
        assertTrue(WorkoutMusic.isValid("spotify:playlist:37i9dQZF1DX70RN3TfWWJh"))
    }

    @Test fun rejectsEverythingElse() {
        val bad = listOf(
            "javascript:alert(1)", "intent://scan/#Intent;scheme=zxing;end", "file:///sdcard/secret.txt", "content://contacts/people",
            "tel:112", "sms:112", "http://open.spotify.com/playlist/x", "https://open.spotify.com.evil.com/x",
            "https://evil.com/?u=https://open.spotify.com/x", "ftp://open.spotify.com/x", "open.spotify.com/playlist/x"
        )
        for (b in bad) assertFalse("should reject: $b", WorkoutMusic.isValid(b))
    }
}


class DayPlannerTest {
    private val wake = 7 * 60
    private val bed = 23 * 60

    private fun input(now: Int, fixed: List<PlanBlock> = emptyList(), tasks: List<FlexItem> = emptyList(), habits: List<FlexItem> = emptyList()) =
        PlanInput(nowMin = now, wakeMin = wake, bedMin = bed, windDownMin = 30, fixed = fixed, tasks = tasks, habits = habits)

    @Test fun emptyDayOnlyHasWindDown() {
        val p = DayPlanner.plan(input(8 * 60))
        assertEquals(1, p.blocks.size)
        assertEquals(BlockKind.WIND_DOWN, p.blocks[0].kind)
        assertEquals(22 * 60 + 30, p.blocks[0].startMin)
    }

    @Test fun taskAvoidsAnEvent() {
        val ev = PlanBlock(10 * 60, 11 * 60, "Meeting", BlockKind.EVENT, true)
        val p = DayPlanner.plan(input(9 * 60 + 50, listOf(ev), listOf(FlexItem("Report", 30))))
        val task = p.blocks.first { it.kind == BlockKind.TASK }
        assertEquals(11 * 60, task.startMin)
        assertEquals(11 * 60 + 30, task.endMin)
    }

    @Test fun highPriorityComesFirst() {
        val p = DayPlanner.plan(input(9 * 60, tasks = listOf(FlexItem("Normal", 30, 0), FlexItem("Urgent", 30, 2))))
        val tasks = p.blocks.filter { it.kind == BlockKind.TASK }
        assertEquals("Urgent", tasks[0].title)
        assertEquals("Normal", tasks[1].title)
        assertEquals(9 * 60 + 35, tasks[1].startMin)
    }

    @Test fun overdueBeatsNormalAtSamePriority() {
        val p = DayPlanner.plan(input(9 * 60, tasks = listOf(FlexItem("Fresh", 30), FlexItem("Late", 30, overdue = true))))
        assertEquals("Late", p.blocks.first { it.kind == BlockKind.TASK }.title)
    }

    @Test fun finishedEventsAreDropped() {
        val old = PlanBlock(8 * 60, 9 * 60, "Gym", BlockKind.EVENT, true)
        assertEquals(0, DayPlanner.plan(input(10 * 60, listOf(old))).blocks.count { it.kind == BlockKind.EVENT })
    }

    @Test fun itemThatDoesNotFitIsReported() {
        val p = DayPlanner.plan(input(21 * 60 + 40, tasks = listOf(FlexItem("Big job", 60))))
        assertEquals(listOf("Big job"), p.unscheduled)
        assertEquals(0, p.blocks.count { it.kind == BlockKind.TASK })
    }

    @Test fun habitsComeAfterTasks() {
        val p = DayPlanner.plan(input(9 * 60, tasks = listOf(FlexItem("Task", 30)), habits = listOf(FlexItem("Stretch 10 min", 10))))
        val flex = p.blocks.filter { it.kind == BlockKind.TASK || it.kind == BlockKind.HABIT }
        assertEquals(BlockKind.TASK, flex[0].kind)
        assertEquals(BlockKind.HABIT, flex[1].kind)
    }

    @Test fun nowIsRoundedUpToTheNextQuarterHour() {
        assertEquals(9 * 60 + 15, DayPlanner.roundUp(9 * 60 + 1))
        assertEquals(9 * 60, DayPlanner.roundUp(9 * 60))
        val p = DayPlanner.plan(input(9 * 60 + 1, tasks = listOf(FlexItem("A", 30))))
        assertEquals(9 * 60 + 15, p.blocks.first { it.kind == BlockKind.TASK }.startMin)
    }

    @Test fun nothingIsPlannedBeforeWakeTime() {
        val p = DayPlanner.plan(input(5 * 60, tasks = listOf(FlexItem("A", 30))))
        assertEquals(wake, p.blocks.first { it.kind == BlockKind.TASK }.startMin)
    }

    @Test fun bedtimeAfterMidnightPlansUntilMidnightWithoutWindDown() {
        val p = DayPlanner.plan(PlanInput(nowMin = 20 * 60, wakeMin = wake, bedMin = 60, windDownMin = 30, tasks = listOf(FlexItem("A", 30))))
        assertEquals(0, p.blocks.count { it.kind == BlockKind.WIND_DOWN })
        assertEquals(1, p.blocks.count { it.kind == BlockKind.TASK })
    }

    @Test fun summaryListsTheNextThreeThings() {
        val p = DayPlan(listOf(
            PlanBlock(600, 660, "Meeting", BlockKind.EVENT, true), PlanBlock(660, 690, "Report", BlockKind.TASK, false),
            PlanBlock(1020, 1080, "Workout", BlockKind.WORKOUT, true), PlanBlock(1100, 1110, "Read", BlockKind.HABIT, false),
            PlanBlock(1350, 1380, "Wind down", BlockKind.WIND_DOWN, true)), emptyList())
        assertEquals("10:00 Meeting, then 11:00 Report, then 17:00 Workout.", DayPlanner.summary(p))
        assertEquals("Nothing planned yet.", DayPlanner.summary(DayPlan(emptyList(), emptyList())))
    }
}


class QuestsTest {
    private val none = QuestStats(0, 0, 0, 0)

    @Test fun alwaysThreeDistinctTypes() {
        for (day in 20000L..20040L) {
            val q = Quests.pick(day, "general")
            assertEquals(3, q.size)
            assertEquals(3, q.map { it.type }.distinct().size)
        }
    }

    @Test fun sameDayGivesSameQuests() = assertEquals(Quests.pick(20100L, "muscle"), Quests.pick(20100L, "muscle"))

    @Test fun differentDaysVary() {
        val sets = (20000L..20015L).map { Quests.pick(it, "general").map { q -> q.id } }.distinct()
        assertTrue(sets.size > 3)
    }

    @Test fun fitnessGoalsAlwaysIncludeAWorkout() {
        for (goal in listOf("muscle", "strength", "fat_loss", "endurance"))
            for (day in 20000L..20040L) assertTrue("no workout quest on $day for $goal", Quests.pick(day, goal).any { it.type == QuestType.WORKOUT })
    }

    @Test fun progressIsCappedForDisplay() {
        val l = QuestLine(QuestDef("t2", QuestType.TASKS, 2, "x", 10), 5, false)
        assertEquals(2, l.shown)
        assertTrue(l.complete)
        assertFalse(QuestLine(QuestDef("t2", QuestType.TASKS, 2, "x", 10), 1, false).complete)
    }

    @Test fun progressReadsTheRightCounter() {
        val s = QuestStats(tasks = 3, habits = 1, workouts = 2, focusMin = 40)
        assertEquals(3, Quests.progress(QuestDef("a", QuestType.TASKS, 1, "", 1), s))
        assertEquals(1, Quests.progress(QuestDef("a", QuestType.HABITS, 1, "", 1), s))
        assertEquals(2, Quests.progress(QuestDef("a", QuestType.WORKOUT, 1, "", 1), s))
        assertEquals(40, Quests.progress(QuestDef("a", QuestType.FOCUS, 1, "", 1), s))
    }

    @Test fun maskResetsOnANewDay() {
        val stored = Quests.encodeMask(20100L, 5)
        assertEquals(5, Quests.parseMask(stored, 20100L))
        assertEquals(0, Quests.parseMask(stored, 20101L))
        assertEquals(0, Quests.parseMask(null, 20100L))
        assertEquals(0, Quests.parseMask("garbage", 20100L))
    }

    @Test fun payoutIsZeroUntilCompleteAndOnlyOnce() {
        val defs = Quests.pick(20000L, "general")
        val notDone = Quests.lines(defs, none, 0)
        assertEquals(0, Quests.payout(notDone, 0))
        val big = QuestStats(99, 99, 99, 999)
        assertEquals(defs[0].xp, Quests.payout(Quests.lines(defs, big, 0), 0))
        assertEquals(0, Quests.payout(Quests.lines(defs, big, 1), 0))
    }

    @Test fun lastClaimAddsTheBonus() {
        val defs = Quests.pick(20000L, "general")
        val big = QuestStats(99, 99, 99, 999)
        val lines = Quests.lines(defs, big, 0b011)
        assertEquals(defs[2].xp + Quests.ALL_BONUS, Quests.payout(lines, 2))
        assertEquals(defs[0].xp, Quests.payout(Quests.lines(defs, big, 0), 0))
    }
}


class CsvImportTest {
    private fun parse(s: String) = CsvParser.parse(s)

    @Test fun parsesQuotesCommasAndLineBreaks() {
        val rows = parse("a,\"b,c\",\"say \"\"hi\"\"\"\r\nx,\"two\nlines\",z\n")
        assertEquals(2, rows.size)
        assertEquals(listOf("a", "b,c", "say \"hi\""), rows[0])
        assertEquals(listOf("x", "two\nlines", "z"), rows[1])
    }

    @Test fun ignoresBomAndBlankLines() {
        val rows = parse("\uFEFFtitle\n\n  \nBuy milk\n")
        assertEquals(listOf(listOf("title"), listOf("Buy milk")), rows)
    }

    @Test fun lastLineWithoutNewlineIsKept() = assertEquals(2, parse("title\nOne").size)

    @Test fun unguardRemovesOnlyTheExportApostrophe() {
        assertEquals("=SUM(A1)", TaskCsv.unguard("'=SUM(A1)"))
        assertEquals("@home", TaskCsv.unguard("'@home"))
        assertEquals("'hello", TaskCsv.unguard("'hello"))
        assertEquals("it's", TaskCsv.unguard("it's"))
    }

    @Test fun columnOrderDoesNotMatterAndUnknownColumnsAreIgnored() {
        val m = TaskCsv.map(parse("extra,status,TITLE,project\nzzz,done,Pay rent,#Home\n"))
        assertEquals(1, m.tasks.size)
        assertEquals("Pay rent", m.tasks[0].title)
        assertEquals("home", m.tasks[0].project)
        assertTrue(m.tasks[0].done)
    }

    @Test fun fileWithoutTitleColumnIsRejected() {
        assertTrue(TaskCsv.map(parse("name2,x\na,b\n")).missingTitleColumn)
        assertTrue(TaskCsv.map(emptyList()).missingTitleColumn)
    }

    @Test fun rowsWithoutATitleAreSkipped() {
        val m = TaskCsv.map(parse("title,project\n,home\nReal,home\n"))
        assertEquals(1, m.tasks.size)
        assertEquals(1, m.skippedNoTitle)
    }

    @Test fun priorityStatusAndRepeatAreRead() {
        val m = TaskCsv.map(parse("title,status,priority,repeat,due\nA,open,high,daily,2026-11-20 09:30\nB,completed,normal,weekly,2026-11-21 08:00\nC,open,normal,daily,\n"))
        assertTrue(m.tasks[0].high); assertFalse(m.tasks[0].done); assertEquals(1, m.tasks[0].repeat)
        assertFalse(m.tasks[1].high); assertTrue(m.tasks[1].done); assertEquals(2, m.tasks[1].repeat)
        assertEquals(0, m.tasks[2].repeat)
    }

    @Test fun badDatesAreCountedNotFatal() {
        val m = TaskCsv.map(parse("title,due\nA,not a date\nB,2026-13-45 99:99\nC,2026-11-20 09:30\n"))
        assertEquals(3, m.tasks.size)
        assertEquals(2, m.badDates)
        assertEquals(null, m.tasks[0].dueMs)
        assertTrue(m.tasks[2].dueMs != null)
    }

    @Test fun datesRoundTripToTheMinute() {
        val ms = TaskCsv.parseDate("2026-11-20 09:30")!!
        val back = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US).format(java.util.Date(ms))
        assertEquals("2026-11-20 09:30", back)
        assertTrue(TaskCsv.parseDate("2026-11-20") != null)
    }

    @Test fun controlCharactersAndLongTitlesAreCleaned() {
        assertEquals("a b", TaskCsv.clean("a\u0000\u0007b"))
        assertEquals(TaskCsv.MAX_TITLE, TaskCsv.clean("x".repeat(500)).length)
        assertEquals("a b c", TaskCsv.clean("  a   b\tc  "))
    }

    @Test fun projectIsCleanedLikeATag() {
        assertEquals("college", TaskCsv.cleanProject("#College!"))
        assertEquals("", TaskCsv.cleanProject("  "))
        assertEquals(20, TaskCsv.cleanProject("a".repeat(50)).length)
    }

    @Test fun rowLimitIsApplied() {
        val big = "title\n" + (1..(TaskCsv.MAX_ROWS + 10)).joinToString("\n") { "t$it" }
        val m = TaskCsv.map(parse(big))
        assertTrue(m.tooMany)
        assertEquals(TaskCsv.MAX_ROWS, m.tasks.size)
    }

    @Test fun ourOwnExportImportsBackIdentically() {
        val head = Csv.row("title", "project", "status", "due", "priority", "repeat", "created", "completed", "subtask_of")
        val titles = listOf("Plain task", "Has, comma", "Say \"hi\"", "=SUM(A1)", "@home call", "-5 degrees", "two\nlines")
        val file = head + "\r\n" + titles.joinToString("") { Csv.row(it, "work", "open", "2026-11-20 09:30", "high", "daily", "", "", "") + "\r\n" }
        val m = TaskCsv.map(parse(file))
        assertEquals(titles.size, m.tasks.size)
        assertEquals(listOf("Plain task", "Has, comma", "Say \"hi\"", "=SUM(A1)", "@home call", "-5 degrees", "two lines"), m.tasks.map { it.title })
        assertTrue(m.tasks.all { it.high && it.repeat == 1 && it.project == "work" && it.dueMs != null })
    }
}


class WidgetTextTest {
    @Test fun restDay() = assertEquals(WidgetText.Lines("Rest day", "3 workout days this week"), WidgetText.workout(null, null, false, 3))

    @Test fun oneWorkoutDayIsSingular() = assertEquals("1 workout day this week", WidgetText.workout(null, null, false, 1).sub)

    @Test fun workoutWithATime() =
        assertEquals(WidgetText.Lines("Push day", "Today at 07:05. 2 workout days this week"), WidgetText.workout("Push day", 7 * 60 + 5, false, 2))

    @Test fun workoutWithoutATime() = assertEquals("Today. 0 workout days this week", WidgetText.workout("Legs", null, false, 0).sub)

    @Test fun finishedWorkout() =
        assertEquals(WidgetText.Lines("Workout done", "Push day. 4 workout days this week"), WidgetText.workout("Push day", 420, true, 4))

    @Test fun streakWording() {
        assertEquals("No streak yet", WidgetText.streak(1, "Rookie", 0, 0, 0).headline)
        assertEquals("1 day streak", WidgetText.streak(1, "Rookie", 1, 0, 0).headline)
        assertEquals("12 day streak", WidgetText.streak(5, "Iron Regular", 12, 3, 5).headline)
    }

    @Test fun streakSubLine() {
        assertEquals("Level 5 Iron Regular. 3 of 5 habits done today", WidgetText.streak(5, "Iron Regular", 12, 3, 5).sub)
        assertEquals("Level 2 Rookie. No habits today", WidgetText.streak(2, "Rookie", 4, 0, 0).sub)
    }
}

class NextRingTest {
    private fun at(day: Int, h: Int, m: Int) = java.util.GregorianCalendar(2027, 0, day, h, m, 0)
    private fun check(now: java.util.Calendar, h: Int, m: Int, day: Int) =
        org.junit.Assert.assertEquals(at(day, h, m).timeInMillis, nextRingAfterFiring(now, h, m).timeInMillis)

    @org.junit.Test fun onTimeRingsTomorrow() = check(at(5, 7, 0), 7, 0, 6)
    @org.junit.Test fun earlyRingSkipsSameMorning() = check(at(5, 6, 30), 7, 0, 6)
    @org.junit.Test fun lateDeliveryRingsTomorrow() = check(at(5, 7, 20), 7, 0, 6)
    @org.junit.Test fun earlyRingBeforeMidnight() = check(at(5, 23, 50), 0, 15, 7)
}
