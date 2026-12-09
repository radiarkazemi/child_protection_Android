package com.guardianfilter.app.block

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.guardianfilter.app.GuardianApp
import com.guardianfilter.app.R
import com.guardianfilter.app.data.AdultDomainList
import com.guardianfilter.app.data.YoutubeAdultFilter

/**
 * Primary enforcement for blacklist mode (works with any third-party VPN):
 * 1) Blocks selected apps (e.g. Instagram) immediately — Telegram stays usable.
 * 2) Scans browser UI for adult / blocked site URLs.
 * 3) Optionally filters adult / age-restricted content inside YouTube.
 */
class AppGuardAccessibilityService : AccessibilityService() {

    private var lastBlockedPackage: String? = null
    private var lastUrlBlockAt = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val prefs = GuardianApp.instance.prefs
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName) return

        if (prefs.isTemporarilyPaused()) return

        // Block listed apps regardless of VPN (Instagram blocked, Telegram allowed).
        if (prefs.isPackageBlocked(pkg)) {
            if (lastBlockedPackage != pkg ||
                event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
            ) {
                lastBlockedPackage = pkg
                prefs.bumpBlockEvent("app", pkg)
                showBlockOverlay(pkg, getString(R.string.block_reason_app))
                performGlobalAction(GLOBAL_ACTION_HOME)
            }
            return
        } else if (lastBlockedPackage == pkg) {
            lastBlockedPackage = null
        }

        if (!prefs.webFilterEnabled) return
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED &&
            event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
        ) {
            return
        }

        val root = rootInActiveWindow ?: return
        try {
            // YouTube adult / age-restricted filter (when YouTube app itself is allowed)
            if (prefs.youtubeAdultFilter && YoutubeAdultFilter.isYoutubePackage(pkg)) {
                val screen = collectText(root)
                if (YoutubeAdultFilter.looksLikeAdultContent(screen)) {
                    val now = System.currentTimeMillis()
                    if (now - lastUrlBlockAt >= 1200) {
                        lastUrlBlockAt = now
                        prefs.bumpBlockEvent("web", "youtube-adult")
                        showBlockOverlay(pkg, getString(R.string.block_reason_youtube))
                        performGlobalAction(GLOBAL_ACTION_BACK)
                    }
                    return
                }
            }

            val suspect =
                findAdultUrl(root, prefs.getCustomBlockedDomains(), prefs.getAllowlistDomains())
            if (suspect != null) {
                val now = System.currentTimeMillis()
                if (now - lastUrlBlockAt < 1200) return
                lastUrlBlockAt = now
                prefs.bumpBlockEvent("web", suspect)
                showBlockOverlay(pkg, getString(R.string.block_reason_web, suspect))
                performGlobalAction(GLOBAL_ACTION_BACK)
            }
        } finally {
            try {
                root.recycle()
            } catch (_: Exception) {
            }
        }
    }

    private fun collectText(node: AccessibilityNodeInfo): String {
        val sb = StringBuilder()
        fun walk(n: AccessibilityNodeInfo) {
            n.text?.let { sb.append(it).append(' ') }
            n.contentDescription?.let { sb.append(it).append(' ') }
            for (i in 0 until n.childCount) {
                val c = n.getChild(i) ?: continue
                walk(c)
                // Do not recycle here — caller may still walk the same tree.
            }
        }
        walk(node)
        return sb.toString()
    }

    private fun findAdultUrl(
        node: AccessibilityNodeInfo,
        custom: Set<String>,
        allow: Set<String>
    ): String? {
        val text = buildString {
            node.text?.let { append(it).append(' ') }
            node.contentDescription?.let { append(it).append(' ') }
        }.lowercase()

        val urlRegex =
            Regex("""https?://[^\s]+|www\.[a-z0-9.-]+\.[a-z]{2,}|(?:[a-z0-9-]+\.)+(?:com|net|org|xxx|tv|io|co|app)(?:/[^\s]*)?""")
        urlRegex.findAll(text).forEach { match ->
            val candidate = match.value
            if (AdultDomainList.isBlockedUrl(candidate, custom, allow)) {
                return AdultDomainList.extractHost(candidate) ?: candidate
            }
        }

        AdultDomainList.KEYWORDS.forEach { kw ->
            if (text.contains(kw) && text.contains(".")) {
                val host = AdultDomainList.extractHost(text) ?: return@forEach
                if (AdultDomainList.isBlockedHost(host, custom, allow)) return host
            }
        }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = findAdultUrl(child, custom, allow)
            try {
                child.recycle()
            } catch (_: Exception) {
            }
            if (found != null) return found
        }
        return null
    }

    private fun showBlockOverlay(blockedPackage: String, reason: String) {
        val intent = Intent(this, BlockOverlayActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(BlockOverlayActivity.EXTRA_PACKAGE, blockedPackage)
            putExtra(BlockOverlayActivity.EXTRA_REASON, reason)
        }
        startActivity(intent)
    }

    override fun onInterrupt() = Unit
}
