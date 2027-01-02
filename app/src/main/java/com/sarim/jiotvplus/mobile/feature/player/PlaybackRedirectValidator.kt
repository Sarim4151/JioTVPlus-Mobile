package com.sarim.jiotvplus.mobile.feature.player

import java.net.URI

enum class RedirectRejectionReason {
    INVALID_LOCATION,
    MAX_REDIRECTS_EXCEEDED,
    REDIRECT_LOOP,
    URL_POLICY_REJECTED
}

sealed interface RedirectValidationResult {
    data class Allowed(val resolvedUrl: String, val host: String) : RedirectValidationResult
    data class Rejected(
        val reason: RedirectRejectionReason,
        val urlReason: UrlRejectionReason? = null
    ) : RedirectValidationResult
}

/**
 * Validates every redirect hop (including HTTPS-to-HTTPS cross-host redirects)
 * against [PlaybackUrlPolicy], loop detection, and maximum hop limits.
 */
class PlaybackRedirectValidator(
    private val urlPolicy: PlaybackUrlPolicy = PlaybackUrlPolicy.FAIL_CLOSED,
    private val maxRedirects: Int = DEFAULT_MAX_REDIRECTS
) {
    fun validateHop(
        currentUrl: String,
        rawLocation: String?,
        visitedUrls: Set<String>,
        redirectsFollowed: Int
    ): RedirectValidationResult {
        if (redirectsFollowed >= maxRedirects) {
            return RedirectValidationResult.Rejected(RedirectRejectionReason.MAX_REDIRECTS_EXCEEDED)
        }
        val location = rawLocation?.trim().orEmpty()
        if (location.isEmpty() || location.any { it.isWhitespace() || it.code < 0x20 || it.code == 0x7F }) {
            return RedirectValidationResult.Rejected(RedirectRejectionReason.INVALID_LOCATION)
        }
        val resolved = try {
            URI(currentUrl).resolve(location).toASCIIString()
        } catch (_: Exception) {
            return RedirectValidationResult.Rejected(RedirectRejectionReason.INVALID_LOCATION)
        }

        val urlCheck = urlPolicy.validate(resolved)
        if (urlCheck !is UrlValidationResult.Allowed) {
            val rejected = urlCheck as UrlValidationResult.Rejected
            return RedirectValidationResult.Rejected(
                reason = RedirectRejectionReason.URL_POLICY_REJECTED,
                urlReason = rejected.reason
            )
        }

        if (visitedUrls.contains(urlCheck.normalizedUrl)) {
            return RedirectValidationResult.Rejected(RedirectRejectionReason.REDIRECT_LOOP)
        }

        return RedirectValidationResult.Allowed(
            resolvedUrl = urlCheck.normalizedUrl,
            host = urlCheck.host
        )
    }

    companion object {
        const val DEFAULT_MAX_REDIRECTS = 5
    }
}
