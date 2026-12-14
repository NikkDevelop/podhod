package dev.nikk.podhod.data

/** Данные первого запуска: справочник упражнений и шаблоны тренировок. */
data class ExerciseSeed(val id: String, val name: String, val group: String, val alt: String)

data class TemplateSeed(val id: String, val name: String, val items: List<Pair<String, Int>>)

object Groups {
    val ALL = listOf("Грудь", "Спина", "Ноги", "Плечи", "Руки", "Пресс", "Кардио")

    fun normalize(value: String?): String {
        val v = value?.trim().orEmpty()
        return ALL.firstOrNull { it.equals(v, ignoreCase = true) } ?: ALL[0]
    }
}

object SeedData {
    const val APP_VERSION = "0.9.7"

    val EXERCISES: List<ExerciseSeed> = listOf(
        ExerciseSeed("ex01", "Жим штанги лёжа", "Грудь", "жим лежа bench press"),
        ExerciseSeed("ex02", "Жим гантелей лёжа", "Грудь", ""),
        ExerciseSeed("ex03", "Жим в наклоне 30°", "Грудь", "жим головой вверх"),
        ExerciseSeed("ex04", "Жим штанги в наклоне", "Грудь", ""),
        ExerciseSeed("ex05", "Разводка гантелей лёжа", "Грудь", "разведения"),
        ExerciseSeed("ex06", "Кроссовер на блоке", "Грудь", "бабочка"),
        ExerciseSeed("ex07", "Отжимания на брусьях", "Грудь", "брусья"),
        ExerciseSeed("ex08", "Отжимания от пола", "Грудь", ""),
        ExerciseSeed("ex09", "Жим в тренажёре Хаммер", "Грудь", "хаммер"),
        ExerciseSeed("ex10", "Пуловер с гантелью", "Грудь", "пуловер"),
        ExerciseSeed("ex11", "Подтягивания", "Спина", "турник"),
        ExerciseSeed("ex12", "Тяга штанги в наклоне", "Спина", "тяга в наклоне"),
        ExerciseSeed("ex13", "Тяга гантели одной рукой", "Спина", ""),
        ExerciseSeed("ex14", "Тяга верхнего блока", "Спина", "вертикальная тяга"),
        ExerciseSeed("ex15", "Тяга горизонтального блока", "Спина", ""),
        ExerciseSeed("ex16", "Становая тяга", "Спина", "deadlift"),
        ExerciseSeed("ex17", "Румынская тяга", "Ноги", "румынка"),
        ExerciseSeed("ex18", "Тяга Т-грифа", "Спина", "т-гриф"),
        ExerciseSeed("ex19", "Шраги со штангой", "Спина", "трапеции"),
        ExerciseSeed("ex20", "Гиперэкстензия", "Спина", ""),
        ExerciseSeed("ex21", "Австралийские подтягивания", "Спина", ""),
        ExerciseSeed("ex22", "Приседания со штангой", "Ноги", "присед squat"),
        ExerciseSeed("ex23", "Фронтальные приседания", "Ноги", "фронт присед"),
        ExerciseSeed("ex24", "Жим ногами", "Ноги", "платформа"),
        ExerciseSeed("ex25", "Гакк-приседания", "Ноги", "гакк"),
        ExerciseSeed("ex26", "Болгарский выпад", "Ноги", "болгарский сплит"),
        ExerciseSeed("ex27", "Выпады с гантелями", "Ноги", ""),
        ExerciseSeed("ex28", "Сгибание ног лёжа", "Ноги", "бицепс бедра"),
        ExerciseSeed("ex29", "Разгибание ног в тренажёре", "Ноги", "квадрицепс"),
        ExerciseSeed("ex30", "Подъём на носки стоя", "Ноги", "икры"),
        ExerciseSeed("ex31", "Ягодичный мост", "Ноги", ""),
        ExerciseSeed("ex32", "Хип-траст", "Ноги", "hip thrust"),
        ExerciseSeed("ex33", "Зашагивания на платформу", "Ноги", ""),
        ExerciseSeed("ex34", "Приседания в Смите", "Ноги", "смит"),
        ExerciseSeed("ex35", "Жим штанги стоя", "Плечи", "армейский жим"),
        ExerciseSeed("ex36", "Жим гантелей сидя", "Плечи", ""),
        ExerciseSeed("ex37", "Махи гантелями в стороны", "Плечи", "средняя дельта"),
        ExerciseSeed("ex38", "Махи в наклоне на заднюю дельту", "Плечи", "задняя дельта"),
        ExerciseSeed("ex39", "Тяга к подбородку", "Плечи", "протяжка"),
        ExerciseSeed("ex40", "Жим Арнольда", "Плечи", ""),
        ExerciseSeed("ex41", "Face pull", "Плечи", "тяга к лицу"),
        ExerciseSeed("ex42", "Подъём штанги на бицепс", "Руки", "бицепс"),
        ExerciseSeed("ex43", "Подъём гантелей на бицепс", "Руки", "бицепс"),
        ExerciseSeed("ex44", "Молотки", "Руки", "хаммеры"),
        ExerciseSeed("ex45", "Подъём на скамье Скотта", "Руки", "скотт"),
        ExerciseSeed("ex46", "Концентрированный подъём", "Руки", ""),
        ExerciseSeed("ex47", "Французский жим", "Руки", "трицепс"),
        ExerciseSeed("ex48", "Разгибание на блоке", "Руки", "трицепс блок"),
        ExerciseSeed("ex49", "Отжимания узким хватом", "Руки", "трицепс отжимания"),
        ExerciseSeed("ex50", "Разгибание гантели из-за головы", "Руки", ""),
        ExerciseSeed("ex51", "Сгибание в блоке", "Руки", "бицепс блок"),
        ExerciseSeed("ex52", "Скручивания", "Пресс", "качать пресс"),
        ExerciseSeed("ex53", "Подъём ног в висе", "Пресс", ""),
        ExerciseSeed("ex54", "Планка", "Пресс", ""),
        ExerciseSeed("ex55", "Боковая планка", "Пресс", ""),
        ExerciseSeed("ex56", "Ролик для пресса", "Пресс", ""),
        ExerciseSeed("ex57", "Кабельные скручивания", "Пресс", ""),
        ExerciseSeed("ex58", "Велосипед", "Пресс", ""),
        ExerciseSeed("ex59", "Беговая дорожка", "Кардио", "бег"),
        ExerciseSeed("ex60", "Велотренажёр", "Кардио", "велосипед"),
        ExerciseSeed("ex61", "Эллипс", "Кардио", "эллиптический"),
        ExerciseSeed("ex62", "Гребной тренажёр", "Кардио", "гребля"),
        ExerciseSeed("ex63", "Скакалка", "Кардио", ""),
        ExerciseSeed("ex64", "Ходьба в горку", "Кардио", "дорожка ходьба"),
    )

    val TEMPLATES: List<TemplateSeed> = listOf(
        TemplateSeed("tpl-upper", "Верх тела", listOf("ex01" to 4, "ex14" to 4, "ex37" to 3, "ex42" to 3)),
        TemplateSeed("tpl-lower", "Низ тела", listOf("ex22" to 5, "ex24" to 3, "ex28" to 3, "ex30" to 3)),
    )
}
