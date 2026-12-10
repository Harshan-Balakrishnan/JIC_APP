package com.janushan.icecream.data

import com.google.firebase.Timestamp
import com.janushan.icecream.domain.model.Promotion

/** Unsupported or malformed offers are withheld instead of showing an unverified price. */
internal fun promotionFromFields(id: String, fields: Map<String, Any?>): Promotion? {
    val rawType = fields["type"]
    if (rawType != null && rawType !is String) return null
    if (((rawType as? String).orEmpty().ifBlank { "PERCENTAGE" }).uppercase() != "PERCENTAGE") return null

    fun integer(value: Any?, default: Int): Int? {
        if (value == null) return default
        val n = value as? Number ?: return null
        val d = n.toDouble()
        if (!d.isFinite() || d % 1.0 != 0.0 || d < Int.MIN_VALUE || d > Int.MAX_VALUE) return null
        return d.toInt()
    }
    fun time(value: Any?, default: Long): Long? = when (value) {
        null -> default
        is Timestamp -> value.toDate().time
        is Number -> {
            val d = value.toDouble()
            if (d.isFinite() && d >= 0 && d <= Long.MAX_VALUE.toDouble() && d % 1.0 == 0.0) d.toLong() else null
        }
        else -> null
    }
    fun strings(value: Any?): List<String>? {
        if (value == null) return emptyList()
        val list = value as? List<*> ?: return null
        if (list.any { it !is String }) return null
        return list.filterIsInstance<String>()
    }
    val rawPercentage = if (fields.containsKey("value")) fields["value"] ?: 0 else fields["percentage"]
    val percentage = integer(rawPercentage, 0) ?: return null
    val minimum = integer(fields["minimumSpend"], 0) ?: return null
    val start = time(fields["startsAt"], 0L) ?: return null
    val end = time(fields["endsAt"], Long.MAX_VALUE) ?: return null
    val productIds = strings(fields["productIds"]) ?: return null
    val categories = strings(fields["categories"]) ?: return null
    if (minimum < 0 || start > end) return null
    return Promotion(
        id = id, title = fields["title"] as? String ?: "", description = fields["description"] as? String ?: "",
        percentage = percentage.coerceIn(0, 100), active = fields["active"] == true,
        minimumSpend = minimum, startsAt = start, endsAt = end, productIds = productIds, categories = categories
    )
}
