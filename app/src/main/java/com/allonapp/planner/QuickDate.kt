package com.allonapp.planner

import java.util.Calendar

/** Pulls a date/time out of a task like "call mom tomorrow at 5pm" or "pay rent in 2 days". */
object QuickDate {
    data class Result(val title: String, val at: Long?)

    private val nums = mapOf(
        "a" to 1, "an" to 1, "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5, "six" to 6,
        "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10, "fifteen" to 15, "twenty" to 20, "thirty" to 30
    )
    private val weekdays = listOf("sunday", "monday", "tuesday", "wednesday", "thursday", "friday", "saturday")
    private val opt = RegexOption.IGNORE_CASE

    private val relative = Regex("""\bin (\d+|an?|one|two|three|four|five|six|seven|eight|nine|ten|fifteen|twenty|thirty) ?(minutes?|mins?|hours?|hrs?|days?|weeks?)\b""", opt)
    private val dayAfter = Regex("""\bday after tomorrow\b""", opt)
    private val simpleDay = Regex("""\b(today|tonight|tomorrow)\b""", opt)
    private val weekdayRx = Regex("""\b(next |on |this )?(sunday|monday|tuesday|wednesday|thursday|friday|saturday)\b""", opt)
    private val timePatterns = listOf(
        Regex("""\bat (\d{1,2})(?::(\d{2}))? ?(am|pm)?\b""", opt),
        Regex("""\b(\d{1,2})(?::(\d{2}))? ?(am|pm)\b""", opt),
        Regex("""\b(\d{1,2}):(\d{2})\b""", opt)
    )

    fun parse(input: String, now: Long = System.currentTimeMillis()): Result {
        var text = " ${input.trim()} "
        var relMillis: Long? = null
        var dayOffset: Int? = null
        var weekday: Int? = null
        var nextWord = false
        var tonight = false
        var hour: Int? = null
        var minute = 0

        relative.find(text)?.let { m ->
            val raw = m.groupValues[1].lowercase()
            val n = raw.toIntOrNull() ?: nums[raw] ?: 1
            val unit = m.groupValues[2].lowercase()
            relMillis = when {
                unit.startsWith("min") -> n * 60_000L
                unit.startsWith("h") -> n * 3_600_000L
                unit.startsWith("d") -> n * 86_400_000L
                else -> n * 7 * 86_400_000L
            }
            text = text.replace(m.value, " ")
        }
        if (relMillis == null) {
            dayAfter.find(text)?.let { m -> dayOffset = 2; text = text.replace(m.value, " ") }
            if (dayOffset == null) simpleDay.find(text)?.let { m ->
                when (m.groupValues[1].lowercase()) {
                    "tomorrow" -> dayOffset = 1
                    "tonight" -> { dayOffset = 0; tonight = true }
                    else -> dayOffset = 0
                }
                text = text.replace(m.value, " ")
            }
            if (dayOffset == null) weekdayRx.find(text)?.let { m ->
                weekday = weekdays.indexOf(m.groupValues[2].lowercase()) + 1   // Calendar.SUNDAY = 1
                nextWord = m.groupValues[1].trim().equals("next", ignoreCase = true)
                text = text.replace(m.value, " ")
            }
            for (rx in timePatterns) {
                val m = rx.find(text) ?: continue
                var h = m.groupValues[1].toInt()
                val mi = m.groupValues.getOrNull(2)?.takeIf { it.isNotEmpty() }?.toIntOrNull() ?: 0
                val ap = m.groupValues.getOrNull(3)?.lowercase().orEmpty()
                if (ap == "pm" && h < 12) h += 12
                if (ap == "am" && h == 12) h = 0
                if (ap.isEmpty() && rx === timePatterns[0] && h in 1..6) h += 12
                if (h in 0..23 && mi in 0..59) {
                    hour = h; minute = mi
                    text = text.replace(m.value, " ")
                    break
                }
            }
        }

        if (relMillis == null && dayOffset == null && weekday == null && hour == null) return Result(input.trim(), null)

        val target = Calendar.getInstance().apply { timeInMillis = now }
        var at: Long? = null
        if (relMillis != null) {
            at = now + relMillis!!
        } else {
            val h = hour ?: if (tonight) 20 else 9
            if (weekday != null) {
                val diff = (weekday!! - target.get(Calendar.DAY_OF_WEEK) + 7) % 7
                target.add(Calendar.DAY_OF_YEAR, if (diff == 0 && nextWord) 7 else diff)
            } else if (dayOffset != null) {
                target.add(Calendar.DAY_OF_YEAR, dayOffset!!)
            }
            target.set(Calendar.HOUR_OF_DAY, h); target.set(Calendar.MINUTE, minute)
            target.set(Calendar.SECOND, 0); target.set(Calendar.MILLISECOND, 0)
            if (target.timeInMillis <= now) {
                when {
                    weekday != null -> target.add(Calendar.DAY_OF_YEAR, 7)
                    dayOffset == null -> target.add(Calendar.DAY_OF_YEAR, 1)   // only a time was given
                }
            }
            if (target.timeInMillis > now) at = target.timeInMillis
        }

        var title = text.replace(Regex("""\s+"""), " ").trim()
        title = title.replace(Regex("""^(to|and)\s+""", opt), "").replace(Regex("""\s+(on|at|by|for|in|due)$""", opt), "").trim(' ', ',', '.')
        if (title.isBlank()) title = input.trim()
        return Result(title.replaceFirstChar { it.uppercase() }, at)
    }
}
