package com.guardianfilter.app.data

/**
 * Packages commonly restricted by parents. Used to pre-check / quick-select
 * when those apps are installed on the device.
 */
object SuggestedApps {
    val BROWSERS = listOf(
        "com.android.chrome",
        "com.chrome.beta",
        "com.sec.android.app.sbrowser",
        "com.opera.browser",
        "com.opera.mini.native",
        "com.brave.browser",
        "org.mozilla.firefox",
        "com.microsoft.emmx",
        "com.kiwibrowser.browser",
        "com.duckduckgo.mobile.android",
        "com.vivaldi.browser",
        "com.uc.browser.en",
        "mark.via.gp"
    )

    val SOCIAL = listOf(
        "com.instagram.android",
        "com.zhiliaoapp.musically", // TikTok
        "com.ss.android.ugc.trill",
        "com.snapchat.android",
        "com.twitter.android",
        "com.reddit.frontpage",
        "com.discord",
        "com.facebook.katana",
        "com.facebook.lite",
        "com.whatsapp",
        "org.telegram.messenger",
        "com.telegram.messenger",
        "com.pinterest",
        "com.tumblr",
        "com.linkedin.android"
    )

    val DATING = listOf(
        "com.tinder",
        "com.badoo.mobile",
        "com.grindrapp.android",
        "com.match.android.matchmobile",
        "co.hinge.app",
        "com.bumble.app",
        "com.okcupid.okcupid"
    )

    val VPN_PROXY = listOf(
        "com.v2ray.ang",
        "com.github.metacubex.clash.meta",
        "com.github.kranbayan.clash",
        "io.nekohasekai.sagernet",
        "com.singbox",
        "com.wireguard.android",
        "com.surfshark.vpnclient.android",
        "com.nordvpn.android",
        "com.expressvpn.vpn",
        "free.vpn.unblock.proxy.turbovpn",
        "com.cloudflare.onedotonedotonedotone"
    )

    val VIDEO_ADULT_RISK = listOf(
        "com.google.android.youtube",
        "com.google.android.apps.youtube.kids",
        "com.netflix.mediaclient",
        "com.amazon.avod.thirdpartyclient",
        "com.reddit.frontpage"
    )

    val ALL_SUGGESTED: Set<String> =
        (BROWSERS + SOCIAL + DATING + VPN_PROXY + VIDEO_ADULT_RISK).toSet()

    fun categoryOf(packageName: String): String? = when (packageName) {
        in BROWSERS -> "Browser"
        in SOCIAL -> "Social"
        in DATING -> "Dating"
        in VPN_PROXY -> "VPN / Proxy"
        in VIDEO_ADULT_RISK -> "Video"
        else -> null
    }
}
