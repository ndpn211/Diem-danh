package com.example.ui.statistics

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.BorderOutline
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.EmeraldPrimaryContainer
import com.example.ui.theme.EmeraldSoftSurface
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkTertiary
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TargetAmberFg
import com.example.ui.theme.TargetGreenFg
import com.example.ui.theme.TargetRedFg

private val TableHeaderBg = EmeraldPrimaryContainer
private val TableGridBorder = Color(0xFFC5D8D1)
private val TableAltRowBg = Color(0xFFF9FCFB)
private val TableAvgCellBg = EmeraldSoftSurface

@Composable
fun QuarterlyReportTableCard(
    report: QuarterlyReportTableData,
    selectedPeriod: StatsPeriodFilter,
    onSelectPeriod: (StatsPeriodFilter) -> Unit,
    onShiftYear: (Int) -> Unit,
    onEditTargets: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SurfaceWhite,
        border = BorderStroke(1.dp, BorderHairline),
        modifier = modifier
            .fillMaxWidth()
            .testTag("quarterly_report_card"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Card Header + Year switcher + Edit targets link
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Báo cáo chi tiết (${report.period.label}/${report.year})",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = report.categoryFilterLabel?.let {
                            "Phân loại: $it • Mục tiêu năm ${report.year}"
                        } ?: "So sánh thực tế theo tháng với Mục tiêu ${report.year}",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                TextButton(
                    onClick = onEditTargets,
                    modifier = Modifier.testTag("quarterly_edit_targets_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Mục tiêu",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    )
                }
            }

            // "Theo tháng" label + Year stepper row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Theo tháng",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = EmeraldPrimary,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = { onShiftYear(-1) },
                        modifier = Modifier.testTag("quarterly_prev_year"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = "Năm trước",
                            tint = EmeraldPrimary,
                        )
                    }
                    Text(
                        text = "Năm ${report.year}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = InkPrimary,
                    )
                    IconButton(
                        onClick = { onShiftYear(1) },
                        modifier = Modifier.testTag("quarterly_next_year"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Năm sau",
                            tint = EmeraldPrimary,
                        )
                    }
                }
            }

            // Pill buttons row: Quý I | Quý II | Quý III | Quý IV | Cả năm
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatsPeriodFilter.entries.forEach { period ->
                    val selected = selectedPeriod == period
                    val bgColor = if (selected) EmeraldPrimary else EmeraldPrimaryContainer
                    val textColor = if (selected) Color.White else EmeraldPrimary
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .background(bgColor)
                            .clickable { onSelectPeriod(period) }
                            .padding(horizontal = 16.dp, vertical = 9.dp)
                            .testTag("stats_period_pill_${period.name.lowercase()}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = period.label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                            ),
                            color = textColor,
                            maxLines = 1,
                        )
                    }
                }
            }

            // Grid-bordered horizontally scrollable report table
            val hScroll = rememberScrollState()
            val labelColW = 132.dp
            val targetColW = 78.dp
            val monthColW = 58.dp
            val avgColW = 66.dp
            val pctColW = 62.dp
            val remColW = 66.dp

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, BorderOutline, RoundedCornerShape(12.dp))
                    .background(SurfaceWhite)
                    .horizontalScroll(hScroll)
                    .testTag("quarterly_report_table"),
            ) {
                Column {
                    // Header row
                    Row(
                        modifier = Modifier
                            .height(IntrinsicSize.Min)
                            .background(TableHeaderBg),
                    ) {
                        TableCell(
                            text = "Hạng mục",
                            width = labelColW,
                            textColor = EmeraldPrimary,
                            fontWeight = FontWeight.Bold,
                            align = TextAlign.Start,
                            background = TableHeaderBg,
                            isHeader = true,
                        )
                        TableCell(
                            text = "M.Tiêu ${report.year}",
                            width = targetColW,
                            textColor = TargetAmberFg,
                            fontWeight = FontWeight.Bold,
                            background = TableHeaderBg,
                            isHeader = true,
                        )
                        report.periodColumnHeaders.forEach { header ->
                            TableCell(
                                text = header,
                                width = monthColW,
                                textColor = EmeraldPrimary,
                                fontWeight = FontWeight.Bold,
                                background = TableHeaderBg,
                                isHeader = true,
                            )
                        }
                        if (report.hasNextYearTarget) {
                            TableCell(
                                text = "M.Tiêu ${report.nextYear}",
                                width = targetColW,
                                textColor = TargetAmberFg,
                                fontWeight = FontWeight.Bold,
                                background = TableHeaderBg,
                                isHeader = true,
                            )
                        }
                        TableCell(
                            text = report.avgColumnHeader,
                            width = avgColW,
                            textColor = EmeraldPrimary,
                            fontWeight = FontWeight.Bold,
                            background = TableHeaderBg,
                            isHeader = true,
                        )
                        TableCell(
                            text = "Đạt %",
                            width = pctColW,
                            textColor = TargetAmberFg,
                            fontWeight = FontWeight.Bold,
                            background = TableHeaderBg,
                            isHeader = true,
                        )
                        TableCell(
                            text = "Còn lại",
                            width = remColW,
                            textColor = TargetRedFg,
                            fontWeight = FontWeight.Bold,
                            background = TableHeaderBg,
                            isHeader = true,
                            isLastColumn = true,
                        )
                    }

                    // Data rows
                    report.rows.forEachIndexed { index, row ->
                        val rowBg = if (index % 2 == 1) TableAltRowBg else SurfaceWhite
                        val isLastRow = index == report.rows.lastIndex

                        Row(
                            modifier = Modifier
                                .height(IntrinsicSize.Min)
                                .background(rowBg),
                        ) {
                            TableCell(
                                text = row.label,
                                width = labelColW,
                                textColor = if (row.isSummaryRow) EmeraldPrimary else InkPrimary,
                                fontWeight = if (row.isSummaryRow) FontWeight.Bold else FontWeight.SemiBold,
                                align = TextAlign.Start,
                                background = rowBg,
                                isLastRow = isLastRow,
                            )
                            TableCell(
                                text = if (row.targetCurrentYear > 0) row.targetCurrentYear.toString() else "—",
                                width = targetColW,
                                textColor = TargetAmberFg,
                                fontWeight = FontWeight.Bold,
                                background = rowBg,
                                isLastRow = isLastRow,
                            )
                            row.periodValues.forEach { value ->
                                TableCell(
                                    text = value?.toString() ?: "—",
                                    width = monthColW,
                                    textColor = if (value != null) InkPrimary else InkTertiary,
                                    fontWeight = if (value != null) FontWeight.Medium else FontWeight.Normal,
                                    background = rowBg,
                                    isLastRow = isLastRow,
                                )
                            }
                            if (report.hasNextYearTarget) {
                                TableCell(
                                    text = row.targetNextYear?.takeIf { it > 0 }?.toString() ?: "—",
                                    width = targetColW,
                                    textColor = TargetAmberFg,
                                    fontWeight = FontWeight.Bold,
                                    background = rowBg,
                                    isLastRow = isLastRow,
                                )
                            }
                            TableCell(
                                text = row.periodAverage.toString(),
                                width = avgColW,
                                textColor = EmeraldPrimary,
                                fontWeight = FontWeight.Bold,
                                background = TableAvgCellBg,
                                isLastRow = isLastRow,
                            )
                            TableCell(
                                text = row.percentFormatted,
                                width = pctColW,
                                textColor = TargetAmberFg,
                                fontWeight = FontWeight.Bold,
                                background = rowBg,
                                isLastRow = isLastRow,
                            )
                            val remColor = when {
                                row.targetCurrentYear <= 0 -> InkTertiary
                                row.remaining < 0 -> TargetRedFg
                                else -> TargetGreenFg
                            }
                            TableCell(
                                text = if (row.targetCurrentYear > 0) row.remainingFormatted else "—",
                                width = remColW,
                                textColor = remColor,
                                fontWeight = FontWeight.Bold,
                                background = rowBg,
                                isLastColumn = true,
                                isLastRow = isLastRow,
                            )
                        }
                    }
                }
            }

            // Compact legend + horizontal scroll hint
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Vuốt ngang bảng để xem đầy đủ các cột",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkTertiary,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LegendDotText("M.Tiêu / %", TargetAmberFg)
                    LegendDotText("TB kỳ", EmeraldPrimary)
                    LegendDotText("Thiếu", TargetRedFg)
                }
            }
        }
    }
}

@Composable
private fun TableCell(
    text: String,
    width: Dp,
    textColor: Color,
    fontWeight: FontWeight,
    background: Color,
    align: TextAlign = TextAlign.Center,
    isHeader: Boolean = false,
    isLastColumn: Boolean = false,
    isLastRow: Boolean = false,
) {
    Box(
        modifier = Modifier
            .width(width)
            .fillMaxHeight()
            .background(background)
            .border(
                width = 0.5.dp,
                color = if (isHeader) EmeraldPrimary.copy(alpha = 0.28f) else TableGridBorder,
            )
            .padding(
                horizontal = if (align == TextAlign.Start) 10.dp else 6.dp,
                vertical = if (isHeader) 10.dp else 9.dp,
            ),
        contentAlignment = if (align == TextAlign.Start) Alignment.CenterStart else Alignment.Center,
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = if (isHeader) 12.sp else 13.sp,
            fontWeight = fontWeight,
            textAlign = align,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun LegendDotText(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(RoundedCornerShape(50))
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = InkSecondary,
            maxLines = 1,
        )
    }
}
