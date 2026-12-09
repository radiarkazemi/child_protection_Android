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
 * 2) Scans browser/app UI for adult tube sites (Pornhub, XVideos, XNXX, …).
 * 3) Optionally (off by default) filters adult-looking content inside YouTube app.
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
            val screen = collectText(root)
            val custom = prefs.getCustomBlockedDomains()
            val allow = prefs.getAllowlistDomains()

            // Adult tube / cam sites first (not YouTube).
            val marker = AdultDomainList.findAdultMarkerInText(screen, custom, allow)
            if (marker != null) {
                blockWeb(pkg, marker)
                return
            }

            val urlHit = findAdultUrlInText(screen, custom, allow)
            if (urlHit != null) {
                blockWeb(pkg, urlHit)
                return
            }

            // Optional YouTube-app-only heuristic (disabled by default).
            if (prefs.youtubeAdultFilter && YoutubeAdultFilter.isYoutubePackage(pkg)) {
                if (YoutubeAdultFilter.looksLikeAdultContent(screen)) {
                    blockWeb(pkg, "youtube-adult", R.string.block_reason_youtube)
                }
            }
        } finally {
            try {
                root.recycle()
            } catch (_: Exception) {
            }
        }
    }

    private fun blockWeb(pkg: String, host: String, reasonRes: Int = R.string.block_reason_web) {
        val now = System.currentTimeMillis()
        if (now - lastUrlBlockAt < 900) return
        lastUrlBlockAt = now
        prefsBump(host)
        val reason = if (reasonRes == R.string.block_reason_web) {
            getString(R.string.block_reason_web, host)
        } else {
            getString(reasonRes)
        }
        showBlockOverlay(pkg, reason)
        performGlobalAction(GLOBAL_ACTION_BACK)
    }

    private fun prefsBump(host: String) {
        GuardianApp.instance.prefs.bumpBlockEvent("web", host)
    }

    private fun collectText(node: AccessibilityNodeInfo): String {
        val sb = StringBuilder(2048)
        fun walk(n: AccessibilityNodeInfo, depth: Int) {
            if (depth > 28 || sb.length > 12000) return
            n.text?.let { sb.append(it).append(' ') }
            n.contentDescription?.let { sb.append(it).append(' ') }
            n.hintText?.let { sb.append(it).append(' ') }
            n.viewIdResourceName?.let { sb.append(it).append(' ') }
            for (i in 0 until n.childCount) {
                val c = n.getChild(i) ?: continue
                try {
                    walk(c, depth + 1)
                } finally {
                    try {
                        c.recycle()
                    } catch (_: Exception) {
                    }
                }
            }
        }
        walk(node, 0)
        return sb.toString()
    }

    private fun findAdultUrlInText(
        text: String,
        custom: Set<String>,
        allow: Set<String>
    ): String? {
        val urlRegex =
            Regex("""https?://[^\s]+|www\.[a-z0-9.-]+\.[a-z]{2,}|(?:[a-z0-9-]+\.)+(?:com|net|org|xxx|tv|io|co|app|me|cc|ru|to)(?:/[^\s]*)?""")
        urlRegex.findAll(text.lowercase()).forEach { match ->
            val candidate = match.value.trimEnd('.', ',', ')', ']', '"', '\'')
            if (AdultDomainList.isBlockedUrl(candidate, custom, allow)) {
                return AdultDomainList.extractHost(candidate) ?: candidate
            }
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
