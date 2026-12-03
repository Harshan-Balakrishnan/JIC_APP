package com.janushan.icecream.ui.checkout

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class ScheduleSlot(
    val startAt: Long,
    val label: String,
    val dateLabel: String
)

fun buildScheduleSlots(
    nowMillis: Long,
    leadMinutes: Int,
    horizonDays: Int,
    count: Int = 8
): List<ScheduleSlot> {
    val now = Calendar.getInstance().apply { timeInMillis = nowMillis }
    now.add(Calendar.MINUTE, leadMinutes.coerceAtLeast(30))
    val remainder = now.get(Calendar.MINUTE) % 30
    if (remainder != 0) now.add(Calendar.MINUTE, 30 - remainder)
    now.set(Calendar.SECOND, 0)
    now.set(Calendar.MILLISECOND, 0)

    val end = Calendar.getInstance().apply {
        timeInMillis = nowMillis
        add(Calendar.DAY_OF_YEAR, horizonDays.coerceIn(1, 14))
        set(Calendar.HOUR_OF_DAY, 23)
        set(Calendar.MINUTE, 59)
        set(Calendar.SECOND, 59)
    }

    val timeFormat = SimpleDateFormat("h:mm a", Locale.getDefault())
    val dateFormat = SimpleDateFormat("EEE, d MMM", Locale.getDefault())
    val out = mutableListOf<ScheduleSlot>()
    val cursor = now.clone() as Calendar
    while (cursor.timeInMillis <= end.timeInMillis && out.size < count) {
        out += ScheduleSlot(cursor.timeInMillis, timeFormat.format(cursor.time), dateFormat.format(cursor.time))
        cursor.add(Calendar.MINUTE, 30)
    }
    return out
}
