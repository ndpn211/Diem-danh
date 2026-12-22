package com.example.ui.statistics

enum class StatsPeriodFilter(
    val label: String,
    val fileSlug: String,
    val months: List<Int>,
) {
    Q1("Quý I", "Quy1", listOf(1, 2, 3)),
    Q2("Quý II", "Quy2", listOf(4, 5, 6)),
    Q3("Quý III", "Quy3", listOf(7, 8, 9)),
    Q4("Quý IV", "Quy4", listOf(10, 11, 12)),
    FULL_YEAR("Cả năm", "CaNam", (1..12).toList());

    companion object {
        fun fromMonth(month: Int): StatsPeriodFilter = when (month) {
            in 1..3 -> Q1
            in 4..6 -> Q2
            in 7..9 -> Q3
            else -> Q4
        }
    }
}

data class QuarterlyReportRow(
    val key: String,
    val label: String,
    val targetCurrentYear: Int,
    val periodValues: List<Int?>,
    val targetNextYear: Int?,
    val periodAverage: Int,
    val percentAchieved: Int,
    val remaining: Int,
    val isSummaryRow: Boolean = false,
) {
    val remainingFormatted: String
        get() = when {
            remaining > 0 -> "+$remaining"
            else -> remaining.toString()
        }

    val percentFormatted: String
        get() = if (targetCurrentYear > 0) "$percentAchieved%" else "—"
}

data class QuarterlyReportTableData(
    val year: Int = 2026,
    val nextYear: Int = 2027,
    val period: StatsPeriodFilter = StatsPeriodFilter.Q4,
    val categoryFilterLabel: String? = null,
    val totalMembersCount: Int = 0,
    val periodColumnHeaders: List<String> = listOf("Th 10", "Th 11", "Th 12"),
    val hasNextYearTarget: Boolean = false,
    val avgColumnHeader: String = "TB quý",
    val rows: List<QuarterlyReportRow> = emptyList(),
) {
    val reportTitle: String
        get() = "Báo cáo Thống kê Điểm Danh Tân Phú - ${period.label}/$year"
}
