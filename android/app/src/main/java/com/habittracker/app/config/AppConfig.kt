package com.habittracker.app.config

/**
 * Central application configuration for backend, ads, and subscription services.
 * Production AdMob IDs are configured below (and can be overridden via CI secrets if needed).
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

    // AdMob Ad Unit IDs (Android)
    const val ANDROID_BANNER_AD_UNIT_ID: String = "ca-app-pub-7617908314207374/7748738207"
    const val ANDROID_INTERSTITIAL_AD_UNIT_ID: String = "ca-app-pub-7617908314207374/5291317018"
    const val ANDROID_REWARDED_AD_UNIT_ID: String = "ca-app-pub-7617908314207374/1039200488"

    // Google Play Billing Subscription Product IDs
    const val PRO_MONTHLY_PRODUCT_ID: String = "habittracker_pro_monthly"
    const val PRO_YEARLY_PRODUCT_ID: String = "habittracker_pro_yearly"

    /** The only account that can see and use "Give someone Pro". */
    const val OWNER_EMAIL: String = "owner@example.com"

    fun isOwnerEmail(email: String?): Boolean = email?.trim()?.lowercase() == OWNER_EMAIL

    // Add emails here (or inject via CI secret PRO_VIP_EMAILS) to grant ad-free Pro to specific accounts.
    val COMPLIMENTARY_PRO_EMAILS: List<String> = listOf(OWNER_EMAIL)

    fun isComplimentaryProEmail(email: String?): Boolean {
        val normalized = email?.trim()?.lowercase().orEmpty()
        if (normalized.isEmpty()) return false
        return COMPLIMENTARY_PRO_EMAILS.any { it.trim().lowercase() == normalized }
    }
}
