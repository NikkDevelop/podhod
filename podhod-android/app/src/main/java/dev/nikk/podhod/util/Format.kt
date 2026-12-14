package dev.nikk.podhod.util

import java.util.Locale

/** Разбор числа: принимаются и запятая, и точка. */
fun parseNum(value: String?): Double {
    val raw = value?.trim().orEmpty()
    if (raw.isEmpty()) return 0.0
    val normalized = raw.replace(',', '.')
    return normalized.toDoubleOrNull() ?: 0.0
}

/** Число без хвостовых нулей: 80 -> "80", 79.75 -> "79,8". */
fun fmtNum(value: Double): String {
    if (!value.isFinite()) return "0"
    val rounded = Math.round(value * 10.0) / 10.0
    return if (rounded == Math.floor(rounded)) {
        rounded.toLong().toString()
    } else {
        String.format(Locale.US, "%.1f", rounded).replace('.', ',')
    }
}

/** Целое число с пробелами между тысячами: 5930 -> "5 930". */
fun spaceNum(value: Double): String {
    if (!value.isFinite()) return "0"
    val rounded = Math.round(value)
    val negative = rounded < 0
    val digits = Math.abs(rounded).toString()
    val sb = StringBuilder()
    for ((index, ch) in digits.withIndex()) {
        if (index > 0 && (digits.length - index) % 3 == 0) sb.append(' ')
        sb.append(ch)
    }
    return if (negative) "-$sb" else sb.toString()
}

fun plural(n: Int, one: String, few: String, many: String): String {
    val abs = Math.abs(n) % 100
    val last = abs % 10
    if (abs in 11..19) return many
    if (last in 2..4) return few
    if (last == 1) return one
    return many
}

fun exWord(n: Int): String = "$n " + plural(n, "упражнение", "упражнения", "упражнений")

fun setWord(n: Int): String = "$n " + plural(n, "подход", "подхода", "подходов")

fun workoutWord(n: Int): String = "$n " + plural(n, "тренировка", "тренировки", "тренировок")

/** Формула Эпли для расчётного 1ПМ. */
fun epley(weight: Double, reps: Double): Double = if (reps > 0) weight * (1 + reps / 30.0) else 0.0

/** Длительность в формате 1:30:00 или 12:05. */
fun hhmm(ms: Long): String {
    val total = Math.max(0L, Math.floor(ms / 1000.0).toLong())
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) {
        "$h:${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}"
    } else {
        "${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}"
    }
}

/** Таймер отдыха: 02:00. */
fun mmss(seconds: Long): String {
    val total = Math.max(0L, Math.round(seconds.toDouble()))
    val m = total / 60
    val s = total % 60
    return "${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}"
}

fun mmssFromMs(ms: Long): String = mmss((ms + 999) / 1000)

/** Минуты отдыха в виде "2 мин" или "1,5 мин". */
fun restLabel(seconds: Int): String {
    val minutes = seconds / 60.0
    return fmtNum(minutes) + " мин"
}

/** Оставляет цифры и один разделитель, чтобы не сломать ввод веса. */
fun cleanDecimalInput(raw: String, maxDecimals: Int = 1): String {
    val filtered = raw.filter { it.isDigit() || it == ',' || it == '.' }
    val sb = StringBuilder()
    var separatorSeen = false
    var decimals = 0
    for (ch in filtered) {
        if (ch == ',' || ch == '.') {
            if (separatorSeen) continue
            separatorSeen = true
            sb.append(if (ch == '.') ',' else ch)
        } else {
            if (separatorSeen) {
                if (decimals >= maxDecimals) continue
                decimals++
            }
            sb.append(ch)
        }
    }
    return sb.toString().take(8)
}

/** Только цифры, максимум length символов. */
fun cleanIntInput(raw: String, length: Int = 4): String = raw.filter { it.isDigit() }.take(length)
