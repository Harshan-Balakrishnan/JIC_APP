package com.janushan.icecream.data

import com.janushan.icecream.domain.model.Product
import com.janushan.icecream.domain.model.isPurchasable
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test

class ErpCatalogueApiClientTest {
    @Test
    fun buildsOnlyTheFixedHttpsCatalogueEndpoint() {
        assertEquals(
            "https://erp.example.com:8443/api/public/catalogue.php",
            ErpCatalogueApiClient.endpointUrl("https://erp.example.com:8443/")
        )
    }

    @Test
    fun rejectsInsecureOrCredentialBearingBaseUrls() {
        val invalid = listOf(
            "http://erp.example.com",
            "https://user:secret@erp.example.com",
            "https://erp.example.com/api",
            "https://erp.example.com?token=secret",
            "https://erp.example.com#fragment",
            "not-a-url"
        )
        invalid.forEach { value ->
            assertThrows(IllegalArgumentException::class.java) {
                ErpCatalogueApiClient.endpointUrl(value)
            }
        }
    }

    @Test
    fun parsesTheVersionedPublicationEnvelope() {
        val publication = ErpCatalogueApiClient.parsePublicationJson(publicationJson())
        assertEquals("erp-preview", publication["mode"])
        val projection = publication["projection"] as Map<*, *>
        assertEquals("test-version", projection["catalogueVersion"])
        val items = projection["items"] as List<*>
        val item = items.single() as Map<*, *>
        assertEquals("TEST-CUP", item["sku"])
        assertEquals(12_500, (item["priceMinor"] as Number).toInt())
    }

    @Test
    fun rejectsOversizedPublicationResponses() {
        val oversized = """{"payload":"${"x".repeat(ErpCatalogueApiClient.MAX_RESPONSE_BYTES)}"}"""
        assertThrows(IllegalArgumentException::class.java) {
            ErpCatalogueApiClient.parsePublicationJson(oversized)
        }
    }

    @Test
    fun apiCataloguePricesArePreviewOnlyAndCannotBePurchased() {
        val publication = ErpCatalogueApiClient.parsePublicationJson(publicationJson())
        val now = Instant.parse("2026-12-04T05:05:00Z").toEpochMilli()
        val products = ErpCataloguePreview.merge(
            listOf(Product(id = "waffle_boat", name = "Old local name", price = 999)),
            publication,
            now
        )
        val product = products.single()
        assertEquals("ERP Cup", product.name)
        assertEquals(125, product.price)
        assertTrue(product.previewOnly)
        assertFalse(product.available)
        assertFalse(product.isPurchasable)
    }

    private fun publicationJson(): String = """
        {
          "mode":"erp-preview",
          "projection":{
            "schemaVersion":1,
            "catalogueVersion":"test-version",
            "generatedAt":"2026-12-04T05:00:00Z",
            "items":[{
              "sku":"TEST-CUP",
              "locationId":"TEST-SHOP",
              "name":"ERP Cup",
              "currency":"LKR",
              "priceMinor":12500,
              "active":true,
              "availability":"in-stock"
            }]
          },
          "bindings":{
            "website":[],
            "android":[{
              "productId":"waffle_boat",
              "sku":"TEST-CUP",
              "locationId":"TEST-SHOP"
            }]
          }
        }
    """.trimIndent()
}
