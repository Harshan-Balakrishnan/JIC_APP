package com.janushan.icecream.domain.model

import java.time.Instant

data class FestivalPublication(val theme: String?, val expiresAtMillis: Long)

/** Strict preview-only publication validation; invalid and expired data is never shown. */
fun parseFestivalPublication(value: Map<String, Any?>, nowMillis: Long): FestivalPublication? {
    if (value.keys != setOf("schemaVersion", "theme", "generatedAt", "expiresAt") || value["schemaVersion"] != 1) return null
    val theme = value["theme"]
    if (theme != null && (theme !is String || theme !in festivalGreetings)) return null
    fun parseTime(field: String): Long? {
        val text = value[field] as? String ?: return null
        if (!text.matches(Regex("""\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}Z"""))) return null
        return runCatching {
            val time = Instant.parse(text)
            if (time.toString() != text) null else time.toEpochMilli()
        }.getOrNull()
    }
    val generated = parseTime("generatedAt") ?: return null
    val expires = parseTime("expiresAt") ?: return null
    if (generated > nowMillis + 30_000 || expires <= nowMillis || expires <= generated || expires - generated > 300_000) return null
    return FestivalPublication(theme as String?, expires)
}
