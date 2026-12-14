package dev.nikk.podhod.data

/** Периоды разбора тренера. */
enum class CoachPeriod(val id: String, val label: String) {
    DAY("day", "День"),
    WEEK("week", "Неделя"),
    MONTH("month", "Месяц");

    companion object {
        fun fromId(value: String?): CoachPeriod = entries.firstOrNull { it.id == value } ?: WEEK
    }
}

data class CoachConfig(
    val server: String = "",
    val token: String = ""
) {
    val ready: Boolean get() = server.isNotBlank() && token.isNotBlank()
}

data class CachedRun(
    val text: String,
    val source: String,
    val date: String,
    val time: String
)

data class CoachHealth(val ai: Boolean, val model: String)

data class CoachReply(val text: String, val model: String)

data class CoachState(
    val period: CoachPeriod = CoachPeriod.WEEK,
    val loading: Boolean = false,
    val text: String = "",
    val source: String = "",
    val date: String = "",
    val time: String = "",
    val error: String? = null,
    val health: CoachHealth? = null,
    val healthLoading: Boolean = false,
    val healthError: String? = null
) {
    val hasText: Boolean get() = text.isNotBlank()
    val isAi: Boolean get() = source == "ai"
}
