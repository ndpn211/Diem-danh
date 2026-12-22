package com.example.ui.statistics

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.prefs.TargetComparisonRow
import com.example.data.prefs.TargetStatus
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.TargetAmberBg
import com.example.ui.theme.TargetAmberFg
import com.example.ui.theme.TargetGreenBg
import com.example.ui.theme.TargetGreenFg
import com.example.ui.theme.TargetRedBg
import com.example.ui.theme.TargetRedFg
import com.example.ui.viewmodel.TwoWeekComparisonSummary
import kotlin.math.roundToInt

/**
 * Compares current statistics against BOTH Monthly Targets and Yearly Targets,
 * showing completion % and +/- diff with green/amber/red visual feedback.
 */
@Composable
fun MonthYearTargetComparisonCard(
    month: Int,
    year: Int,
    monthRows: List<TargetComparisonRow>,
    yearRows: List<TargetComparisonRow>,
    onEditTargets: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // 0 = Mục tiêu tháng, 1 = Mục tiêu năm
    var modeIndex by remember { mutableIntStateOf(0) }

    val monthAvgPct = remember(monthRows) { averagePercent(monthRows) }
    val yearAvgPct = remember(yearRows) { averagePercent(yearRows) }
    val monthAchieved = remember(monthRows) { monthRows.count { it.status == TargetStatus.ACHIEVED } }
    val yearAchieved = remember(yearRows) { yearRows.count { it.status == TargetStatus.ACHIEVED } }
    val activeRows = if (modeIndex == 0) monthRows else yearRows

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, BorderHairline),
        modifier = modifier
            .fillMaxWidth()
            .testTag("stats_month_year_target_card"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "So sánh với Mục tiêu",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Đối chiếu kết quả thực tế với Mục tiêu Tháng & Năm",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(
                    onClick = onEditTargets,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("stats_edit_targets_shortcut"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Flag,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Sửa", style = MaterialTheme.typography.labelLarge)
                }
            }

            // Dual Summary Pills: Mục tiêu Tháng vs Mục tiêu Năm at a glance
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TargetOverviewTile(
                    title = "Mục tiêu Tháng $month",
                    percent = monthAvgPct,
                    subtitle = "Đạt $monthAchieved/${monthRows.count { it.target > 0 }} chỉ tiêu",
                    selected = modeIndex == 0,
                    onClick = { modeIndex = 0 },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("stats_target_summary_month"),
                )
                TargetOverviewTile(
                    title = "Mục tiêu Năm $year",
                    percent = yearAvgPct,
                    subtitle = "Đạt $yearAchieved/${yearRows.count { it.target > 0 }} chỉ tiêu",
                    selected = modeIndex == 1,
                    onClick = { modeIndex = 1 },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("stats_target_summary_year"),
                )
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = modeIndex == 0,
                    onClick = { modeIndex = 0 },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                    modifier = Modifier.testTag("stats_compare_month_btn"),
                ) {
                    Text("Chi tiết Tháng $month", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                SegmentedButton(
                    selected = modeIndex == 1,
                    onClick = { modeIndex = 1 },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                    modifier = Modifier.testTag("stats_compare_year_btn"),
                ) {
                    Text("Chi tiết Năm $year", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                activeRows.forEachIndexed { idx, row ->
                    TargetComparisonItemRow(row = row)
                    if (idx < activeRows.lastIndex) {
                        HorizontalDivider(thickness = 0.5.dp, color = BorderHairline)
                    }
                }
            }
        }
    }
}

@Composable
private fun TargetOverviewTile(
    title: String,
    percent: Int,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val status = when {
        percent >= 100 -> TargetStatus.ACHIEVED
        percent >= 80 -> TargetStatus.NEAR
        else -> TargetStatus.BELOW
    }
    val (fg, bg) = statusColors(status)

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) bg else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) fg.copy(alpha = 0.5f) else BorderHairline,
        ),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "$percent%",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = fg,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TargetComparisonItemRow(row: TargetComparisonRow) {
    val (fg, bg) = statusColors(row.status)
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = row.label,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Thực tế: ${row.actual} • Mục tiêu: ${row.target} (${row.unitLabel})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            if (row.target > 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Surface(shape = RoundedCornerShape(7.dp), color = bg) {
                        Text(
                            text = "${row.percent}%",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = fg,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                    Surface(shape = RoundedCornerShape(7.dp), color = bg) {
                        Text(
                            text = row.diffFormatted,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = fg,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            } else {
                Text(
                    text = "Chưa đặt",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        LinearProgressIndicator(
            progress = { row.progressRatio },
            color = fg,
            trackColor = bg.copy(alpha = 0.6f),
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
        )
    }
}

/**
 * Compares the active/latest recorded week against the 2 most recent preceding weeks,
 * explicitly showing +/- people and +/- % changes overall and per meeting.
 */
@Composable
fun TwoRecentWeeksComparisonCard(
    comparison: TwoWeekComparisonSummary,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, BorderHairline),
        modifier = modifier
            .fillMaxWidth()
            .testTag("stats_two_recent_weeks_card"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column {
                Text(
                    text = "So sánh với 2 tuần gần nhất",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                val curLabel = "Tuần ${comparison.currentWeek.weekOfMonth} (${comparison.currentWeek.rangeLabel})"
                Text(
                    text = "Đang đối chiếu $curLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Overall comparison boxes: vs 1 tuần trước & vs 2 tuần trước
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                WeekDeltaBox(
                    title = comparison.prev1Week?.let { "So với Tuần ${it.weekOfMonth} (1 tuần trước)" }
                        ?: "So với 1 tuần trước",
                    currentUnique = comparison.currentUnique,
                    prevUnique = comparison.prev1Unique,
                    diffPeople = comparison.uniqueDiffVsPrev1,
                    pctPeople = comparison.uniquePctVsPrev1,
                    diffCheckIns = comparison.checkInsDiffVsPrev1,
                    pctCheckIns = comparison.checkInsPctVsPrev1,
                    modifier = Modifier.weight(1f),
                )
                WeekDeltaBox(
                    title = comparison.prev2Week?.let { "So với Tuần ${it.weekOfMonth} (2 tuần trước)" }
                        ?: "So với 2 tuần trước",
                    currentUnique = comparison.currentUnique,
                    prevUnique = comparison.prev2Unique,
                    diffPeople = comparison.uniqueDiffVsPrev2,
                    pctPeople = comparison.uniquePctVsPrev2,
                    diffCheckIns = comparison.checkInsDiffVsPrev2,
                    pctCheckIns = comparison.checkInsPctVsPrev2,
                    modifier = Modifier.weight(1f),
                )
            }

            // Per-meeting breakdown table
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Buổi nhóm",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1.35f),
                        )
                        Text(
                            text = "T${comparison.currentWeek.weekOfMonth}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = EmeraldPrimary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(0.55f),
                        )
                        Text(
                            text = comparison.prev1Week?.let { "vs T${it.weekOfMonth}" } ?: "vs T-1",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(1.05f),
                        )
                        Text(
                            text = comparison.prev2Week?.let { "vs T${it.weekOfMonth}" } ?: "vs T-2",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(1.05f),
                        )
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = BorderHairline)

                    comparison.meetingDeltas.forEach { delta ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = delta.meeting.shortName,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1.35f),
                            )
                            Text(
                                text = delta.currentCount.toString(),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = EmeraldPrimary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(0.55f),
                            )
                            Box(
                                modifier = Modifier.weight(1.05f),
                                contentAlignment = Alignment.CenterEnd,
                            ) {
                                CompactDeltaChip(delta.diffVsPrev1, delta.pctVsPrev1)
                            }
                            Box(
                                modifier = Modifier.weight(1.05f),
                                contentAlignment = Alignment.CenterEnd,
                            ) {
                                CompactDeltaChip(delta.diffVsPrev2, delta.pctVsPrev2)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekDeltaBox(
    title: String,
    currentUnique: Int,
    prevUnique: Int?,
    diffPeople: Int?,
    pctPeople: Int?,
    diffCheckIns: Int?,
    pctCheckIns: Int?,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.5.dp, BorderHairline),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (prevUnique == null || diffPeople == null || pctPeople == null) {
                Text(
                    text = "Chưa có dữ liệu",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                val (fg, bg) = deltaColors(diffPeople)
                val sign = if (diffPeople > 0) "+" else ""
                val pctSign = if (pctPeople > 0) "+" else ""
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Surface(shape = RoundedCornerShape(6.dp), color = bg) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Icon(
                                imageVector = when {
                                    diffPeople > 0 -> Icons.Rounded.ArrowUpward
                                    diffPeople < 0 -> Icons.Rounded.ArrowDownward
                                    else -> Icons.Rounded.Remove
                                },
                                contentDescription = null,
                                tint = fg,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = "$sign$diffPeople người ($pctSign$pctPeople%)",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = fg,
                                maxLines = 1,
                            )
                        }
                    }
                }
                Text(
                    text = "$prevUnique → $currentUnique người tham dự",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (diffCheckIns != null && pctCheckIns != null) {
                    val ciSign = if (diffCheckIns > 0) "+" else ""
                    val ciPctSign = if (pctCheckIns > 0) "+" else ""
                    Text(
                        text = "Lượt nhóm: $ciSign$diffCheckIns ($ciPctSign$pctCheckIns%)",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactDeltaChip(diff: Int?, pct: Int?) {
    if (diff == null || pct == null) {
        Text(
            text = "—",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    val (fg, bg) = deltaColors(diff)
    val sign = if (diff > 0) "+" else ""
    val pctSign = if (pct > 0) "+" else ""
    Surface(shape = RoundedCornerShape(6.dp), color = bg) {
        Text(
            text = "$sign$diff ($pctSign$pct%)",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = fg,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
        )
    }
}

private fun averagePercent(rows: List<TargetComparisonRow>): Int {
    val active = rows.filter { it.target > 0 }
    if (active.isEmpty()) return 0
    return active.map { it.percent }.average().roundToInt()
}

private fun statusColors(status: TargetStatus): Pair<Color, Color> = when (status) {
    TargetStatus.ACHIEVED -> TargetGreenFg to TargetGreenBg
    TargetStatus.NEAR -> TargetAmberFg to TargetAmberBg
    TargetStatus.BELOW -> TargetRedFg to TargetRedBg
    TargetStatus.UNSET -> Color(0xFF475569) to Color(0xFFE2E8F0)
}

private fun deltaColors(diff: Int): Pair<Color, Color> = when {
    diff > 0 -> TargetGreenFg to TargetGreenBg
    diff < 0 -> TargetRedFg to TargetRedBg
    else -> Color(0xFF475569) to Color(0xFFE2E8F0)
}
