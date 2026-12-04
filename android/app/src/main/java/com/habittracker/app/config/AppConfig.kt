package com.habittracker.app.config

/**
 * Central application configuration for backend, ads, and subscription services.
 * Defaults use Google Mobile Ads test unit IDs so builds work safely out of the box;
 * replace with your production AdMob IDs (or inject via CI secrets) before store release.
 */
object AppConfig {
    /**
     * Paste your Supabase Project URL here (e.g. "https://abcdefghijklmnopqrst.supabase.co")
     */
    const val DEFAULT_SUPABASE_URL: String = ""

    /**
     * Paste your Supabase Anon Public Key here
     */
    const val DEFAULT_SUPABASE_ANON_KEY: String = ""

    val isAutoSyncConfigured: Boolean
        get() = DEFAULT_SUPABASE_URL.isNotBlank() && DEFAULT_SUPABASE_ANON_KEY.isNotBlank()

    // AdMob Ad Unit IDs (Android) — defaults to Google's official test IDs
    const val ANDROID_BANNER_AD_UNIT_ID: String = "ca-app-pub-3940256099942544/6300978111"
    const val ANDROID_INTERSTITIAL_AD_UNIT_ID: String = "ca-app-pub-3940256099942544/1033173712"
    const val ANDROID_REWARDED_AD_UNIT_ID: String = "ca-app-pub-3940256099942544/5224354917"

    // Google Play Billing Subscription Product IDs
    const val PRO_MONTHLY_PRODUCT_ID: String = "habittracker_pro_monthly"
    const val PRO_YEARLY_PRODUCT_ID: String = "habittracker_pro_yearly"

    // Add emails here (or inject via CI secret PRO_VIP_EMAILS) to grant ad-free Pro to specific accounts.
    val COMPLIMENTARY_PRO_EMAILS: List<String> = listOf("mickeykera7@gmail.com")

    fun isComplimentaryProEmail(email: String?): Boolean {
        val normalized = email?.trim()?.lowercase().orEmpty()
        if (normalized.isEmpty()) return false
        return COMPLIMENTARY_PRO_EMAILS.any { it.trim().lowercase() == normalized }
    }
}
