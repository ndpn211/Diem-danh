package com.example.ui.viewmodel

import com.example.data.local.CareAction
import com.example.data.local.MeetingType
import com.example.data.local.Member
import com.example.data.local.WeeklyAttendance
import com.example.data.prefs.AttendanceTargets
import com.example.data.prefs.TargetComparisonRow
import com.example.ui.execution.CareCardItem
import com.example.ui.statistics.QuarterlyReportRow
import com.example.ui.statistics.QuarterlyReportTableData
import com.example.ui.statistics.StatsPeriodFilter
import com.example.util.VietnameseUtils
import com.example.util.WeekCalendarUtils
import com.example.util.WeekInfo
import kotlin.math.roundToInt

internal data class CareBuildResult(
    val items: List<CareCardItem>,
    val evaluatedWeekNum: Int?,
    val heldMeetingCount: Int,
)

internal object StatisticsCalculator {

    fun computeStatistics(
        members: List<Member>,
        monthRecords: List<WeeklyAttendance>,
        yearRecords: List<WeeklyAttendance>,
        weeksInMonth: List<WeekInfo>,
        selectedWeek: WeekInfo,
        monthlyTotals: Map<Int, Int>,
        weekMap: Map<Int, WeeklyAttendance>,
        year: Int,
        month: Int,
        targets: AttendanceTargets,
        yearlyTargets: AttendanceTargets,
    ): MonthlyStatistics {
        val totalMembers = members.size
        val activeMembers = members.count { (monthlyTotals[it.id] ?: 0) > 0 }
        val newMembers = members.count { it.isNew }
        val totalCheckIns = monthRecords.sumOf { it.countPresent() }
        val avgPerMember = if (totalMembers > 0) totalCheckIns.toFloat() / totalMembers else 0f

        val recordedWeeks = monthRecords
            .filter { it.countPresent() > 0 }
            .map { it.weekOfMonth }
            .distinct()
        val recordedWeekCount = recordedWeeks.size.coerceAtLeast(1)

        val meetingStats = MeetingType.entries.map { meeting ->
            val checkIns = monthRecords.count { it.isPresent(meeting) }
            val unique = monthRecords.filter { it.isPresent(meeting) }.map { it.memberId }.distinct().size
            val maxPossible = (totalMembers * recordedWeekCount).coerceAtLeast(1)
            MeetingStat(
                meeting = meeting,
                totalCheckIns = checkIns,
                uniqueMembers = unique,
                maxPossible = maxPossible,
                ratio = (checkIns.toFloat() / maxPossible).coerceIn(0f, 1f),
            )
        }

        val groupStats = members.groupBy { it.groupNumber }
            .toSortedMap()
            .map { (groupNum, groupMembers) ->
                val groupIds = groupMembers.map { it.id }.toSet()
                val checkIns = monthRecords.filter { it.memberId in groupIds }.sumOf { it.countPresent() }
                GroupStat(
                    groupNumber = groupNum,
                    memberCount = groupMembers.size,
                    totalCheckIns = checkIns,
                    averagePerMember = if (groupMembers.isNotEmpty()) {
                        checkIns.toFloat() / groupMembers.size
                    } else 0f,
                )
            }

        val membersByDetailedCat = members.groupBy { VietnameseUtils.normalizeCategoryCode(it.category) }
        val sortedDetailedCats = VietnameseUtils.sortDetailedCategoryCodes(membersByDetailedCat.keys)
        val categoryStats = sortedDetailedCats.map { catKey ->
            val catMembers = membersByDetailedCat[catKey].orEmpty()
            val ids = catMembers.map { it.id }.toSet()
            val checkIns = monthRecords.filter { it.memberId in ids }.sumOf { it.countPresent() }
            CategoryStat(
                categoryGroup = catKey,
                memberCount = catMembers.size,
                totalCheckIns = checkIns,
                averagePerMember = if (catMembers.isNotEmpty()) {
                    checkIns.toFloat() / catMembers.size
                } else 0f,
            )
        }

        val weeklyTrends = weeksInMonth.map { week ->
            val recs = monthRecords.filter { it.weekOfMonth == week.weekOfMonth }
            WeeklyTrendPoint(
                week = week,
                totalCheckIns = recs.sumOf { it.countPresent() },
                uniqueAttendees = recs.count { it.countPresent() > 0 },
            )
        }

        val weeklyMeetingBreakdowns = weeksInMonth.map { week ->
            val recs = monthRecords.filter { it.weekOfMonth == week.weekOfMonth }
            val counts = MeetingType.entries.associateWith { mt ->
                recs.count { it.isPresent(mt) }
            }
            WeeklyMeetingBreakdown(
                week = week,
                countsByMeeting = counts,
                hasAnyData = recs.any { it.countPresent() > 0 },
            )
        }

        val recordedBreakdowns = weeklyMeetingBreakdowns.filter { it.hasAnyData }
        val twoWeekComparison: TwoWeekComparisonSummary? = if (recordedBreakdowns.isNotEmpty()) {
            val activeIdx = recordedBreakdowns.indexOfFirst {
                it.week.weekOfMonth == selectedWeek.weekOfMonth
            }.let { idx -> if (idx >= 0) idx else recordedBreakdowns.lastIndex }

            val curB = recordedBreakdowns[activeIdx]
            val p1B = recordedBreakdowns.getOrNull(activeIdx - 1)
            val p2B = recordedBreakdowns.getOrNull(activeIdx - 2)

            val trendByWeek = weeklyTrends.associateBy { it.week.weekOfMonth }
            val curTrend = trendByWeek[curB.week.weekOfMonth]
            val p1Trend = p1B?.let { trendByWeek[it.week.weekOfMonth] }
            val p2Trend = p2B?.let { trendByWeek[it.week.weekOfMonth] }

            TwoWeekComparisonSummary(
                currentWeek = curB.week,
                prev1Week = p1B?.week,
                prev2Week = p2B?.week,
                currentUnique = curTrend?.uniqueAttendees ?: 0,
                prev1Unique = p1Trend?.uniqueAttendees,
                prev2Unique = p2Trend?.uniqueAttendees,
                currentTotalCheckIns = curTrend?.totalCheckIns ?: 0,
                prev1TotalCheckIns = p1Trend?.totalCheckIns,
                prev2TotalCheckIns = p2Trend?.totalCheckIns,
                meetingDeltas = MeetingType.statsFormOrder.map { mt ->
                    MeetingTwoWeekDelta(
                        meeting = mt,
                        currentCount = curB.countsByMeeting[mt] ?: 0,
                        prev1Count = p1B?.countsByMeeting?.get(mt),
                        prev2Count = p2B?.countsByMeeting?.get(mt),
                    )
                },
            )
        } else null

        val memberRows = members.map { member ->
            MemberMonthlyRow(
                member = member,
                monthlyTotal = monthlyTotals[member.id] ?: 0,
                weeklyCount = weekMap[member.id]?.countPresent() ?: 0,
            )
        }

        val topMembers = memberRows
            .filter { it.monthlyTotal > 0 }
            .sortedWith(compareByDescending<MemberMonthlyRow> { it.monthlyTotal }.thenBy { it.member.firstName })
            .take(6)

        val needsFollowUp = memberRows
            .filter { it.monthlyTotal <= 2 }
            .sortedWith(compareBy<MemberMonthlyRow> { it.monthlyTotal }.thenBy { it.member.groupNumber })
            .take(6)

        val baptizedInMonthCount = members.count {
            WeekCalendarUtils.matchesBaptismMonth(it.baptismDate, year, month)
        }
        val targetComparisons = buildList {
            add(
                TargetComparisonRow(
                    key = "total_members",
                    label = "Tổng danh sách hiện tại",
                    unitLabel = "Tháng",
                    actual = totalMembers,
                    target = targets.totalMembers,
                )
            )
            MeetingType.statsFormOrder.forEach { meeting ->
                val avgWeekly = if (recordedWeeks.isNotEmpty()) {
                    recordedWeeks.map { wkNum ->
                        monthRecords.count { it.weekOfMonth == wkNum && it.isPresent(meeting) }
                    }.average().roundToInt()
                } else 0
                add(
                    TargetComparisonRow(
                        key = meeting.sheetKey,
                        label = meeting.statsFormLabel,
                        unitLabel = "TB/tuần",
                        actual = avgWeekly,
                        target = targets.forMeeting(meeting),
                    )
                )
            }
            add(
                TargetComparisonRow(
                    key = "regular_members",
                    label = "Nhóm thường xuyên",
                    unitLabel = "Tháng",
                    actual = activeMembers,
                    target = targets.regularMembers,
                )
            )
            add(
                TargetComparisonRow(
                    key = "baptisms",
                    label = "Số báp-tem",
                    unitLabel = "Tháng",
                    actual = baptizedInMonthCount,
                    target = targets.baptisms,
                )
            )
        }

        val yearRecordedWeekKeys = yearRecords
            .filter { it.countPresent() > 0 }
            .map { "${it.month}_${it.weekOfMonth}" }
            .distinct()
        val yearActiveMemberCount = yearRecords
            .filter { it.countPresent() > 0 }
            .map { it.memberId }
            .distinct()
            .size
        val baptizedInYearCount = members.count { member ->
            (1..12).any { m -> WeekCalendarUtils.matchesBaptismMonth(member.baptismDate, year, m) }
        }
        val yearlyTargetComparisons = buildList {
            add(
                TargetComparisonRow(
                    key = "year_total_members",
                    label = "Tổng danh sách cuối năm",
                    unitLabel = "Năm $year",
                    actual = totalMembers,
                    target = yearlyTargets.totalMembers,
                )
            )
            MeetingType.statsFormOrder.forEach { meeting ->
                val avgWeeklyYear = if (yearRecordedWeekKeys.isNotEmpty()) {
                    yearRecordedWeekKeys.map { wkKey ->
                        yearRecords.count { "${it.month}_${it.weekOfMonth}" == wkKey && it.isPresent(meeting) }
                    }.average().roundToInt()
                } else 0
                add(
                    TargetComparisonRow(
                        key = "year_${meeting.sheetKey}",
                        label = meeting.statsFormLabel,
                        unitLabel = "TB/tuần năm",
                        actual = avgWeeklyYear,
                        target = yearlyTargets.forMeeting(meeting),
                    )
                )
            }
            add(
                TargetComparisonRow(
                    key = "year_regular_members",
                    label = "Nhóm thường xuyên",
                    unitLabel = "Năm $year",
                    actual = yearActiveMemberCount,
                    target = yearlyTargets.regularMembers,
                )
            )
            add(
                TargetComparisonRow(
                    key = "year_baptisms",
                    label = "Tổng số báp-tem",
                    unitLabel = "Năm $year",
                    actual = baptizedInYearCount,
                    target = yearlyTargets.baptisms,
                )
            )
        }

        return MonthlyStatistics(
            totalMembers = totalMembers,
            activeMembers = activeMembers,
            newMembers = newMembers,
            totalCheckIns = totalCheckIns,
            avgPerMember = avgPerMember,
            meetingStats = meetingStats,
            groupStats = groupStats,
            categoryStats = categoryStats,
            weeklyTrends = weeklyTrends,
            weeklyMeetingBreakdowns = weeklyMeetingBreakdowns,
            topMembers = topMembers,
            needsFollowUpMembers = needsFollowUp,
            targetComparisons = targetComparisons,
            yearlyTargetComparisons = yearlyTargetComparisons,
            twoWeekComparison = twoWeekComparison,
        )
    }

    fun computeQuarterlyReport(
        members: List<Member>,
        yearRecords: List<WeeklyAttendance>,
        year: Int,
        period: StatsPeriodFilter,
        categoryFilterCode: String?,
        currentYearTargets: AttendanceTargets,
        nextYearTargets: AttendanceTargets?,
    ): QuarterlyReportTableData {
        val totalMembers = members.size
        val recordsByMonth = yearRecords.groupBy { it.month }

        fun monthRecordedWeeks(month: Int): List<Int> =
            recordsByMonth[month].orEmpty()
                .filter { it.countPresent() > 0 }
                .map { it.weekOfMonth }
                .distinct()

        fun meetingMonthAvg(meeting: MeetingType, month: Int): Int? {
            val mRecs = recordsByMonth[month].orEmpty()
            val weeks = monthRecordedWeeks(month)
            if (weeks.isEmpty()) return null
            return weeks.map { wk ->
                mRecs.count { it.weekOfMonth == wk && it.isPresent(meeting) }
            }.average().roundToInt()
        }

        fun regularMonthCount(month: Int): Int? {
            val mRecs = recordsByMonth[month].orEmpty()
            if (monthRecordedWeeks(month).isEmpty()) return null
            return mRecs.filter { it.countPresent() > 0 }.map { it.memberId }.distinct().size
        }

        fun baptismMonthCount(month: Int): Int? {
            val count = members.count { WeekCalendarUtils.matchesBaptismMonth(it.baptismDate, year, month) }
            return if (count > 0 || monthRecordedWeeks(month).isNotEmpty()) count else null
        }

        val isFullYear = period == StatsPeriodFilter.FULL_YEAR
        val columnHeaders = if (isFullYear) {
            listOf("Quý I", "Quý II", "Quý III", "Quý IV")
        } else {
            period.months.map { "Th $it" }
        }
        val quarterMonthGroups = listOf(1..3, 4..6, 7..9, 10..12)

        fun buildRow(
            key: String,
            label: String,
            targetCurrent: Int,
            targetNext: Int?,
            isSummaryRow: Boolean = false,
            sumMode: Boolean = false,
            monthValueProvider: (Int) -> Int?,
        ): QuarterlyReportRow {
            val colValues: List<Int?> = if (isFullYear) {
                quarterMonthGroups.map { qMonths ->
                    val vals = qMonths.mapNotNull(monthValueProvider)
                    when {
                        vals.isEmpty() -> null
                        sumMode -> vals.sum()
                        else -> vals.average().roundToInt()
                    }
                }
            } else {
                period.months.map(monthValueProvider)
            }

            val rawVals = period.months.mapNotNull(monthValueProvider)
            val periodAvg = when {
                rawVals.isEmpty() -> 0
                sumMode -> rawVals.sum()
                else -> rawVals.average().roundToInt()
            }
            val pct = if (targetCurrent > 0) {
                ((periodAvg.toFloat() / targetCurrent) * 100f).roundToInt()
            } else 0
            val remaining = periodAvg - targetCurrent

            return QuarterlyReportRow(
                key = key,
                label = label,
                targetCurrentYear = targetCurrent,
                periodValues = colValues,
                targetNextYear = targetNext,
                periodAverage = periodAvg,
                percentAchieved = pct,
                remaining = remaining,
                isSummaryRow = isSummaryRow,
            )
        }

        val rows = buildList {
            // 1. Tổng danh sách
            add(
                buildRow(
                    key = "total_members",
                    label = "Tổng danh sách",
                    targetCurrent = currentYearTargets.totalMembers,
                    targetNext = nextYearTargets?.totalMembers,
                    isSummaryRow = true,
                ) { month ->
                    if (monthRecordedWeeks(month).isNotEmpty()) totalMembers else null
                }.let { row ->
                    // Even if no attendance recorded in selected quarter yet, total headcount is still current list size
                    if (row.periodAverage == 0 && totalMembers > 0) {
                        val pct = if (currentYearTargets.totalMembers > 0) {
                            ((totalMembers.toFloat() / currentYearTargets.totalMembers) * 100f).roundToInt()
                        } else 0
                        row.copy(
                            periodAverage = totalMembers,
                            percentAchieved = pct,
                            remaining = totalMembers - currentYearTargets.totalMembers,
                        )
                    } else row
                }
            )

            // 2..8. The 7 meetings in exact official order
            MeetingType.statsFormOrder.forEach { meeting ->
                add(
                    buildRow(
                        key = meeting.sheetKey,
                        label = meeting.statsFormLabel,
                        targetCurrent = currentYearTargets.forMeeting(meeting),
                        targetNext = nextYearTargets?.forMeeting(meeting),
                    ) { month -> meetingMonthAvg(meeting, month) }
                )
            }

            // 9. Thường xuyên
            add(
                buildRow(
                    key = "regular_members",
                    label = "Thường xuyên",
                    targetCurrent = currentYearTargets.regularMembers,
                    targetNext = nextYearTargets?.regularMembers,
                    isSummaryRow = true,
                ) { month -> regularMonthCount(month) }
            )

            // 10. Báp-têm (cumulative count across quarter / year)
            add(
                buildRow(
                    key = "baptisms",
                    label = "Báp-têm",
                    targetCurrent = currentYearTargets.baptisms,
                    targetNext = nextYearTargets?.baptisms,
                    sumMode = true,
                ) { month -> baptismMonthCount(month) }
            )
        }

        return QuarterlyReportTableData(
            year = year,
            nextYear = year + 1,
            period = period,
            categoryFilterLabel = categoryFilterCode?.let { VietnameseUtils.categoryDisplayLabel(it) },
            totalMembersCount = totalMembers,
            periodColumnHeaders = columnHeaders,
            hasNextYearTarget = nextYearTargets != null,
            avgColumnHeader = if (isFullYear) "TB năm" else "TB quý",
            rows = rows,
        )
    }

    fun buildWeekCareItems(
        members: List<Member>,
        monthRecords: List<WeeklyAttendance>,
        week: WeekInfo,
        savedCareActions: List<CareAction>,
    ): CareBuildResult {
        val weekIso = week.startIsoDate.ifBlank {
            WeekCalendarUtils.mondayIsoDateFor(week.year, week.month, week.weekOfMonth)
        }
        val savedMap = savedCareActions.associateBy { it.memberId }

        val recordedWeeks = monthRecords
            .filter { it.countPresent() > 0 }
            .map { it.weekOfMonth }
            .distinct()
            .sorted()

        val selectedWeekRecords = monthRecords.filter { it.weekOfMonth == week.weekOfMonth }
        val evalWeekNum = when {
            selectedWeekRecords.any { it.countPresent() > 0 } -> week.weekOfMonth
            recordedWeeks.isNotEmpty() -> recordedWeeks.last()
            else -> null
        }

        val evalWeekRecords = if (evalWeekNum != null) {
            monthRecords.filter { it.weekOfMonth == evalWeekNum }
        } else emptyList()

        val heldMeetings = if (evalWeekRecords.isNotEmpty()) {
            MeetingType.entries.filter { mt -> evalWeekRecords.any { it.isPresent(mt) } }
        } else emptyList()

        val evalByMember = evalWeekRecords.associateBy { it.memberId }

        val items = mutableListOf<CareCardItem>()
        members.forEach { member ->
            val saved = savedMap[member.id]
            val rec = evalByMember[member.id]

            if (heldMeetings.isNotEmpty() && evalWeekNum != null) {
                val presentCount = heldMeetings.count { mt -> rec?.isPresent(mt) == true }
                val missedCount = heldMeetings.size - presentCount

                if (missedCount >= 1) {
                    val autoReason = if (presentCount == 0) {
                        "Vắng cả ${heldMeetings.size} buổi (Tuần $evalWeekNum)"
                    } else {
                        "Vắng $missedCount/${heldMeetings.size} buổi (Tuần $evalWeekNum)"
                    }
                    val autoPriority = when {
                        presentCount == 0 && member.isNew -> 1
                        presentCount == 0 -> 2
                        else -> 3
                    }
                    val reason = saved?.reason?.ifBlank { autoReason } ?: autoReason
                    val priority = when {
                        saved?.isManual == true -> 0
                        saved != null && (saved.method.isNotBlank() || saved.assignee.isNotBlank()) -> 0
                        else -> autoPriority
                    }
                    items.add(
                        CareCardItem(
                            member = member,
                            weekStartIso = weekIso,
                            reason = reason,
                            priority = priority,
                            method = saved?.method.orEmpty(),
                            assignee = saved?.assignee.orEmpty(),
                            isDone = saved?.isDone == true,
                            completedAt = saved?.completedAt.orEmpty(),
                            isManual = saved?.isManual == true,
                            isAutoSuggested = true,
                            hasReturned = false,
                        )
                    )
                } else if (saved != null) {
                    items.add(
                        CareCardItem(
                            member = member,
                            weekStartIso = weekIso,
                            reason = "Đã đi nhóm lại • Đủ ${heldMeetings.size}/${heldMeetings.size} buổi (Tuần $evalWeekNum)",
                            priority = 5,
                            method = saved.method,
                            assignee = saved.assignee,
                            isDone = saved.isDone,
                            completedAt = saved.completedAt,
                            isManual = saved.isManual,
                            isAutoSuggested = false,
                            hasReturned = true,
                        )
                    )
                }
            } else if (saved != null) {
                items.add(
                    CareCardItem(
                        member = member,
                        weekStartIso = weekIso,
                        reason = saved.reason.ifBlank { "Thêm thủ công" },
                        priority = 0,
                        method = saved.method,
                        assignee = saved.assignee,
                        isDone = saved.isDone,
                        completedAt = saved.completedAt,
                        isManual = saved.isManual,
                        isAutoSuggested = false,
                        hasReturned = false,
                    )
                )
            }
        }

        val sorted = items.sortedWith(
            compareBy<CareCardItem> { it.hasReturned }
                .thenBy { it.isDone }
                .thenBy { it.priority }
                .thenBy { it.member.groupNumber }
                .thenBy { it.member.firstName }
                .thenBy { it.member.lastName }
        )
        return CareBuildResult(
            items = sorted,
            evaluatedWeekNum = evalWeekNum,
            heldMeetingCount = heldMeetings.size,
        )
    }
}
