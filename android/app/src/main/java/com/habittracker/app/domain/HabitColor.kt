package com.habittracker.app.domain

import androidx.compose.ui.graphics.Color
import com.habittracker.app.data.Habit

/**
 * The colour a habit wears everywhere: its icon, check mark, calendar and charts.
 * Keep the keys and rules in step with HabitColor.swift on iOS.
 */
enum class HabitColor(val key: String, val label: String, val color: Color) {
    BLUE("blue", "Blue", Color(0xFF2F6BFF)),
    SKY("sky", "Sky", Color(0xFF0E8FCB)),
    TEAL("teal", "Teal", Color(0xFF0A968B)),
    GREEN("green", "Green", Color(0xFF2C9A53)),
    AMBER("amber", "Amber", Color(0xFFC97A00)),
    CORAL("coral", "Coral", Color(0xFFE5573F)),
    PINK("pink", "Pink", Color(0xFFD8457F)),
    VIOLET("violet", "Violet", Color(0xFF7A5AF0));

    /** Soft background for an icon in this colour. */
    val tint: Color get() = color.copy(alpha = 0.13f)

    companion object {
        /** Matched against the icon's name first, then the habit's title. First hit wins. */
        private val rules: List<Pair<HabitColor, List<String>>> = listOf(
            SKY to listOf("water", "hydrat", "drink", "swim", "coffee", "tea"),
            VIOLET to listOf("sleep", "bed", "meditat", "yoga", "mindful", "breath", "calm", "pray", "church", "bible", "quran"),
            GREEN to listOf("walk", "step", "hike", "bike", "cycl", "eat", "diet", "salad", "fruit", "veg", "meal", "save", "money", "budget"),
            CORAL to listOf("run", "jog", "gym", "workout", "exercise", "lift", "train", "burn", "calorie", "weight", "stretch", "stand"),
            AMBER to listOf("book", "read", "library", "sun", "morning", "wake", "energy"),
            PINK to listOf("heart", "love", "gratitude", "write", "journal", "diary", "music", "guitar", "piano", "art", "draw", "paint", "family", "friend"),
            TEAL to listOf("study", "learn", "language", "code", "vitamin", "med", "teeth", "skin", "clean", "tidy", "chore")
        )

        fun fromKey(key: String): HabitColor? = entries.find { it.key == key }

        fun of(habit: Habit): HabitColor {
            HabitIconCode.color(habit.customIcon)?.let { return it }
            val iconName = HabitIconCode.icon(habit.customIcon).removePrefix("icon:").lowercase()
            return match(iconName) ?: match(habit.title.lowercase()) ?: BLUE
        }

        private fun match(text: String): HabitColor? {
            if (text.isBlank()) return null
            // Whole words by their start, so "art" doesn't match "start"
            val words = text.split(Regex("[^\\p{L}\\p{N}]+"))
            return rules.firstOrNull { (_, stems) -> stems.any { stem -> words.any { it.startsWith(stem) } } }?.first
        }
    }
}

val Habit.color: HabitColor get() = HabitColor.of(this)

/**
 * `customIcon` holds the icon and, after a '#', the colour the user picked: "icon:water#teal".
 * Sharing one field means the colour syncs and is backed up without a database change.
 */
object HabitIconCode {
    fun icon(code: String): String = if (color(code) == null) code else code.substringBeforeLast('#')

    fun color(code: String): HabitColor? =
        if ('#' in code) HabitColor.fromKey(code.substringAfterLast('#')) else null

    fun combine(icon: String, color: HabitColor?): String =
        if (color == null) icon else "$icon#${color.key}"
}
