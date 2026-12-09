package com.guardianfilter.app.data

import android.content.Context
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.atomic.AtomicReference
import java.util.zip.GZIPInputStream

/**
 * Built-in adult / NSFW domain blocklist used by the local VPN DNS filter
 * and Accessibility URL scanner. Parents can extend via custom domains.
 *
 * Primary source is assets/adult_domains.bin (gzip of 100k+ adult sites).
 * Keyword heuristics also catch adult-named hosts that are not yet listed.
 * Mainstream sites such as YouTube/Google are not in this domain list.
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
        "exhentai.org", "javlibrary.com", "javdb.com", "jable.tv", "avgle.com",
        "bongacams.com", "myfreecams.com", "streamate.com", "adultfriendfinder.com"
    )

    /**
     * Host-label keywords that indicate adult sites even when not in the static list.
     * Matched against individual DNS labels (not the whole URL) to reduce false positives.
     */
    val KEYWORDS: Set<String> = setOf(
        "porn", "porno", "pornhub", "pornstar", "xxx", "nsfw", "hentai", "onlyfans",
        "xvideos", "xnxx", "xhamster", "nude", "nudes", "camgirl", "camgirls", "escort",
        "escorts", "jav", "javhub", "rule34", "fansly", "stripchat", "chaturbate",
        "brazzers", "sexcam", "sexcams", "deepfake", "deepfakes", "redtube", "youporn",
        "spankbang", "tube8", "nhentai", "missav", "hanime", "erotic", "erotica",
        "nudecams", "adultvideo", "adultvideos", "webcamsex", "sexvideo", "sexvideos",
        "fap", "faphouse", "thot", "thots", "blowjob", "milf", "hentaihaven",
        "livejasmin", "bongacams", "myfreecams", "eporner", "hqporner", "youjizz",
        "motherless", "imagefap", "tnaflix", "drtuber", "gotporn", "sunporno",
        "anyporn", "empflix", "porntrex", "sxyprn", "daftsex", "avgle", "jable"
    )

    /**
     * High-signal adult tube / cam site markers for Accessibility screen scans.
     * These catch sites like Pornhub / XVideos / XNXX (video tubes), not YouTube.
     */
    val SCREEN_MARKERS: List<String> = listOf(
        "pornhub.com", "pornhub.org", "xvideos.com", "xnxx.com", "xhamster.com",
        "redtube.com", "youporn.com", "tube8.com", "spankbang.com", "chaturbate.com",
        "stripchat.com", "livejasmin.com", "bongacams.com", "cam4.com", "myfreecams.com",
        "onlyfans.com", "fansly.com", "brazzers.com", "realitykings.com", "bangbros.com",
        "nhentai.net", "rule34.xxx", "missav.com", "hqporner.com", "eporner.com",
        "porntrex.com", "beeg.com", "erome.com", "motherless.com", "youjizz.com",
        "daftsex.com", "sxyprn.com", "thisvid.com", "imagefap.com", "tnaflix.com",
        "drtuber.com", "gotporn.com", "sunporno.com", "anyporn.com", "4tube.com",
        "empflix.com", "pornmd.com", "theporndude.com", "mrdeepfakes.com", "hanime.tv",
        "e-hentai.org", "exhentai.org", "javlibrary.com", "javdb.com", "jable.tv",
        "avgle.com", "manyvids.com", "fancentro.com", "adultfriendfinder.com",
        "pornhubpremium.com", "xhamsterlive.com", "xnxx.tv", "xvideos2.com"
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
            val fromBin = readDomainLines(ctx, "adult_domains.bin", gzipped = true)
            if (fromBin != null && fromBin.isNotEmpty()) return fromBin
            readDomainLines(ctx, "adult_domains.txt", gzipped = false)
        } catch (_: Exception) {
            null
        }
    }

    private fun readDomainLines(
        context: Context,
        assetName: String,
        gzipped: Boolean
    ): Set<String>? {
        return try {
            context.assets.open(assetName).use { raw ->
                val stream = if (gzipped) GZIPInputStream(raw) else raw
                BufferedReader(InputStreamReader(stream)).useLines { lines ->
                    lines
                        .map { it.trim().lowercase() }
                        .filter { it.isNotBlank() && !it.startsWith("#") }
                        .map { it.removePrefix("www.") }
                        .filter { it.contains('.') && !it.contains(' ') }
                        .toSet()
                }.ifEmpty { null }
            }
        } catch (_: Exception) {
            null
        }
    }

    fun isBlockedHost(host: String, customBlocked: Set<String>, allowlist: Set<String>): Boolean {
        val h = host.lowercase().trim('.').removePrefix("www.")
        if (h.isBlank()) return false
        if (hostOrParentsInSet(h, allowlist)) return false
        if (hostOrParentsInSet(h, customBlocked)) return true
        if (hostOrParentsInSet(h, domains())) return true
        val labels = h.split('.')
        return labels.any { labelMatchesKeyword(it) }
    }

    /** Fast suffix lookup: host, then parents (a.b.c → b.c → c). */
    private fun hostOrParentsInSet(host: String, set: Set<String>): Boolean {
        if (set.isEmpty()) return false
        var cur = host
        while (true) {
            if (set.contains(cur)) return true
            val dot = cur.indexOf('.')
            if (dot < 0) return false
            cur = cur.substring(dot + 1)
        }
    }

    private fun labelMatchesKeyword(label: String): Boolean {
        return KEYWORDS.any { kw ->
            label == kw ||
                label.startsWith("$kw-") ||
                label.endsWith("-$kw") ||
                (label.startsWith(kw) && label.length <= kw.length + 2) ||
                (
                    kw.length >= 4 && (
                        label.endsWith(kw) ||
                            label.contains("-$kw") ||
                            label.contains("$kw-")
                        )
                    )
        }
    }

    /** Search helper for the in-app domain browser (caps results). */
    fun search(context: Context, query: String, limit: Int = 200): List<String> {
        val q = query.trim().lowercase()
        if (q.length < 2) return emptyList()
        return domains(context)
            .asSequence()
            .filter { it.contains(q) }
            .sorted()
            .take(limit)
            .toList()
    }

    fun isBlockedUrl(url: String, customBlocked: Set<String>, allowlist: Set<String>): Boolean {
        val host = extractHost(url) ?: return KEYWORDS.any { url.lowercase().contains(it) }
        return isBlockedHost(host, customBlocked, allowlist)
    }

    /**
     * Fast scan of visible browser/app text for known adult tube domains.
     * Returns the matched marker (e.g. pornhub.com) or null.
     */
    fun findAdultMarkerInText(text: String, customBlocked: Set<String>, allowlist: Set<String>): String? {
        val t = text.lowercase()
        if (t.isBlank()) return null
        for (marker in SCREEN_MARKERS) {
            if (t.contains(marker)) {
                if (allowlist.any { marker == it || marker.endsWith(".$it") || it.endsWith(".$marker") }) {
                    continue
                }
                return marker
            }
        }
        for (custom in customBlocked) {
            val c = custom.lowercase().removePrefix("www.")
            if (c.length >= 4 && t.contains(c)) return c
        }
        return null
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
