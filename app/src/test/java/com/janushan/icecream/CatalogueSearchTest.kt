package com.janushan.icecream

import com.janushan.icecream.domain.model.Product
import com.janushan.icecream.domain.model.matchesCatalogueQuery
import org.junit.Assert.*
import org.junit.Test

class CatalogueSearchTest {
    private val product = Product(name = "Vanilla cone", nameTa = "வெண்ணிலா", nameSi = "වැනිලා",
        flavour = "Vanilla", flavourTa = "பால்", flavourSi = "කිරි",
        category = "Cone", categoryTa = "கோன்", categorySi = "කෝන්")

    @Test fun matchesOriginalAndTranslatedFields() {
        listOf(" VAnilla ", "வெண்ணிலா", "වැනිලා", "பால்", "කිරි", "கோன்", "කෝන්").forEach {
            assertTrue(it, product.matchesCatalogueQuery(it))
        }
    }

    @Test fun emptyQueryMatchesAndUnknownDoesNot() {
        assertTrue(product.matchesCatalogueQuery("  "))
        assertFalse(product.matchesCatalogueQuery("chocolate"))
    }
}
