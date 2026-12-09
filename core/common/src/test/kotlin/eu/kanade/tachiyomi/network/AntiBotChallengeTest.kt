package eu.kanade.tachiyomi.network

import eu.kanade.tachiyomi.network.interceptor.CloudflareBypassException
import io.kotest.matchers.shouldBe
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.Test
import java.io.IOException

/**
 * Tanukiyomi-specific file
 */
class AntiBotChallengeTest {

    private fun response(
        code: Int = 200,
        server: String? = null,
        contentType: String = "text/html; charset=utf-8",
        body: String = "",
        cfMitigated: String? = null,
    ): Response {
        return Response.Builder()
            .request(Request.Builder().url("https://example.com/").build())
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message("")
            .apply {
                server?.let { header("Server", it) }
                cfMitigated?.let { header("cf-mitigated", it) }
            }
            .body(body.toResponseBody(contentType.toMediaType()))
            .build()
    }

    @Test
    fun `challenge headers and statuses are detected`() {
        response(code = 403, server = "cloudflare", cfMitigated = "challenge").isAntiBotChallenge() shouldBe true
        response(code = 403, server = "ddos-guard").isAntiBotChallenge() shouldBe true
        response(code = 503, server = "ddos-guard").isAntiBotChallenge() shouldBe true
        response(code = 429, server = "cloudflare").isAntiBotChallenge() shouldBe false
        response(code = 503, server = "cloudflare").isAntiBotChallenge() shouldBe false
        response(code = 403, server = "cloudflare").isAntiBotChallenge() shouldBe false
        response(code = 404, server = "cloudflare").isAntiBotChallenge() shouldBe false
        response(code = 403, server = "nginx").isAntiBotChallenge() shouldBe false
    }

    @Test
    fun `a 200 HTML page is a challenge only with a challenge marker`() {
        val cloudflare = "<html><head><title>Just a moment...</title></head></html>"
        val ddosGuard = "<html><head><title>DDoS-Guard</title></head></html>"
        // Cloudflare injects this script into ordinary pages too
        val ordinary = """<html><script src="/cdn-cgi/challenge-platform/scripts/jsd/main.js"></script></html>"""

        response(body = cloudflare).isAntiBotChallenge() shouldBe true
        response(body = ddosGuard).isAntiBotChallenge() shouldBe true
        response(body = ordinary).isAntiBotChallenge() shouldBe false
        response(body = cloudflare, contentType = "application/json").isAntiBotChallenge() shouldBe false
    }

    @Test
    fun `a marker past the peeked prefix is ignored`() {
        val late = " ".repeat(32 * 1024) + "<title>Just a moment...</title>"
        response(body = late).isAntiBotChallenge() shouldBe false
    }

    @Test
    fun `a failed Cloudflare bypass is found among the causes`() {
        IOException("Failed", CloudflareBypassException()).isCloudflareBypassFailure() shouldBe true
        IOException("Failed").isCloudflareBypassFailure() shouldBe false
    }
}
