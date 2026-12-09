package com.guardianfilter.app.data

import android.content.Context
import java.util.concurrent.atomic.AtomicReference

/**
 * Built-in adult / NSFW domain blocklist used by the local VPN DNS filter
 * and Accessibility URL scanner. Parents can extend via custom domains.
 */
object AdultDomainList {
    private val cached = AtomicReference<Set<String>?>(null)

    private val FALLBACK: Set<String> = setOf(
        "pornhub.com", "xvideos.com", "xnxx.com", "xhamster.com", "redtube.com",
        "youporn.com", "tube8.com", "spankbang.com", "chaturbate.com", "onlyfans.com",
        "fansly.com", "brazzers.com", "realitykings.com", "bangbros.com", "livejasmin.com",
        "stripchat.com", "cam4.com", "manyvids.com", "nhentai.net", "rule34.xxx",
        "gelbooru.com", "e621.net", "missav.com", "hqporner.com", "eporner.com",
        "porntrex.com", "beeg.com", "erome.com", "motherless.com", "youjizz.com",
        "daftsex.com", "sxyprn.com", "thisvid.com", "imagefap.com", "tnaflix.com",
        "drtuber.com", "nuvid.com", "gotporn.com", "sunporno.com", "anyporn.com",
        "4tube.com", "empflix.com", "porn.com", "sex.com", "xxx.com", "pornmd.com",
        "theporndude.com", "mrdeepfakes.com", "hanime.tv", "hitomi.la", "e-hentai.org",
        "exhentai.org", "javlibrary.com", "javdb.com", "jable.tv", "avgle.com"
    )

    val KEYWORDS: Set<String> = setOf(
        "porn", "xxx", "nsfw", "hentai", "onlyfans", "xvideos", "pornhub", "xnxx",
        "xhamster", "nude", "camgirl", "escort", "jav", "rule34", "fansly", "stripchat",
        "chaturbate", "brazzers", "sexcam", "deepfake", "thot"
    )

    fun domains(context: Context? = null): Set<String> {
        cached.get()?.let { return it }
        val loaded = loadFromAssets(context) ?: FALLBACK
        cached.compareAndSet(null, loaded)
        return cached.get() ?: loaded
    }

    /** Convenience for callers that already have Application context. */
    val DOMAINS: Set<String>
        get() = domains(null)

    fun ensureLoaded(context: Context) {
        domains(context.applicationContext)
    }

    private fun loadFromAssets(context: Context?): Set<String>? {
        val ctx = context ?: try {
            com.guardianfilter.app.GuardianApp.instance
        } catch (_: Exception) {
            null
        } ?: return null
        return try {
            ctx.assets.open("adult_domains.txt").bufferedReader().useLines { lines ->
                lines
                    .map { it.trim().lowercase() }
                    .filter { it.isNotBlank() && !it.startsWith("#") }
                    .map { it.removePrefix("www.") }
                    .filter { it.contains('.') && !it.contains(' ') }
                    .toSet()
            }.ifEmpty { null }
        } catch (_: Exception) {
            null
        }
    }

    fun isBlockedHost(host: String, customBlocked: Set<String>, allowlist: Set<String>): Boolean {
        val h = host.lowercase().trim('.').removePrefix("www.")
        if (h.isBlank()) return false
        if (allowlist.any { matchesDomain(h, it) }) return false
        if (customBlocked.any { matchesDomain(h, it) }) return true
        if (domains().any { matchesDomain(h, it) }) return true
        val labels = h.split('.')
        return labels.any { label ->
            KEYWORDS.any { kw -> label == kw || label.startsWith("$kw-") || label.endsWith(kw) }
        }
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
