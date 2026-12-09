package tachiyomi.data.source

import eu.kanade.tachiyomi.network.AntiBotChallengeException
import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.HttpException
import eu.kanade.tachiyomi.network.await
import eu.kanade.tachiyomi.network.interceptor.CloudflareInterceptor
import eu.kanade.tachiyomi.network.isAntiBotChallenge
import eu.kanade.tachiyomi.network.isCloudflareBypassFailure
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.online.HttpSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlin.time.Duration.Companion.seconds

/**
 * Tanukiyomi-specific file
 * [error] of this source, or an [AntiBotChallengeException] if the source's home page answers with a verification
 * page, which clears the whole site once passed. Costs one request, so only call it once a request has failed.
 */
suspend fun Source.antiBotChallengeOr(error: Exception): Exception {
    if (error is AntiBotChallengeException || error is NoResultsException) return error
    if (error.isCloudflareBypassFailure()) {
        val probeUrl = (this as? HttpSource)?.getHomeUrl() ?: return error
        return AntiBotChallengeException(name, probeUrl, error)
    }
    if (!shouldProbeForChallenge(error)) return error
    val httpSource = this as? HttpSource ?: return error
    val probeUrl = httpSource.getHomeUrl()
    val probeClient = httpSource.client.newBuilder()
        .apply { interceptors().removeAll { it is CloudflareInterceptor } }
        .callTimeout(PROBE_TIMEOUT)
        .build()
    val challenged = try {
        withContext(Dispatchers.IO) {
            probeClient.newCall(GET(probeUrl, httpSource.headers)).await().use { it.isAntiBotChallenge() }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        e.isCloudflareBypassFailure()
    }
    return if (challenged) AntiBotChallengeException(name, probeUrl, error) else error
}

private fun shouldProbeForChallenge(error: Exception): Boolean = when (error) {
    is HttpException -> error.code in CHALLENGE_HTTP_CODES
    is IOException -> error.message?.let { msg ->
        "cloudflare" in msg.lowercase() || "ddos-guard" in msg.lowercase() || "403" in msg || "503" in msg
    } ?: false
    else -> true
}

private val CHALLENGE_HTTP_CODES = setOf(403, 503)
private val PROBE_TIMEOUT = 10.seconds
