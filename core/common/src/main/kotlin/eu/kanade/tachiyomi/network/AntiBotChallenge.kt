package eu.kanade.tachiyomi.network

import eu.kanade.tachiyomi.network.interceptor.CloudflareBypassException
import okhttp3.Response
import java.io.IOException

/**
 * Tanukiyomi-specific file
 * A request to [sourceName] got an anti-bot verification page, which the user can pass by opening [url] in a WebView.
 */
class AntiBotChallengeException(
    val sourceName: String,
    val url: String,
    cause: Throwable? = null,
) : IOException("$sourceName needs a verification in WebView: $url", cause)

/**
 * Whether this response is a Cloudflare or DDoS-Guard verification page instead of the site's content. Only peeks a
 * bounded prefix of an HTML body, so it's meant for a single check on a path that already failed.
 */
fun Response.isAntiBotChallenge(): Boolean {
    if (header("cf-mitigated").equals("challenge", ignoreCase = true)) return true
    val server = header("Server").orEmpty().lowercase()
    val isHtml = body.contentType()?.subtype in HTML_SUBTYPES
    if (code in DDOS_GUARD_CODES && "ddos-guard" in server && isHtml) return true
    if (!isHtml) return false
    val bodyPrefix = peekBody(BODY_PREFIX_BYTES).string()
    return CHALLENGE_MARKERS.any { bodyPrefix.contains(it, ignoreCase = true) }
}

/**
 * Whether [CloudflareInterceptor][eu.kanade.tachiyomi.network.interceptor.CloudflareInterceptor] failed to pass a
 * challenge somewhere in this throwable's causes.
 */
fun Throwable.isCloudflareBypassFailure(): Boolean {
    return generateSequence(this) { it.cause }.any { it is CloudflareBypassException }
}

private val DDOS_GUARD_CODES = setOf(403, 503)
private val HTML_SUBTYPES = setOf("html", "xhtml+xml")

// Only strings of the challenge pages themselves: Cloudflare also injects its challenge-platform script into
// ordinary pages
private val CHALLENGE_MARKERS = listOf(
    "_cf_chl_opt",
    "<title>Just a moment...</title>",
    "<title>DDoS-Guard</title>",
    "Checking your browser before accessing",
)

private const val BODY_PREFIX_BYTES = 16L * 1024
