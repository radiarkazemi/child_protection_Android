package com.guardianfilter.app.data

/**
 * Built-in adult / NSFW domain blocklist used by the local VPN DNS filter
 * and Accessibility URL scanner. Parents can extend via custom domains.
 */
object AdultDomainList {
    val DOMAINS: Set<String> = setOf(
        "pornhub.com",
        "www.pornhub.com",
        "xvideos.com",
        "www.xvideos.com",
        "xnxx.com",
        "www.xnxx.com",
        "xhamster.com",
        "www.xhamster.com",
        "redtube.com",
        "youporn.com",
        "tube8.com",
        "spankbang.com",
        "chaturbate.com",
        "onlyfans.com",
        "www.onlyfans.com",
        "porn.com",
        "sex.com",
        "xxx.com",
        "brazzers.com",
        "realitykings.com",
        "bangbros.com",
        "adultfriendfinder.com",
        "ashleymadison.com",
        "livejasmin.com",
        "stripchat.com",
        "cam4.com",
        "manyvids.com",
        "fansly.com",
        "nhentai.net",
        "rule34.xxx",
        "gelbooru.com",
        "e621.net",
        "hentaihaven.xxx",
        "javlibrary.com",
        "missav.com",
        "hqporner.com",
        "eporner.com",
        "porntrex.com",
        "tnaflix.com",
        "drtuber.com",
        "beeg.com",
        "nuvid.com",
        "pornhd.com",
        "sexy.com",
        "erome.com",
        "imagefap.com",
        "motherless.com",
        "xtube.com",
        "pornmd.com",
        "adultswim.com" // kept out — entertainment brand; do not add
    ).filterNot { it == "adultswim.com" }.toSet()

    val KEYWORDS: Set<String> = setOf(
        "porn",
        "xxx",
        "nsfw",
        "hentai",
        "onlyfans",
        "xvideos",
        "pornhub",
        "xnxx",
        "xhamster",
        "nude",
        "camgirl",
        "escort"
    )

    fun isBlockedHost(host: String, customBlocked: Set<String>, allowlist: Set<String>): Boolean {
        val h = host.lowercase().trim('.').removePrefix("www.")
        if (h.isBlank()) return false
        if (allowlist.any { matchesDomain(h, it) }) return false
        if (customBlocked.any { matchesDomain(h, it) }) return true
        if (DOMAINS.any { matchesDomain(h, it) }) return true
        // Keyword heuristic on host labels (conservative)
        val labels = h.split('.')
        return labels.any { label -> KEYWORDS.any { kw -> label == kw || label.startsWith("$kw-") } }
    }

    fun isBlockedUrl(url: String, customBlocked: Set<String>, allowlist: Set<String>): Boolean {
        val host = extractHost(url) ?: return KEYWORDS.any { url.lowercase().contains(it) }
        return isBlockedHost(host, customBlocked, allowlist)
    }

    fun extractHost(urlOrHost: String): String? {
        val raw = urlOrHost.trim().lowercase()
        return try {
            when {
                raw.startsWith("http://") || raw.startsWith("https://") ->
                    android.net.Uri.parse(raw).host
                raw.contains("/") -> raw.substringBefore("/").substringBefore(":")
                else -> raw.substringBefore(":")
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun matchesDomain(host: String, pattern: String): Boolean {
        val p = pattern.lowercase().trim('.').removePrefix("www.")
        return host == p || host.endsWith(".$p")
    }
}
