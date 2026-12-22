package com.example.export

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.local.MeetingType
import com.example.data.local.Member
import com.example.data.local.WeeklyAttendance
import com.example.data.prefs.AttendanceTargets
import com.example.data.prefs.ExcelExportConfig
import com.example.data.prefs.ExportMemberScope
import com.example.data.prefs.ExportTimeScope
import com.example.data.prefs.TargetComparisonRow
import com.example.data.prefs.TargetStatus
import com.example.ui.execution.CareCardItem
import com.example.util.VietnameseUtils
import com.example.util.WeekCalendarUtils
import com.example.util.WeekInfo
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

data class ExcelExportResult(
    val file: File,
    val fileName: String,
    val uri: Uri,
    val sizeBytes: Long,
    val sheetCount: Int,
    val memberCount: Int,
)

object OoxmlXlsxExporter {

    fun export(
        context: Context,
        config: ExcelExportConfig,
        targetYear: Int,
        targetMonth: Int,
        rangeStartMillis: Long,
        rangeEndMillis: Long,
        allMembers: List<Member>,
        allAttendance: List<WeeklyAttendance>,
        targets: AttendanceTargets = AttendanceTargets(),
        careItems: List<CareCardItem> = emptyList(),
        careWeekLabel: String = "",
    ): ExcelExportResult {
        // 1. Filter members according to MemberScope
        val filteredMembers = allMembers.filter { member ->
            when (config.memberScope) {
                ExportMemberScope.ALL -> true
                ExportMemberScope.GROUP -> member.groupNumber == config.selectedGroupFilter
                ExportMemberScope.CATEGORY ->
                    VietnameseUtils.categoryGroup(member.category) == config.selectedCategoryFilter
                ExportMemberScope.NEW_ONLY -> member.isNew
            }
        }

        // 2. Determine weeks covered by selected TimeScope
        val targetWeeks: List<WeekInfo> = when (config.timeScope) {
            ExportTimeScope.MONTH_YEAR -> WeekCalendarUtils.getWeeksForMonth(targetYear, targetMonth)
            ExportTimeScope.DATE_RANGE -> {
                val monthPairs = WeekCalendarUtils.monthYearPairsInRange(rangeStartMillis, rangeEndMillis)
                monthPairs.flatMap { (y, m) -> WeekCalendarUtils.getWeeksForMonth(y, m) }
                    .distinctBy { it.startIsoDate }
                    .filter { wk -> wk.endMillis >= rangeStartMillis && wk.startMillis <= rangeEndMillis }
            }
        }

        // Index attendance quickly by "memberId|year|month|weekOfMonth"
        val attendanceIndex = allAttendance.associateBy {
            "${it.memberId}|${it.year}|${it.month}|${it.weekOfMonth}"
        }

        val orderedMeetings = MeetingType.entries.filter { it in config.selectedMeetings }
            .ifEmpty { MeetingType.entries }

        val scopeSubtitle = buildScopeSubtitle(
            config = config,
            year = targetYear,
            month = targetMonth,
            rangeStartMillis = rangeStartMillis,
            rangeEndMillis = rangeEndMillis,
        )

        val sheets = mutableListOf<SheetSpec>()

        if (config.includeStatsFormSheet) {
            sheets.add(
                buildStatsFormSheet(
                    year = targetYear,
                    month = targetMonth,
                    members = filteredMembers,
                    attendanceIndex = attendanceIndex,
                    config = config,
                    targets = targets,
                )
            )
        }

        if (config.includeMonthlySummary) {
            sheets.add(
                buildMonthlySummarySheet(
                    members = filteredMembers,
                    weeks = targetWeeks,
                    meetings = orderedMeetings,
                    attendanceIndex = attendanceIndex,
                    config = config,
                    subtitle = scopeSubtitle,
                )
            )
        }

        if (config.includeWeeklyDetail) {
            sheets.add(
                buildWeeklyDetailSheet(
                    members = filteredMembers,
                    weeks = targetWeeks,
                    meetings = orderedMeetings,
                    attendanceIndex = attendanceIndex,
                    config = config,
                    subtitle = scopeSubtitle,
                )
            )
        }

        if (config.includeExecutionSheet) {
            val memberIdSet = filteredMembers.map { it.id }.toSet()
            val scopedCareItems = careItems.filter { it.member.id in memberIdSet }
            sheets.add(
                buildExecutionSheet(
                    careItems = scopedCareItems,
                    weekLabel = careWeekLabel,
                    subtitle = scopeSubtitle,
                )
            )
        }

        if (config.includeAbsentList) {
            sheets.add(
                buildAbsentListSheet(
                    members = filteredMembers,
                    weeks = targetWeeks,
                    meetings = orderedMeetings,
                    attendanceIndex = attendanceIndex,
                    config = config,
                    subtitle = scopeSubtitle,
                )
            )
        }

        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val fileName = "PhieuThongKe_TanPhu_Thang${targetMonth}_${targetYear}.xlsx"
        val outFile = File(exportDir, fileName)

        FileOutputStream(outFile).use { fos ->
            OoxmlWorkbookBuilder().writeTo(sheets, fos)
        }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            outFile,
        )

        return ExcelExportResult(
            file = outFile,
            fileName = fileName,
            uri = uri,
            sizeBytes = outFile.length(),
            sheetCount = sheets.size,
            memberCount = filteredMembers.size,
        )
    }

    /**
     * Exact official template: "PHIẾU THỐNG KÊ SỐ LIỆU"
     * Aligned cleanly on Columns A..L (12 cols) for 1-page A4 Landscape print,
     * with `Mục tiêu` (Col I) and `So sánh / % Đạt` (Col J) right after `Tổng & Tr.bình` (Col H).
     */
    private fun buildStatsFormSheet(
        year: Int,
        month: Int,
        members: List<Member>,
        attendanceIndex: Map<String, WeeklyAttendance>,
        config: ExcelExportConfig,
        targets: AttendanceTargets,
    ): SheetSpec {
        val monthWeeks = WeekCalendarUtils.getWeeksForMonth(year, month)
        val weekSlots: List<WeekInfo?> = (0 until 5).map { monthWeeks.getOrNull(it) }

        // Determine which weeks actually have at least 1 check-in so unrecorded weeks don't skew AVERAGE
        val weekHasData: List<Boolean> = weekSlots.map { wk ->
            wk != null && members.any { member ->
                val rec = attendanceIndex["${member.id}|${wk.year}|${wk.month}|${wk.weekOfMonth}"]
                (rec?.countPresent() ?: 0) > 0
            }
        }

        val baptizedInMonth = members.filter {
            WeekCalendarUtils.matchesBaptismMonth(it.baptismDate, year, month)
        }
        val addedCount = config.addedCountOverride
            ?: (baptizedInMonth.size.takeIf { it > 0 } ?: members.count { it.isNew })
        val removedCount = config.removedCount.coerceAtLeast(0)
        val currentTotal = members.size
        val previousTotal = config.previousTotalOverride
            ?: (currentTotal - addedCount + removedCount).coerceAtLeast(0)

        // Count active regular members ("Nhóm thường xuyên": attended >= 1 meeting in this month)
        val regularCount = members.count { member ->
            monthWeeks.any { wk ->
                val rec = attendanceIndex["${member.id}|${wk.year}|${wk.month}|${wk.weekOfMonth}"]
                (rec?.countPresent() ?: 0) > 0
            }
        }

        fun targetStatusStyle(status: TargetStatus): Int = when (status) {
            TargetStatus.ACHIEVED -> XlsxStyle.CELL_STATUS_GREEN
            TargetStatus.NEAR -> XlsxStyle.CELL_STATUS_AMBER
            TargetStatus.BELOW -> XlsxStyle.CELL_STATUS_RED
            TargetStatus.UNSET -> XlsxStyle.CELL_CENTER_BORDER
        }

        fun comparisonCellPair(rowNum: Int, actual: Int, target: Int): Pair<StyledCell, StyledCell> {
            val cmp = TargetComparisonRow(
                key = "r$rowNum",
                label = "",
                unitLabel = "",
                actual = actual,
                target = target,
            )
            val targetCell = StyledCell(
                8,
                if (target > 0) CellValue.Number(target.toDouble()) else CellValue.Blank,
                XlsxStyle.CELL_CENTER_BOLD,
            )
            val formula = """IF(I$rowNum>0,ROUND(H$rowNum/I$rowNum*100,0)&"% ("&IF(H$rowNum>=I$rowNum,"+","")&(H$rowNum-I$rowNum)&")","")"""
            val compareCell = if (target > 0) {
                StyledCell(
                    9,
                    CellValue.Formula(formula = formula, cachedText = cmp.excelComparisonText),
                    targetStatusStyle(cmp.status),
                )
            } else {
                StyledCell(9, CellValue.Blank, XlsxStyle.CELL_CENTER_BORDER)
            }
            return targetCell to compareCell
        }

        val rows = mutableListOf<StyledRow>()
        val merges = mutableListOf<MergeRange>()

        // Row 1: Title + Month/Year
        rows.add(
            StyledRow(
                rowIndex = 1,
                heightPt = 28f,
                cells = listOf(
                    StyledCell(0, CellValue.Text("PHIẾU THỐNG KÊ SỐ LIỆU"), XlsxStyle.TITLE_LARGE),
                    StyledCell(2, CellValue.Text("Tháng $month   Năm $year"), XlsxStyle.TITLE_CENTER),
                ),
            )
        )
        merges.add(MergeRange(1, 0, 1, 1)) // A1:B1
        merges.add(MergeRange(1, 2, 1, 7)) // C1:H1

        // Row 2: Tên phòng nhóm: Tân Phú (đỏ đậm)
        rows.add(
            StyledRow(
                rowIndex = 2,
                heightPt = 22f,
                cells = listOf(
                    StyledCell(0, CellValue.Text("Tên phòng nhóm:"), XlsxStyle.LABEL_BOLD),
                    StyledCell(1, CellValue.Text("Tân Phú"), XlsxStyle.LABEL_RED_BOLD),
                ),
            )
        )

        // Row 3: Table 1 Header (A..L)
        val headerCells = mutableListOf(
            StyledCell(0, CellValue.Text("STT"), XlsxStyle.HEADER_BORDER),
            StyledCell(1, CellValue.Text("Nội Dung"), XlsxStyle.HEADER_BORDER),
        )
        weekSlots.forEachIndexed { idx, wk ->
            val label = if (wk != null) {
                "Tuần ${idx + 1}\n(${WeekCalendarUtils.getExcelWeekRangeLabel(wk)})"
            } else {
                "Tuần ${idx + 1}\n( )"
            }
            headerCells.add(StyledCell(2 + idx, CellValue.Text(label), XlsxStyle.HEADER_BORDER))
        }
        headerCells.add(StyledCell(7, CellValue.Text("Tổng &\nTr.bình"), XlsxStyle.HEADER_BORDER))
        headerCells.add(StyledCell(8, CellValue.Text("Mục tiêu"), XlsxStyle.HEADER_BORDER))
        headerCells.add(StyledCell(9, CellValue.Text("So sánh /\n% Đạt"), XlsxStyle.HEADER_BORDER))
        headerCells.add(StyledCell(10, CellValue.Text("Ghi chú"), XlsxStyle.HEADER_BORDER))
        headerCells.add(StyledCell(11, CellValue.Blank, XlsxStyle.HEADER_BORDER))
        rows.add(StyledRow(rowIndex = 3, heightPt = 36f, cells = headerCells))
        merges.add(MergeRange(3, 10, 3, 11)) // K3:L3

        // Rows 4..7: STT 1 (Tổng danh sách) merged across 4 rows
        merges.add(MergeRange(4, 0, 7, 0)) // A4:A7
        merges.add(MergeRange(4, 1, 7, 1)) // B4:B7

        val subRows1 = listOf(
            Triple(
                "Tổng danh sách tháng trước --->",
                CellValue.Number(previousTotal.toDouble()),
                "" to XlsxStyle.CELL_LEFT_BORDER,
            ),
            Triple(
                "Số thêm vào (báp-tem, chuyển đến...) --->",
                CellValue.Number(addedCount.toDouble()),
                "" to XlsxStyle.CELL_LEFT_BORDER,
            ),
            Triple(
                "Số giảm đi (qua đời, di trú...) --->",
                CellValue.Number(removedCount.toDouble()),
                "" to XlsxStyle.CELL_LEFT_BORDER,
            ),
            Triple(
                "Tổng DANH SÁCH tháng hiện tại --->",
                CellValue.Formula("H4+H5-H6", currentTotal.toDouble()),
                "(không tính ấu nhi, thiếu nhi)" to XlsxStyle.CELL_RED_NOTE_BORDER,
            ),
        )

        subRows1.forEachIndexed { idx, (label, hValue, notePair) ->
            val r = 4 + idx
            val isLast = idx == 3
            val cells = mutableListOf<StyledCell>()
            cells.add(StyledCell(0, if (idx == 0) CellValue.Number(1.0) else CellValue.Blank, XlsxStyle.CELL_CENTER_BOLD))
            cells.add(StyledCell(1, if (idx == 0) CellValue.Text("Tổng danh sách") else CellValue.Blank, XlsxStyle.CELL_BOLD_LEFT_BORDER))
            cells.add(StyledCell(2, CellValue.Text(label), XlsxStyle.CELL_RIGHT_BORDER))
            for (c in 3..6) cells.add(StyledCell(c, CellValue.Blank, XlsxStyle.CELL_RIGHT_BORDER))
            cells.add(
                StyledCell(
                    7,
                    hValue,
                    if (isLast) XlsxStyle.CELL_PURPLE_RED_BOLD else XlsxStyle.CELL_CENTER_BORDER,
                )
            )
            if (isLast) {
                val (targetCell, compareCell) = comparisonCellPair(r, currentTotal, targets.totalMembers)
                cells.add(targetCell)
                cells.add(compareCell)
            } else {
                cells.add(StyledCell(8, CellValue.Blank, XlsxStyle.CELL_CENTER_BORDER))
                cells.add(StyledCell(9, CellValue.Blank, XlsxStyle.CELL_CENTER_BORDER))
            }
            cells.add(StyledCell(10, if (notePair.first.isNotEmpty()) CellValue.Text(notePair.first) else CellValue.Blank, notePair.second))
            cells.add(StyledCell(11, CellValue.Blank, notePair.second))

            rows.add(StyledRow(rowIndex = r, heightPt = 21f, cells = cells))
            merges.add(MergeRange(r, 2, r, 6)) // C..G
            merges.add(MergeRange(r, 10, r, 11)) // K..L
        }

        // Rows 8..14: STT 2..8 (7 meetings in exact template order)
        MeetingType.statsFormOrder.forEachIndexed { idx, meeting ->
            val r = 8 + idx
            val stt = 2 + idx
            val cells = mutableListOf<StyledCell>()
            cells.add(StyledCell(0, CellValue.Number(stt.toDouble()), XlsxStyle.CELL_CENTER_BORDER))
            cells.add(StyledCell(1, CellValue.Text(meeting.statsFormLabel), XlsxStyle.CELL_LEFT_BORDER))

            val presentCounts = mutableListOf<Int>()
            weekSlots.forEachIndexed { wIdx, wk ->
                if (wk == null || !weekHasData[wIdx]) {
                    cells.add(StyledCell(2 + wIdx, CellValue.Blank, XlsxStyle.CELL_CENTER_BORDER))
                } else {
                    val count = members.count { member ->
                        attendanceIndex["${member.id}|${wk.year}|${wk.month}|${wk.weekOfMonth}"]
                            ?.isPresent(meeting) == true
                    }
                    presentCounts.add(count)
                    cells.add(StyledCell(2 + wIdx, CellValue.Number(count.toDouble()), XlsxStyle.CELL_CENTER_BORDER))
                }
            }
            val cachedAvgInt = if (presentCounts.isNotEmpty()) {
                presentCounts.average().roundToInt()
            } else 0
            cells.add(
                StyledCell(
                    7,
                    CellValue.Formula("IFERROR(ROUND(AVERAGE(C$r:G$r),0),0)", cachedAvgInt.toDouble()),
                    XlsxStyle.CELL_PURPLE_BOLD,
                )
            )
            val (targetCell, compareCell) = comparisonCellPair(r, cachedAvgInt, targets.forMeeting(meeting))
            cells.add(targetCell)
            cells.add(compareCell)
            cells.add(StyledCell(10, CellValue.Blank, XlsxStyle.CELL_LEFT_BORDER))
            cells.add(StyledCell(11, CellValue.Blank, XlsxStyle.CELL_LEFT_BORDER))
            rows.add(StyledRow(rowIndex = r, heightPt = 21f, cells = cells))
            merges.add(MergeRange(r, 10, r, 11))
        }

        // Row 15: STT 9 (Nhóm thường xuyên — ô vàng)
        val (regTargetCell, regCompareCell) = comparisonCellPair(15, regularCount, targets.regularMembers)
        rows.add(
            StyledRow(
                rowIndex = 15,
                heightPt = 24f,
                cells = listOf(
                    StyledCell(0, CellValue.Number(9.0), XlsxStyle.CELL_CENTER_BORDER),
                    StyledCell(1, CellValue.Text("Nhóm thường xuyên"), XlsxStyle.CELL_BOLD_LEFT_BORDER),
                    StyledCell(2, CellValue.Text("Ghi tổng NHÓM THƯỜNG XUYÊN vào ô màu vàng --->"), XlsxStyle.CELL_RIGHT_BORDER),
                    StyledCell(3, CellValue.Blank, XlsxStyle.CELL_RIGHT_BORDER),
                    StyledCell(4, CellValue.Blank, XlsxStyle.CELL_RIGHT_BORDER),
                    StyledCell(5, CellValue.Blank, XlsxStyle.CELL_RIGHT_BORDER),
                    StyledCell(6, CellValue.Blank, XlsxStyle.CELL_RIGHT_BORDER),
                    StyledCell(7, CellValue.Number(regularCount.toDouble()), XlsxStyle.CELL_YELLOW_BOLD),
                    regTargetCell,
                    regCompareCell,
                    StyledCell(10, CellValue.Text("(kiểm tra cột \"Nhóm TX\" đầy đủ công thức)"), XlsxStyle.CELL_RED_NOTE_BORDER),
                    StyledCell(11, CellValue.Blank, XlsxStyle.CELL_RED_NOTE_BORDER),
                ),
            )
        )
        merges.add(MergeRange(15, 2, 15, 6))
        merges.add(MergeRange(15, 10, 15, 11))

        // Row 16: STT 10 (Số báp-tem — ô vàng)
        val (bapTargetCell, bapCompareCell) = comparisonCellPair(16, baptizedInMonth.size, targets.baptisms)
        rows.add(
            StyledRow(
                rowIndex = 16,
                heightPt = 24f,
                cells = listOf(
                    StyledCell(0, CellValue.Number(10.0), XlsxStyle.CELL_CENTER_BORDER),
                    StyledCell(1, CellValue.Text("Số báp-tem"), XlsxStyle.CELL_BOLD_LEFT_BORDER),
                    StyledCell(2, CellValue.Text("Ghi tổng BÁP-TEM vào ô màu vàng --->"), XlsxStyle.CELL_RIGHT_BORDER),
                    StyledCell(3, CellValue.Blank, XlsxStyle.CELL_RIGHT_BORDER),
                    StyledCell(4, CellValue.Blank, XlsxStyle.CELL_RIGHT_BORDER),
                    StyledCell(5, CellValue.Blank, XlsxStyle.CELL_RIGHT_BORDER),
                    StyledCell(6, CellValue.Blank, XlsxStyle.CELL_RIGHT_BORDER),
                    StyledCell(7, CellValue.Number(baptizedInMonth.size.toDouble()), XlsxStyle.CELL_YELLOW_BOLD),
                    bapTargetCell,
                    bapCompareCell,
                    StyledCell(10, CellValue.Blank, XlsxStyle.CELL_LEFT_BORDER),
                    StyledCell(11, CellValue.Blank, XlsxStyle.CELL_LEFT_BORDER),
                ),
            )
        )
        merges.add(MergeRange(16, 2, 16, 6))
        merges.add(MergeRange(16, 10, 16, 11))

        // Row 17: Blank separator row
        rows.add(StyledRow(rowIndex = 17, heightPt = 12f, cells = emptyList()))

        // Row 18: Table 2 Title ("DANH SÁCH BÁP-TEM")
        rows.add(
            StyledRow(
                rowIndex = 18,
                heightPt = 26f,
                cells = listOf(
                    StyledCell(0, CellValue.Text("DANH SÁCH BÁP-TEM"), XlsxStyle.SECTION_TITLE),
                    StyledCell(5, CellValue.Text("Ngày BT"), XlsxStyle.LABEL_BOLD),
                    StyledCell(6, CellValue.Text("Ghi đúng dạng NGÀY/THÁNG/NĂM"), XlsxStyle.NOTE_ITALIC_RED),
                ),
            )
        )
        merges.add(MergeRange(18, 0, 18, 3)) // A18:D18
        merges.add(MergeRange(18, 6, 18, 11)) // G18:L18

        // Row 19: Table 2 Header (Ghi chú spans J..L to align flush with Table 1)
        val t2Headers = listOf(
            "STT", "Họ và tên (đầy đủ)", "Tên", "Nam/Nữ", "Năm sinh",
            "Tuổi", "Độ tuổi", "Ngày BT", "Nghề nghiệp", "Ghi chú",
        )
        val t2HeaderCells = t2Headers.mapIndexed { col, title ->
            StyledCell(col, CellValue.Text(title), XlsxStyle.HEADER_BORDER)
        }.toMutableList()
        t2HeaderCells.add(StyledCell(10, CellValue.Blank, XlsxStyle.HEADER_BORDER))
        t2HeaderCells.add(StyledCell(11, CellValue.Blank, XlsxStyle.HEADER_BORDER))
        rows.add(StyledRow(rowIndex = 19, heightPt = 28f, cells = t2HeaderCells))
        merges.add(MergeRange(19, 9, 19, 11)) // J19:L19

        // Rows 20..(20 + max(15, baptized.size) - 1): Pink columns C..G (2..6)
        val totalBaptismRows = maxOf(15, baptizedInMonth.size)
        for (i in 0 until totalBaptismRows) {
            val r = 20 + i
            val member = baptizedInMonth.getOrNull(i)
            val age = member?.let { VietnameseUtils.ageFromBirthYear(it.birthYear) }
            val ageGroup = member?.let { VietnameseUtils.categoryGroup(it.category) } ?: ""

            val cells = listOf(
                StyledCell(0, CellValue.Number((i + 1).toDouble()), XlsxStyle.CELL_CENTER_BORDER),
                StyledCell(1, member?.let { CellValue.Text(it.fullName) } ?: CellValue.Blank, XlsxStyle.CELL_LEFT_BORDER),
                StyledCell(2, member?.let { CellValue.Text(it.firstName) } ?: CellValue.Blank, XlsxStyle.CELL_PINK_LEFT),
                StyledCell(3, member?.let { CellValue.Text(it.gender) } ?: CellValue.Blank, XlsxStyle.CELL_PINK_CENTER),
                StyledCell(4, member?.let { CellValue.Number(it.birthYear.toDouble()) } ?: CellValue.Blank, XlsxStyle.CELL_PINK_CENTER),
                StyledCell(5, age?.let { CellValue.Number(it.toDouble()) } ?: CellValue.Blank, XlsxStyle.CELL_PINK_CENTER),
                StyledCell(6, if (ageGroup.isNotEmpty()) CellValue.Text(ageGroup) else CellValue.Blank, XlsxStyle.CELL_PINK_CENTER),
                StyledCell(7, member?.let { CellValue.Text(it.baptismDate) } ?: CellValue.Blank, XlsxStyle.CELL_CENTER_BORDER),
                StyledCell(8, member?.takeIf { it.occupation.isNotBlank() }?.let { CellValue.Text(it.occupation) } ?: CellValue.Blank, XlsxStyle.CELL_LEFT_BORDER),
                StyledCell(9, member?.takeIf { it.note.isNotBlank() }?.let { CellValue.Text(it.note) } ?: CellValue.Blank, XlsxStyle.CELL_LEFT_BORDER),
                StyledCell(10, CellValue.Blank, XlsxStyle.CELL_LEFT_BORDER),
                StyledCell(11, CellValue.Blank, XlsxStyle.CELL_LEFT_BORDER),
            )
            rows.add(StyledRow(rowIndex = r, heightPt = 20f, cells = cells))
            merges.add(MergeRange(r, 9, r, 11)) // J..L
        }

        // Carefully balanced 12 column widths for 1-page A4 Landscape
        val colWidths = listOf(
            6.0,  // A: STT
            25.0, // B: Nội Dung / Họ và tên (đầy đủ)
            12.5, // C: Tuần 1 / Tên
            12.5, // D: Tuần 2 / Nam/Nữ
            12.5, // E: Tuần 3 / Năm sinh
            12.5, // F: Tuần 4 / Tuổi
            12.5, // G: Tuần 5 / Độ tuổi
            12.5, // H: Tổng & Tr.bình / Ngày BT
            11.0, // I: Mục tiêu / Nghề nghiệp
            15.5, // J: So sánh / % Đạt / Ghi chú
            11.5, // K: Ghi chú
            11.5, // L: Ghi chú
        )

        return SheetSpec(
            name = "Phiếu TK số liệu",
            columnWidths = colWidths,
            rows = rows,
            merges = merges,
            freezeRows = 0,
            landscapeA4FitOnePage = true,
        )
    }

    private fun buildMonthlySummarySheet(
        members: List<Member>,
        weeks: List<WeekInfo>,
        meetings: List<MeetingType>,
        attendanceIndex: Map<String, WeeklyAttendance>,
        config: ExcelExportConfig,
        subtitle: String,
    ): SheetSpec {
        val headers = mutableListOf("STT", "Họ", "Tên")
        if (config.showGroup) headers.add("Tổ")
        if (config.showIsNew) headers.add("Mới")
        if (config.showCategory) headers.add("Phân loại")
        if (config.showBirthYearAndAge) {
            headers.add("Năm sinh")
            headers.add("Tuổi")
        }
        if (config.showGender) headers.add("Giới tính")

        val meetingStartCol = headers.size
        meetings.forEach { headers.add(it.displayName) }
        val totalCol = if (config.showMonthlyTotal) {
            headers.add("N. T. Xuyên")
            headers.size - 1
        } else -1

        val rows = mutableListOf<StyledRow>()
        val merges = mutableListOf<MergeRange>()

        rows.add(
            StyledRow(
                rowIndex = 1,
                heightPt = 26f,
                cells = listOf(StyledCell(0, CellValue.Text("BÁO CÁO TỔNG HỢP ĐIỂM DANH — TÂN PHÚ"), XlsxStyle.TITLE_LARGE)),
            )
        )
        merges.add(MergeRange(1, 0, 1, (headers.size - 1).coerceAtLeast(0)))

        rows.add(
            StyledRow(
                rowIndex = 2,
                heightPt = 20f,
                cells = listOf(StyledCell(0, CellValue.Text(subtitle), XlsxStyle.LABEL_BOLD)),
            )
        )
        merges.add(MergeRange(2, 0, 2, (headers.size - 1).coerceAtLeast(0)))

        rows.add(
            StyledRow(
                rowIndex = 3,
                heightPt = 28f,
                cells = headers.mapIndexed { col, title ->
                    StyledCell(col, CellValue.Text(title), XlsxStyle.EMERALD_HEADER)
                },
            )
        )

        val meetingColumnSums = IntArray(meetings.size)
        var grandTotal = 0

        members.forEachIndexed { idx, member ->
            val r = 4 + idx
            val cells = mutableListOf<StyledCell>()
            var c = 0
            cells.add(StyledCell(c++, CellValue.Number((idx + 1).toDouble()), XlsxStyle.CELL_CENTER_BORDER))
            cells.add(StyledCell(c++, CellValue.Text(member.lastName), XlsxStyle.CELL_LEFT_BORDER))
            cells.add(StyledCell(c++, CellValue.Text(member.firstName), XlsxStyle.CELL_LEFT_BORDER))
            if (config.showGroup) cells.add(StyledCell(c++, CellValue.Text(VietnameseUtils.groupLabel(member.groupNumber)), XlsxStyle.CELL_CENTER_BORDER))
            if (config.showIsNew) cells.add(StyledCell(c++, if (member.isNew) CellValue.Text("Mới") else CellValue.Blank, XlsxStyle.CELL_CENTER_BORDER))
            if (config.showCategory) cells.add(StyledCell(c++, CellValue.Text(member.category), XlsxStyle.CELL_CENTER_BORDER))
            if (config.showBirthYearAndAge) {
                cells.add(StyledCell(c++, CellValue.Number(member.birthYear.toDouble()), XlsxStyle.CELL_CENTER_BORDER))
                cells.add(StyledCell(c++, CellValue.Number(VietnameseUtils.ageFromBirthYear(member.birthYear).toDouble()), XlsxStyle.CELL_CENTER_BORDER))
            }
            if (config.showGender) cells.add(StyledCell(c++, CellValue.Text(member.gender), XlsxStyle.CELL_CENTER_BORDER))

            var memberSum = 0
            meetings.forEachIndexed { mIdx, mt ->
                val count = weeks.count { wk ->
                    attendanceIndex["${member.id}|${wk.year}|${wk.month}|${wk.weekOfMonth}"]
                        ?.isPresent(mt) == true
                }
                memberSum += count
                meetingColumnSums[mIdx] += count
                cells.add(
                    StyledCell(
                        c++,
                        if (count > 0) CellValue.Number(count.toDouble()) else CellValue.Blank,
                        XlsxStyle.CELL_CENTER_BORDER,
                    )
                )
            }
            grandTotal += memberSum

            if (totalCol >= 0) {
                val startL = colLetter(meetingStartCol)
                val endL = colLetter(meetingStartCol + meetings.size - 1)
                cells.add(
                    StyledCell(
                        totalCol,
                        CellValue.Formula("SUM($startL$r:$endL$r)", memberSum.toDouble()),
                        XlsxStyle.CELL_PURPLE_BOLD,
                    )
                )
            }
            rows.add(StyledRow(rowIndex = r, heightPt = 20f, cells = cells))
        }

        // Total row at bottom
        val totalRowIdx = 4 + members.size
        val lastDataRow = totalRowIdx - 1
        val totalCells = mutableListOf<StyledCell>()
        for (c in 0 until meetingStartCol) {
            totalCells.add(
                StyledCell(
                    c,
                    if (c == 0) CellValue.Text("TỔNG CỘNG (${members.size} thành viên)") else CellValue.Blank,
                    XlsxStyle.TOTAL_ROW_LEFT,
                )
            )
        }
        if (meetingStartCol > 1) {
            merges.add(MergeRange(totalRowIdx, 0, totalRowIdx, meetingStartCol - 1))
        }
        meetings.forEachIndexed { mIdx, _ ->
            val col = meetingStartCol + mIdx
            val letter = colLetter(col)
            val formula = if (members.isNotEmpty()) "SUM(${letter}4:${letter}$lastDataRow)" else "0"
            totalCells.add(
                StyledCell(col, CellValue.Formula(formula, meetingColumnSums[mIdx].toDouble()), XlsxStyle.TOTAL_ROW_BOLD)
            )
        }
        if (totalCol >= 0) {
            val letter = colLetter(totalCol)
            val formula = if (members.isNotEmpty()) "SUM(${letter}4:${letter}$lastDataRow)" else "0"
            totalCells.add(
                StyledCell(totalCol, CellValue.Formula(formula, grandTotal.toDouble()), XlsxStyle.TOTAL_ROW_BOLD)
            )
        }
        rows.add(StyledRow(rowIndex = totalRowIdx, heightPt = 24f, cells = totalCells))

        return SheetSpec(
            name = "Tổng hợp tháng",
            columnWidths = autoSizeColumns(headers, rows),
            rows = rows,
            merges = merges,
            freezeRows = 3,
            landscapeA4FitOnePage = false,
        )
    }

    private fun buildWeeklyDetailSheet(
        members: List<Member>,
        weeks: List<WeekInfo>,
        meetings: List<MeetingType>,
        attendanceIndex: Map<String, WeeklyAttendance>,
        config: ExcelExportConfig,
        subtitle: String,
    ): SheetSpec {
        val baseHeaders = mutableListOf("STT", "Họ", "Tên")
        if (config.showGroup) baseHeaders.add("Tổ")
        if (config.showIsNew) baseHeaders.add("Mới")
        if (config.showCategory) baseHeaders.add("Phân loại")
        if (config.showBirthYearAndAge) {
            baseHeaders.add("Năm sinh")
            baseHeaders.add("Tuổi")
        }
        if (config.showGender) baseHeaders.add("Giới tính")

        val baseCount = baseHeaders.size
        val dynamicMeetingCount = weeks.size * meetings.size
        val totalCol = if (config.showMonthlyTotal) baseCount + dynamicMeetingCount else -1
        val lastCol = if (totalCol >= 0) totalCol else (baseCount + dynamicMeetingCount - 1).coerceAtLeast(0)

        val rows = mutableListOf<StyledRow>()
        val merges = mutableListOf<MergeRange>()

        rows.add(
            StyledRow(
                rowIndex = 1,
                heightPt = 26f,
                cells = listOf(StyledCell(0, CellValue.Text("CHI TIẾT ĐIỂM DANH TỪNG TUẦN — TÂN PHÚ"), XlsxStyle.TITLE_LARGE)),
            )
        )
        merges.add(MergeRange(1, 0, 1, lastCol))

        rows.add(
            StyledRow(
                rowIndex = 2,
                heightPt = 20f,
                cells = listOf(StyledCell(0, CellValue.Text(subtitle), XlsxStyle.LABEL_BOLD)),
            )
        )
        merges.add(MergeRange(2, 0, 2, lastCol))

        // Row 3: Week group headers, Row 4: Meeting names
        val row3 = mutableListOf<StyledCell>()
        val row4 = mutableListOf<StyledCell>()
        baseHeaders.forEachIndexed { col, title ->
            row3.add(StyledCell(col, CellValue.Text(title), XlsxStyle.EMERALD_HEADER))
            row4.add(StyledCell(col, CellValue.Blank, XlsxStyle.EMERALD_HEADER))
            merges.add(MergeRange(3, col, 4, col))
        }

        weeks.forEachIndexed { wIdx, wk ->
            val startCol = baseCount + wIdx * meetings.size
            val endCol = startCol + meetings.size - 1
            row3.add(
                StyledCell(
                    startCol,
                    CellValue.Text("Tuần ${wk.weekOfMonth} (${WeekCalendarUtils.getExcelWeekRangeLabel(wk)})"),
                    XlsxStyle.EMERALD_HEADER,
                )
            )
            for (c in startCol + 1..endCol) {
                row3.add(StyledCell(c, CellValue.Blank, XlsxStyle.EMERALD_HEADER))
            }
            if (endCol > startCol) merges.add(MergeRange(3, startCol, 3, endCol))

            meetings.forEachIndexed { mIdx, mt ->
                row4.add(StyledCell(startCol + mIdx, CellValue.Text(mt.shortName), XlsxStyle.HEADER_BORDER))
            }
        }
        if (totalCol >= 0) {
            row3.add(StyledCell(totalCol, CellValue.Text("Tổng cộng"), XlsxStyle.EMERALD_HEADER))
            row4.add(StyledCell(totalCol, CellValue.Blank, XlsxStyle.EMERALD_HEADER))
            merges.add(MergeRange(3, totalCol, 4, totalCol))
        }

        rows.add(StyledRow(rowIndex = 3, heightPt = 24f, cells = row3))
        rows.add(StyledRow(rowIndex = 4, heightPt = 24f, cells = row4))

        val colSums = IntArray(dynamicMeetingCount)
        var grandSum = 0

        members.forEachIndexed { idx, member ->
            val r = 5 + idx
            val cells = mutableListOf<StyledCell>()
            var c = 0
            cells.add(StyledCell(c++, CellValue.Number((idx + 1).toDouble()), XlsxStyle.CELL_CENTER_BORDER))
            cells.add(StyledCell(c++, CellValue.Text(member.lastName), XlsxStyle.CELL_LEFT_BORDER))
            cells.add(StyledCell(c++, CellValue.Text(member.firstName), XlsxStyle.CELL_LEFT_BORDER))
            if (config.showGroup) cells.add(StyledCell(c++, CellValue.Text(VietnameseUtils.groupLabel(member.groupNumber)), XlsxStyle.CELL_CENTER_BORDER))
            if (config.showIsNew) cells.add(StyledCell(c++, if (member.isNew) CellValue.Text("Mới") else CellValue.Blank, XlsxStyle.CELL_CENTER_BORDER))
            if (config.showCategory) cells.add(StyledCell(c++, CellValue.Text(member.category), XlsxStyle.CELL_CENTER_BORDER))
            if (config.showBirthYearAndAge) {
                cells.add(StyledCell(c++, CellValue.Number(member.birthYear.toDouble()), XlsxStyle.CELL_CENTER_BORDER))
                cells.add(StyledCell(c++, CellValue.Number(VietnameseUtils.ageFromBirthYear(member.birthYear).toDouble()), XlsxStyle.CELL_CENTER_BORDER))
            }
            if (config.showGender) cells.add(StyledCell(c++, CellValue.Text(member.gender), XlsxStyle.CELL_CENTER_BORDER))

            var rowSum = 0
            var dIdx = 0
            weeks.forEach { wk ->
                val rec = attendanceIndex["${member.id}|${wk.year}|${wk.month}|${wk.weekOfMonth}"]
                meetings.forEach { mt ->
                    val present = rec?.isPresent(mt) == true
                    if (present) {
                        rowSum++
                        colSums[dIdx]++
                    }
                    // Present = 1, Absent = blank (exact user preference!)
                    cells.add(
                        StyledCell(
                            c++,
                            if (present) CellValue.Number(1.0) else CellValue.Blank,
                            XlsxStyle.CELL_CENTER_BORDER,
                        )
                    )
                    dIdx++
                }
            }
            grandSum += rowSum
            if (totalCol >= 0) {
                val startL = colLetter(baseCount)
                val endL = colLetter((baseCount + dynamicMeetingCount - 1).coerceAtLeast(baseCount))
                val formula = if (dynamicMeetingCount > 0) "SUM($startL$r:$endL$r)" else "0"
                cells.add(StyledCell(totalCol, CellValue.Formula(formula, rowSum.toDouble()), XlsxStyle.CELL_PURPLE_BOLD))
            }
            rows.add(StyledRow(rowIndex = r, heightPt = 20f, cells = cells))
        }

        // Bottom Total Row
        val totalRowIdx = 5 + members.size
        val lastDataRow = totalRowIdx - 1
        val totalCells = mutableListOf<StyledCell>()
        for (c in 0 until baseCount) {
            totalCells.add(
                StyledCell(
                    c,
                    if (c == 0) CellValue.Text("TỔNG CỘNG") else CellValue.Blank,
                    XlsxStyle.TOTAL_ROW_LEFT,
                )
            )
        }
        if (baseCount > 1) merges.add(MergeRange(totalRowIdx, 0, totalRowIdx, baseCount - 1))
        for (d in 0 until dynamicMeetingCount) {
            val col = baseCount + d
            val letter = colLetter(col)
            val formula = if (members.isNotEmpty()) "SUM(${letter}5:${letter}$lastDataRow)" else "0"
            totalCells.add(StyledCell(col, CellValue.Formula(formula, colSums[d].toDouble()), XlsxStyle.TOTAL_ROW_BOLD))
        }
        if (totalCol >= 0) {
            val letter = colLetter(totalCol)
            val formula = if (members.isNotEmpty()) "SUM(${letter}5:${letter}$lastDataRow)" else "0"
            totalCells.add(StyledCell(totalCol, CellValue.Formula(formula, grandSum.toDouble()), XlsxStyle.TOTAL_ROW_BOLD))
        }
        rows.add(StyledRow(rowIndex = totalRowIdx, heightPt = 24f, cells = totalCells))

        val colWidths = MutableList(lastCol + 1) { 9.5 }
        colWidths[0] = 6.0
        colWidths[1] = 20.0
        colWidths[2] = 11.0
        if (config.showGroup) {
            val idx = baseHeaders.indexOf("Tổ")
            if (idx >= 0) colWidths[idx] = 8.0
        }
        if (config.showCategory) {
            val idx = baseHeaders.indexOf("Phân loại")
            if (idx >= 0) colWidths[idx] = 10.5
        }
        if (totalCol >= 0 && totalCol < colWidths.size) colWidths[totalCol] = 11.0

        return SheetSpec(
            name = "Chi tiết từng tuần",
            columnWidths = colWidths,
            rows = rows,
            merges = merges,
            freezeRows = 4,
            landscapeA4FitOnePage = false,
        )
    }

    /**
     * Members who have ZERO (0) check-ins across the selected weeks & meetings.
     */
    private fun buildAbsentListSheet(
        members: List<Member>,
        weeks: List<WeekInfo>,
        meetings: List<MeetingType>,
        attendanceIndex: Map<String, WeeklyAttendance>,
        config: ExcelExportConfig,
        subtitle: String,
    ): SheetSpec {
        val absentMembers = members.filter { member ->
            val sum = weeks.sumOf { wk ->
                val rec = attendanceIndex["${member.id}|${wk.year}|${wk.month}|${wk.weekOfMonth}"]
                meetings.count { mt -> rec?.isPresent(mt) == true }
            }
            sum == 0
        }

        val headers = mutableListOf("STT", "Họ", "Tên")
        if (config.showGroup) headers.add("Tổ")
        if (config.showIsNew) headers.add("Mới")
        if (config.showCategory) headers.add("Phân loại")
        if (config.showBirthYearAndAge) {
            headers.add("Năm sinh")
            headers.add("Tuổi")
        }
        if (config.showGender) headers.add("Giới tính")
        headers.add("Số buổi")
        headers.add("Ghi chú")

        val rows = mutableListOf<StyledRow>()
        val merges = mutableListOf<MergeRange>()
        rows.add(
            StyledRow(
                rowIndex = 1,
                heightPt = 26f,
                cells = listOf(StyledCell(0, CellValue.Text("DANH SÁCH THÀNH VIÊN VẮNG MẶT (0 BUỔI)"), XlsxStyle.TITLE_LARGE)),
            )
        )
        merges.add(MergeRange(1, 0, 1, headers.size - 1))
        rows.add(
            StyledRow(
                rowIndex = 2,
                heightPt = 20f,
                cells = listOf(StyledCell(0, CellValue.Text("$subtitle • ${absentMembers.size} thành viên cần quan tâm"), XlsxStyle.LABEL_RED_BOLD)),
            )
        )
        merges.add(MergeRange(2, 0, 2, headers.size - 1))

        rows.add(
            StyledRow(
                rowIndex = 3,
                heightPt = 28f,
                cells = headers.mapIndexed { col, title ->
                    StyledCell(col, CellValue.Text(title), XlsxStyle.EMERALD_HEADER)
                },
            )
        )

        absentMembers.forEachIndexed { idx, member ->
            val r = 4 + idx
            val cells = mutableListOf<StyledCell>()
            var c = 0
            cells.add(StyledCell(c++, CellValue.Number((idx + 1).toDouble()), XlsxStyle.CELL_CENTER_BORDER))
            cells.add(StyledCell(c++, CellValue.Text(member.lastName), XlsxStyle.CELL_LEFT_BORDER))
            cells.add(StyledCell(c++, CellValue.Text(member.firstName), XlsxStyle.CELL_LEFT_BORDER))
            if (config.showGroup) cells.add(StyledCell(c++, CellValue.Text(VietnameseUtils.groupLabel(member.groupNumber)), XlsxStyle.CELL_CENTER_BORDER))
            if (config.showIsNew) cells.add(StyledCell(c++, if (member.isNew) CellValue.Text("Mới") else CellValue.Blank, XlsxStyle.CELL_CENTER_BORDER))
            if (config.showCategory) cells.add(StyledCell(c++, CellValue.Text(member.category), XlsxStyle.CELL_CENTER_BORDER))
            if (config.showBirthYearAndAge) {
                cells.add(StyledCell(c++, CellValue.Number(member.birthYear.toDouble()), XlsxStyle.CELL_CENTER_BORDER))
                cells.add(StyledCell(c++, CellValue.Number(VietnameseUtils.ageFromBirthYear(member.birthYear).toDouble()), XlsxStyle.CELL_CENTER_BORDER))
            }
            if (config.showGender) cells.add(StyledCell(c++, CellValue.Text(member.gender), XlsxStyle.CELL_CENTER_BORDER))
            cells.add(StyledCell(c++, CellValue.Number(0.0), XlsxStyle.CELL_PURPLE_RED_BOLD))
            cells.add(StyledCell(c, CellValue.Text(member.note), XlsxStyle.CELL_LEFT_BORDER))
            rows.add(StyledRow(rowIndex = r, heightPt = 20f, cells = cells))
        }

        if (absentMembers.isEmpty()) {
            rows.add(
                StyledRow(
                    rowIndex = 4,
                    heightPt = 24f,
                    cells = listOf(
                        StyledCell(0, CellValue.Text("Tuyệt vời! Không có thành viên nào vắng mặt cả kỳ."), XlsxStyle.CELL_CENTER_BORDER)
                    ),
                )
            )
            merges.add(MergeRange(4, 0, 4, headers.size - 1))
        }

        return SheetSpec(
            name = "Danh sách vắng mặt",
            columnWidths = autoSizeColumns(headers, rows),
            rows = rows,
            merges = merges,
            freezeRows = 3,
            landscapeA4FitOnePage = true,
        )
    }

    /**
     * Compact per-person "Thực hiện" care sheet with 1-based STT.
     */
    private fun buildExecutionSheet(
        careItems: List<CareCardItem>,
        weekLabel: String,
        subtitle: String,
    ): SheetSpec {
        val headers = listOf(
            "STT",
            "Họ và tên",
            "Tổ",
            "Phân loại",
            "Lý do",
            "Phương cách",
            "Phụ trách",
            "Trạng thái",
        )
        val total = careItems.size
        val done = careItems.count { it.isDone }
        val pending = (total - done).coerceAtLeast(0)

        val rows = mutableListOf<StyledRow>()
        val merges = mutableListOf<MergeRange>()

        rows.add(
            StyledRow(
                rowIndex = 1,
                heightPt = 25f,
                cells = listOf(
                    StyledCell(0, CellValue.Text("THỰC HIỆN CHĂM SÓC (TÓM GỌN)"), XlsxStyle.TITLE_LARGE)
                ),
            )
        )
        merges.add(MergeRange(1, 0, 1, headers.size - 1))

        val subLine = buildString {
            if (weekLabel.isNotBlank()) {
                append(weekLabel)
                append(" • ")
            }
            append(subtitle)
            append(" • Đã xong $done/$total người")
        }
        rows.add(
            StyledRow(
                rowIndex = 2,
                heightPt = 19f,
                cells = listOf(
                    StyledCell(0, CellValue.Text(subLine), XlsxStyle.LABEL_BOLD)
                ),
            )
        )
        merges.add(MergeRange(2, 0, 2, headers.size - 1))

        rows.add(
            StyledRow(
                rowIndex = 3,
                heightPt = 25f,
                cells = headers.mapIndexed { col, title ->
                    StyledCell(col, CellValue.Text(title), XlsxStyle.EMERALD_HEADER)
                },
            )
        )

        careItems.forEachIndexed { idx, item ->
            val r = 4 + idx
            val statusText = when {
                item.isDone && item.completedAt.isNotBlank() -> "Đã xong (${item.completedAt})"
                item.isDone -> "Đã xong"
                item.hasReturned -> "Đã đi nhóm lại"
                else -> "Chưa xong"
            }
            val statusStyle = if (item.isDone || item.hasReturned) {
                XlsxStyle.CELL_CENTER_BORDER
            } else {
                XlsxStyle.CELL_PURPLE_RED_BOLD
            }
            rows.add(
                StyledRow(
                    rowIndex = r,
                    heightPt = 19f,
                    cells = listOf(
                        StyledCell(0, CellValue.Number((idx + 1).toDouble()), XlsxStyle.CELL_CENTER_BORDER),
                        StyledCell(1, CellValue.Text(item.member.fullName), XlsxStyle.CELL_LEFT_BORDER),
                        StyledCell(2, CellValue.Text(VietnameseUtils.groupLabel(item.member.groupNumber)), XlsxStyle.CELL_CENTER_BORDER),
                        StyledCell(3, CellValue.Text(item.member.category), XlsxStyle.CELL_CENTER_BORDER),
                        StyledCell(4, CellValue.Text(item.reason), XlsxStyle.CELL_LEFT_BORDER),
                        StyledCell(5, CellValue.Text(item.method.ifBlank { "—" }), XlsxStyle.CELL_LEFT_BORDER),
                        StyledCell(6, CellValue.Text(item.assignee.ifBlank { "—" }), XlsxStyle.CELL_CENTER_BORDER),
                        StyledCell(7, CellValue.Text(statusText), statusStyle),
                    ),
                )
            )
        }

        if (careItems.isEmpty()) {
            rows.add(
                StyledRow(
                    rowIndex = 4,
                    heightPt = 22f,
                    cells = listOf(
                        StyledCell(0, CellValue.Text("Không có thành viên cần chăm sóc trong phạm vi này."), XlsxStyle.CELL_CENTER_BORDER)
                    ),
                )
            )
            merges.add(MergeRange(4, 0, 4, headers.size - 1))
        } else {
            val summaryRowIdx = 4 + careItems.size
            rows.add(
                StyledRow(
                    rowIndex = summaryRowIdx,
                    heightPt = 21f,
                    cells = listOf(
                        StyledCell(
                            0,
                            CellValue.Text("Tổng cộng: $total người • Đã thực hiện: $done • Chưa thực hiện: $pending"),
                            XlsxStyle.LABEL_RED_BOLD,
                        )
                    ),
                )
            )
            merges.add(MergeRange(summaryRowIdx, 0, summaryRowIdx, headers.size - 1))
        }

        val widths = autoSizeColumns(headers, rows).toMutableList()
        if (widths.size >= 8) {
            widths[0] = 6.0  // STT
            widths[1] = widths[1].coerceAtLeast(22.0) // Họ và tên
            widths[2] = 7.5  // Tổ
            widths[3] = 10.0 // Phân loại
            widths[4] = widths[4].coerceAtLeast(18.0) // Lý do
            widths[5] = widths[5].coerceAtLeast(20.0) // Phương cách
            widths[6] = widths[6].coerceAtLeast(14.0) // Phụ trách
            widths[7] = widths[7].coerceAtLeast(15.0) // Trạng thái
        }

        return SheetSpec(
            name = "Thực hiện",
            columnWidths = widths,
            rows = rows,
            merges = merges,
            freezeRows = 3,
            landscapeA4FitOnePage = true,
        )
    }

    private fun autoSizeColumns(headers: List<String>, rows: List<StyledRow>): List<Double> {
        val widths = headers.map { (it.length * 1.25 + 4.0).coerceIn(7.0, 26.0) }.toMutableList()
        rows.drop(2).forEach { row ->
            row.cells.forEach { cell ->
                if (cell.colIndex in widths.indices) {
                    val len = when (val v = cell.value) {
                        is CellValue.Text -> v.value.length
                        is CellValue.Number -> v.value.toLong().toString().length + 2
                        is CellValue.Formula -> 6
                        is CellValue.Blank -> 0
                    }
                    val est = (len * 1.18 + 3.5).coerceAtMost(30.0)
                    if (est > widths[cell.colIndex]) widths[cell.colIndex] = est
                }
            }
        }
        return widths
    }

    private fun buildScopeSubtitle(
        config: ExcelExportConfig,
        year: Int,
        month: Int,
        rangeStartMillis: Long,
        rangeEndMillis: Long,
    ): String {
        val timeText = when (config.timeScope) {
            ExportTimeScope.MONTH_YEAR -> "Tháng $month/$year"
            ExportTimeScope.DATE_RANGE ->
                "Từ ${WeekCalendarUtils.formatMillisAsVnDate(rangeStartMillis)} đến ${WeekCalendarUtils.formatMillisAsVnDate(rangeEndMillis)}"
        }
        val groupText = when (config.memberScope) {
            ExportMemberScope.ALL -> "Tất cả thành viên"
            ExportMemberScope.GROUP -> VietnameseUtils.groupLabel(config.selectedGroupFilter)
            ExportMemberScope.CATEGORY -> "Phân loại: ${config.selectedCategoryFilter}"
            ExportMemberScope.NEW_ONLY -> "Chỉ thành viên mới"
        }
        return "$timeText • $groupText"
    }
}
