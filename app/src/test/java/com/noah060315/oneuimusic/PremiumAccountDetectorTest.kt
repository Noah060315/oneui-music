package com.noah060315.oneuimusic

import com.noah060315.oneuimusic.data.MusicMembership
import com.noah060315.oneuimusic.data.PremiumAccountDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PremiumAccountDetectorTest {

    private fun accountMenu(vararg items: String): String =
        """{"actions":[{"openPopupAction":{"popup":{"multiPageMenuRenderer":{"header":{"activeAccountHeaderRenderer":{"accountName":{"simpleText":"Alex"}}},"sections":[{"multiPageMenuSectionRenderer":{"items":[${items.joinToString(",")}]}}]}}}}]}"""

    private fun linkItem(iconType: String, browseId: String? = null, url: String? = null): String {
        val nav = buildList {
            if (browseId != null) add(""""browseEndpoint":{"browseId":"$browseId"}""")
            if (url != null) add(""""urlEndpoint":{"url":"$url"}""")
        }.joinToString(",")
        return """{"compactLinkRenderer":{"icon":{"iconType":"$iconType"},"navigationEndpoint":{$nav}}}"""
    }

    @Test
    fun parsesMembershipPrecedenceMatchingMetrolist() {
        val offerFree = accountMenu(
            linkItem("MUSIC_FILLED", browseId = "SPunlimited", url = "/music_premium"),
            linkItem("MONETIZATION_ON", browseId = "SPmemberships", url = "/paid_memberships"),
        )
        assertEquals(MusicMembership.FREE, PremiumAccountDetector.parseMembershipFromAccountMenuJson(offerFree))
        assertEquals(false, PremiumAccountDetector.detectFromAccountMenuJson(offerFree))

        val unlimitedUnknown = accountMenu(
            linkItem("UNLIMITED", browseId = "SPunlimited"),
            linkItem("MONETIZATION_ON", browseId = "SPmemberships"),
        )
        assertEquals(MusicMembership.UNKNOWN, PremiumAccountDetector.parseMembershipFromAccountMenuJson(unlimitedUnknown))
        assertNull(PremiumAccountDetector.detectFromAccountMenuJson(unlimitedUnknown))

        val paidMemberships = accountMenu(
            linkItem("MONETIZATION_ON", browseId = "SPmemberships", url = "/paid_memberships"),
        )
        assertEquals(MusicMembership.PREMIUM, PremiumAccountDetector.parseMembershipFromAccountMenuJson(paidMemberships))
        assertEquals(true, PremiumAccountDetector.detectFromAccountMenuJson(paidMemberships))

        val paidByUrlOnly = accountMenu(
            linkItem("ACCOUNT_BOX", url = "https://music.youtube.com/paid_memberships?hl=en"),
        )
        assertEquals(MusicMembership.PREMIUM, PremiumAccountDetector.parseMembershipFromAccountMenuJson(paidByUrlOnly))

        val neutralMenu = accountMenu(linkItem("SETTINGS", browseId = "SPsettings"))
        assertEquals(MusicMembership.UNKNOWN, PremiumAccountDetector.parseMembershipFromAccountMenuJson(neutralMenu))

        val neutralMenuWithUnrelatedUpsell =
            """{"actions":[{"openPopupAction":{"popup":{"multiPageMenuRenderer":{"header":{"activeAccountHeaderRenderer":{"accountName":{"simpleText":"Alex"}}},"sections":[{"multiPageMenuSectionRenderer":{"items":[${linkItem("SETTINGS", browseId = "SPsettings")}]}}]}}}}],"promoText":"Get Music Premium"}"""
        assertEquals(
            MusicMembership.UNKNOWN,
            PremiumAccountDetector.parseMembershipFromAccountMenuJson(neutralMenuWithUnrelatedUpsell),
        )
    }

    @Test
    fun detectsPremiumFromAccountMenuJson() {
        val upsellJson = """{"actions":[{"items":[{"text":"Get Music Premium"}]}]}"""
        assertEquals(false, PremiumAccountDetector.detectFromAccountMenuJson(upsellJson))

        val upsellIconJson = """{"actions":[{"icon":{"iconType":"MUSIC_PREMIUM_UPSELL"}}]}"""
        assertEquals(false, PremiumAccountDetector.detectFromAccountMenuJson(upsellIconJson))

        val memberJson = """{"header":{"icon":{"iconType":"YOUTUBE_MUSIC_PREMIUM"}}}"""
        assertEquals(true, PremiumAccountDetector.detectFromAccountMenuJson(memberJson))

        val paidMembershipsJson = """{"actions":[{"text":"Paid memberships"}]}"""
        assertEquals(true, PremiumAccountDetector.detectFromAccountMenuJson(paidMembershipsJson))

        val neutralJson = """{"header":{"accountName":"Alex"}}"""
        assertNull(PremiumAccountDetector.detectFromAccountMenuJson(neutralJson))
    }

    @Test
    fun detectsPremiumFromHomeTopbarLogo() {
        val premiumHome = """{"topbar":{"topbarLogoRenderer":{"iconImage":{"iconType":"YOUTUBE_MUSIC_PREMIUM"}}}}"""
        assertEquals(true, PremiumAccountDetector.detectFromHomeJson(premiumHome))

        val tooltipHome = """{"topbar":{"topbarLogoRenderer":{"tooltip":"YouTube Music Premium"}}}"""
        assertEquals(true, PremiumAccountDetector.detectFromHomeJson(tooltipHome))

        val labelHome = """{"topbar":{"topbarLogoRenderer":{"label":"YouTube Music Premium"}}}"""
        assertEquals(true, PremiumAccountDetector.detectFromHomeJson(labelHome))

        val freeHome = """{"contents":{"banner":"Get Music Premium"}}"""
        assertEquals(false, PremiumAccountDetector.detectFromHomeJson(freeHome))

        val unknownHome = """{"contents":{"tabs":[]}}"""
        assertNull(PremiumAccountDetector.detectFromHomeJson(unknownHome))
    }

    @Test
    fun identifiesPremiumStreamFormats() {
        assertTrue(PremiumAccountDetector.isPremiumStreamFormat(itag = 141, bitrateKbps = 256))
        assertTrue(PremiumAccountDetector.isPremiumStreamFormat(itag = 774, bitrateKbps = 252))
        assertTrue(PremiumAccountDetector.isPremiumStreamFormat(itag = 999, bitrateKbps = 220))

        assertFalse(PremiumAccountDetector.isPremiumStreamFormat(itag = 140, bitrateKbps = 128))
        assertFalse(PremiumAccountDetector.isPremiumStreamFormat(itag = 251, bitrateKbps = 135))
        assertFalse(PremiumAccountDetector.isPremiumStreamFormat(itag = 139, bitrateKbps = 48))
        assertFalse(PremiumAccountDetector.isPremiumStreamFormat(itag = null, bitrateKbps = null))
    }
}
