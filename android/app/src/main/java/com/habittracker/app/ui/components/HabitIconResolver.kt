package com.habittracker.app.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Church
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DirectionsBike
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LocalLibrary
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.MoneyOff
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NoDrinks
import androidx.compose.material.icons.filled.NoFood
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PhoneDisabled
import androidx.compose.material.icons.filled.Pool
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.SmokeFree
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Work
import androidx.compose.ui.graphics.vector.ImageVector
import com.habittracker.app.data.Habit
import com.habittracker.app.data.HabitType

data class HabitIconOption(
    val key: String,
    val label: String,
    val icon: ImageVector
)

/**
 * Resolves custom emojis/icons or falls back to relevant Material icons for common habits.
 */
object HabitIconResolver {
    val selectableIcons: List<HabitIconOption> = listOf(
        HabitIconOption("water", "Water", Icons.Default.WaterDrop),
        HabitIconOption("walk", "Walk", Icons.Default.DirectionsWalk),
        HabitIconOption("run", "Run", Icons.Default.DirectionsRun),
        HabitIconOption("bike", "Cycling", Icons.Default.DirectionsBike),
        HabitIconOption("gym", "Workout", Icons.Default.FitnessCenter),
        HabitIconOption("stand", "Stand", Icons.Default.AccessibilityNew),
        HabitIconOption("sleep", "Sleep", Icons.Default.Bedtime),
        HabitIconOption("meditation", "Meditate", Icons.Default.SelfImprovement),
        HabitIconOption("calorie", "Active Cal", Icons.Default.Bolt),
        HabitIconOption("burn", "Burn Cal", Icons.Default.LocalFireDepartment),
        HabitIconOption("weight", "Weight", Icons.Default.MonitorWeight),
        HabitIconOption("book", "Book", Icons.Default.MenuBook),
        HabitIconOption("library", "Library", Icons.Default.LocalLibrary),
        HabitIconOption("church", "Church", Icons.Default.Church),
        HabitIconOption("pray", "Faith", Icons.Default.AutoAwesome),
        HabitIconOption("study", "Study", Icons.Default.School),
        HabitIconOption("alcohol", "No Alcohol", Icons.Default.NoDrinks),
        HabitIconOption("coffee", "Caffeine", Icons.Default.LocalCafe),
        HabitIconOption("smoke", "No Smoke", Icons.Default.SmokeFree),
        HabitIconOption("phone", "No Screen", Icons.Default.PhoneDisabled),
        HabitIconOption("eat", "Diet", Icons.Default.Restaurant),
        HabitIconOption("vitamins", "Meds", Icons.Default.Medication),
        HabitIconOption("code", "Code", Icons.Default.Code),
        HabitIconOption("write", "Journal", Icons.Default.EditNote),
        HabitIconOption("work", "Focus", Icons.Default.Work),
        HabitIconOption("clean", "Clean", Icons.Default.CleaningServices),
        HabitIconOption("save", "Save", Icons.Default.Savings),
        HabitIconOption("music", "Music", Icons.Default.MusicNote),
        HabitIconOption("art", "Art", Icons.Default.Brush),
        HabitIconOption("swim", "Swim", Icons.Default.Pool),
        HabitIconOption("heart", "Heart", Icons.Default.Favorite),
        HabitIconOption("sun", "Morning", Icons.Default.WbSunny),
        HabitIconOption("family", "People", Icons.Default.People),
        HabitIconOption("star", "Star", Icons.Default.Star),
        HabitIconOption("block", "Quit", Icons.Default.Block)
    )

    val selectableEmojis: List<String> = listOf(
        "💧", "🚶", "🏃", "🚴", "💪", "🧘", "😴", "🧍",
        "🔥", "⚡", "⚖️", "📚", "📖", "⛪", "🙏", "🎓",
        "☕", "🍷", "🚭", "📱", "✍️", "💻", "🎵", "🎨",
        "💰", "🥗", "💊", "🧹", "✨", "⭐", "❤️", "🌞"
    )

    private val iconsByKey: Map<String, ImageVector> = selectableIcons.associate { it.key to it.icon }

    private val titleIconRules: List<Pair<List<String>, ImageVector>> = listOf(
        listOf("water", "hydrat", "h2o") to Icons.Default.WaterDrop,
        listOf("library") to Icons.Default.LocalLibrary,
        listOf("book", "read", "novel", "chapter") to Icons.Default.MenuBook,
        listOf("church", "mass", "chapel", "worship", "sermon") to Icons.Default.Church,
        listOf("pray", "bible", "quran", "faith", "devotion", "mosque") to Icons.Default.AutoAwesome,
        listOf("study", "school", "learn", "homework", "exam", "course", "class") to Icons.Default.School,
        listOf("stand") to Icons.Default.AccessibilityNew,
        listOf("active cal") to Icons.Default.Bolt,
        listOf("burn cal", "calorie") to Icons.Default.LocalFireDepartment,
        listOf("weight", "weigh") to Icons.Default.MonitorWeight,
        listOf("run", "jog", "sprint", "cardio") to Icons.Default.DirectionsRun,
        listOf("walk", "step", "hike") to Icons.Default.DirectionsWalk,
        listOf("gym", "workout", "lift", "fitness", "pushup", "exercise", "train") to Icons.Default.FitnessCenter,
        listOf("bike", "cycl") to Icons.Default.DirectionsBike,
        listOf("swim") to Icons.Default.Pool,
        listOf("yoga", "stretch", "pilates", "meditat", "mindful", "breath", "calm") to Icons.Default.SelfImprovement,
        listOf("gratitude", "thankful", "love", "kind") to Icons.Default.Favorite,
        listOf("sleep", "bed", "nap", "rest") to Icons.Default.Bedtime,
        listOf("wake", "morning", "sunrise") to Icons.Default.WbSunny,
        listOf("smoke", "vape", "nicotine", "cig") to Icons.Default.SmokeFree,
        listOf("alcohol", "beer", "wine", "sober", "liquor") to Icons.Default.NoDrinks,
        listOf("sugar", "candy", "soda", "junk", "sweet", "snack", "fast food") to Icons.Default.NoFood,
        listOf("coffee", "caffeine", "tea", "energy drink") to Icons.Default.LocalCafe,
        listOf("drink") to Icons.Default.WaterDrop,
        listOf("phone", "screen", "social media", "tiktok", "instagram", "youtube", "scroll") to Icons.Default.PhoneDisabled,
        listOf("game", "gaming") to Icons.Default.SportsEsports,
        listOf("spend", "shop", "gambl", "bet") to Icons.Default.MoneyOff,
        listOf("eat", "diet", "salad", "veggie", "fruit", "healthy", "meal", "cook", "protein", "fast") to Icons.Default.Restaurant,
        listOf("vitamin", "med", "pill", "supplement") to Icons.Default.Medication,
        listOf("brush", "teeth", "floss", "skin", "hygiene", "shower", "face") to Icons.Default.Spa,
        listOf("code", "program", "dev", "software") to Icons.Default.Code,
        listOf("write", "journal", "diary", "note", "blog") to Icons.Default.EditNote,
        listOf("work", "focus", "deep", "plan", "task", "email") to Icons.Default.Work,
        listOf("clean", "tidy", "laundry", "dish", "chore", "room") to Icons.Default.CleaningServices,
        listOf("save", "money", "budget", "invest", "finance", "bank") to Icons.Default.Savings,
        listOf("music", "guitar", "piano", "sing") to Icons.Default.MusicNote,
        listOf("art", "draw", "paint", "sketch") to Icons.Default.Brush,
        listOf("language", "spanish", "french", "english", "vocab", "arabic") to Icons.Default.Translate,
        listOf("family", "friend", "call", "mom", "dad") to Icons.Default.People
    )

    fun customEmoji(customIcon: String): String? {
        if (!customIcon.startsWith("emoji:")) return null
        return customIcon.removePrefix("emoji:").takeIf { it.isNotBlank() }
    }

    fun iconForCustomString(customIcon: String): ImageVector? {
        if (!customIcon.startsWith("icon:")) return null
        val key = customIcon.removePrefix("icon:")
        return iconsByKey[key]
    }

    fun iconByKey(key: String): ImageVector =
        iconsByKey[key] ?: Icons.Default.Star

    fun iconFor(habit: Habit): ImageVector {
        iconForCustomString(habit.customIcon)?.let { return it }
        val lower = habit.title.lowercase()
        for ((keywords, icon) in titleIconRules) {
            if (keywords.any { lower.contains(it) }) {
                return icon
            }
        }
        return if (habit.habitType == HabitType.QUIT) Icons.Default.Block else Icons.Default.Star
    }
}
