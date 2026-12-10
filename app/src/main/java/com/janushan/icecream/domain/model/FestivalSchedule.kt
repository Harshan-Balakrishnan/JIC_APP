package com.janushan.icecream.domain.model

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Demo schedules require owner-confirmed dates and never imply an offer. */
val festivalGreetings = linkedMapOf(
    "pongal" to "Happy Pongal",
    "newyear" to "Happy Sinhala and Tamil New Year",
    "deepavali" to "Happy Deepavali",
    "vesak" to "Wishing you a peaceful Vesak",
    "halloween" to "Happy Halloween",
    "christmas" to "Merry Christmas"
)

private fun festivalDate(value: String): LocalDate? {
    if (!value.matches(Regex("""\d{4}-\d{2}-\d{2}"""))) return null
    return runCatching { LocalDate.parse(value) }.getOrNull()?.takeIf { it.year in 2000..2100 }
}

fun festivalScheduleError(settings: AppSettings): String? {
    if (!settings.festivalEnabled) return null
    if (settings.festivalTheme !in festivalGreetings) return "Choose a festival design."
    val start = festivalDate(settings.festivalStartDate)
    val end = festivalDate(settings.festivalEndDate)
    if (start == null || end == null || end < start || ChronoUnit.DAYS.between(start, end) > 30) {
        return "Choose valid dates in YYYY-MM-DD format, up to 31 days inclusive."
    }
    return null
}

fun activeDemoFestival(settings: AppSettings, nowMillis: Long): String? {
    if (festivalScheduleError(settings) != null) return null
    val today = runCatching {
        Instant.ofEpochMilli(nowMillis).atZone(ZoneId.of("Asia/Colombo")).toLocalDate()
    }.getOrNull() ?: return null
    if (settings.festivalEnabled) {
        val start = festivalDate(settings.festivalStartDate) ?: return null
        val end = festivalDate(settings.festivalEndDate) ?: return null
        if (today >= start.minusDays(7) && today <= end) return settings.festivalTheme
    }
    if (settings.festivalAutoFixed) {
        if (today.monthValue == 10 && today.dayOfMonth in 24..31) return "halloween"
        if (today.monthValue == 12 && today.dayOfMonth in 18..25) return "christmas"
    }
    return null
}
