package com.habittracker.app.monetization

import android.app.Activity
import android.content.Context
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.habittracker.app.config.AppConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AdManager(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("habit_tracker_prefs", Context.MODE_PRIVATE)

    private val _adFreeHabitCredits = MutableStateFlow(prefs.getInt("ad_free_habit_credits", 0))
    val adFreeHabitCredits: StateFlow<Int> = _adFreeHabitCredits.asStateFlow()

    private var interstitialAd: InterstitialAd? = null
    private var rewardedAd: RewardedAd? = null

    init {
        try {
            MobileAds.initialize(appContext) {}
            preloadInterstitial()
            preloadRewarded()
        } catch (_: Exception) {
        }
    }

    fun preloadInterstitial() {
        val request = AdRequest.Builder().build()
        InterstitialAd.load(
            appContext,
            AppConfig.ANDROID_INTERSTITIAL_AD_UNIT_ID,
            request,
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    interstitialAd = ad
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    interstitialAd = null
                }
            }
        )
    }

    fun preloadRewarded() {
        val request = AdRequest.Builder().build()
        RewardedAd.load(
            appContext,
            AppConfig.ANDROID_REWARDED_AD_UNIT_ID,
            request,
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    rewardedAd = ad
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    rewardedAd = null
                }
            }
        )
    }

    fun consumeHabitCreditIfAvailable(): Boolean {
        val current = _adFreeHabitCredits.value
        if (current <= 0) return false
        setCredits(current - 1)
        return true
    }

    fun grantThreeHabitPackAfterCurrent(): Unit {
        // 1 habit is added immediately, leaving 2 more ad-free habit additions
        setCredits(_adFreeHabitCredits.value + 2)
    }

    private fun setCredits(value: Int) {
        val safe = maxOf(0, value)
        _adFreeHabitCredits.value = safe
        prefs.edit().putInt("ad_free_habit_credits", safe).apply()
    }

    fun hasLoadedInterstitial(): Boolean = interstitialAd != null

    fun hasLoadedRewarded(): Boolean = rewardedAd != null

    fun showInterstitialIfLoaded(activity: Activity?, onFinished: () -> Unit): Boolean {
        val ad = interstitialAd
        if (activity == null || ad == null) return false
        interstitialAd = null
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                preloadInterstitial()
                onFinished()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                preloadInterstitial()
                onFinished()
            }
        }
        ad.show(activity)
        return true
    }

    fun showRewardedIfLoaded(
        activity: Activity?,
        onRewardEarned: () -> Unit,
        onDismissedWithoutReward: () -> Unit
    ): Boolean {
        val ad = rewardedAd
        if (activity == null || ad == null) return false
        rewardedAd = null
        var earned = false
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                preloadRewarded()
                if (earned) onRewardEarned() else onDismissedWithoutReward()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                preloadRewarded()
                onDismissedWithoutReward()
            }
        }
        ad.show(activity) {
            earned = true
        }
        return true
    }
}
