package com.sarim.jiotvplus.mobile

import com.sarim.jiotvplus.mobile.feature.player.PlaybackRedirectValidator
import com.sarim.jiotvplus.mobile.feature.player.PlaybackUrlPolicy
import com.sarim.jiotvplus.mobile.feature.player.RedirectRejectionReason
import com.sarim.jiotvplus.mobile.feature.player.RedirectValidationResult
import com.sarim.jiotvplus.mobile.feature.player.UrlRejectionReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackRedirectValidatorTest {

    private val policy = PlaybackUrlPolicy(setOf("cdn-a.example.test", "cdn-b.example.test"))
    private val validator = PlaybackRedirectValidator(policy, maxRedirects = 3)

    @Test
    fun allowsSameHostAndExplicitlyAllowlistedCrossHostHttpsRedirects() {
        val current = "https://cdn-a.example.test/live/master.m3u8"
        val r1 = validator.validateHop(current, "/live/variant.m3u8", setOf(current), 0)
        assertTrue(r1 is RedirectValidationResult.Allowed)
        assertEquals("https://cdn-a.example.test/live/variant.m3u8", (r1 as RedirectValidationResult.Allowed).resolvedUrl)

        val r2 = validator.validateHop(current, "https://cdn-b.example.test/stream/index.m3u8", setOf(current), 1)
        assertTrue(r2 is RedirectValidationResult.Allowed)
        assertEquals("cdn-b.example.test", (r2 as RedirectValidationResult.Allowed).host)
    }

    @Test
    fun rejectsUnauthorizedCrossHostHttpsRedirect() {
        val current = "https://cdn-a.example.test/live/master.m3u8"
        val res = validator.validateHop(current, "https://evil.example.test/steal.m3u8", setOf(current), 0)
        assertEquals(
            RedirectValidationResult.Rejected(
                RedirectRejectionReason.URL_POLICY_REJECTED,
                UrlRejectionReason.HOST_NOT_AUTHORIZED
            ),
            res
        )
    }

    @Test
    fun rejectsDowngradeUserinfoUnexpectedPortAndFragmentRedirects() {
        val current = "https://cdn-a.example.test/live/master.m3u8"
        val visited = setOf(current)

        assertEquals(
            RedirectValidationResult.Rejected(
                RedirectRejectionReason.URL_POLICY_REJECTED,
                UrlRejectionReason.NON_HTTPS_SCHEME
            ),
            validator.validateHop(current, "http://cdn-a.example.test/live.m3u8", visited, 0)
        )
        assertEquals(
            RedirectValidationResult.Rejected(
                RedirectRejectionReason.URL_POLICY_REJECTED,
                UrlRejectionReason.USERINFO_NOT_ALLOWED
            ),
            validator.validateHop(current, "https://user:pass@cdn-a.example.test/live.m3u8", visited, 0)
        )
        assertEquals(
            RedirectValidationResult.Rejected(
                RedirectRejectionReason.URL_POLICY_REJECTED,
                UrlRejectionReason.UNEXPECTED_PORT
            ),
            validator.validateHop(current, "https://cdn-a.example.test:8443/live.m3u8", visited, 0)
        )
        assertEquals(
            RedirectValidationResult.Rejected(
                RedirectRejectionReason.URL_POLICY_REJECTED,
                UrlRejectionReason.FRAGMENT_NOT_ALLOWED
            ),
            validator.validateHop(current, "https://cdn-a.example.test/live.m3u8#frag", visited, 0)
        )
    }

    @Test
    fun rejectsInvalidLocationsLoopsAndExceedingMaxRedirects() {
        val current = "https://cdn-a.example.test/live/master.m3u8"

        assertEquals(
            RedirectValidationResult.Rejected(RedirectRejectionReason.INVALID_LOCATION),
            validator.validateHop(current, null, setOf(current), 0)
        )
        assertEquals(
            RedirectValidationResult.Rejected(RedirectRejectionReason.INVALID_LOCATION),
            validator.validateHop(current, "   ", setOf(current), 0)
        )
        assertEquals(
            RedirectValidationResult.Rejected(RedirectRejectionReason.INVALID_LOCATION),
            validator.validateHop(current, "https://[bad-uri", setOf(current), 0)
        )
        assertEquals(
            RedirectValidationResult.Rejected(RedirectRejectionReason.REDIRECT_LOOP),
            validator.validateHop(current, current, setOf(current), 0)
        )
        assertEquals(
            RedirectValidationResult.Rejected(RedirectRejectionReason.MAX_REDIRECTS_EXCEEDED),
            validator.validateHop(current, "https://cdn-b.example.test/next.m3u8", setOf(current), 3)
        )
    }

    @Test
    fun failClosedDefaultValidator_rejectsEveryRedirect() {
        val current = "https://api-jiotvplus.media.jio.com/a.m3u8"
        val res = PlaybackRedirectValidator().validateHop(
            current,
            "https://api-jiotvplus.media.jio.com/b.m3u8",
            setOf(current),
            0
        )
        assertEquals(
            RedirectValidationResult.Rejected(
                RedirectRejectionReason.URL_POLICY_REJECTED,
                UrlRejectionReason.HOST_NOT_AUTHORIZED
            ),
            res
        )
    }
}
