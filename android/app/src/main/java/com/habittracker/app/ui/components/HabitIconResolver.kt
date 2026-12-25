package com.habittracker.app.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Church
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DirectionsBike
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LocalLibrary
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MoneyOff
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NoDrinks
import androidx.compose.material.icons.rounded.NoFood
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PhoneDisabled
import androidx.compose.material.icons.rounded.Pool
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.SmokeFree
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Work
import androidx.compose.ui.graphics.vector.ImageVector
import com.habittracker.app.data.Habit
import com.habittracker.app.data.HabitType
import com.habittracker.app.domain.HabitIconCode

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
        HabitIconOption("water", "Water", Icons.Rounded.WaterDrop),
        HabitIconOption("walk", "Walk", Icons.Rounded.DirectionsWalk),
        HabitIconOption("run", "Run", Icons.Rounded.DirectionsRun),
        HabitIconOption("bike", "Cycling", Icons.Rounded.DirectionsBike),
        HabitIconOption("gym", "Workout", Icons.Rounded.FitnessCenter),
        HabitIconOption("stand", "Stand", Icons.Rounded.AccessibilityNew),
        HabitIconOption("sleep", "Sleep", Icons.Rounded.Bedtime),
        HabitIconOption("meditation", "Meditate", Icons.Rounded.SelfImprovement),
        HabitIconOption("calorie", "Active Cal", Icons.Rounded.Bolt),
        HabitIconOption("burn", "Burn Cal", Icons.Rounded.LocalFireDepartment),
        HabitIconOption("weight", "Weight", Icons.Rounded.MonitorWeight),
        HabitIconOption("book", "Book", Icons.Rounded.MenuBook),
        HabitIconOption("library", "Library", Icons.Rounded.LocalLibrary),
        HabitIconOption("church", "Church", Icons.Rounded.Church),
        HabitIconOption("pray", "Faith", Icons.Rounded.AutoAwesome),
        HabitIconOption("study", "Study", Icons.Rounded.School),
        HabitIconOption("alcohol", "No Alcohol", Icons.Rounded.NoDrinks),
        HabitIconOption("coffee", "Caffeine", Icons.Rounded.LocalCafe),
        HabitIconOption("smoke", "No Smoke", Icons.Rounded.SmokeFree),
        HabitIconOption("phone", "No Screen", Icons.Rounded.PhoneDisabled),
        HabitIconOption("eat", "Diet", Icons.Rounded.Restaurant),
        HabitIconOption("vitamins", "Meds", Icons.Rounded.Medication),
        HabitIconOption("code", "Code", Icons.Rounded.Code),
        HabitIconOption("write", "Journal", Icons.Rounded.EditNote),
        HabitIconOption("work", "Focus", Icons.Rounded.Work),
        HabitIconOption("clean", "Clean", Icons.Rounded.CleaningServices),
        HabitIconOption("save", "Save", Icons.Rounded.Savings),
        HabitIconOption("music", "Music", Icons.Rounded.MusicNote),
        HabitIconOption("art", "Art", Icons.Rounded.Brush),
        HabitIconOption("swim", "Swim", Icons.Rounded.Pool),
        HabitIconOption("heart", "Heart", Icons.Rounded.Favorite),
        HabitIconOption("sun", "Morning", Icons.Rounded.WbSunny),
        HabitIconOption("family", "People", Icons.Rounded.People),
        HabitIconOption("star", "Star", Icons.Rounded.Star),
        HabitIconOption("block", "Quit", Icons.Rounded.Block)
    )

    val selectableEmojis: List<String> = listOf(
        "💧", "🚶", "🏃", "🚴", "💪", "🧘", "😴", "🧍",
        "🔥", "⚡", "⚖️", "📚", "📖", "⛪", "🙏", "🎓",
        "☕", "🍷", "🚭", "📱", "✍️", "💻", "🎵", "🎨",
        "💰", "🥗", "💊", "🧹", "✨", "⭐", "❤️", "🌞"
    )

    private val iconsByKey: Map<String, ImageVector> = selectableIcons.associate { it.key to it.icon }

    private val titleIconRules: List<Pair<List<String>, ImageVector>> = listOf(
        listOf("water", "hydrat", "h2o") to Icons.Rounded.WaterDrop,
        listOf("library") to Icons.Rounded.LocalLibrary,
        listOf("book", "read", "novel", "chapter") to Icons.Rounded.MenuBook,
        listOf("church", "mass", "chapel", "worship", "sermon") to Icons.Rounded.Church,
        listOf("pray", "bible", "quran", "faith", "devotion", "mosque") to Icons.Rounded.AutoAwesome,
        listOf("study", "school", "learn", "homework", "exam", "course", "class") to Icons.Rounded.School,
        listOf("stand") to Icons.Rounded.AccessibilityNew,
        listOf("active cal") to Icons.Rounded.Bolt,
        listOf("burn cal", "calorie") to Icons.Rounded.LocalFireDepartment,
        listOf("weight", "weigh") to Icons.Rounded.MonitorWeight,
        listOf("run", "jog", "sprint", "cardio") to Icons.Rounded.DirectionsRun,
        listOf("walk", "step", "hike") to Icons.Rounded.DirectionsWalk,
        listOf("gym", "workout", "lift", "fitness", "pushup", "exercise", "train") to Icons.Rounded.FitnessCenter,
        listOf("bike", "cycl") to Icons.Rounded.DirectionsBike,
        listOf("swim") to Icons.Rounded.Pool,
        listOf("yoga", "stretch", "pilates", "meditat", "mindful", "breath", "calm") to Icons.Rounded.SelfImprovement,
        listOf("gratitude", "thankful", "love", "kind") to Icons.Rounded.Favorite,
        listOf("sleep", "bed", "nap", "rest") to Icons.Rounded.Bedtime,
        listOf("wake", "morning", "sunrise") to Icons.Rounded.WbSunny,
        listOf("smoke", "vape", "nicotine", "cig") to Icons.Rounded.SmokeFree,
        listOf("alcohol", "beer", "wine", "sober", "liquor") to Icons.Rounded.NoDrinks,
        listOf("sugar", "candy", "soda", "junk", "sweet", "snack", "fast food") to Icons.Rounded.NoFood,
        listOf("coffee", "caffeine", "tea", "energy drink") to Icons.Rounded.LocalCafe,
        listOf("drink") to Icons.Rounded.WaterDrop,
        listOf("phone", "screen", "social media", "tiktok", "instagram", "youtube", "scroll") to Icons.Rounded.PhoneDisabled,
        listOf("game", "gaming") to Icons.Rounded.SportsEsports,
        listOf("spend", "shop", "gambl", "bet") to Icons.Rounded.MoneyOff,
        listOf("eat", "diet", "salad", "veggie", "fruit", "healthy", "meal", "cook", "protein", "fast") to Icons.Rounded.Restaurant,
        listOf("vitamin", "med", "pill", "supplement") to Icons.Rounded.Medication,
        listOf("brush", "teeth", "floss", "skin", "hygiene", "shower", "face") to Icons.Rounded.Spa,
        listOf("code", "program", "dev", "software") to Icons.Rounded.Code,
        listOf("write", "journal", "diary", "note", "blog") to Icons.Rounded.EditNote,
        listOf("work", "focus", "deep", "plan", "task", "email") to Icons.Rounded.Work,
        listOf("clean", "tidy", "laundry", "dish", "chore", "room") to Icons.Rounded.CleaningServices,
        listOf("save", "money", "budget", "invest", "finance", "bank") to Icons.Rounded.Savings,
        listOf("music", "guitar", "piano", "sing") to Icons.Rounded.MusicNote,
        listOf("art", "draw", "paint", "sketch") to Icons.Rounded.Brush,
        listOf("language", "spanish", "french", "english", "vocab", "arabic") to Icons.Rounded.Translate,
        listOf("family", "friend", "call", "mom", "dad") to Icons.Rounded.People
    )

    fun customEmoji(customIcon: String): String? {
        val icon = HabitIconCode.icon(customIcon)
        if (!icon.startsWith("emoji:")) return null
        return icon.removePrefix("emoji:").takeIf { it.isNotBlank() }
    }

    fun iconForCustomString(customIcon: String): ImageVector? {
        val icon = HabitIconCode.icon(customIcon)
        if (!icon.startsWith("icon:")) return null
        return iconsByKey[icon.removePrefix("icon:")]
    }

    fun iconByKey(key: String): ImageVector =
        iconsByKey[key] ?: Icons.Rounded.Star

    fun iconFor(habit: Habit): ImageVector {
        iconForCustomString(habit.customIcon)?.let { return it }
        val lower = habit.title.lowercase()
        for ((keywords, icon) in titleIconRules) {
            if (keywords.any { lower.contains(it) }) {
                return icon
            }
        }
        return if (habit.habitType == HabitType.QUIT) Icons.Rounded.Block else Icons.Rounded.Star
    }
}
