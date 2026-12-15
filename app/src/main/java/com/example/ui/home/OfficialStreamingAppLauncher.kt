package com.example.ui.home

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.domain.model.TmdbWatchProvider
import java.util.Locale

/**
 * Resolves TMDB Watch Providers to installed official Android TV / Android apps
 * (Netflix, Prime Video, Disney+, RaiPlay, Mediaset Infinity, NOW, Apple TV+, etc.)
 * and launches them directly, falling back cleanly to the official TMDB/JustWatch web link.
 */
object OfficialStreamingAppLauncher {

    private data class ProviderPackages(
        val tvPackages: List<String>,
        val mobilePackages: List<String> = emptyList()
    )

    private val providerIdToPackages: Map<Int, ProviderPackages> = mapOf(
        // Netflix
        8 to ProviderPackages(
            tvPackages = listOf("com.netflix.ninja"),
            mobilePackages = listOf("com.netflix.mediaclient")
        ),
        // Amazon Prime Video
        119 to ProviderPackages(
            tvPackages = listOf("com.amazon.amazonvideo.livingroom"),
            mobilePackages = listOf("com.amazon.avod.thirdpartyclient")
        ),
        9 to ProviderPackages(
            tvPackages = listOf("com.amazon.amazonvideo.livingroom"),
            mobilePackages = listOf("com.amazon.avod.thirdpartyclient")
        ),
        10 to ProviderPackages(
            tvPackages = listOf("com.amazon.amazonvideo.livingroom"),
            mobilePackages = listOf("com.amazon.avod.thirdpartyclient")
        ),
        // Disney+
        337 to ProviderPackages(
            tvPackages = listOf("com.disney.disneyplus"),
            mobilePackages = listOf("com.disney.disneyplus")
        ),
        // RaiPlay
        222 to ProviderPackages(
            tvPackages = listOf("it.rainet.androidtv"),
            mobilePackages = listOf("it.rainet")
        ),
        // Mediaset Infinity
        359 to ProviderPackages(
            tvPackages = listOf("it.mediaset.mediasetplay.tv"),
            mobilePackages = listOf("it.mediaset.mediasetplay")
        ),
        // NOW / Sky
        39 to ProviderPackages(
            tvPackages = listOf("com.nowtv.it.tv"),
            mobilePackages = listOf("com.sky.go")
        ),
        29 to ProviderPackages(
            tvPackages = listOf("com.nowtv.it.tv"),
            mobilePackages = listOf("com.sky.go")
        ),
        // Apple TV+
        350 to ProviderPackages(
            tvPackages = listOf("com.apple.atve.androidtv.appletv", "com.apple.atve.sony.appletv")
        ),
        2 to ProviderPackages(
            tvPackages = listOf("com.apple.atve.androidtv.appletv", "com.apple.atve.sony.appletv")
        ),
        // Paramount+
        531 to ProviderPackages(
            tvPackages = listOf("com.cbs.ca", "com.cbs.app"),
            mobilePackages = listOf("com.cbs.app")
        ),
        // Crunchyroll
        283 to ProviderPackages(
            tvPackages = listOf("com.crunchyroll.crunchyroid")
        ),
        // YouTube / YouTube Premium
        192 to ProviderPackages(
            tvPackages = listOf("com.google.android.youtube.tv"),
            mobilePackages = listOf("com.google.android.youtube")
        ),
        188 to ProviderPackages(
            tvPackages = listOf("com.google.android.youtube.tv"),
            mobilePackages = listOf("com.google.android.youtube")
        ),
        // Google TV / Play Movies
        3 to ProviderPackages(
            tvPackages = listOf("com.google.android.videos")
        ),
        // Rakuten TV
        35 to ProviderPackages(
            tvPackages = listOf("tv.wuaki.tv"),
            mobilePackages = listOf("tv.wuaki")
        ),
        // Pluto TV
        300 to ProviderPackages(
            tvPackages = listOf("tv.pluto.android")
        ),
        // MUBI
        11 to ProviderPackages(
            tvPackages = listOf("com.mubi")
        ),
        // Chili
        40 to ProviderPackages(
            tvPackages = listOf("com.chili.androidtv")
        ),
        // Plex
        538 to ProviderPackages(
            tvPackages = listOf("com.plexapp.android")
        )
    )

    private fun candidatePackages(provider: TmdbWatchProvider): List<String> {
        providerIdToPackages[provider.providerId]?.let { entry ->
            return (entry.tvPackages + entry.mobilePackages).distinct()
        }
        val lower = provider.providerName.lowercase(Locale.ROOT)
        return when {
            lower.contains("netflix") -> listOf("com.netflix.ninja", "com.netflix.mediaclient")
            lower.contains("prime") || lower.contains("amazon") ->
                listOf("com.amazon.amazonvideo.livingroom", "com.amazon.avod.thirdpartyclient")
            lower.contains("disney") -> listOf("com.disney.disneyplus")
            lower.contains("raiplay") || lower.contains("rai play") -> listOf("it.rainet.androidtv", "it.rainet")
            lower.contains("mediaset") || lower.contains("infinity") ->
                listOf("it.mediaset.mediasetplay.tv", "it.mediaset.mediasetplay")
            lower.contains("now") || lower.contains("sky") -> listOf("com.nowtv.it.tv", "com.sky.go")
            lower.contains("apple") -> listOf("com.apple.atve.androidtv.appletv", "com.apple.atve.sony.appletv")
            lower.contains("paramount") -> listOf("com.cbs.ca", "com.cbs.app")
            lower.contains("youtube") -> listOf("com.google.android.youtube.tv", "com.google.android.youtube")
            lower.contains("crunchyroll") -> listOf("com.crunchyroll.crunchyroid")
            lower.contains("rakuten") -> listOf("tv.wuaki.tv", "tv.wuaki")
            lower.contains("pluto") -> listOf("tv.pluto.android")
            lower.contains("mubi") -> listOf("com.mubi")
            lower.contains("plex") -> listOf("com.plexapp.android")
            else -> emptyList()
        }
    }

    fun isOfficialAppInstalled(context: Context, provider: TmdbWatchProvider): Boolean {
        val pm = context.packageManager
        return candidatePackages(provider).any { pkg ->
            pm.getLeanbackLaunchIntentForPackage(pkg) != null || pm.getLaunchIntentForPackage(pkg) != null
        }
    }

    /**
     * Launches the official streaming app if installed on the TV/device; otherwise opens the
     * official TMDB/JustWatch watch page in the browser.
     * Returns true if an installed official app was launched directly.
     */
    fun launchProvider(
        context: Context,
        provider: TmdbWatchProvider,
        title: String,
        fallbackWebUrl: String
    ): Boolean {
        val pm = context.packageManager
        for (pkg in candidatePackages(provider)) {
            // Try direct YouTube search deep link when launching YouTube
            if (pkg.startsWith("com.google.android.youtube") && title.isNotBlank()) {
                val ytIntent = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(title)}")
                ).apply {
                    setPackage(pkg)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (ytIntent.resolveActivity(pm) != null) {
                    val launched = runCatching { context.startActivity(ytIntent) }.isSuccess
                    if (launched) return true
                }
            }

            val launchIntent = pm.getLeanbackLaunchIntentForPackage(pkg)
                ?: pm.getLaunchIntentForPackage(pkg)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                val launched = runCatching { context.startActivity(launchIntent) }.isSuccess
                if (launched) return true
            }
        }

        // Fallback to official TMDB / JustWatch streaming availability page
        if (fallbackWebUrl.isNotBlank()) {
            runCatching {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(fallbackWebUrl)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }
        }
        return false
    }
}
