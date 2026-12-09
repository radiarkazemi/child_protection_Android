package com.guardianfilter.app.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdultDomainListTest {
    @Test
    fun blocksKnownAdultHosts() {
        assertTrue(AdultDomainList.isBlockedHost("pornhub.com", emptySet(), emptySet()))
        assertTrue(AdultDomainList.isBlockedHost("www.xvideos.com", emptySet(), emptySet()))
        assertTrue(AdultDomainList.isBlockedHost("m.xnxx.com", emptySet(), emptySet()))
        assertTrue(AdultDomainList.isBlockedHost("onlyfans.com", emptySet(), emptySet()))
        assertTrue(AdultDomainList.isBlockedHost("missav.com", emptySet(), emptySet()))
    }

    @Test
    fun allowsNormalSites() {
        assertFalse(AdultDomainList.isBlockedHost("google.com", emptySet(), emptySet()))
        assertFalse(AdultDomainList.isBlockedHost("youtube.com", emptySet(), emptySet()))
        assertFalse(AdultDomainList.isBlockedHost("samsung.com", emptySet(), emptySet()))
        assertFalse(AdultDomainList.isBlockedHost("github.com", emptySet(), emptySet()))
        assertFalse(AdultDomainList.isBlockedHost("wikipedia.org", emptySet(), emptySet()))
        assertFalse(AdultDomainList.isBlockedHost("telegram.org", emptySet(), emptySet()))
        assertFalse(AdultDomainList.isBlockedHost("instagram.com", emptySet(), emptySet()))
    }

    @Test
    fun blocksAdultNamedHostsByKeyword() {
        assertTrue(AdultDomainList.isBlockedHost("super-porn-tube.net", emptySet(), emptySet()))
        assertTrue(AdultDomainList.isBlockedHost("freehentai.example", emptySet(), emptySet()))
        assertTrue(AdultDomainList.isBlockedHost("cams.xxx", emptySet(), emptySet()))
    }

    @Test
    fun findsAdultTubeMarkersInScreenText() {
        assertTrue(
            AdultDomainList.findAdultMarkerInText(
                "Open https://www.pornhub.com/video/1 now",
                emptySet(),
                emptySet()
            ) == "pornhub.com"
        )
        assertTrue(
            AdultDomainList.findAdultMarkerInText(
                "visit xvideos.com tonight",
                emptySet(),
                emptySet()
            ) == "xvideos.com"
        )
        assertTrue(
            AdultDomainList.findAdultMarkerInText(
                "Watch something on youtube.com",
                emptySet(),
                emptySet()
            ) == null
        )
    }

    @Test
    fun respectsAllowlistAndCustomBlock() {
        assertFalse(
            AdultDomainList.isBlockedHost("pornhub.com", emptySet(), setOf("pornhub.com"))
        )
        assertTrue(
            AdultDomainList.isBlockedHost(
                "bad.example.com",
                setOf("bad.example.com"),
                emptySet()
            )
        )
    }

    @Test
    fun blocksUrls() {
        assertTrue(
            AdultDomainList.isBlockedUrl(
                "https://www.pornhub.com/video/1",
                emptySet(),
                emptySet()
            )
        )
        assertFalse(
            AdultDomainList.isBlockedUrl("https://wikipedia.org/wiki/Test", emptySet(), emptySet())
        )
    }

    @Test
    fun fallbackDomainSetIsLarge() {
        assertTrue(AdultDomainList.DOMAINS.size >= 20)
    }
}
