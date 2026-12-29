package com.allonapp.planner

import android.app.Activity
import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.RequestConfiguration
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform

/** Free + ads. Ads are shown only on Today and Progress (never during workouts, alarms or on Settings),
 * and are never targeted using health data. Consent form (UMP) runs first where the law requires it. */
object Ads {
    var ready by mutableStateOf(false)
    private var started = false
    private var sdkStarted = false

    /** AdMob only serves to apps it can match to a store listing, so ads run only for Play installs (and debug test ads). */
    fun allowed(context: Context): Boolean {
        if (BuildConfig.DEBUG) return true
        val installer = runCatching {
            if (android.os.Build.VERSION.SDK_INT >= 30) context.packageManager.getInstallSourceInfo(context.packageName).installingPackageName
            else @Suppress("DEPRECATION") context.packageManager.getInstallerPackageName(context.packageName)
        }.getOrNull()
        return installer == "com.android.vending"
    }

    fun init(activity: Activity) {
        if (!allowed(activity)) return
        if (started) return
        started = true
        val info = UserMessagingPlatform.getConsentInformation(activity)
        info.requestConsentInfoUpdate(
            activity,
            ConsentRequestParameters.Builder().build(),
            { UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { startSdk(activity, info) } },
            { startSdk(activity, info) }
        )
        if (info.canRequestAds()) startSdk(activity, info)
    }

    private fun startSdk(activity: Activity, info: ConsentInformation) {
        if (sdkStarted || !info.canRequestAds()) return
        sdkStarted = true
        MobileAds.setRequestConfiguration(
            RequestConfiguration.Builder().setMaxAdContentRating(RequestConfiguration.MAX_AD_CONTENT_RATING_T).build()
        )
        MobileAds.initialize(activity.applicationContext) { ready = true }
    }

    fun privacyOptionsRequired(context: Context): Boolean =
        allowed(context) && UserMessagingPlatform.getConsentInformation(context).privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

    fun showPrivacyOptions(activity: Activity) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { }
    }
}

@Composable
fun BannerAd(modifier: Modifier = Modifier) {
    if (!Ads.ready) return
    val unit = BuildConfig.ADMOB_BANNER_ID
    Box(modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
        AndroidView(
            modifier = Modifier.width(320.dp).height(50.dp),
            factory = { ctx ->
                AdView(ctx).apply {
                    setAdSize(AdSize.BANNER)
                    adUnitId = unit
                    loadAd(AdRequest.Builder().build())
                }
            },
            onRelease = { it.destroy() }
        )
    }
}
