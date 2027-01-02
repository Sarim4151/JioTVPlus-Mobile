package com.sarim.jiotvplus.mobile.feature.player

import java.net.URI
import java.util.Locale

enum class UrlRejectionReason {
    EMPTY_OR_MALFORMED,
    CONTROL_OR_WHITESPACE,
    NON_HTTPS_SCHEME,
    MISSING_HOST,
    USERINFO_NOT_ALLOWED,
    UNEXPECTED_PORT,
    FRAGMENT_NOT_ALLOWED,
    HOST_NOT_AUTHORIZED
}

sealed interface UrlValidationResult {
    data class Allowed(val normalizedUrl: String, val host: String) : UrlValidationResult
    data class Rejected(val reason: UrlRejectionReason) : UrlValidationResult
}

/**
 * Strict, fail-closed URL validator for authorized media playback.
 *
 * The default [allowedHosts] set is intentionally EMPTY so no unverified
 * domain (including Jio domains observed only statically) is implicitly trusted.
 */
class PlaybackUrlPolicy(
    allowedHosts: Set<String> = emptySet()
) {
    private val normalizedHosts: Set<String> = allowedHosts
        .mapNotNull { host -> host.trim().lowercase(Locale.ROOT).takeIf { it.isNotEmpty() } }
        .toSet()

    fun validate(rawUrl: String): UrlValidationResult {
        if (rawUrl.isBlank()) {
            return UrlValidationResult.Rejected(UrlRejectionReason.EMPTY_OR_MALFORMED)
        }
        if (rawUrl.any { it.isWhitespace() || it.code < 0x20 || it.code == 0x7F }) {
            return UrlValidationResult.Rejected(UrlRejectionReason.CONTROL_OR_WHITESPACE)
        }
        val uri = try {
            URI(rawUrl)
        } catch (_: Exception) {
            return UrlValidationResult.Rejected(UrlRejectionReason.EMPTY_OR_MALFORMED)
        }

        val scheme = uri.scheme?.lowercase(Locale.ROOT)
        if (scheme != "https") {
            return UrlValidationResult.Rejected(UrlRejectionReason.NON_HTTPS_SCHEME)
        }
        if (uri.rawUserInfo != null) {
            return UrlValidationResult.Rejected(UrlRejectionReason.USERINFO_NOT_ALLOWED)
        }
        if (uri.rawFragment != null) {
            return UrlValidationResult.Rejected(UrlRejectionReason.FRAGMENT_NOT_ALLOWED)
        }
        if (uri.port != -1 && uri.port != 443) {
            return UrlValidationResult.Rejected(UrlRejectionReason.UNEXPECTED_PORT)
        }

        val host = uri.host?.lowercase(Locale.ROOT)?.takeIf { it.isNotEmpty() }
            ?: return UrlValidationResult.Rejected(UrlRejectionReason.MISSING_HOST)

        if (host.endsWith(".") || host.contains("..")) {
            return UrlValidationResult.Rejected(UrlRejectionReason.MISSING_HOST)
        }
        if (!normalizedHosts.contains(host)) {
            return UrlValidationResult.Rejected(UrlRejectionReason.HOST_NOT_AUTHORIZED)
        }

        return UrlValidationResult.Allowed(
            normalizedUrl = uri.toASCIIString(),
            host = host
        )
    }

    fun isHostAllowed(host: String?): Boolean {
        val normalized = host?.trim()?.lowercase(Locale.ROOT) ?: return false
        return normalizedHosts.contains(normalized)
    }

    companion object {
        val FAIL_CLOSED = PlaybackUrlPolicy(emptySet())
    }
}
