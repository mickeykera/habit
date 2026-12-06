package com.habittracker.app.health

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

enum class HealthProvider(
    val displayName: String,
    val primaryPackage: String?,
    val candidatePackages: List<String> = listOfNotNull(primaryPackage)
) {
    HEALTH_CONNECT(
        displayName = "Health Connect",
        primaryPackage = "com.google.android.apps.healthdata",
        candidatePackages = listOf(
            "com.google.android.apps.healthdata",
            "com.google.android.healthconnect.controller"
        )
    ),
    HUAWEI_HEALTH(
        displayName = "Huawei Health",
        primaryPackage = "com.huawei.health"
    ),
    HONOR_HEALTH(
        displayName = "Honor Health",
        primaryPackage = "com.hihonor.health"
    ),
    SAMSUNG_HEALTH(
        displayName = "Samsung Health",
        primaryPackage = "com.sec.android.app.shealth"
    ),
    XIAOMI_FITNESS(
        displayName = "Mi Fitness",
        primaryPackage = "com.mi.health",
        candidatePackages = listOf(
            "com.mi.health",
            "com.xiaomi.hm.health",
            "com.huami.watch.hmwatchmanager"
        )
    ),
    OPPO_HEALTH(
        displayName = "OHealth / HeyTap Health",
        primaryPackage = "com.heytap.health",
        candidatePackages = listOf(
            "com.oplus.health",
            "com.heytap.health.international",
            "com.heytap.health",
            "com.oneplus.health.international"
        )
    ),
    VIVO_HEALTH(
        displayName = "vivo Health",
        primaryPackage = "com.vivo.health"
    ),
    GOOGLE_FIT(
        displayName = "Google Fit",
        primaryPackage = "com.google.android.apps.fitness"
    ),
    UNAVAILABLE(
        displayName = "Device Health",
        primaryPackage = null,
        candidatePackages = emptyList()
    )
}

data class InstalledHealthOption(
    val provider: HealthProvider,
    val packageName: String
)

data class DeviceHealthProfile(
    val deviceDisplayName: String,
    val osLabel: String,
    val provider: HealthProvider,
    val providerPackage: String?,
    val isProviderInstalled: Boolean,
    val canInstallHealthConnect: Boolean,
    val supportsDirectHealthConnect: Boolean,
    val installedAlternatives: List<InstalledHealthOption> = emptyList()
)

data class HealthMetricsSnapshot(
    val deviceProfile: DeviceHealthProfile? = null,
    val isAvailable: Boolean = false,
    val hasPermission: Boolean = false,
    val statusMessage: String = "Checking device health provider...",
    val todayStressAverage: Int? = null,
    val yesterdayStressAverage: Int? = null,
    val restingHeartRateBpm: Int? = null,
    val hrvTrendPoints: List<Pair<LocalDate, Double>> = emptyList(),
    val stressCalendarByDate: Map<LocalDate, Int> = emptyMap(),
    val syncedMoodsByDate: Map<LocalDate, String> = emptyMap()
)

object HealthDataManager {
    private const val PREFS_NAME = "habit_health_companion_prefs"
    private const val KEY_LINKED_PROVIDER = "linked_provider_name"
    private const val KEY_PREFERRED_PROVIDER = "preferred_provider_override"

    val permissions: Set<String> = setOf(
        HealthPermission.getReadPermission(HeartRateRecord::class),
        HealthPermission.getReadPermission(RestingHeartRateRecord::class),
        HealthPermission.getReadPermission(HeartRateVariabilityRmssdRecord::class),
        HealthPermission.getReadPermission(SleepSessionRecord::class)
    )

    @SuppressLint("PrivateApi")
    private fun readSystemProperty(key: String): String {
        return try {
            val clazz = Class.forName("android.os.SystemProperties")
            val get = clazz.getMethod("get", String::class.java)
            (get.invoke(null, key) as? String)?.trim().orEmpty()
        } catch (_: Throwable) {
            ""
        }
    }

    private fun isPackageInstalled(context: Context, packageName: String): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(packageName, 0)
            }
            true
        } catch (_: Throwable) {
            false
        }
    }

    private fun firstInstalledPackage(context: Context, provider: HealthProvider): String? {
        return provider.candidatePackages.firstOrNull { isPackageInstalled(context, it) }
    }

    private fun friendlyDeviceName(): String {
        val model = Build.MODEL.orEmpty().trim()
        val brand = Build.BRAND.orEmpty().trim()
        val manufacturer = Build.MANUFACTURER.orEmpty().trim()
        val upperModel = model.uppercase()

        return when {
            upperModel.startsWith("ANA-") -> "Huawei P40"
            upperModel.startsWith("ELS-") -> "Huawei P40 Pro"
            upperModel.startsWith("NOH-") -> "Huawei Mate 40 Pro"
            upperModel.startsWith("OCE-") -> "Huawei Mate 40"
            upperModel.startsWith("JAD-") -> "Huawei P50 Pro"
            upperModel.startsWith("ABR-") -> "Huawei P50"
            upperModel.startsWith("LNA-") || upperModel.startsWith("MNA-") -> "Huawei P60"
            upperModel.startsWith("HBN-") -> "Huawei Pura 70"
            upperModel.startsWith("VOG-") || upperModel.startsWith("ELE-") -> "Huawei P30"
            upperModel.startsWith("SM-") && brand.equals("samsung", ignoreCase = true) -> "Samsung $model"
            brand.equals("google", ignoreCase = true) && model.contains("Pixel", ignoreCase = true) -> model
            brand.isNotBlank() && !model.startsWith(brand, ignoreCase = true) -> {
                val formattedBrand = brand.lowercase().replaceFirstChar { it.uppercase() }
                "$formattedBrand $model".trim()
            }
            manufacturer.isNotBlank() && !model.startsWith(manufacturer, ignoreCase = true) -> {
                val formattedMfg = manufacturer.lowercase().replaceFirstChar { it.uppercase() }
                "$formattedMfg $model".trim()
            }
            else -> model.ifBlank { "Android Device" }
        }
    }

    private fun detectOsLabel(): String {
        val harmonyVersion = readSystemProperty("hw_sc.build.platform.version")
        if (harmonyVersion.isNotBlank()) return "HarmonyOS $harmonyVersion"

        val magicOsVersion = readSystemProperty("ro.build.magic_api_level")
        val emuiVersion = readSystemProperty("ro.build.version.emui")
        if (emuiVersion.isNotBlank()) {
            return if (emuiVersion.startsWith("MagicUI", ignoreCase = true) || magicOsVersion.isNotBlank()) {
                emuiVersion.replace("MagicUI_", "MagicOS ")
            } else {
                emuiVersion.replace("EmotionUI_", "EMUI ")
            }
        }

        val hyperOsVersion = readSystemProperty("ro.mi.os.version.name")
        if (hyperOsVersion.isNotBlank()) return "HyperOS $hyperOsVersion"

        val miuiVersion = readSystemProperty("ro.miui.ui.version.name")
        if (miuiVersion.isNotBlank()) return "MIUI $miuiVersion"

        val colorOsVersion = readSystemProperty("ro.build.version.opporom")
        if (colorOsVersion.isNotBlank()) return "ColorOS $colorOsVersion"

        val vivoOsVersion = readSystemProperty("ro.vivo.os.build.display.id")
        if (vivoOsVersion.isNotBlank()) return vivoOsVersion

        return "Android ${Build.VERSION.RELEASE}"
    }

    fun setPreferredProviderOverride(context: Context, provider: HealthProvider?) {
        val editor = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        if (provider == null) {
            editor.remove(KEY_PREFERRED_PROVIDER)
        } else {
            editor.putString(KEY_PREFERRED_PROVIDER, provider.name)
        }
        editor.apply()
    }

    fun detectDeviceProfile(context: Context): DeviceHealthProfile {
        val manufacturer = Build.MANUFACTURER.lowercase()
        val brand = Build.BRAND.lowercase()
        val harmonyVersion = readSystemProperty("hw_sc.build.platform.version")
        val isHonorBrand = manufacturer.contains("honor") || brand.contains("honor")
        val isHuaweiBrand = manufacturer.contains("huawei") || brand.contains("huawei") || harmonyVersion.isNotBlank()
        val isXiaomiFamily = manufacturer.contains("xiaomi") || brand.contains("xiaomi") || brand.contains("redmi") || brand.contains("poco")
        val isOppoFamily = manufacturer.contains("oppo") || brand.contains("oppo") || brand.contains("oneplus") || brand.contains("realme") || manufacturer.contains("oneplus") || manufacturer.contains("realme")
        val isVivoFamily = manufacturer.contains("vivo") || brand.contains("vivo") || brand.contains("iqoo") || manufacturer.contains("iqoo")
        val isSamsung = manufacturer.contains("samsung") || brand.contains("samsung")

        val hcStatus = try {
            HealthConnectClient.getSdkStatus(context)
        } catch (_: Throwable) {
            HealthConnectClient.SDK_UNAVAILABLE
        }
        val hcAvailable = hcStatus == HealthConnectClient.SDK_AVAILABLE
        val hcInstallable = hcStatus == HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED

        val installedList = mutableListOf<InstalledHealthOption>()
        if (hcAvailable) {
            val hcPkg = firstInstalledPackage(context, HealthProvider.HEALTH_CONNECT)
                ?: HealthProvider.HEALTH_CONNECT.primaryPackage!!
            installedList += InstalledHealthOption(HealthProvider.HEALTH_CONNECT, hcPkg)
        }
        val oemCandidates = listOf(
            HealthProvider.HUAWEI_HEALTH,
            HealthProvider.HONOR_HEALTH,
            HealthProvider.SAMSUNG_HEALTH,
            HealthProvider.XIAOMI_FITNESS,
            HealthProvider.OPPO_HEALTH,
            HealthProvider.VIVO_HEALTH,
            HealthProvider.GOOGLE_FIT
        )
        for (p in oemCandidates) {
            firstInstalledPackage(context, p)?.let { pkg ->
                installedList += InstalledHealthOption(p, pkg)
            }
        }

        val deviceName = friendlyDeviceName()
        val osLabel = detectOsLabel()

        // Honor explicit user provider selection if still valid/installed (or Health Connect)
        val overrideName = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_PREFERRED_PROVIDER, null)
        val overrideProvider = overrideName?.let { runCatching { HealthProvider.valueOf(it) }.getOrNull() }
        if (overrideProvider != null) {
            if (overrideProvider == HealthProvider.HEALTH_CONNECT && hcAvailable) {
                return DeviceHealthProfile(
                    deviceDisplayName = deviceName,
                    osLabel = osLabel,
                    provider = HealthProvider.HEALTH_CONNECT,
                    providerPackage = firstInstalledPackage(context, HealthProvider.HEALTH_CONNECT)
                        ?: HealthProvider.HEALTH_CONNECT.primaryPackage,
                    isProviderInstalled = true,
                    canInstallHealthConnect = false,
                    supportsDirectHealthConnect = true,
                    installedAlternatives = installedList
                )
            }
            val installedMatch = installedList.firstOrNull { it.provider == overrideProvider }
            if (installedMatch != null && overrideProvider != HealthProvider.HEALTH_CONNECT) {
                return DeviceHealthProfile(
                    deviceDisplayName = deviceName,
                    osLabel = osLabel,
                    provider = overrideProvider,
                    providerPackage = installedMatch.packageName,
                    isProviderInstalled = true,
                    canInstallHealthConnect = hcInstallable,
                    supportsDirectHealthConnect = false,
                    installedAlternatives = installedList
                )
            }
        }

        // 1. Google Health Connect actively available (Pixel, Android 14+ global phones, GMS phones with Health Connect)
        if (hcAvailable && harmonyVersion.isBlank() && !isHuaweiBrand) {
            return DeviceHealthProfile(
                deviceDisplayName = deviceName,
                osLabel = osLabel,
                provider = HealthProvider.HEALTH_CONNECT,
                providerPackage = firstInstalledPackage(context, HealthProvider.HEALTH_CONNECT)
                    ?: HealthProvider.HEALTH_CONNECT.primaryPackage,
                isProviderInstalled = true,
                canInstallHealthConnect = false,
                supportsDirectHealthConnect = true,
                installedAlternatives = installedList
            )
        }

        // 2. Huawei / HarmonyOS phones -> Huawei Health
        val huaweiPkg = firstInstalledPackage(context, HealthProvider.HUAWEI_HEALTH)
        if (isHuaweiBrand || (huaweiPkg != null && !isHonorBrand)) {
            return DeviceHealthProfile(
                deviceDisplayName = deviceName,
                osLabel = osLabel,
                provider = HealthProvider.HUAWEI_HEALTH,
                providerPackage = huaweiPkg ?: HealthProvider.HUAWEI_HEALTH.primaryPackage,
                isProviderInstalled = huaweiPkg != null,
                canInstallHealthConnect = false,
                supportsDirectHealthConnect = false,
                installedAlternatives = installedList
            )
        }

        // 3. Honor phones -> Honor Health (or Huawei Health on older pre-split EMUI Honor devices)
        val honorPkg = firstInstalledPackage(context, HealthProvider.HONOR_HEALTH)
        if (isHonorBrand || honorPkg != null) {
            return if (honorPkg == null && huaweiPkg != null) {
                DeviceHealthProfile(
                    deviceDisplayName = deviceName,
                    osLabel = osLabel,
                    provider = HealthProvider.HUAWEI_HEALTH,
                    providerPackage = huaweiPkg,
                    isProviderInstalled = true,
                    canInstallHealthConnect = hcInstallable,
                    supportsDirectHealthConnect = false,
                    installedAlternatives = installedList
                )
            } else {
                DeviceHealthProfile(
                    deviceDisplayName = deviceName,
                    osLabel = osLabel,
                    provider = HealthProvider.HONOR_HEALTH,
                    providerPackage = honorPkg ?: HealthProvider.HONOR_HEALTH.primaryPackage,
                    isProviderInstalled = honorPkg != null,
                    canInstallHealthConnect = hcInstallable,
                    supportsDirectHealthConnect = false,
                    installedAlternatives = installedList
                )
            }
        }

        // 4. Samsung phones -> Samsung Health (or installable Health Connect)
        val samsungPkg = firstInstalledPackage(context, HealthProvider.SAMSUNG_HEALTH)
        if (isSamsung || samsungPkg != null) {
            return DeviceHealthProfile(
                deviceDisplayName = deviceName,
                osLabel = osLabel,
                provider = HealthProvider.SAMSUNG_HEALTH,
                providerPackage = samsungPkg ?: HealthProvider.SAMSUNG_HEALTH.primaryPackage,
                isProviderInstalled = samsungPkg != null,
                canInstallHealthConnect = hcInstallable,
                supportsDirectHealthConnect = false,
                installedAlternatives = installedList
            )
        }

        // 5. Xiaomi / Redmi / POCO (MIUI / HyperOS) -> Mi Fitness / Zepp Life
        val xiaomiPkg = firstInstalledPackage(context, HealthProvider.XIAOMI_FITNESS)
        if (isXiaomiFamily || xiaomiPkg != null) {
            return DeviceHealthProfile(
                deviceDisplayName = deviceName,
                osLabel = osLabel,
                provider = HealthProvider.XIAOMI_FITNESS,
                providerPackage = xiaomiPkg ?: HealthProvider.XIAOMI_FITNESS.primaryPackage,
                isProviderInstalled = xiaomiPkg != null,
                canInstallHealthConnect = hcInstallable,
                supportsDirectHealthConnect = false,
                installedAlternatives = installedList
            )
        }

        // 6. OPPO / OnePlus / Realme (ColorOS / OxygenOS / Realme UI) -> OHealth / HeyTap Health
        val oppoPkg = firstInstalledPackage(context, HealthProvider.OPPO_HEALTH)
        if (isOppoFamily || oppoPkg != null) {
            return DeviceHealthProfile(
                deviceDisplayName = deviceName,
                osLabel = osLabel,
                provider = HealthProvider.OPPO_HEALTH,
                providerPackage = oppoPkg ?: HealthProvider.OPPO_HEALTH.primaryPackage,
                isProviderInstalled = oppoPkg != null,
                canInstallHealthConnect = hcInstallable,
                supportsDirectHealthConnect = false,
                installedAlternatives = installedList
            )
        }

        // 7. vivo / iQOO (OriginOS / FuntouchOS) -> vivo Health
        val vivoPkg = firstInstalledPackage(context, HealthProvider.VIVO_HEALTH)
        if (isVivoFamily || vivoPkg != null) {
            return DeviceHealthProfile(
                deviceDisplayName = deviceName,
                osLabel = osLabel,
                provider = HealthProvider.VIVO_HEALTH,
                providerPackage = vivoPkg ?: HealthProvider.VIVO_HEALTH.primaryPackage,
                isProviderInstalled = vivoPkg != null,
                canInstallHealthConnect = hcInstallable,
                supportsDirectHealthConnect = false,
                installedAlternatives = installedList
            )
        }

        // 8. Non-OEM Android phones where Health Connect can be installed/updated from Play Store
        if (hcInstallable) {
            return DeviceHealthProfile(
                deviceDisplayName = deviceName,
                osLabel = osLabel,
                provider = HealthProvider.HEALTH_CONNECT,
                providerPackage = HealthProvider.HEALTH_CONNECT.primaryPackage,
                isProviderInstalled = false,
                canInstallHealthConnect = true,
                supportsDirectHealthConnect = false,
                installedAlternatives = installedList
            )
        }

        // 9. Google Fit fallback
        val fitPkg = firstInstalledPackage(context, HealthProvider.GOOGLE_FIT)
        if (fitPkg != null) {
            return DeviceHealthProfile(
                deviceDisplayName = deviceName,
                osLabel = osLabel,
                provider = HealthProvider.GOOGLE_FIT,
                providerPackage = fitPkg,
                isProviderInstalled = true,
                canInstallHealthConnect = false,
                supportsDirectHealthConnect = false,
                installedAlternatives = installedList
            )
        }

        return DeviceHealthProfile(
            deviceDisplayName = deviceName,
            osLabel = osLabel,
            provider = HealthProvider.UNAVAILABLE,
            providerPackage = null,
            isProviderInstalled = false,
            canInstallHealthConnect = false,
            supportsDirectHealthConnect = false,
            installedAlternatives = installedList
        )
    }

    fun isAvailable(context: Context): Boolean {
        val profile = detectDeviceProfile(context)
        return profile.supportsDirectHealthConnect || profile.provider != HealthProvider.UNAVAILABLE
    }

    fun markPartnerProviderLinked(context: Context, provider: HealthProvider) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LINKED_PROVIDER, provider.name)
            .apply()
    }

    fun isPartnerProviderLinked(context: Context, provider: HealthProvider): Boolean {
        val linked = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LINKED_PROVIDER, null)
        return linked == provider.name
    }

    fun savePartnerHealthReading(
        context: Context,
        provider: HealthProvider,
        restingHeartRateBpm: Int?,
        stressScore: Int?,
        sleepHours: Double?
    ) {
        val today = LocalDate.now().toString()
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit().putString(KEY_LINKED_PROVIDER, provider.name)

        if (restingHeartRateBpm != null && restingHeartRateBpm in 35..160) {
            editor.putInt("latest_rhr", restingHeartRateBpm)
        }
        val derivedStress = stressScore?.coerceIn(10, 99)
        if (derivedStress != null) {
            editor.putInt("stress_$today", derivedStress)
        }
        if (sleepHours != null && sleepHours > 0.0) {
            val mood = when {
                sleepHours >= 7.5 -> "😊"
                sleepHours >= 6.5 -> "🙂"
                sleepHours >= 5.5 -> "😐"
                sleepHours >= 4.0 -> "😔"
                else -> "😴"
            }
            editor.putString("mood_$today", mood)
        } else if (derivedStress != null) {
            val mood = when {
                derivedStress <= 30 -> "😊"
                derivedStress <= 50 -> "🙂"
                derivedStress <= 70 -> "😐"
                else -> "😔"
            }
            editor.putString("mood_$today", mood)
        }
        editor.apply()
    }

    fun openHealthProviderApp(context: Context, profile: DeviceHealthProfile): Boolean {
        val pkg = profile.providerPackage ?: return false
        if (profile.isProviderInstalled) {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (launchIntent != null) {
                return try {
                    context.startActivity(launchIntent)
                    true
                } catch (_: Throwable) {
                    false
                }
            }
        }
        return installHealthProvider(context, profile)
    }

    fun installHealthProvider(context: Context, profile: DeviceHealthProfile): Boolean {
        val pkg = profile.providerPackage ?: return false
        val uris = when (profile.provider) {
            HealthProvider.HUAWEI_HEALTH -> listOf(
                Uri.parse("appmarket://details?id=$pkg"),
                Uri.parse("https://appgallery.huawei.com/app/C10414141"),
                Uri.parse("https://consumer.huawei.com/en/mobileservices/health/")
            )
            HealthProvider.HONOR_HEALTH -> listOf(
                Uri.parse("market://details?id=$pkg"),
                Uri.parse("appmarket://details?id=$pkg"),
                Uri.parse("https://play.google.com/store/apps/details?id=$pkg")
            )
            HealthProvider.XIAOMI_FITNESS -> listOf(
                Uri.parse("mimarket://details?id=$pkg"),
                Uri.parse("market://details?id=$pkg"),
                Uri.parse("https://play.google.com/store/apps/details?id=$pkg")
            )
            HealthProvider.SAMSUNG_HEALTH -> listOf(
                Uri.parse("samsungapps://ProductDetail/$pkg"),
                Uri.parse("market://details?id=$pkg"),
                Uri.parse("https://play.google.com/store/apps/details?id=$pkg")
            )
            HealthProvider.OPPO_HEALTH -> listOf(
                Uri.parse("heytapmarket://details?id=$pkg"),
                Uri.parse("market://details?id=$pkg"),
                Uri.parse("https://play.google.com/store/apps/details?id=$pkg")
            )
            HealthProvider.VIVO_HEALTH -> listOf(
                Uri.parse("vivomarket://details?id=$pkg"),
                Uri.parse("market://details?id=$pkg"),
                Uri.parse("https://play.google.com/store/apps/details?id=$pkg")
            )
            else -> listOf(
                Uri.parse("market://details?id=$pkg"),
                Uri.parse("https://play.google.com/store/apps/details?id=$pkg")
            )
        }
        for (uri in uris) {
            try {
                val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                return true
            } catch (_: Throwable) {
            }
        }
        return false
    }

    suspend fun hasPermissions(context: Context): Boolean = withContext(Dispatchers.IO) {
        val profile = detectDeviceProfile(context)
        if (!profile.supportsDirectHealthConnect) {
            return@withContext isPartnerProviderLinked(context, profile.provider)
        }
        return@withContext try {
            val client = HealthConnectClient.getOrCreate(context)
            val granted = client.permissionController.getGrantedPermissions()
            granted.containsAll(permissions)
        } catch (_: Throwable) {
            false
        }
    }

    private fun readPartnerHealthSnapshot(
        context: Context,
        profile: DeviceHealthProfile
    ): HealthMetricsSnapshot {
        val linked = isPartnerProviderLinked(context, profile.provider)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val today = LocalDate.now()
        val yesterday = today.minusDays(1)

        val storedRhr = if (prefs.contains("latest_rhr")) prefs.getInt("latest_rhr", 0).takeIf { it > 0 } else null
        val calendarMap = mutableMapOf<LocalDate, Int>()
        val moodsByDate = mutableMapOf<LocalDate, String>()

        for (offset in 0..29) {
            val d = today.minusDays(29L - offset)
            val key = d.toString()
            if (prefs.contains("stress_$key")) {
                calendarMap[d] = prefs.getInt("stress_$key", 0)
            }
            prefs.getString("mood_$key", null)?.let { emoji ->
                if (offset >= 23) moodsByDate[d] = emoji
            }
        }

        val todayStress = calendarMap[today]
        val yesterdayStress = calendarMap[yesterday]

        val status = when {
            !profile.isProviderInstalled && profile.canInstallHealthConnect ->
                "${profile.deviceDisplayName} (${profile.osLabel}) · Install Health Connect to sync vitals."
            !profile.isProviderInstalled ->
                "${profile.deviceDisplayName} (${profile.osLabel}) · Install ${profile.provider.displayName} to connect."
            !linked ->
                "${profile.deviceDisplayName} (${profile.osLabel}) detected · Tap Connect ${profile.provider.displayName}."
            todayStress == null && storedRhr == null ->
                "${profile.provider.displayName} linked on ${profile.deviceDisplayName} · Sync vitals to populate Stress & Moods."
            else ->
                "Synced via ${profile.provider.displayName} (${profile.deviceDisplayName})"
        }

        return HealthMetricsSnapshot(
            deviceProfile = profile,
            isAvailable = profile.provider != HealthProvider.UNAVAILABLE,
            hasPermission = linked,
            statusMessage = status,
            todayStressAverage = todayStress,
            yesterdayStressAverage = yesterdayStress,
            restingHeartRateBpm = storedRhr,
            hrvTrendPoints = emptyList(),
            stressCalendarByDate = calendarMap,
            syncedMoodsByDate = moodsByDate
        )
    }

    suspend fun fetchMetrics(context: Context): HealthMetricsSnapshot = withContext(Dispatchers.IO) {
        val profile = detectDeviceProfile(context)
        if (!profile.supportsDirectHealthConnect) {
            return@withContext readPartnerHealthSnapshot(context, profile)
        }

        val client = try {
            HealthConnectClient.getOrCreate(context)
        } catch (_: Throwable) {
            return@withContext HealthMetricsSnapshot(
                deviceProfile = profile,
                isAvailable = false,
                hasPermission = false,
                statusMessage = "Could not initialize Health Connect on ${profile.deviceDisplayName}."
            )
        }

        val granted = try {
            client.permissionController.getGrantedPermissions()
        } catch (_: Throwable) {
            emptySet()
        }

        if (!granted.containsAll(permissions)) {
            return@withContext HealthMetricsSnapshot(
                deviceProfile = profile,
                isAvailable = true,
                hasPermission = false,
                statusMessage = "${profile.deviceDisplayName} (${profile.osLabel}) · Tap Connect Health Connect to grant permissions."
            )
        }

        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val yesterday = today.minusDays(1)
        val start30d = today.minusDays(29).atStartOfDay(zone).toInstant()
        val nowInstant = Instant.now()

        val hrvByDate = mutableMapOf<LocalDate, MutableList<Double>>()
        val hrByDate = mutableMapOf<LocalDate, MutableList<Long>>()
        var latestRestingHr: Int? = null
        val moodsByDate = mutableMapOf<LocalDate, String>()

        try {
            val hrvResponse = client.readRecords(
                ReadRecordsRequest(
                    recordType = HeartRateVariabilityRmssdRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(start30d, nowInstant)
                )
            )
            for (rec in hrvResponse.records) {
                val d = rec.time.atZone(zone).toLocalDate()
                hrvByDate.getOrPut(d) { mutableListOf() }.add(rec.heartRateVariabilityMillis)
            }
        } catch (_: Throwable) {
        }

        try {
            val rhrResponse = client.readRecords(
                ReadRecordsRequest(
                    recordType = RestingHeartRateRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(start30d, nowInstant)
                )
            )
            latestRestingHr = rhrResponse.records.maxByOrNull { it.time }?.beatsPerMinute?.toInt()
        } catch (_: Throwable) {
        }

        try {
            val hrResponse = client.readRecords(
                ReadRecordsRequest(
                    recordType = HeartRateRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(
                        yesterday.atStartOfDay(zone).toInstant(),
                        nowInstant
                    )
                )
            )
            for (rec in hrResponse.records) {
                for (sample in rec.samples) {
                    val d = sample.time.atZone(zone).toLocalDate()
                    hrByDate.getOrPut(d) { mutableListOf() }.add(sample.beatsPerMinute)
                }
            }
            if (latestRestingHr == null) {
                val allHrs = hrByDate.values.flatten()
                if (allHrs.isNotEmpty()) {
                    latestRestingHr = allHrs.sorted().take(maxOf(1, allHrs.size / 4)).average().roundToInt()
                }
            }
        } catch (_: Throwable) {
        }

        try {
            val sleepResponse = client.readRecords(
                ReadRecordsRequest(
                    recordType = SleepSessionRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(
                        today.minusDays(6).atStartOfDay(zone).toInstant(),
                        nowInstant
                    )
                )
            )
            for (session in sleepResponse.records) {
                val d = session.endTime.atZone(zone).toLocalDate()
                val hours = Duration.between(session.startTime, session.endTime).toMinutes() / 60.0
                val mood = when {
                    hours >= 7.5 -> "😊"
                    hours >= 6.5 -> "🙂"
                    hours >= 5.5 -> "😐"
                    hours >= 4.0 -> "😔"
                    else -> "😴"
                }
                moodsByDate[d] = mood
            }
        } catch (_: Throwable) {
        }

        fun stressFrom(date: LocalDate): Int? {
            val hrvValues = hrvByDate[date]
            if (!hrvValues.isNullOrEmpty()) {
                val avgHrv = hrvValues.average()
                return (100.0 - (avgHrv.coerceIn(10.0, 95.0) - 10.0) * (80.0 / 85.0)).roundToInt().coerceIn(12, 95)
            }
            val hrs = hrByDate[date]
            if (!hrs.isNullOrEmpty()) {
                val avgHr = hrs.average()
                val base = (latestRestingHr ?: 64).toDouble()
                return (25.0 + ((avgHr - base).coerceAtLeast(0.0) * 1.6)).roundToInt().coerceIn(15, 95)
            }
            return null
        }

        val calendarMap = mutableMapOf<LocalDate, Int>()
        val hrvPoints = mutableListOf<Pair<LocalDate, Double>>()
        for (offset in 0..29) {
            val d = today.minusDays(29L - offset)
            hrvByDate[d]?.takeIf { it.isNotEmpty() }?.let { vals ->
                hrvPoints.add(d to vals.average())
            }
            stressFrom(d)?.let { s ->
                calendarMap[d] = s
                if (!moodsByDate.containsKey(d) && offset >= 23) {
                    moodsByDate[d] = when {
                        s <= 30 -> "😊"
                        s <= 50 -> "🙂"
                        s <= 70 -> "😐"
                        else -> "😔"
                    }
                }
            }
        }

        val todayStress = stressFrom(today)
        val yesterdayStress = stressFrom(yesterday)

        val msg = if (todayStress == null && yesterdayStress == null && latestRestingHr == null && moodsByDate.isEmpty()) {
            "Connected to Health Connect (${profile.deviceDisplayName}). No recent heart rate, HRV, or sleep entries found yet."
        } else {
            "Synced with Health Connect (${profile.deviceDisplayName})"
        }

        return@withContext HealthMetricsSnapshot(
            deviceProfile = profile,
            isAvailable = true,
            hasPermission = true,
            statusMessage = msg,
            todayStressAverage = todayStress,
            yesterdayStressAverage = yesterdayStress,
            restingHeartRateBpm = latestRestingHr,
            hrvTrendPoints = hrvPoints,
            stressCalendarByDate = calendarMap,
            syncedMoodsByDate = moodsByDate
        )
    }
}
