package eu.kanade.tachiyomi.util.system

import android.content.Context
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.util.formattedMessage
import eu.kanade.tachiyomi.network.AntiBotChallengeException
import eu.kanade.tachiyomi.network.HttpException
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.source.model.SourceNotInstalledException
import tachiyomi.i18n.tnk.TNKMR
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/**
 * Tanukiyomi-specific file
 * An error that can say in the user's words what happened; null when it has nothing to add.
 */
interface UserFacingError {
    fun userMessage(context: Context): String?
}

/** Thrown with a [message] the app wrote for the user from a string resource. */
class UserFacingException(message: String, cause: Throwable? = null) : IOException(message, cause), UserFacingError {
    override fun userMessage(context: Context): String? = message
}

/**
 * What happened, in plain words, for a notification: never the raw exception text.
 *
 * @param fromSource the error came from a source, whose extension writes the message of a plain [Exception] for the
 * user, such as "Log in via WebView".
 */
fun Throwable.notificationMessage(context: Context, fromSource: Boolean = false): String {
    for (error in generateSequence(this) { it.cause }.take(MAX_CAUSE_DEPTH)) {
        if (error is UserFacingError) error.userMessage(context)?.let { return it }
        if (error is UnknownHostException || error is AntiBotChallengeException || error is SourceNotInstalledException) {
            return with(context) { error.formattedMessage }
        }
        knownErrorText(error)?.let { (text, args) -> return context.stringResource(text, *args.toTypedArray()) }
        if (fromSource && error::class == Exception::class && !error.message.isNullOrBlank()) return error.message!!
    }
    return context.stringResource(TNKMR.strings.error_unexpected)
}

/** The text for an error the app knows by its type, with its format arguments. */
internal fun knownErrorText(error: Throwable): Pair<StringResource, List<Any>>? {
    val message = error.message.orEmpty()
    return when {
        error is OutOfMemoryError -> TNKMR.strings.error_out_of_memory to emptyList()
        error is SocketTimeoutException || error is ConnectException -> TNKMR.strings.error_server_no_answer to emptyList()
        error is SSLException -> TNKMR.strings.error_secure_connection to emptyList()
        error is HttpException -> httpErrorText(error.code)
        "ENOSPC" in message || "No space left" in message -> TNKMR.strings.error_storage_full to emptyList()
        else -> null
    }
}

private fun httpErrorText(code: Int): Pair<StringResource, List<Any>> = when (code) {
    401, 403 -> TNKMR.strings.error_http_access_denied to emptyList()
    404 -> TNKMR.strings.error_http_not_found to emptyList()
    429 -> TNKMR.strings.error_http_too_many_requests to emptyList()
    in 500..599 -> TNKMR.strings.error_http_server to emptyList()
    else -> TNKMR.strings.error_http_other to listOf(code)
}

private const val MAX_CAUSE_DEPTH = 10
