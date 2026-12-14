package dev.nikk.podhod

import dev.nikk.podhod.util.cleanDecimalInput
import dev.nikk.podhod.util.cleanIntInput
import dev.nikk.podhod.util.epley
import dev.nikk.podhod.util.exWord
import dev.nikk.podhod.util.fmtNum
import dev.nikk.podhod.util.hhmm
import dev.nikk.podhod.util.mmss
import dev.nikk.podhod.util.mmssFromMs
import dev.nikk.podhod.util.parseNum
import dev.nikk.podhod.util.restLabel
import dev.nikk.podhod.util.setWord
import dev.nikk.podhod.util.spaceNum
import dev.nikk.podhod.util.workoutWord
import org.junit.Assert.assertEquals
import org.junit.Test

class FormatTest {

    @Test
    fun numbersAcceptCommaAndDot() {
        assertEquals(62.5, parseNum("62,5"), 0.0001)
        assertEquals(62.5, parseNum("62.5"), 0.0001)
        assertEquals(0.0, parseNum(""), 0.0001)
        assertEquals(0.0, parseNum("abc"), 0.0001)
        assertEquals(0.0, parseNum(null), 0.0001)
    }

    @Test
    fun formatsNumberLikePrototype() {
        assertEquals("80", fmtNum(80.0))
        assertEquals("79,8", fmtNum(79.78))
        assertEquals("0", fmtNum(0.0))
        assertEquals("62,5", fmtNum(62.5))
        assertEquals("5 930", spaceNum(5930.0))
        assertEquals("22 165", spaceNum(22165.0))
        assertEquals("0", spaceNum(0.0))
        assertEquals("-1 200", spaceNum(-1200.0))
    }

    @Test
    fun pluralsFollowRussianRules() {
        assertEquals("1 тренировка", workoutWord(1))
        assertEquals("2 тренировки", workoutWord(2))
        assertEquals("5 тренировок", workoutWord(5))
        assertEquals("11 тренировок", workoutWord(11))
        assertEquals("21 тренировка", workoutWord(21))
        assertEquals("1 упражнение", exWord(1))
        assertEquals("3 упражнения", exWord(3))
        assertEquals("1 подход", setWord(1))
        assertEquals("4 подхода", setWord(4))
    }

    @Test
    fun epleyMatchesWebFormula() {
        assertEquals(119.0, epley(105.0, 4.0), 0.001)
        assertEquals(0.0, epley(100.0, 0.0), 0.001)
    }

    @Test
    fun durationsHaveExpectedFormat() {
        assertEquals("1:30:00", hhmm(5_400_000L))
        assertEquals("01:05", hhmm(65_000L))
        assertEquals("00:00", hhmm(0L))
        assertEquals("02:00", mmss(120L))
        assertEquals("02:00", mmssFromMs(119_900L))
        assertEquals("00:01", mmssFromMs(1L))
    }

    @Test
    fun restLabelsAreHuman() {
        assertEquals("1 мин", restLabel(60))
        assertEquals("1,5 мин", restLabel(90))
        assertEquals("2 мин", restLabel(120))
        assertEquals("4 мин", restLabel(240))
    }

    @Test
    fun inputCleanersKeepOneSeparator() {
        assertEquals("62,5", cleanDecimalInput("62.5"))
        assertEquals("62,5", cleanDecimalInput("6a2,5"))
        assertEquals("62,5", cleanDecimalInput("62,5,7"))
        assertEquals("123", cleanIntInput("12a34", 3))
        assertEquals("", cleanIntInput("abc", 4))
    }
}
