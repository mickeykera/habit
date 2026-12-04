package com.habittracker.app.data

enum class HabitPresetCategory(val label: String) {
    POPULAR("Popular"),
    HEALTH("Health"),
    SPORTS("Sports"),
    LIFESTYLE("Lifestyle"),
    TIME("Time"),
    QUIT("Quit")
}

data class HabitPreset(
    val id: String,
    val title: String,
    val description: String,
    val categories: List<HabitPresetCategory>,
    val customIcon: String,
    val groupName: String,
    val type: HabitType,
    val goalPeriodType: String,
    val goalPeriodDays: Int,
    val targetValue: Int,
    val unit: String,
    val timeRange: String
)

object HabitPresets {
    val all: List<HabitPreset> = listOf(
        HabitPreset(
            id = "walk",
            title = "Walk",
            description = "Get moving with a brisk daily walk.",
            categories = listOf(HabitPresetCategory.POPULAR, HabitPresetCategory.SPORTS, HabitPresetCategory.HEALTH),
            customIcon = "icon:walk",
            groupName = "Health & Fitness",
            type = HabitType.BUILD,
            goalPeriodType = "day",
            goalPeriodDays = 1,
            targetValue = 30,
            unit = "min",
            timeRange = "anytime"
        ),
        HabitPreset(
            id = "sleep",
            title = "Sleep",
            description = "Rest well to recharge body and mind.",
            categories = listOf(HabitPresetCategory.POPULAR, HabitPresetCategory.HEALTH, HabitPresetCategory.LIFESTYLE, HabitPresetCategory.TIME),
            customIcon = "icon:sleep",
            groupName = "Evening",
            type = HabitType.BUILD,
            goalPeriodType = "day",
            goalPeriodDays = 1,
            targetValue = 8,
            unit = "hr",
            timeRange = "evening"
        ),
        HabitPreset(
            id = "drink_water",
            title = "Drink Water",
            description = "Stay hydrated throughout the day.",
            categories = listOf(HabitPresetCategory.POPULAR, HabitPresetCategory.HEALTH, HabitPresetCategory.LIFESTYLE),
            customIcon = "icon:water",
            groupName = "Health & Fitness",
            type = HabitType.BUILD,
            goalPeriodType = "day",
            goalPeriodDays = 1,
            targetValue = 8,
            unit = "glasses",
            timeRange = "anytime"
        ),
        HabitPreset(
            id = "meditation",
            title = "Meditation",
            description = "Take quiet mindful minutes to reset.",
            categories = listOf(HabitPresetCategory.POPULAR, HabitPresetCategory.HEALTH, HabitPresetCategory.LIFESTYLE, HabitPresetCategory.TIME),
            customIcon = "icon:meditation",
            groupName = "Mind & Faith",
            type = HabitType.BUILD,
            goalPeriodType = "day",
            goalPeriodDays = 1,
            targetValue = 10,
            unit = "min",
            timeRange = "morning"
        ),
        HabitPreset(
            id = "run",
            title = "Run",
            description = "Build endurance with a steady run.",
            categories = listOf(HabitPresetCategory.POPULAR, HabitPresetCategory.SPORTS),
            customIcon = "icon:run",
            groupName = "Health & Fitness",
            type = HabitType.BUILD,
            goalPeriodType = "day",
            goalPeriodDays = 1,
            targetValue = 3,
            unit = "km",
            timeRange = "morning"
        ),
        HabitPreset(
            id = "stand",
            title = "Stand",
            description = "Stand up and stretch regularly during the day.",
            categories = listOf(HabitPresetCategory.HEALTH, HabitPresetCategory.LIFESTYLE, HabitPresetCategory.TIME),
            customIcon = "icon:stand",
            groupName = "Health & Fitness",
            type = HabitType.BUILD,
            goalPeriodType = "day",
            goalPeriodDays = 1,
            targetValue = 8,
            unit = "times",
            timeRange = "anytime"
        ),
        HabitPreset(
            id = "cycling",
            title = "Cycling",
            description = "Outdoor or stationary bike cardio session.",
            categories = listOf(HabitPresetCategory.SPORTS),
            customIcon = "icon:bike",
            groupName = "Health & Fitness",
            type = HabitType.BUILD,
            goalPeriodType = "day",
            goalPeriodDays = 1,
            targetValue = 30,
            unit = "min",
            timeRange = "afternoon"
        ),
        HabitPreset(
            id = "workout",
            title = "Workout",
            description = "Strength or full-body training session.",
            categories = listOf(HabitPresetCategory.POPULAR, HabitPresetCategory.SPORTS, HabitPresetCategory.TIME),
            customIcon = "icon:gym",
            groupName = "Health & Fitness",
            type = HabitType.BUILD,
            goalPeriodType = "day",
            goalPeriodDays = 1,
            targetValue = 45,
            unit = "min",
            timeRange = "anytime"
        ),
        HabitPreset(
            id = "active_calorie",
            title = "Active Calorie",
            description = "Hit your active movement energy goal.",
            categories = listOf(HabitPresetCategory.HEALTH, HabitPresetCategory.SPORTS),
            customIcon = "icon:calorie",
            groupName = "Health & Fitness",
            type = HabitType.BUILD,
            goalPeriodType = "day",
            goalPeriodDays = 1,
            targetValue = 400,
            unit = "kcal",
            timeRange = "anytime"
        ),
        HabitPreset(
            id = "burn_calorie",
            title = "Burn Calorie",
            description = "Burn daily calories through activity.",
            categories = listOf(HabitPresetCategory.HEALTH, HabitPresetCategory.SPORTS),
            customIcon = "icon:burn",
            groupName = "Health & Fitness",
            type = HabitType.BUILD,
            goalPeriodType = "day",
            goalPeriodDays = 1,
            targetValue = 500,
            unit = "kcal",
            timeRange = "anytime"
        ),
        HabitPreset(
            id = "exercise",
            title = "Exercise",
            description = "Stay consistent with daily physical exercise.",
            categories = listOf(HabitPresetCategory.POPULAR, HabitPresetCategory.SPORTS, HabitPresetCategory.TIME),
            customIcon = "icon:gym",
            groupName = "Health & Fitness",
            type = HabitType.BUILD,
            goalPeriodType = "day",
            goalPeriodDays = 1,
            targetValue = 30,
            unit = "min",
            timeRange = "anytime"
        ),
        HabitPreset(
            id = "read_book",
            title = "Read a Book",
            description = "Read a few pages every day to keep learning.",
            categories = listOf(HabitPresetCategory.POPULAR, HabitPresetCategory.LIFESTYLE, HabitPresetCategory.TIME),
            customIcon = "icon:book",
            groupName = "Work & Study",
            type = HabitType.BUILD,
            goalPeriodType = "day",
            goalPeriodDays = 1,
            targetValue = 20,
            unit = "pages",
            timeRange = "evening"
        ),
        HabitPreset(
            id = "drink_less_alcohol",
            title = "Drink Less Alcohol",
            description = "Avoid alcohol or stay strictly within your limit.",
            categories = listOf(HabitPresetCategory.QUIT),
            customIcon = "icon:alcohol",
            groupName = "Health & Fitness",
            type = HabitType.QUIT,
            goalPeriodType = "day",
            goalPeriodDays = 1,
            targetValue = 1,
            unit = "drinks",
            timeRange = "evening"
        ),
        HabitPreset(
            id = "drink_less_caffeine",
            title = "Drink Less Caffeine",
            description = "Cut back on coffee and caffeinated drinks.",
            categories = listOf(HabitPresetCategory.QUIT),
            customIcon = "icon:coffee",
            groupName = "Health & Fitness",
            type = HabitType.QUIT,
            goalPeriodType = "day",
            goalPeriodDays = 1,
            targetValue = 1,
            unit = "cups",
            timeRange = "morning"
        ),
        HabitPreset(
            id = "log_weight",
            title = "Log Weight",
            description = "Track your body weight consistently.",
            categories = listOf(HabitPresetCategory.HEALTH, HabitPresetCategory.LIFESTYLE),
            customIcon = "icon:weight",
            groupName = "Health & Fitness",
            type = HabitType.BUILD,
            goalPeriodType = "day",
            goalPeriodDays = 1,
            targetValue = 1,
            unit = "times",
            timeRange = "morning"
        )
    )

    fun forCategory(category: HabitPresetCategory): List<HabitPreset> =
        all.filter { it.categories.contains(category) }
}
