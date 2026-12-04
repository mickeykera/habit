package com.habittracker.app.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Block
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
import androidx.compose.material.icons.filled.LocalLibrary
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.MenuBook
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

/**
 * Resolves a relevant Material icon for common build and quit habits based on the habit title.
 */
object HabitIconResolver {
    private val titleIconRules: List<Pair<List<String>, ImageVector>> = listOf(
        listOf("water", "hydrat", "h2o") to Icons.Default.WaterDrop,
        listOf("library") to Icons.Default.LocalLibrary,
        listOf("book", "read", "novel", "chapter") to Icons.Default.MenuBook,
        listOf("church", "mass", "chapel", "worship", "sermon") to Icons.Default.Church,
        listOf("pray", "bible", "quran", "faith", "devotion", "mosque") to Icons.Default.AutoAwesome,
        listOf("study", "school", "learn", "homework", "exam", "course", "class") to Icons.Default.School,
        listOf("run", "jog", "sprint", "cardio") to Icons.Default.DirectionsRun,
        listOf("walk", "step", "hike") to Icons.Default.DirectionsWalk,
        listOf("gym", "workout", "lift", "weight", "fitness", "pushup", "exercise", "train") to Icons.Default.FitnessCenter,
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

    fun iconFor(habit: Habit): ImageVector {
        val lower = habit.title.lowercase()
        for ((keywords, icon) in titleIconRules) {
            if (keywords.any { lower.contains(it) }) {
                return icon
            }
        }
        return if (habit.habitType == HabitType.QUIT) Icons.Default.Block else Icons.Default.Star
    }
}
