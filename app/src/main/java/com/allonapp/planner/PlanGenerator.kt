package com.allonapp.planner

import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

data class Exercise(
    val name: String,
    val group: String,
    val tier: Int,
    val level: Int,
    val anim: String,
    val cue: String,
    val avoid: Set<String> = emptySet(),
    val timed: Boolean = false
)

data class PlanItem(
    val name: String,
    val sets: Int,
    val reps: Int,
    val restSec: Int,
    val timed: Boolean,
    val anim: String,
    val cue: String
)

data class PlanDay(val dayOfWeek: Int, val title: String, val items: List<PlanItem>) {
    val approxMinutes: Int get() = items.sumOf { it.sets * 2 } + 5
}

data class Targets(val calories: Int, val proteinG: Int, val waterL: Double)

val EXERCISES = listOf(
    Exercise("Bodyweight Squat", "quads", 0, 0, "SQUAT", "Chest up, hips back, knees track toes", setOf("knee")),
    Exercise("Reverse Lunge", "quads", 0, 1, "LUNGE", "Step back, drop back knee, push through front heel", setOf("knee")),
    Exercise("Calf Raise", "quads", 0, 0, "CALF", "Rise high on toes, slow lower"),
    Exercise("Glute Bridge", "hams", 0, 0, "BRIDGE", "Drive through heels, squeeze glutes at top"),
    Exercise("Knee Push-up", "chest", 0, 0, "PUSHUP", "Body straight from knees to head, chest to floor", setOf("shoulder")),
    Exercise("Push-up", "chest", 0, 1, "PUSHUP", "Elbows 45 degrees, full range, core tight", setOf("shoulder")),
    Exercise("Superman", "back", 0, 0, "SUPERMAN", "Lift chest and legs together, pause, lower slowly", setOf("back")),
    Exercise("Plank", "core", 0, 0, "PLANK", "Straight line head to heels, brace abs", timed = true),
    Exercise("Crunch", "core", 0, 0, "CRUNCH", "Curl ribs toward hips, keep neck relaxed"),
    Exercise("Mountain Climbers", "cardio", 0, 1, "CLIMBER", "Hips low, drive knees fast", setOf("shoulder"), timed = true),
    Exercise("High Knees", "cardio", 0, 0, "HIGHKNEES", "Knees to hip height, pump arms", setOf("knee"), timed = true),

    Exercise("Goblet Squat", "quads", 1, 0, "SQUAT", "Hold weight at chest, sit between hips", setOf("knee")),
    Exercise("Dumbbell Lunge", "quads", 1, 1, "LUNGE", "Dumbbells at sides, torso upright", setOf("knee")),
    Exercise("Romanian Deadlift", "hams", 1, 1, "HINGE", "Push hips back, flat back, feel hamstrings", setOf("back")),
    Exercise("Dumbbell Chest Press", "chest", 1, 0, "CHESTPRESS", "Lower to chest level, press up and in", setOf("shoulder")),
    Exercise("Dumbbell Row", "back", 1, 0, "ROW", "Flat back, pull elbow to hip", setOf("back")),
    Exercise("Dumbbell Shoulder Press", "shoulders", 1, 0, "PRESS", "Press overhead, ribs down, don't arch", setOf("shoulder")),
    Exercise("Dumbbell Curl", "arms", 1, 0, "CURL", "Elbows pinned to sides, no swinging"),

    Exercise("Barbell Back Squat", "quads", 2, 1, "SQUAT", "Brace core, hit depth, drive up", setOf("knee")),
    Exercise("Barbell Bench Press", "chest", 2, 1, "CHESTPRESS", "Shoulder blades tucked, bar to mid-chest", setOf("shoulder")),
    Exercise("Deadlift", "hams", 2, 2, "HINGE", "Bar close to legs, flat back, hips and knees together", setOf("back")),
    Exercise("Barbell Overhead Press", "shoulders", 2, 1, "PRESS", "Squeeze glutes, press straight up", setOf("shoulder")),
    Exercise("Barbell Row", "back", 2, 1, "ROW", "Hinge forward, pull bar to lower ribs", setOf("back")),
    Exercise("Barbell Curl", "arms", 2, 0, "CURL", "Strict form, full range"),
    Exercise("Hip Thrust", "hams", 2, 1, "BRIDGE", "Chin tucked, full hip extension, pause at top"),

    Exercise("Wall Sit", "quads", 0, 0, "SQUAT", "Back flat on the wall, thighs parallel, hold", setOf("knee"), timed = true),
    Exercise("Jump Squat", "quads", 0, 1, "SQUAT", "Land softly, knees over toes", setOf("knee")),
    Exercise("Step-up", "quads", 0, 0, "LUNGE", "Drive through the heel, control the way down", setOf("knee")),
    Exercise("Pike Push-up", "shoulders", 0, 1, "PUSHUP", "Hips high, head toward the floor between hands", setOf("shoulder")),
    Exercise("Diamond Push-up", "chest", 0, 2, "PUSHUP", "Hands close, elbows tight to ribs", setOf("shoulder")),
    Exercise("Bench Dip", "arms", 0, 0, "PUSHUP", "Elbows back, lower to 90 degrees", setOf("shoulder")),
    Exercise("Single-leg Glute Bridge", "hams", 0, 1, "BRIDGE", "Hips level, squeeze at the top"),
    Exercise("Good Morning", "hams", 0, 0, "HINGE", "Hands behind head, hinge at the hips, flat back", setOf("back")),
    Exercise("Dead Bug", "core", 0, 0, "CRUNCH", "Low back pressed down, move opposite arm and leg slowly"),
    Exercise("Leg Raise", "core", 0, 1, "CRUNCH", "Lower slowly, don't arch your back"),
    Exercise("Russian Twist", "core", 0, 0, "CRUNCH", "Lean back slightly, rotate from the ribs"),
    Exercise("Side Plank", "core", 0, 1, "PLANK", "Stack feet, hips high, hold", timed = true),
    Exercise("Bird Dog", "back", 0, 0, "SUPERMAN", "Opposite arm and leg, keep hips square"),
    Exercise("Reverse Snow Angel", "back", 0, 1, "SUPERMAN", "Arms sweep wide, squeeze shoulder blades", setOf("back")),
    Exercise("Burpee", "cardio", 0, 1, "CLIMBER", "Chest to floor, jump and clap overhead", setOf("shoulder", "knee"), timed = true),
    Exercise("Jumping Jacks", "cardio", 0, 0, "HIGHKNEES", "Soft landings, steady rhythm", setOf("knee"), timed = true),
    Exercise("Butt Kicks", "cardio", 0, 0, "HIGHKNEES", "Heels to glutes, quick light steps", timed = true),
    Exercise("Bear Crawl", "cardio", 0, 1, "CLIMBER", "Knees hover, move opposite hand and foot", setOf("shoulder"), timed = true),

    Exercise("Incline Dumbbell Press", "chest", 1, 1, "CHESTPRESS", "Bench at 30 degrees, press up and slightly in", setOf("shoulder")),
    Exercise("Dumbbell Fly", "chest", 1, 1, "CHESTPRESS", "Soft elbows, wide arc, stretch then squeeze", setOf("shoulder")),
    Exercise("Lateral Raise", "shoulders", 1, 0, "PRESS", "Lead with the elbows, stop at shoulder height", setOf("shoulder")),
    Exercise("Front Raise", "shoulders", 1, 0, "PRESS", "Raise to eye level, no swinging", setOf("shoulder")),
    Exercise("Arnold Press", "shoulders", 1, 1, "PRESS", "Rotate palms as you press", setOf("shoulder")),
    Exercise("Hammer Curl", "arms", 1, 0, "CURL", "Palms facing in, elbows still"),
    Exercise("Overhead Triceps Extension", "arms", 1, 0, "PRESS", "Elbows close to ears, lower behind the head", setOf("shoulder")),
    Exercise("Triceps Kickback", "arms", 1, 0, "ROW", "Upper arm parallel to the floor, extend fully"),
    Exercise("Renegade Row", "back", 1, 2, "ROW", "Wide feet, hips square, row without twisting", setOf("back", "shoulder")),
    Exercise("Bulgarian Split Squat", "quads", 1, 2, "LUNGE", "Back foot on a bench, drop straight down", setOf("knee")),
    Exercise("Dumbbell Step-up", "quads", 1, 1, "LUNGE", "Full foot on the bench, stand tall at the top", setOf("knee")),
    Exercise("Sumo Squat", "quads", 1, 0, "SQUAT", "Wide stance, toes out, hold weight low", setOf("knee")),
    Exercise("Dumbbell Deadlift", "hams", 1, 1, "HINGE", "Dumbbells close to the legs, hinge, flat back", setOf("back")),
    Exercise("Dumbbell Hip Thrust", "hams", 1, 0, "BRIDGE", "Weight on the hips, pause at the top"),

    Exercise("Lat Pulldown", "back", 2, 0, "ROW", "Pull to upper chest, elbows down"),
    Exercise("Seated Cable Row", "back", 2, 0, "ROW", "Chest tall, pull to the belly button"),
    Exercise("T-Bar Row", "back", 2, 1, "ROW", "Flat back, pull to the chest", setOf("back")),
    Exercise("Pull-up", "back", 2, 2, "ROW", "Full hang, chin over the bar", setOf("shoulder")),
    Exercise("Face Pull", "shoulders", 2, 0, "ROW", "Pull to the face, elbows high, squeeze rear delts"),
    Exercise("Incline Bench Press", "chest", 2, 1, "CHESTPRESS", "Bar to upper chest, control the descent", setOf("shoulder")),
    Exercise("Chest Fly Machine", "chest", 2, 0, "CHESTPRESS", "Slow squeeze, don't let the weights slam", setOf("shoulder")),
    Exercise("Leg Press", "quads", 2, 0, "SQUAT", "Feet shoulder-width, don't lock the knees", setOf("knee")),
    Exercise("Leg Extension", "quads", 2, 0, "SQUAT", "Pause at the top, lower slowly", setOf("knee")),
    Exercise("Leg Curl", "hams", 2, 0, "BRIDGE", "Smooth curl, don't lift the hips"),
    Exercise("Cable Triceps Pushdown", "arms", 2, 0, "CURL", "Elbows pinned, full extension"),
    Exercise("Cable Crunch", "core", 2, 0, "CRUNCH", "Round the spine, pull ribs to hips"),
    Exercise("Treadmill Intervals", "cardio", 2, 0, "HIGHKNEES", "30 seconds fast, rest, repeat", timed = true),
    Exercise("Rowing Machine", "cardio", 2, 0, "ROW", "Legs, then back, then arms; reverse on the return", timed = true)
)

private val TEMPLATES = mapOf(
    "FULL" to listOf("quads", "chest", "back", "hams", "shoulders", "core", "arms"),
    "UPPER" to listOf("chest", "back", "shoulders", "arms", "core", "chest", "back"),
    "LOWER" to listOf("quads", "hams", "quads", "core", "cardio", "hams", "quads"),
    "PUSH" to listOf("chest", "shoulders", "chest", "arms", "core", "shoulders", "chest"),
    "PULL" to listOf("back", "back", "arms", "core", "hams", "back", "arms"),
    "LEGS" to listOf("quads", "hams", "quads", "core", "cardio", "hams", "quads")
)

private val TITLES = mapOf(
    "FULL" to "Full body", "UPPER" to "Upper body", "LOWER" to "Lower body",
    "PUSH" to "Push", "PULL" to "Pull", "LEGS" to "Legs"
)

private fun levelIdx(l: String) = when (l) { "advanced" -> 2; "intermediate" -> 1; else -> 0 }
private fun tierIdx(e: String) = when (e) { "gym" -> 2; "dumbbell" -> 1; else -> 0 }

private fun splitFor(n: Int, level: String): List<String> = when {
    n <= 3 -> List(n) { "FULL" }
    level == "beginner" && n == 4 -> List(4) { "FULL" }
    n == 4 -> listOf("UPPER", "LOWER", "UPPER", "LOWER")
    n == 5 -> listOf("PUSH", "PULL", "LEGS", "UPPER", "LOWER")
    else -> listOf("PUSH", "PULL", "LEGS", "PUSH", "PULL", "LEGS", "FULL").take(n)
}

private fun mondayFirst(dow: Int) = (dow + 5) % 7

fun generatePlan(pf: PlanProfile): List<PlanDay> {
    val lvl = levelIdx(pf.level)
    val tier = tierIdx(pf.equipment)
    val days = pf.days.sortedBy { mondayFirst(it) }
    if (days.isEmpty()) return emptyList()
    val split = splitFor(days.size, pf.level)

    var count = (pf.sessionMin / 8).coerceIn(3, 7)
    if (pf.busy == "packed") count = (count - 1).coerceAtLeast(3)

    val sets = when {
        pf.goal == "strength" -> if (lvl == 0) 3 else 4
        lvl == 0 -> 2
        else -> 3
    }
    val reps = when (pf.goal) { "strength" -> if (tier == 0) 8 else 5; "fat_loss" -> 12; "endurance" -> 15; "muscle" -> 10; else -> 10 }
    val rest = when (pf.goal) { "strength" -> 150; "muscle" -> 90; "fat_loss" -> 45; "endurance" -> 30; else -> 60 }
    val timedSec = 30 + lvl * 10

    return days.mapIndexed { idx, dow ->
        val kind = split[idx]
        val chosen = mutableListOf<Exercise>()
        val groups = (TEMPLATES[kind] ?: TEMPLATES.getValue("FULL")).toMutableList()
        if (pf.goal == "fat_loss" && "cardio" !in groups.take(count)) {
            if (groups.size >= count) groups[count - 1] = "cardio" else groups.add("cardio")
        }
        for (g in groups.take(count)) {
            val pool = EXERCISES.filter {
                it.group == g && it.tier <= tier && it.level <= lvl &&
                    it.avoid.none { a -> a in pf.limits } && chosen.none { c -> c.name == it.name }
            }
            if (pool.isEmpty()) continue
            val best = pool.maxOf { it.tier }
            val top = pool.filter { it.tier == best }
            chosen.add(top[idx % top.size])
        }
        val items = chosen.map {
            PlanItem(it.name, sets, if (it.timed) timedSec else reps, rest, it.timed, it.anim, it.cue)
        }
        PlanDay(dow, "${TITLES[kind]} #${idx + 1}", items)
    }
}

fun computeTargets(pf: PlanProfile): Targets {
    val base = 10 * pf.weightKg + 6.25 * pf.heightCm - 5 * pf.age
    val bmr = when (pf.sex) { "male" -> base + 5; "female" -> base - 161; else -> base - 78 }
    val tdee = bmr * (1.2 + 0.075 * pf.days.size).coerceAtMost(1.725)
    val cal = when (pf.goal) { "fat_loss" -> (tdee - 400).coerceAtLeast(bmr); "muscle" -> tdee + 250; else -> tdee }
    val protein = pf.weightKg * if (pf.goal == "general" || pf.goal == "endurance") 1.4 else 1.8
    return Targets(cal.toInt(), protein.toInt(), (pf.weightKg * 0.035 * 10).toInt() / 10.0)
}

fun restForGoal(goal: String) = when (goal) { "strength" -> 150; "muscle" -> 90; "fat_loss" -> 45; "endurance" -> 30; else -> 60 }

fun dayName(dow: Int): String = L.t(dayNameEn(dow))

private fun dayNameEn(dow: Int) = when (dow) {
    Calendar.MONDAY -> "Mon"; Calendar.TUESDAY -> "Tue"; Calendar.WEDNESDAY -> "Wed"
    Calendar.THURSDAY -> "Thu"; Calendar.FRIDAY -> "Fri"; Calendar.SATURDAY -> "Sat"; else -> "Sun"
}

fun planToJson(plan: List<PlanDay>): String = JSONArray().also { arr ->
    plan.forEach { d ->
        arr.put(JSONObject().put("dow", d.dayOfWeek).put("title", d.title).put("items", JSONArray().also { ia ->
            d.items.forEach { i ->
                ia.put(JSONObject().put("n", i.name).put("s", i.sets).put("r", i.reps).put("rest", i.restSec)
                    .put("t", i.timed).put("a", i.anim).put("c", i.cue))
            }
        }))
    }
}.toString()

fun planFromJson(json: String?): List<PlanDay> {
    if (json.isNullOrBlank()) return emptyList()
    return runCatching {
        val arr = JSONArray(json)
        (0 until arr.length()).map { k ->
            val o = arr.getJSONObject(k)
            val ia = o.getJSONArray("items")
            PlanDay(o.getInt("dow"), o.getString("title"), (0 until ia.length()).map { j ->
                val i = ia.getJSONObject(j)
                PlanItem(i.getString("n"), i.getInt("s"), i.getInt("r"), i.getInt("rest"),
                    i.getBoolean("t"), i.getString("a"), i.getString("c"))
            })
        }
    }.getOrDefault(emptyList())
}

fun epochDayOf(millis: Long): Long =
    (millis + java.util.TimeZone.getDefault().getOffset(millis)) / 86_400_000L

/** Today's session: a missed workout moved onto today wins, otherwise the weekday's planned session. */
fun todaysWorkout(context: android.content.Context, plan: List<PlanDay>): PlanDay? {
    val moved = context.getSharedPreferences("autopilot_prefs", android.content.Context.MODE_PRIVATE)
        .getString("moved_${todayEpochDay()}", null)
    val day = (if (moved != null) plan.find { it.title == moved } else null)
        ?: plan.find { it.dayOfWeek == Calendar.getInstance().get(Calendar.DAY_OF_WEEK) }
    // exam-week mode: keep the session short (first 3 exercises)
    return if (day != null && ExamMode.enabled(context)) day.copy(items = day.items.take(3)) else day
}
