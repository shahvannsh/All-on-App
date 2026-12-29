package com.allonapp.planner

sealed class VoiceAction {
    data class AddTodo(val title: String) : VoiceAction()
    data class AddHabit(val name: String) : VoiceAction()
    data class CompleteHabit(val name: String) : VoiceAction()
    data class LogWorkout(val exercise: String, val sets: Int, val reps: Int, val weightKg: Double) : VoiceAction()
    data class StartRest(val seconds: Int) : VoiceAction()
    data class AskFact(val question: String) : VoiceAction()
}

private val numberRegex = Regex("""(\d+(?:\.\d+)?)""")

private val numberWords = mapOf(
    "zero" to 0, "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5, "six" to 6, "seven" to 7,
    "eight" to 8, "nine" to 9, "ten" to 10, "twelve" to 12, "fifteen" to 15, "twenty" to 20, "thirty" to 30,
    "forty" to 40, "fifty" to 50, "sixty" to 60, "ninety" to 90
)

private fun wordsToDigits(t: String): String =
    t.split(" ").joinToString(" ") { w -> numberWords[w]?.toString() ?: w }

private fun normalize(raw: String): String {
    var t = raw.trim().lowercase()
        .replace(Regex("""[^a-z0-9.\s]"""), " ")
        .replace(Regex("""\s+"""), " ")
        .trim()
    val fillers = listOf("hey ", "ok ", "okay ", "please ", "can you ", "could you ", "i want to ", "i would like to ")
    var changed = true
    while (changed) {
        changed = false
        for (f in fillers) if (t.startsWith(f)) { t = t.removePrefix(f); changed = true }
    }
    return t.replace(Regex("""^(a|an|the) """), "")
}

private fun cap(s: String) = s.trim().replaceFirstChar { it.uppercase() }

/** Rule-based, on-device parser: keyword matching only. */
fun parseVoiceCommand(raw: String): VoiceAction {
    val text = normalize(raw)

    // Rest timer: "rest", "rest 60 seconds", "start rest timer for 2 minutes", "reset timer"
    val restText = wordsToDigits(text)
    if (Regex("""^(start |set |begin )?(a )?(rest|reset)( timer)?( for)?( \d+( ?(seconds?|secs?|minutes?|mins?))?)?$""").matches(restText)) {
        val n = numberRegex.find(restText)?.value?.toDoubleOrNull()
        val seconds = when {
            n == null -> UserProfile.lastRestOrDefault()
            restText.contains("min") -> (n * 60).toInt()
            else -> n.toInt()
        }
        return VoiceAction.StartRest(seconds)
    }

    // Workout: "log workout squats 3 sets 10 reps 40 kg" / "workout bench press 4x8 60kg"
    val workoutPrefixes = listOf("log workout ", "log exercise ", "workout ", "exercise ", "i did ")
    for (p in workoutPrefixes) {
        if (text.startsWith(p)) {
            val body = wordsToDigits(text.removePrefix(p).trim())
            if (p == "i did " && numberRegex.find(body) == null) break
            val xPattern = Regex("""(\d+)\s*(?:x|by|times)\s*(\d+)""").find(body)
            val numbers = numberRegex.findAll(body).map { it.value.toDouble() }.toList()
            val sets = xPattern?.groupValues?.get(1)?.take(6)?.toInt() ?: numbers.getOrNull(0)?.toInt() ?: 0
            val reps = xPattern?.groupValues?.get(2)?.take(6)?.toInt() ?: numbers.getOrNull(1)?.toInt() ?: 0
            val weight = if (xPattern != null) numbers.getOrNull(2) ?: 0.0 else numbers.getOrNull(2) ?: 0.0
            val exercise = body
                .replace(Regex("""\d+(\.\d+)?\s*(sets?|reps?|repetitions?|kg|kilos?|kilograms?|x|by|times)?"""), " ")
                .replace(Regex("""\b(of|at|for|with|and|sets?|reps?)\b"""), " ")
                .replace(Regex("""\s+"""), " ")
                .trim()
                .ifBlank { "Exercise" }
            return VoiceAction.LogWorkout(cap(exercise), sets.coerceAtLeast(1), reps.coerceAtLeast(1), weight)
        }
    }

    // Habit completion
    val completePrefixes = listOf("done ", "complete habit ", "completed habit ", "complete ", "completed ", "log habit ", "finished ", "i did ", "i finished ", "i completed ")
    for (p in completePrefixes) {
        if (text.startsWith(p)) return VoiceAction.CompleteHabit(cap(text.removePrefix(p)))
    }
    if (text.startsWith("mark ") && text.endsWith(" done")) {
        return VoiceAction.CompleteHabit(cap(text.removePrefix("mark ").removeSuffix(" done")))
    }

    // New habit
    val newHabitPrefixes = listOf("add habit ", "add a habit ", "start habit ", "new habit ", "create habit ", "track habit ")
    for (p in newHabitPrefixes) {
        if (text.startsWith(p)) return VoiceAction.AddHabit(cap(text.removePrefix(p)))
    }

    // Tasks
    val taskPrefixes = listOf("add task ", "add a task ", "add todo ", "add to do ", "new task ", "create task ", "remind me to ", "i need to ", "to do ", "todo ", "task ")
    for (p in taskPrefixes) {
        if (text.startsWith(p)) return VoiceAction.AddTodo(cap(text.removePrefix(p)))
    }

    return VoiceAction.AskFact(raw.trim())
}

fun describeAction(action: VoiceAction): String = when (action) {
    is VoiceAction.AddTodo -> "Added task: \"${action.title}\""
    is VoiceAction.AddHabit -> "Added habit: \"${action.name}\""
    is VoiceAction.CompleteHabit -> "Marked \"${action.name}\" done today"
    is VoiceAction.LogWorkout -> "Logged ${action.exercise}: ${action.sets} sets x ${action.reps} reps" +
        if (action.weightKg > 0) " @ ${action.weightKg}kg" else ""
    is VoiceAction.StartRest -> "Rest timer started: ${action.seconds}s"
    is VoiceAction.AskFact -> "Sent to Fact Checker: \"${action.question}\""
}
