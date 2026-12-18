package eu.kanade.tachiyomi.util.system

import eu.kanade.tachiyomi.network.HttpException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import tachiyomi.i18n.tnk.TNKMR
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import javax.net.ssl.SSLHandshakeException

/**
 * Tanukiyomi-specific file
 */
class NotificationErrorMessageTest {

    @Test
    fun `a server that doesn't answer asks to try later`() {
        assertEquals(TNKMR.strings.error_server_no_answer to emptyList<Any>(), knownErrorText(SocketTimeoutException("timeout")))
        assertEquals(TNKMR.strings.error_server_no_answer to emptyList<Any>(), knownErrorText(ConnectException("refused")))
    }

    @Test
    fun `a failed secure connection has its own text`() {
        assertEquals(TNKMR.strings.error_secure_connection to emptyList<Any>(), knownErrorText(SSLHandshakeException("bad cert")))
    }

    @Test
    fun `http errors are told apart by code`() {
        assertEquals(TNKMR.strings.error_http_access_denied, knownErrorText(HttpException(401))?.first)
        assertEquals(TNKMR.strings.error_http_access_denied, knownErrorText(HttpException(403))?.first)
        assertEquals(TNKMR.strings.error_http_not_found, knownErrorText(HttpException(404))?.first)
        assertEquals(TNKMR.strings.error_http_too_many_requests, knownErrorText(HttpException(429))?.first)
        assertEquals(TNKMR.strings.error_http_server, knownErrorText(HttpException(500))?.first)
        assertEquals(TNKMR.strings.error_http_server, knownErrorText(HttpException(599))?.first)
        assertEquals(TNKMR.strings.error_http_other to listOf<Any>(418), knownErrorText(HttpException(418)))
    }

    @Test
    fun `a full disk asks to free space`() {
        val full = IOException("write failed: ENOSPC (No space left on device)")
        assertEquals(TNKMR.strings.error_storage_full to emptyList<Any>(), knownErrorText(full))
    }

    @Test
    fun `an error of an unknown kind has no known text`() {
        assertNull(knownErrorText(IOException("unexpected end of stream")))
        assertNull(knownErrorText(IllegalStateException("boom")))
    }
}
