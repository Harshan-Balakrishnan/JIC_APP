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
    fun rejectsOversizedPublicationResponsesBeforeJsonParsing() {
        val oversized = """{"payload":"${"x".repeat(ErpCatalogueApiClient.MAX_RESPONSE_BYTES)}"}"""
        assertThrows(IllegalArgumentException::class.java) {
            ErpCatalogueApiClient.parsePublicationJson(oversized)
        }
    }

    @Test
    fun apiCataloguePricesArePreviewOnlyAndCannotBePurchased() {
        val now = Instant.parse("2026-12-04T05:05:00Z").toEpochMilli()
        val products = ErpCataloguePreview.merge(
            listOf(Product(id = "waffle_boat", name = "Old local name", price = 999)),
            publicationMap(),
            now
        )
        val product = products.single()
        assertEquals("ERP Cup", product.name)
        assertEquals(125, product.price)
        assertTrue(product.previewOnly)
        assertFalse(product.available)
        assertFalse(product.isPurchasable)
    }

    @Test
    fun staleOrFutureCatalogueNeverFallsBackToLocalPrice() {
        val local = listOf(Product(id = "waffle_boat", name = "Local name", price = 999))
        val generated = Instant.parse("2026-12-04T05:00:00Z").toEpochMilli()
        assertTrue(ErpCataloguePreview.merge(local, publicationMap(), generated + 900_001L).isEmpty())
        assertTrue(ErpCataloguePreview.merge(local, publicationMap(), generated - 60_001L).isEmpty())
        assertTrue(ErpCataloguePreview.merge(local, null, generated).isEmpty())
    }

    @Test
    fun unmappedOrDuplicateBindingsDoNotExposeEditorialProducts() {
        val now = Instant.parse("2026-12-04T05:05:00Z").toEpochMilli()
        val local = listOf(Product(id = "waffle_boat", name = "Local name", price = 999))
        val publication = publicationMap()
        val bindings = publication.getValue("bindings") as Map<*, *>
        val missing = publication + ("bindings" to (bindings + ("android" to emptyList<Any>())))
        assertTrue(ErpCataloguePreview.merge(local, missing, now).isEmpty())

        val row = mapOf("productId" to "waffle_boat", "sku" to "TEST-CUP", "locationId" to "TEST-SHOP")
        val duplicates = publication + ("bindings" to (bindings + ("android" to listOf(row, row))))
        assertTrue(ErpCataloguePreview.merge(local, duplicates, now).isEmpty())
    }

    @Test
    fun fractionalRupeesAreWithheldAndSoldOutItemsRemainReadOnly() {
        val now = Instant.parse("2026-12-04T05:05:00Z").toEpochMilli()
        val local = listOf(Product(id = "waffle_boat", name = "Local name", price = 999))
        val publication = publicationMap()
        val projection = publication.getValue("projection") as Map<*, *>
        val row = (projection.getValue("items") as List<*>).single() as Map<*, *>
        val fractional = publication + ("projection" to (projection + ("items" to listOf(row + ("priceMinor" to 12_525L)))))
        assertTrue(ErpCataloguePreview.merge(local, fractional, now).isEmpty())

        val soldOut = publication + ("projection" to (projection + ("items" to listOf(row + ("availability" to "sold-out")))))
        val product = ErpCataloguePreview.merge(local, soldOut, now).single()
        assertTrue(product.previewOnly)
        assertFalse(product.isPurchasable)
    }

    private fun publicationMap(): Map<String, Any?> = mapOf(
        "mode" to "erp-preview",
        "projection" to mapOf(
            "schemaVersion" to 1L,
            "catalogueVersion" to "test-version",
            "generatedAt" to "2026-12-04T05:00:00Z",
            "items" to listOf(
                mapOf(
                    "sku" to "TEST-CUP",
                    "locationId" to "TEST-SHOP",
                    "name" to "ERP Cup",
                    "currency" to "LKR",
                    "priceMinor" to 12_500L,
                    "active" to true,
                    "availability" to "in-stock"
                )
            )
        ),
        "bindings" to mapOf(
            "website" to emptyList<Any>(),
            "android" to listOf(
                mapOf(
                    "productId" to "waffle_boat",
                    "sku" to "TEST-CUP",
                    "locationId" to "TEST-SHOP"
                )
            )
        )
    )
}
