package eu.kanade.tachiyomi.network

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Cookie
import okhttp3.HttpUrl

/**
 * Tanukiyomi-specific file
 */
data class CookieImport(val cookies: List<Cookie>, val skipped: Int)

/**
 * Parses a Netscape `cookies.txt` file or a JSON array of browser-extension cookies.
 * Expired and malformed entries are counted as skipped.
 */
fun parseCookieFile(text: String, nowMillis: Long = System.currentTimeMillis()): CookieImport {
    val entries = if (text.trimStart().startsWith("[")) {
        parseJsonEntries(text)
    } else {
        parseNetscapeEntries(text)
    }
    val cookies = entries.mapNotNull { entry ->
        entry?.takeIf { !it.persistent || it.expiresAt > nowMillis }
    }
    return CookieImport(cookies, entries.size - cookies.size)
}

/** Null entries stand for lines that could not be parsed. */
private fun parseNetscapeEntries(text: String): List<Cookie?> {
    return text.lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() && (!it.startsWith("#") || it.startsWith(HTTP_ONLY_PREFIX)) }
        .map { line ->
            val httpOnly = line.startsWith(HTTP_ONLY_PREFIX)
            val fields = line.removePrefix(HTTP_ONLY_PREFIX).split("\t")
            if (fields.size != 7) return@map null
            buildCookie(
                name = fields[5],
                value = fields[6],
                domain = fields[0],
                hostOnly = !fields[1].equals("TRUE", ignoreCase = true),
                path = fields[2],
                secure = fields[3].equals("TRUE", ignoreCase = true),
                httpOnly = httpOnly,
                expiresSeconds = fields[4].toDoubleOrNull() ?: return@map null,
            )
        }
        .toList()
}

private fun parseJsonEntries(text: String): List<Cookie?> {
    val array = runCatching { Json.parseToJsonElement(text).jsonArray }.getOrElse { return listOf(null) }
    return array.map { element ->
        runCatching {
            val obj = element.jsonObject
            val domain = obj.string("domain")!!
            val expiryElement = obj["expirationDate"] ?: obj["expires"]
            val expiresSeconds = if (expiryElement == null || expiryElement is JsonNull) {
                0.0
            } else {
                expiryElement.jsonPrimitive.doubleOrNull ?: return@map null
            }
            buildCookie(
                name = obj.string("name")!!,
                value = obj.string("value").orEmpty(),
                domain = domain,
                hostOnly = obj.boolean("hostOnly") ?: !domain.startsWith("."),
                path = obj.string("path") ?: "/",
                secure = obj.boolean("secure") ?: false,
                httpOnly = obj.boolean("httpOnly") ?: false,
                expiresSeconds = expiresSeconds,
            )
        }.getOrNull()
    }
}

private fun JsonObject.string(key: String) = get(key)?.takeIf { it !is JsonNull }?.jsonPrimitive?.contentOrNull

private fun JsonObject.boolean(key: String) = get(key)?.takeIf { it !is JsonNull }?.jsonPrimitive?.booleanOrNull

private fun hasForbiddenChars(value: String): Boolean = value.any { it == ';' || it.code < 0x20 || it.code == 0x7F }

/** Returns null when OkHttp rejects a field. An expiry of 0 or less marks a session cookie. */
private fun buildCookie(
    name: String,
    value: String,
    domain: String,
    hostOnly: Boolean,
    path: String,
    secure: Boolean,
    httpOnly: Boolean,
    expiresSeconds: Double,
): Cookie? {
    if (!expiresSeconds.isFinite()) return null
    if (hasForbiddenChars(name) || hasForbiddenChars(value) || hasForbiddenChars(path) || hasForbiddenChars(domain)) {
        return null
    }
    return runCatching {
        val host = domain.removePrefix(".")
        val built = Cookie.Builder()
            .name(name)
            .value(value)
            .apply { if (hostOnly) hostOnlyDomain(host) else domain(host) }
            .path(path)
            .apply { if (secure) secure() }
            .apply { if (httpOnly) httpOnly() }
            .apply { if (expiresSeconds > 0) expiresAt((expiresSeconds * 1000).toLong()) }
            .build()
        // Validate against RFC/PSL rules (e.g. reject domain cookies on public suffixes like ".com")
        val url = built.importUrl()
        Cookie.parse(url, built.toString()) ?: return@runCatching null
        if (!built.hostOnly) {
            if ('.' !in built.domain) return@runCatching null
            val isPublicSuffix = try {
                url.topPrivateDomain() == null
            } catch (_: Throwable) {
                // OkHttp's Android PSL loader relies on Android Context/Log, unavailable in plain JVM unit tests
                false
            }
            if (isPublicSuffix) return@runCatching null
        }
        built
    }.getOrNull()
}

private const val HTTP_ONLY_PREFIX = "#HttpOnly_"

/** The URL OkHttp and the WebView need to store [cookie] for its own domain and path. */
fun Cookie.importUrl(): HttpUrl = HttpUrl.Builder().scheme("https").host(domain).encodedPath(path).build()
