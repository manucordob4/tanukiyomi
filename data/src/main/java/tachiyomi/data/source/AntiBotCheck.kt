package tachiyomi.data.source

import eu.kanade.tachiyomi.network.AntiBotChallengeException
import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.await
import eu.kanade.tachiyomi.network.isAntiBotChallenge
import eu.kanade.tachiyomi.network.isCloudflareBypassFailure
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.online.HttpSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Tanukiyomi-specific file
 * [error] of this source, or an [AntiBotChallengeException] if the source's home page answers with a verification
 * page, which clears the whole site once passed. Costs one request, so only call it once a request has failed.
 */
suspend fun Source.antiBotChallengeOr(error: Exception): Exception {
    if (error is AntiBotChallengeException || error is NoResultsException) return error
    // Offline or timed out: a probe would only fail the same way after another wait
    if (error is IOException && !error.isCloudflareBypassFailure()) return error
    val httpSource = this as? HttpSource ?: return error
    val probeUrl = httpSource.getHomeUrl()
    val challenged = error.isCloudflareBypassFailure() || try {
        withContext(Dispatchers.IO) {
            httpSource.client.newCall(GET(probeUrl, httpSource.headers)).await().use { it.isAntiBotChallenge() }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        e.isCloudflareBypassFailure()
    }
    return if (challenged) AntiBotChallengeException(name, probeUrl, error) else error
}
