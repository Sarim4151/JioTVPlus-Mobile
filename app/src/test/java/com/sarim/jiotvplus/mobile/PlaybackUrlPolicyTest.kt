package com.sarim.jiotvplus.mobile

import com.sarim.jiotvplus.mobile.feature.player.PlaybackUrlPolicy
import com.sarim.jiotvplus.mobile.feature.player.UrlRejectionReason
import com.sarim.jiotvplus.mobile.feature.player.UrlValidationResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackUrlPolicyTest {

    private val allowedHost = "streams.example.test"
    private val policy = PlaybackUrlPolicy(setOf(allowedHost))

    @Test
    fun failClosedDefault_rejectsAllHostsIncludingStaticJioDomains() {
        val result = PlaybackUrlPolicy.FAIL_CLOSED.validate("https://api-jiotvplus.media.jio.com/stream.m3u8")
        assertEquals(UrlValidationResult.Rejected(UrlRejectionReason.HOST_NOT_AUTHORIZED), result)
        assertFalse(PlaybackUrlPolicy.FAIL_CLOSED.isHostAllowed("streams.example.test"))
    }

    @Test
    fun explicitAllowlist_acceptsValidHttpsAndDefault443Port() {
        val r1 = policy.validate("https://streams.example.test/live/index.m3u8")
        assertTrue(r1 is UrlValidationResult.Allowed)
        assertEquals("streams.example.test", (r1 as UrlValidationResult.Allowed).host)

        val r2 = policy.validate("https://STREAMS.EXAMPLE.TEST:443/live/index.mpd")
        assertTrue(r2 is UrlValidationResult.Allowed)
        assertEquals("streams.example.test", (r2 as UrlValidationResult.Allowed).host)
    }

    @Test
    fun rejectsNonHttpsUserinfoPortsFragmentsWhitespaceAndSpoofedHosts() {
        assertEquals(
            UrlValidationResult.Rejected(UrlRejectionReason.NON_HTTPS_SCHEME),
            policy.validate("http://streams.example.test/live.m3u8")
        )
        assertEquals(
            UrlValidationResult.Rejected(UrlRejectionReason.USERINFO_NOT_ALLOWED),
            policy.validate("https://user:pass@streams.example.test/live.m3u8")
        )
        assertEquals(
            UrlValidationResult.Rejected(UrlRejectionReason.UNEXPECTED_PORT),
            policy.validate("https://streams.example.test:8443/live.m3u8")
        )
        assertEquals(
            UrlValidationResult.Rejected(UrlRejectionReason.FRAGMENT_NOT_ALLOWED),
            policy.validate("https://streams.example.test/live.m3u8#frag")
        )
        assertEquals(
            UrlValidationResult.Rejected(UrlRejectionReason.CONTROL_OR_WHITESPACE),
            policy.validate("https://streams.example.test/live 1.m3u8")
        )
        assertEquals(
            UrlValidationResult.Rejected(UrlRejectionReason.HOST_NOT_AUTHORIZED),
            policy.validate("https://evil-streams.example.test/live.m3u8")
        )
        assertEquals(
            UrlValidationResult.Rejected(UrlRejectionReason.HOST_NOT_AUTHORIZED),
            policy.validate("https://sub.streams.example.test/live.m3u8")
        )
        assertEquals(
            UrlValidationResult.Rejected(UrlRejectionReason.MISSING_HOST),
            policy.validate("https://streams.example.test./live.m3u8")
        )
        assertEquals(
            UrlValidationResult.Rejected(UrlRejectionReason.EMPTY_OR_MALFORMED),
            policy.validate("")
        )
        assertEquals(
            UrlValidationResult.Rejected(UrlRejectionReason.CONTROL_OR_WHITESPACE),
            policy.validate("not a valid uri :::")
        )
        assertEquals(
            UrlValidationResult.Rejected(UrlRejectionReason.EMPTY_OR_MALFORMED),
            policy.validate("https://[invalid")
        )
    }
}
