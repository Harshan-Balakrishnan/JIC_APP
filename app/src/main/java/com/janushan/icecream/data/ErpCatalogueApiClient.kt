package com.janushan.icecream.data

import com.janushan.icecream.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets

/** Read-only public ERP catalogue client. No credentials or write methods are exposed. */
internal class ErpCatalogueApiClient(
    private val baseUrl: String = BuildConfig.ERP_API_BASE_URL
) {
    suspend fun fetchPublication(): Map<String, Any?> = withContext(Dispatchers.IO) {
        val endpoint = endpointUrl(baseUrl)
        val connection = URL(endpoint).openConnection() as? HttpURLConnection
            ?: throw IOException("ERP catalogue connection is unsupported.")

        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 5_000
            connection.readTimeout = 5_000
            connection.instanceFollowRedirects = false
            connection.doInput = true
            connection.setRequestProperty("Accept", "application/json")
            connection.connect()

            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                throw IOException("ERP catalogue returned HTTP ${connection.responseCode}.")
            }
            val contentType = connection.contentType?.substringBefore(';')?.trim()?.lowercase()
            if (contentType != "application/json") {
                throw IOException("ERP catalogue returned an unsupported content type.")
            }
            val declaredLength = connection.getHeaderFieldLong("Content-Length", -1L)
            if (declaredLength > MAX_RESPONSE_BYTES) {
                throw IOException("ERP catalogue response exceeds the size limit.")
            }

            val bytes = connection.inputStream.use { readBounded(it) }
            val decoder = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
            val body = decoder.decode(ByteBuffer.wrap(bytes)).toString()
            parsePublicationJson(body)
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        const val MAX_RESPONSE_BYTES = 500_000

        internal fun endpointUrl(baseUrl: String): String {
            val uri = runCatching { URI(baseUrl.trim()) }
                .getOrElse { throw IllegalArgumentException("ERP API base URL is invalid.") }
            require(uri.scheme.equals("https", ignoreCase = true)) {
                "ERP API preview requires HTTPS."
            }
            require(!uri.host.isNullOrBlank() && uri.userInfo == null &&
                uri.rawQuery == null && uri.rawFragment == null &&
                (uri.rawPath.isNullOrEmpty() || uri.rawPath == "/") &&
                (uri.port == -1 || uri.port in 1..65535)) {
                "ERP API base URL must contain only an HTTPS origin."
            }
            return "https://${uri.rawAuthority}/api/public/catalogue.php"
        }

        internal fun parsePublicationJson(raw: String): Map<String, Any?> {
            if (raw.toByteArray(StandardCharsets.UTF_8).size > MAX_RESPONSE_BYTES) {
                throw IllegalArgumentException("ERP catalogue response exceeds the size limit.")
            }
            return JSONObject(raw).toKotlinMap()
        }

        private fun readBounded(input: java.io.InputStream): ByteArray {
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8_192)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                if (output.size() + count > MAX_RESPONSE_BYTES) {
                    throw IOException("ERP catalogue response exceeds the size limit.")
                }
                output.write(buffer, 0, count)
            }
            return output.toByteArray()
        }

        private fun JSONObject.toKotlinMap(): Map<String, Any?> {
            val result = linkedMapOf<String, Any?>()
            val iterator = keys()
            while (iterator.hasNext()) {
                val key = iterator.next()
                result[key] = jsonValue(get(key))
            }
            return result
        }

        private fun jsonValue(value: Any?): Any? = when {
            value === JSONObject.NULL -> null
            value is JSONObject -> value.toKotlinMap()
            value is JSONArray -> List(value.length()) { index -> jsonValue(value.get(index)) }
            else -> value
        }
    }
}
