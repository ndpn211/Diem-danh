package com.example.util

import java.util.Calendar
import java.util.Locale

data class WeekInfo(
    val year: Int,
    val month: Int, // 1..12
    val weekOfMonth: Int, // 1..6
    val startDate: String, // e.g., "30/11"
    val endDate: String,   // e.g., "6/12"
    val startIsoDate: String = "", // e.g., "2026-11-30" (Monday)
    val startMillis: Long = 0L,
    val endMillis: Long = 0L,
) {
    val rangeLabel: String get() = "$startDate - $endDate"
    val compactRangeLabel: String get() = "$startDate-$endDate"
    val headerLabel: String get() = "Tháng $month • Tuần $weekOfMonth ($startDate - $endDate)"
}

object WeekCalendarUtils {

    private fun daysSinceMonday(dayOfWeek: Int): Int = when (dayOfWeek) {
        Calendar.MONDAY -> 0
        Calendar.TUESDAY -> 1
        Calendar.WEDNESDAY -> 2
        Calendar.THURSDAY -> 3
        Calendar.FRIDAY -> 4
        Calendar.SATURDAY -> 5
        Calendar.SUNDAY -> 6
        else -> 0
    }

    private fun formatIsoDate(cal: Calendar): String = String.format(
        Locale.US,
        "%04d-%02d-%02d",
        cal.get(Calendar.YEAR),
        cal.get(Calendar.MONTH) + 1,
        cal.get(Calendar.DAY_OF_MONTH),
    )

    private fun formatShortDayMonth(cal: Calendar): String {
        val d = cal.get(Calendar.DAY_OF_MONTH)
        val m = cal.get(Calendar.MONTH) + 1
        return "$d/$m"
    }

    private fun formatPaddedDayMonth(cal: Calendar): String = String.format(
        Locale.US,
        "%02d/%02d",
        cal.get(Calendar.DAY_OF_MONTH),
        cal.get(Calendar.MONTH) + 1,
    )

    /**
     * Generates Monday-to-Sunday weeks overlapping the given month (1..12).
     * For December 2026:
     * Tuần 1: 30/11 - 6/12 (startIsoDate = "2026-11-30")
     * Tuần 2: 7/12 - 13/12
     * Tuần 3: 14/12 - 20/12
     * Tuần 4: 21/12 - 27/12
     * Tuần 5: 28/12 - 3/1
     */
    fun getWeeksForMonth(year: Int, month: Int): List<WeekInfo> {
        val cal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
            firstDayOfWeek = Calendar.MONDAY
        }

        val offset = daysSinceMonday(cal.get(Calendar.DAY_OF_WEEK))
        cal.add(Calendar.DAY_OF_MONTH, -offset)

        val weeks = mutableListOf<WeekInfo>()
        var weekNum = 1
        while (weekNum <= 6) {
            val endCal = (cal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_MONTH, 6)
                set(Calendar.HOUR_OF_DAY, 23)
                set(Calendar.MINUTE, 59)
                set(Calendar.SECOND, 59)
                set(Calendar.MILLISECOND, 999)
            }

            val startMonth = cal.get(Calendar.MONTH) + 1
            val endMonth = endCal.get(Calendar.MONTH) + 1
            val startInTarget = (cal.get(Calendar.YEAR) == year && startMonth == month)
            val endInTarget = (endCal.get(Calendar.YEAR) == year && endMonth == month)
            val isFirstWeekCoveringFirst = weekNum == 1

            if (startInTarget || endInTarget || isFirstWeekCoveringFirst) {
                weeks.add(
                    WeekInfo(
                        year = year,
                        month = month,
                        weekOfMonth = weekNum,
                        startDate = formatShortDayMonth(cal),
                        endDate = formatShortDayMonth(endCal),
                        startIsoDate = formatIsoDate(cal),
                        startMillis = cal.timeInMillis,
                        endMillis = endCal.timeInMillis,
                    )
                )
            } else {
                break
            }

            cal.add(Calendar.DAY_OF_MONTH, 7)
            weekNum++
        }
        return weeks
    }

    /**
     * Returns padded `dd/mm-dd/mm` label for Excel headers (e.g., "30/11-06/12").
     */
    fun getExcelWeekRangeLabel(week: WeekInfo): String {
        val cal = parseIsoToCalendar(week.startIsoDate) ?: return week.compactRangeLabel
        val start = formatPaddedDayMonth(cal)
        val endCal = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, 6) }
        val end = formatPaddedDayMonth(endCal)
        return "$start-$end"
    }

    fun mondayIsoDateFor(year: Int, month: Int, weekOfMonth: Int): String {
        val weeks = getWeeksForMonth(year, month)
        return weeks.firstOrNull { it.weekOfMonth == weekOfMonth }?.startIsoDate
            ?: String.format(Locale.US, "%04d-%02d-01", year, month)
    }

    /**
     * Maps a Monday ISO date ("yyyy-MM-dd") from Google Sheet back to WeekInfo.
     * Assigns month/year based on Thursday (ISO week convention) so weeks crossing month boundaries
     * stay consistent (e.g., 2026-11-30 -> Thursday 2026-12-03 -> Dec 2026 Tuần 1!).
     */
    fun weekInfoFromMondayIso(isoDate: String): WeekInfo? {
        val monday = parseIsoToCalendar(isoDate) ?: return null
        val offset = daysSinceMonday(monday.get(Calendar.DAY_OF_WEEK))
        monday.add(Calendar.DAY_OF_MONTH, -offset)

        val thursday = (monday.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, 3) }
        val targetYear = thursday.get(Calendar.YEAR)
        val targetMonth = thursday.get(Calendar.MONTH) + 1
        val weeks = getWeeksForMonth(targetYear, targetMonth)
        val normalizedIso = formatIsoDate(monday)

        return weeks.firstOrNull { it.startIsoDate == normalizedIso }
            ?: weeks.firstOrNull()
    }

    fun parseIsoToCalendar(isoDate: String): Calendar? {
        val parts = isoDate.trim().split("-")
        if (parts.size != 3) return null
        val y = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        val d = parts[2].toIntOrNull() ?: return null
        return Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, y)
            set(Calendar.MONTH, (m - 1).coerceIn(0, 11))
            set(Calendar.DAY_OF_MONTH, d.coerceIn(1, 31))
            firstDayOfWeek = Calendar.MONDAY
        }
    }

    fun formatMillisAsVnDate(millis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return String.format(
            Locale.US,
            "%02d/%02d/%04d",
            cal.get(Calendar.DAY_OF_MONTH),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.YEAR),
        )
    }

    fun monthBoundsMillis(year: Int, month: Int): Pair<Long, Long> {
        val start = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val end = (start.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return start.timeInMillis to end.timeInMillis
    }

    fun monthYearPairsInRange(startMillis: Long, endMillis: Long): List<Pair<Int, Int>> {
        val result = mutableListOf<Pair<Int, Int>>()
        val startCal = Calendar.getInstance().apply {
            timeInMillis = startMillis
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val endCal = Calendar.getInstance().apply { timeInMillis = endMillis }
        val endKey = endCal.get(Calendar.YEAR) * 12 + endCal.get(Calendar.MONTH)
        var guard = 0
        while (startCal.get(Calendar.YEAR) * 12 + startCal.get(Calendar.MONTH) <= endKey && guard < 36) {
            result.add(startCal.get(Calendar.YEAR) to (startCal.get(Calendar.MONTH) + 1))
            startCal.add(Calendar.MONTH, 1)
            guard++
        }
        return result
    }

    fun matchesBaptismMonth(baptismDate: String, year: Int, month: Int): Boolean {
        val cleaned = baptismDate.trim()
        if (cleaned.isEmpty()) return false
        val slashParts = cleaned.split("/")
        if (slashParts.size == 3) {
            val m = slashParts[1].toIntOrNull()
            val y = slashParts[2].toIntOrNull()
            return m == month && y == year
        }
        val dashParts = cleaned.split("-")
        if (dashParts.size == 3) {
            val y = dashParts[0].toIntOrNull()
            val m = dashParts[1].toIntOrNull()
            return m == month && y == year
        }
        return false
    }

    fun defaultSelection(): WeekInfo {
        val now = Calendar.getInstance()
        val year = now.get(Calendar.YEAR)
        val month = now.get(Calendar.MONTH) + 1
        val day = now.get(Calendar.DAY_OF_MONTH)
        val weeks = getWeeksForMonth(year, month)

        val cal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val offset = daysSinceMonday(cal.get(Calendar.DAY_OF_WEEK))
        val weekIdx = ((day + offset - 1) / 7)
        return weeks.getOrElse(weekIdx) { weeks.first() }
    }

    fun shiftMonth(year: Int, month: Int, delta: Int): Pair<Int, Int> {
        var newMonth = month + delta
        var newYear = year
        while (newMonth < 1) {
            newMonth += 12
            newYear--
        }
        while (newMonth > 12) {
            newMonth -= 12
            newYear++
        }
        return newYear to newMonth
    }
}
