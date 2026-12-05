package com.janushan.icecream.data

import com.janushan.icecream.BuildConfig
import com.janushan.icecream.domain.model.FestivalPublication
import com.janushan.icecream.domain.model.parseFestivalPublication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets

/** Read-only staging preview. HTTPS origin is validated by the catalogue client. */
internal class ErpFestivalApiClient(private val baseUrl: String = BuildConfig.ERP_API_BASE_URL) {
    suspend fun fetch(): FestivalPublication? = withContext(Dispatchers.IO) {
        val url = ErpCatalogueApiClient.endpointUrl(baseUrl).removeSuffix("catalogue.php") + "festival.php"
        val connection = URL(url).openConnection() as? HttpURLConnection ?: throw IOException("Unsupported festival connection.")
        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 5_000
            connection.readTimeout = 5_000
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("Accept", "application/json")
            if (connection.responseCode != HttpURLConnection.HTTP_OK) throw IOException("Festival feed unavailable.")
            if (connection.contentType?.substringBefore(';')?.trim()?.lowercase() != "application/json") throw IOException("Invalid festival content type.")
            if (connection.getHeaderFieldLong("Content-Length", -1L) > 4_096) throw IOException("Festival response too large.")
            val output = ByteArrayOutputStream()
            connection.inputStream.use { stream ->
                val buffer = ByteArray(1024)
                while (true) {
                    val read = stream.read(buffer)
                    if (read < 0) break
                    if (output.size() + read > 4_096) throw IOException("Festival response too large.")
                    output.write(buffer, 0, read)
                }
            }
            val decoder = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
            val body = decoder.decode(ByteBuffer.wrap(output.toByteArray())).toString()
            parseFestivalPublication(ErpCatalogueApiClient.parsePublicationJson(body), System.currentTimeMillis())
        } finally { connection.disconnect() }
    }
}
