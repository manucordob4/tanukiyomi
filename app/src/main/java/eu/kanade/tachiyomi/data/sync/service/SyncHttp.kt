package eu.kanade.tachiyomi.data.sync.service

import eu.kanade.tachiyomi.network.await
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.Headers
import okhttp3.OkHttpClient
import okhttp3.Request
import okio.BufferedSource
import org.apache.http.HttpStatus
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * SY-specific file
 */
private val CONNECT_TIMEOUT = 30.seconds
private val WRITE_TIMEOUT = 60.seconds
private val READ_TIMEOUT = 5.minutes

private val SERVER_ERRORS = 500..599
private const val ERROR_PREVIEW_LENGTH = 200

private val RETRY_DELAYS = listOf(5.seconds, 20.seconds)

internal const val BODY_LIMIT_BYTES = 64L * 1024

internal fun buildSyncClient(): OkHttpClient = OkHttpClient.Builder()
    .connectTimeout(CONNECT_TIMEOUT)
    .writeTimeout(WRITE_TIMEOUT)
    .readTimeout(READ_TIMEOUT)
    .followRedirects(false)
    .followSslRedirects(false)
    .build()

internal object SyncHttpClient {
    val shared: OkHttpClient by lazy(::buildSyncClient)
}

internal class HttpAnswer(val code: Int, val headers: Headers, val body: ByteArray) {
    val isSuccessful: Boolean get() = code in 200..299
    val isServerError: Boolean get() = code in SERVER_ERRORS
    val isRedirect: Boolean get() = code in 300..399 && code != HttpStatus.SC_NOT_MODIFIED

    fun text(): String = body.decodeToString()

    fun preview(): String = text().take(ERROR_PREVIEW_LENGTH)
}

// TNK -->

/**
 * An answer whose body, when successful, was handed to a reader as it arrived instead of being held in memory, with
 * what the reader made of it. Any other answer keeps the start of its body for the error message.
 */
internal class StreamedAnswer<T : Any>(val answer: HttpAnswer, val value: T?)
// TNK <--

private fun Throwable.causedByOutOfMemory(): Boolean = generateSequence(this) { it.cause }.any { it is OutOfMemoryError }

internal fun Throwable.isTransientNetworkFailure(): Boolean = this is IOException && !causedByOutOfMemory()

internal class RetryingHttp(
    private val client: OkHttpClient,
    private val delays: List<Duration> = RETRY_DELAYS,
    private val pause: suspend (Duration) -> Unit = { delay(it) },
) {
    suspend fun send(request: Request, callTimeout: Duration? = null, bodyLimit: Long = Long.MAX_VALUE): HttpAnswer =
        /* TNK --> */ retrying(HttpAnswer::isServerError) {
            /* TNK <-- */ sendOnce(request, callTimeout, bodyLimit)
        }

    // TNK -->

    /**
     * Like [send], but a successful body goes to [read] as it arrives, so it is never held in memory whole.
     */
    suspend fun <T : Any> sendStreaming(request: Request, read: (BufferedSource) -> T): StreamedAnswer<T> =
        retrying({ it.answer.isServerError }) { sendOnceStreaming(request, read) }

    suspend fun <T : Any> sendOnceStreaming(request: Request, read: (BufferedSource) -> T): StreamedAnswer<T> {
        return withContext(Dispatchers.IO) {
            client.newCall(request).await().use { response ->
                if (response.isSuccessful) {
                    StreamedAnswer(HttpAnswer(response.code, response.headers, ByteArray(0)), read(response.body.source()))
                } else {
                    StreamedAnswer(HttpAnswer(response.code, response.headers, response.peekBody(BODY_LIMIT_BYTES).bytes()), null)
                }
            }
        }
    }

    private suspend fun <R> retrying(isServerError: (R) -> Boolean, attempt: suspend () -> R): R {
        var retries = 0
        while (true) {
            currentCoroutineContext().ensureActive()
            val result = try {
                Result.success(attempt())
            } catch (e: IOException) {
                if (!e.isTransientNetworkFailure()) throw e
                Result.failure(e)
            }
            val retryable = result.isFailure || isServerError(result.getOrThrow())
            if (!retryable || retries == delays.size) return result.getOrThrow()
            pause(delays[retries++])
        }
    }
    // TNK <--

    suspend fun sendOnce(request: Request, callTimeout: Duration? = null, bodyLimit: Long = Long.MAX_VALUE): HttpAnswer {
        val call = client.newCall(request)
        callTimeout?.let { call.timeout().timeout(it.inWholeMilliseconds, TimeUnit.MILLISECONDS) }
        return call.await().use { response ->
            val limit = if (response.isSuccessful) bodyLimit else BODY_LIMIT_BYTES
            val body = if (limit == Long.MAX_VALUE) response.body.bytes() else response.peekBody(limit).bytes()
            HttpAnswer(response.code, response.headers, body)
        }
    }
}
