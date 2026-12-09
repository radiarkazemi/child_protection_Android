package com.guardianfilter.app.block

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.guardianfilter.app.GuardianApp
import com.guardianfilter.app.data.AdultDomainList

/**
 * Second-line enforcement:
 * 1) Blocks selected apps by detecting foreground package and showing overlay.
 * 2) Scans browser address / page text for adult URLs even if a third-party VPN
 *    bypasses the local DNS filter.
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
                showBlockOverlay(pkg, getString(com.guardianfilter.app.R.string.block_reason_app))
            }
            return
        }

        if (!prefs.webFilterEnabled) return
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED &&
            event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
        ) {
            return
        }

        val root = rootInActiveWindow ?: return
        val suspect = findAdultUrl(root, prefs.getCustomBlockedDomains(), prefs.getAllowlistDomains())
        root.recycle()
        if (suspect != null) {
            val now = System.currentTimeMillis()
            if (now - lastUrlBlockAt < 1500) return
            lastUrlBlockAt = now
            prefs.bumpBlockEvent("web", suspect)
            showBlockOverlay(pkg, getString(com.guardianfilter.app.R.string.block_reason_web, suspect))
            // Best-effort: leave the offending app / page
            performGlobalAction(GLOBAL_ACTION_BACK)
        }
    }

    private fun findAdultUrl(
        node: AccessibilityNodeInfo,
        custom: Set<String>,
        allow: Set<String>
    ): String? {
        val text = buildString {
            node.text?.let { append(it).append(' ') }
            node.contentDescription?.let { append(it).append(' ') }
            node.viewIdResourceName?.let { append(it).append(' ') }
        }.lowercase()

        // Common URL-looking tokens
        val urlRegex = Regex("""https?://[^\s]+|www\.[a-z0-9.-]+\.[a-z]{2,}|(?:[a-z0-9-]+\.)+(?:com|net|org|xxx|tv|io|co)(?:/[^\s]*)?""")
        urlRegex.findAll(text).forEach { match ->
            val candidate = match.value
            if (AdultDomainList.isBlockedUrl(candidate, custom, allow)) {
                return AdultDomainList.extractHost(candidate) ?: candidate
            }
        }

        // Direct keyword host hits in address bars
        AdultDomainList.KEYWORDS.forEach { kw ->
            if (text.contains(kw) && text.contains(".")) {
                val host = AdultDomainList.extractHost(text) ?: return@forEach
                if (AdultDomainList.isBlockedHost(host, custom, allow)) return host
            }
        }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = findAdultUrl(child, custom, allow)
            child.recycle()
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
