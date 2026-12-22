package com.example.ui.statistics

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.MeetingType
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.TargetGreenBg
import com.example.ui.theme.TargetGreenFg
import com.example.ui.theme.TargetRedBg
import com.example.ui.theme.TargetRedFg
import com.example.ui.viewmodel.WeeklyMeetingBreakdown

private val PrevWeekBarColor = Color(0xFF94A3B8)

@Composable
fun WeeklyAttendanceChartCard(
    breakdowns: List<WeeklyMeetingBreakdown>,
    activeWeekNum: Int,
    modifier: Modifier = Modifier,
) {
    // 0 = Theo từng buổi (Tuần 1..N), 1 = So sánh 2 tuần gần nhất (Grouped Bar Chart)
    var modeIndex by remember { mutableIntStateOf(0) }
    var selectedMeeting by remember { mutableStateOf(MeetingType.TO_NHO) }

    val recordedWeeks = remember(breakdowns) { breakdowns.filter { it.hasAnyData } }
    val prevWeek = recordedWeeks.getOrNull((recordedWeeks.size - 2).coerceAtLeast(0))
        ?.takeIf { recordedWeeks.size >= 2 }
    val latestWeek = recordedWeeks.lastOrNull() ?: breakdowns.firstOrNull()

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, BorderHairline),
        modifier = modifier
            .fillMaxWidth()
            .testTag("weekly_attendance_chart_card"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column {
                Text(
                    text = "Biểu đồ điểm danh theo tuần",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                val subtitle = if (modeIndex == 1 && prevWeek != null && latestWeek != null) {
                    "Tuần ${prevWeek.week.weekOfMonth} (${prevWeek.week.rangeLabel}) vs Tuần ${latestWeek.week.weekOfMonth} (${latestWeek.week.rangeLabel})"
                } else {
                    "Số người tham dự từng tuần theo từng buổi nhóm"
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = modeIndex == 0,
                    onClick = { modeIndex = 0 },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                    modifier = Modifier.testTag("chart_mode_single_meeting"),
                ) {
                    Text("Theo từng buổi", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                SegmentedButton(
                    selected = modeIndex == 1,
                    onClick = { modeIndex = 1 },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                    modifier = Modifier.testTag("chart_mode_compare_two_weeks"),
                ) {
                    Text("2 tuần gần nhất", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            if (modeIndex == 0) {
                SingleMeetingWeeklyChart(
                    breakdowns = breakdowns,
                    meeting = selectedMeeting,
                    activeWeekNum = activeWeekNum,
                    prevWeek = prevWeek,
                    latestWeek = latestWeek,
                    onSelectMeeting = { selectedMeeting = it },
                )
            } else {
                TwoWeeksGroupedOverviewChart(
                    prevWeek = prevWeek,
                    latestWeek = latestWeek,
                )
            }
        }
    }
}

@Composable
private fun SingleMeetingWeeklyChart(
    breakdowns: List<WeeklyMeetingBreakdown>,
    meeting: MeetingType,
    activeWeekNum: Int,
    prevWeek: WeeklyMeetingBreakdown?,
    latestWeek: WeeklyMeetingBreakdown?,
    onSelectMeeting: (MeetingType) -> Unit,
) {
    val textMeasurer = rememberTextMeasurer()
    val gridColor = BorderHairline
    val trackColor = MaterialTheme.colorScheme.surfaceContainerLow

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            MeetingType.statsFormOrder.forEach { mt ->
                val selected = mt == meeting
                FilterChip(
                    selected = selected,
                    onClick = { onSelectMeeting(mt) },
                    label = {
                        Text(
                            text = mt.shortName,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier.testTag("chart_meeting_chip_${mt.name.lowercase()}"),
                )
            }
        }

        val maxData = breakdowns.maxOfOrNull { it.countsByMeeting[meeting] ?: 0 } ?: 0
        val scaleMax = maxOf(maxData, 4) * 1.18f

        val valueTextStyle = TextStyle(
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(186.dp),
        ) {
            val topPad = 22.dp.toPx()
            val bottomPad = 4.dp.toPx()
            val chartHeight = (size.height - topPad - bottomPad).coerceAtLeast(1f)
            val baselineY = topPad + chartHeight

            listOf(0.25f, 0.5f, 0.75f, 1.0f).forEach { frac ->
                val y = baselineY - chartHeight * frac
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx(),
                )
            }

            val count = breakdowns.size.coerceAtLeast(1)
            val slotWidth = size.width / count
            val barWidth = (slotWidth * 0.52f).coerceAtMost(44.dp.toPx())

            breakdowns.forEachIndexed { idx, item ->
                val value = item.countsByMeeting[meeting] ?: 0
                val x = idx * slotWidth + (slotWidth - barWidth) / 2f
                val isCurrent = item.week.weekOfMonth == activeWeekNum

                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(x, topPad),
                    size = Size(barWidth, chartHeight),
                    cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                )

                if (item.hasAnyData) {
                    val ratio = (value / scaleMax).coerceIn(0f, 1f)
                    val barH = (chartHeight * ratio).coerceAtLeast(if (value > 0) 8.dp.toPx() else 2.dp.toPx())
                    val barTop = baselineY - barH
                    val color = if (isCurrent) EmeraldPrimary else EmeraldAccent
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(x, barTop),
                        size = Size(barWidth, barH),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                    )
                    val labelLayout = textMeasurer.measure(value.toString(), style = valueTextStyle)
                    drawText(
                        textLayoutResult = labelLayout,
                        topLeft = Offset(
                            x = x + (barWidth - labelLayout.size.width) / 2f,
                            y = (barTop - labelLayout.size.height - 3.dp.toPx()).coerceAtLeast(0f),
                        ),
                    )
                } else {
                    val dashLayout = textMeasurer.measure(
                        "—",
                        style = valueTextStyle.copy(color = Color(0xFF94A3B8), fontWeight = FontWeight.Normal),
                    )
                    drawText(
                        textLayoutResult = dashLayout,
                        topLeft = Offset(
                            x = x + (barWidth - dashLayout.size.width) / 2f,
                            y = baselineY - dashLayout.size.height - 4.dp.toPx(),
                        ),
                    )
                }
            }
        }

        // Week labels + week-over-week deltas
        Row(modifier = Modifier.fillMaxWidth()) {
            var lastRecordedValue: Int? = null
            breakdowns.forEach { item ->
                val isCurrent = item.week.weekOfMonth == activeWeekNum
                val value = item.countsByMeeting[meeting] ?: 0
                val delta = if (item.hasAnyData && lastRecordedValue != null) {
                    value - lastRecordedValue!!
                } else null
                if (item.hasAnyData) lastRecordedValue = value

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "T${item.week.weekOfMonth}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                        ),
                        color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = item.week.startDate,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                    if (delta != null) {
                        val (dfg, dbg) = when {
                            delta > 0 -> TargetGreenFg to TargetGreenBg
                            delta < 0 -> TargetRedFg to TargetRedBg
                            else -> Color(0xFF475569) to Color(0xFFE2E8F0)
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = dbg,
                        ) {
                            Text(
                                text = when {
                                    delta > 0 -> "↑+$delta"
                                    delta < 0 -> "↓$delta"
                                    else -> "= 0"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = dfg,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                maxLines = 1,
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.height(14.dp))
                    }
                }
            }
        }

        if (latestWeek != null && latestWeek.hasAnyData) {
            val latestVal = latestWeek.countsByMeeting[meeting] ?: 0
            val prevVal = prevWeek?.countsByMeeting?.get(meeting)

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = meeting.statsFormLabel,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    val detail = if (prevWeek != null && prevVal != null) {
                        val diff = latestVal - prevVal
                        val sign = if (diff > 0) "+" else ""
                        "T${prevWeek.week.weekOfMonth}: $prevVal → T${latestWeek.week.weekOfMonth}: $latestVal ($sign$diff)"
                    } else {
                        "T${latestWeek.week.weekOfMonth}: $latestVal người"
                    }
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun TwoWeeksGroupedOverviewChart(
    prevWeek: WeeklyMeetingBreakdown?,
    latestWeek: WeeklyMeetingBreakdown?,
) {
    if (latestWeek == null || !latestWeek.hasAnyData) {
        Text(
            text = "Chưa có dữ liệu điểm danh trong tháng này để so sánh.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 12.dp),
        )
        return
    }

    val meetings = MeetingType.statsFormOrder
    val textMeasurer = rememberTextMeasurer()
    val gridColor = BorderHairline

    val scaleMax = remember(prevWeek, latestWeek) {
        val mPrev = prevWeek?.let { pw -> meetings.maxOfOrNull { pw.countsByMeeting[it] ?: 0 } ?: 0 } ?: 0
        val mLatest = meetings.maxOfOrNull { latestWeek.countsByMeeting[it] ?: 0 } ?: 0
        maxOf(mPrev, mLatest, 4) * 1.18f
    }

    val labelStyle = TextStyle(
        fontSize = 9.5.sp,
        fontWeight = FontWeight.Bold,
        color = EmeraldPrimary,
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (prevWeek != null) {
                SmallLegendItem(PrevWeekBarColor, "Tuần ${prevWeek.week.weekOfMonth} (trước)")
            }
            SmallLegendItem(EmeraldAccent, "Tuần ${latestWeek.week.weekOfMonth} (mới nhất)")
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp),
        ) {
            val topPad = 20.dp.toPx()
            val bottomPad = 4.dp.toPx()
            val chartHeight = (size.height - topPad - bottomPad).coerceAtLeast(1f)
            val baselineY = topPad + chartHeight

            listOf(0.25f, 0.5f, 0.75f, 1.0f).forEach { frac ->
                val y = baselineY - chartHeight * frac
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx(),
                )
            }

            val groupCount = meetings.size
            val slotWidth = size.width / groupCount
            val groupBarPad = 3.dp.toPx()
            val pairWidth = (slotWidth * 0.72f).coerceAtMost(38.dp.toPx())
            val singleBarW = if (prevWeek != null) (pairWidth - groupBarPad) / 2f else pairWidth * 0.65f

            meetings.forEachIndexed { idx, mt ->
                val groupLeft = idx * slotWidth + (slotWidth - pairWidth) / 2f
                val latestVal = latestWeek.countsByMeeting[mt] ?: 0
                val prevVal = prevWeek?.countsByMeeting?.get(mt) ?: 0

                if (prevWeek != null) {
                    val prevH = (chartHeight * (prevVal / scaleMax).coerceIn(0f, 1f))
                        .coerceAtLeast(if (prevVal > 0) 4.dp.toPx() else 1.5.dp.toPx())
                    drawRoundRect(
                        color = PrevWeekBarColor,
                        topLeft = Offset(groupLeft, baselineY - prevH),
                        size = Size(singleBarW, prevH),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                    )
                }

                val latestLeft = if (prevWeek != null) {
                    groupLeft + singleBarW + groupBarPad
                } else {
                    groupLeft + (pairWidth - singleBarW) / 2f
                }
                val latestH = (chartHeight * (latestVal / scaleMax).coerceIn(0f, 1f))
                    .coerceAtLeast(if (latestVal > 0) 4.dp.toPx() else 1.5.dp.toPx())
                drawRoundRect(
                    color = EmeraldAccent,
                    topLeft = Offset(latestLeft, baselineY - latestH),
                    size = Size(singleBarW, latestH),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                )

                val valLayout = textMeasurer.measure(latestVal.toString(), style = labelStyle)
                drawText(
                    textLayoutResult = valLayout,
                    topLeft = Offset(
                        x = latestLeft + (singleBarW - valLayout.size.width) / 2f,
                        y = (baselineY - latestH - valLayout.size.height - 2.dp.toPx()).coerceAtLeast(0f),
                    ),
                )
            }
        }

        Row(modifier = Modifier.fillMaxWidth()) {
            meetings.forEach { mt ->
                Text(
                    text = when (mt) {
                        MeetingType.CAU_NGUYEN -> "Cầu Ng."
                        MeetingType.DI_RA_P_AM -> "P. Âm"
                        MeetingType.ND_T_GIA -> "Tư gia"
                        MeetingType.TO_NHO -> "Tổ nhỏ"
                        MeetingType.BAN_CHUA -> "B. Chúa"
                        MeetingType.NT_TRI -> "NT Tri"
                        MeetingType.NCSS -> "NCSS"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                meetings.forEach { mt ->
                    val latestVal = latestWeek.countsByMeeting[mt] ?: 0
                    val prevVal = prevWeek?.countsByMeeting?.get(mt)
                    val diff = if (prevVal != null) latestVal - prevVal else null

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = mt.statsFormLabel,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1.4f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (prevVal != null) "$prevVal → $latestVal" else "$latestVal người",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(0.9f),
                            textAlign = TextAlign.End,
                        )
                        Box(modifier = Modifier.weight(0.75f), contentAlignment = Alignment.CenterEnd) {
                            if (diff != null) {
                                val (dfg, dbg) = when {
                                    diff > 0 -> TargetGreenFg to TargetGreenBg
                                    diff < 0 -> TargetRedFg to TargetRedBg
                                    else -> Color(0xFF475569) to Color(0xFFE2E8F0)
                                }
                                Surface(shape = RoundedCornerShape(6.dp), color = dbg) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Icon(
                                            imageVector = when {
                                                diff > 0 -> Icons.Rounded.ArrowUpward
                                                diff < 0 -> Icons.Rounded.ArrowDownward
                                                else -> Icons.Rounded.Remove
                                            },
                                            contentDescription = null,
                                            tint = dfg,
                                            modifier = Modifier.size(11.dp),
                                        )
                                        Text(
                                            text = if (diff > 0) "+$diff" else "$diff",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                            color = dfg,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallLegendItem(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}
