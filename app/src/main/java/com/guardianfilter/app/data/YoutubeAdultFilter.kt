package com.guardianfilter.app.data

/**
 * Heuristics for adult / age-gated content inside the YouTube app or youtube.com.
 * This cannot read encrypted video bytes; it uses on-screen text Accessibility exposes.
 */
object YoutubeAdultFilter {
    val YOUTUBE_PACKAGES = setOf(
        "com.google.android.youtube",
        "com.google.android.youtube.tv",
        "com.vanced.android.youtube",
        "com.google.android.apps.youtube.music"
    )

    private val MARKERS = listOf(
        "age-restricted",
        "age restricted",
        "sign in to confirm your age",
        "this video may be inappropriate",
        "may be inappropriate for some users",
        "content warning",
        "for mature audiences",
        "18+",
        "nsfw",
        "xxx",
        "porn",
        "onlyfans",
        "sex tape",
        "nude",
        "naked",
        "hentai",
        "striptease",
        "erotic",
        "adult video",
        "adult content"
    )

    fun isYoutubePackage(packageName: String): Boolean =
        packageName in YOUTUBE_PACKAGES || packageName.contains("youtube")

    fun looksLikeAdultContent(screenText: String): Boolean {
        val t = screenText.lowercase()
        if (t.isBlank()) return false
        return MARKERS.any { t.contains(it) }
    }
}
