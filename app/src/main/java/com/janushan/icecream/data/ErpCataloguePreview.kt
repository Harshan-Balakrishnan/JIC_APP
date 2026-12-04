package com.janushan.icecream.data

import com.janushan.icecream.domain.model.Product
import java.time.Instant

/** Preview only. Missing/cached/expired metadata never authorizes a price or purchase. */
object ErpCataloguePreview {
    private fun integer(v: Any?): Long? = when(v) { is Long -> v; is Int -> v.toLong(); else -> null }
    private fun key(sku: String, location: String) = Pair(sku, location)
    fun merge(editorial: List<Product>, publication: Map<String, Any?>?, now: Long): List<Product> = runCatching {
        require(publication != null && publication.keys == setOf("mode","projection","bindings"))
        require(publication["mode"] == "erp-preview")
        val projection = publication["projection"] as? Map<*,*> ?: error("Invalid projection")
        require(projection.keys == setOf("schemaVersion","catalogueVersion","generatedAt","items"))
        require(integer(projection["schemaVersion"]) == 1L)
        val version = projection["catalogueVersion"] as? String ?: error("Invalid version")
        require(version.isNotBlank() && version.length <= 128)
        val generated = Instant.parse(projection["generatedAt"] as? String ?: error("Missing date")).toEpochMilli()
        require(now-generated in -60_000L..900_000L)
        val items = projection["items"] as? List<*> ?: error("Invalid items")
        require(items.size <= 500)
        val index = mutableMapOf<Pair<String,String>, Map<*,*>>()
        for (item in items) {
            val row = item as? Map<*,*> ?: error("Invalid item")
            require(row.keys == setOf("sku","locationId","name","currency","priceMinor","active","availability"))
            val sku = row["sku"] as? String ?: error("Invalid SKU")
            val location = row["locationId"] as? String ?: error("Invalid location")
            val name = row["name"] as? String ?: error("Invalid name")
            require(sku.isNotBlank() && sku.length <= 80 && location.isNotBlank() && location.length <= 80 && name.isNotBlank() && name.length <= 180)
            require(row["currency"] == "LKR" && row["active"] is Boolean)
            val price = integer(row["priceMinor"])
            require(row["priceMinor"] == null || (price != null && price in 0L..9007199254740991L))
            require(row["availability"] in setOf("unknown","in-stock","low-stock","sold-out"))
            require((row["active"] == true && price != null) || row["availability"] in setOf("unknown","sold-out"))
            require(index.put(key(sku,location),row) == null)
        }
        val channels = publication["bindings"] as? Map<*,*> ?: error("Invalid bindings")
        require(channels.keys == setOf("website","android"))
        var androidBindings = emptyMap<String,Map<*,*>>()
        for (channel in listOf("website","android")) {
            val bindings = channels[channel] as? List<*> ?: error("Invalid channel")
            require(bindings.size <= 500)
            val ids = mutableMapOf<String,Map<*,*>>()
            val pairs = mutableSetOf<Pair<String,String>>()
            for(entry in bindings) {
                val binding=entry as? Map<*,*> ?: error("Invalid binding")
                require(binding.keys == setOf("productId","sku","locationId"))
                val id=binding["productId"] as? String ?: error("Invalid ID")
                val sku=binding["sku"] as? String ?: error("Invalid SKU")
                val loc=binding["locationId"] as? String ?: error("Invalid location")
                require(id.isNotBlank() && id == id.trim() && id.length <= 128 && !id.contains('/') && id.none { it.code < 32 })
                val pair=key(sku,loc)
                require(pairs.add(pair))
                require(ids.put(id,index[pair] ?: error("Unknown SKU/location")) == null)
            }
            if(channel=="android") androidBindings=ids
        }
        editorial.mapNotNull { product ->
            val row=androidBindings[product.id] ?: return@mapNotNull null
            val price=integer(row["priceMinor"]) ?: return@mapNotNull null
            // Existing Android money model is whole LKR. Never round fractional rupees.
            if(row["active"] != true || price % 100L != 0L || price / 100L > Int.MAX_VALUE) return@mapNotNull null
            product.copy(name=row["name"] as String, nameTa="", nameSi="", price=(price/100L).toInt(), available=false,
                stockManaged=false, stockQuantity=0, previewOnly=true)
        }
    }.getOrDefault(emptyList())
}
