package com.habittracker.app.domain

/** Sensible amounts per unit for the goal control. Keep in step with HabitAmount.swift on iOS. */
object HabitAmount {
    const val MAX = 99_999

    val units = listOf("times", "min", "hr", "glasses", "pages", "steps", "km", "kcal", "cups", "kg")

    private class Profile(val step: Int, val default: Int, val quick: List<Int>)

    private fun profile(unit: String): Profile = when (unit.trim().lowercase()) {
        "min" -> Profile(5, 30, listOf(5, 10, 15, 20, 30, 45, 60, 90))
        "hr" -> Profile(1, 1, listOf(1, 2, 3, 4, 6, 8))
        "glasses" -> Profile(1, 8, listOf(4, 6, 8, 10, 12))
        "pages" -> Profile(5, 10, listOf(5, 10, 20, 30, 50))
        "steps" -> Profile(500, 8_000, listOf(3_000, 5_000, 8_000, 10_000, 12_000))
        "km" -> Profile(1, 3, listOf(1, 2, 3, 5, 10))
        "kcal" -> Profile(50, 300, listOf(100, 200, 300, 400, 500))
        else -> Profile(1, 1, listOf(1, 2, 3, 5, 10))
    }

    fun default(unit: String): Int = profile(unit).default

    /** How much one tap adds. */
    fun step(unit: String): Int = profile(unit).step

    fun quickPicks(unit: String): List<Int> = profile(unit).quick

    /** Next round amount for the unit: 32 min goes to 35, then 40. */
    fun increase(value: Int, unit: String): Int {
        val step = profile(unit).step
        return ((value / step + 1) * step).coerceAtMost(MAX)
    }

    fun decrease(value: Int, unit: String): Int {
        val step = profile(unit).step
        return ((value - 1) / step * step).coerceAtLeast(1)
    }
}
