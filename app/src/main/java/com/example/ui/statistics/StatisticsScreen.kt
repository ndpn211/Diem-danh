package com.example.ui.statistics

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.export.PdfExportResult
import com.example.export.StatsPdfExporter
import com.example.ui.components.EmptyStateView
import com.example.ui.components.GroupBadge
import com.example.ui.components.categoryBadgeColors
import com.example.ui.components.groupColorFor
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.EmeraldPrimaryContainer
import com.example.ui.viewmodel.CategoryStat
import com.example.ui.viewmodel.GroupStat
import com.example.ui.viewmodel.MainUiState
import com.example.ui.viewmodel.MeetingStat
import com.example.ui.viewmodel.MonthlyStatistics
import com.example.util.VietnameseUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private const val PDF_MIME = "application/pdf"

@Composable
fun StatisticsScreen(
    uiState: MainUiState,
    onShiftMonth: (Int) -> Unit,
    onShiftYear: (Int) -> Unit,
    onSelectPeriod: (StatsPeriodFilter) -> Unit,
    onSelectCategoryFilter: (String?) -> Unit,
    onOpenExcelExport: () -> Unit,
    onOpenTargetsTab: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val stats = uiState.statistics
    val activeCategory = uiState.statsCategoryFilter

    var isExportingPdf by remember { mutableStateOf(false) }
    var pdfResult by remember { mutableStateOf<PdfExportResult?>(null) }

    fun triggerPdfExport() {
        if (isExportingPdf) return
        val reportSnapshot = uiState.quarterlyReport
        scope.launch {
            isExportingPdf = true
            try {
                val generated = withContext(Dispatchers.IO) {
                    StatsPdfExporter.exportQuarterlyReportPdf(context, reportSnapshot)
                }
                pdfResult = generated
            } catch (e: Exception) {
                Toast.makeText(
                    context,
                    "Không thể tạo PDF: ${e.message ?: "Lỗi không xác định"}",
                    Toast.LENGTH_SHORT,
                ).show()
            } finally {
                isExportingPdf = false
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Header with prominent "Xuất PDF" + Excel & Share actions
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.tab_statistics),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "Báo cáo điểm danh Tân Phú",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Button(
                    onClick = ::triggerPdfExport,
                    enabled = !isExportingPdf,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldPrimary,
                        contentColor = Color.White,
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier.testTag("export_stats_pdf_button"),
                ) {
                    if (isExportingPdf) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = Color.White,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.PictureAsPdf,
                            contentDescription = "Xuất PDF",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isExportingPdf) "Đang xuất..." else "Xuất PDF",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                    )
                }
                FilledTonalIconButton(
                    onClick = onOpenExcelExport,
                    modifier = Modifier.testTag("open_excel_export_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Description,
                        contentDescription = "Xuất Excel",
                        modifier = Modifier.size(20.dp),
                    )
                }
                FilledTonalIconButton(
                    onClick = {
                        shareMonthlyReport(
                            context = context,
                            month = uiState.selectedMonth,
                            year = uiState.selectedYear,
                            categoryFilter = activeCategory,
                            stats = stats,
                        )
                    },
                    modifier = Modifier.testTag("share_stats_report_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = stringResource(R.string.cd_share_report),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        // Detailed Category Filter Row (Tất cả | Thiếu niên | SV1, SV2... | TN đi làm | Gia đình trẻ | Trung lão)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FilterChip(
                selected = activeCategory == null,
                onClick = { onSelectCategoryFilter(null) },
                label = {
                    Text(
                        text = stringResource(R.string.filter_all),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier.testTag("stats_cat_filter_all"),
            )
            uiState.availableStatsCategories.forEach { code ->
                val isSelected = activeCategory == code
                val (bg, fg) = categoryBadgeColors(code)
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectCategoryFilter(if (isSelected) null else code) },
                    label = {
                        Text(
                            text = VietnameseUtils.categoryDisplayLabel(code),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = bg,
                        selectedLabelColor = fg,
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = isSelected,
                        selectedBorderColor = fg.copy(alpha = 0.55f),
                    ),
                    modifier = Modifier.testTag("stats_cat_filter_${code.lowercase()}"),
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 6.dp,
                bottom = 28.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 1. Detailed Quarterly / Yearly Report Table with Pill Buttons (Quý I..IV | Cả năm)
            item {
                QuarterlyReportTableCard(
                    report = uiState.quarterlyReport,
                    selectedPeriod = uiState.statsPeriodFilter,
                    onSelectPeriod = onSelectPeriod,
                    onShiftYear = onShiftYear,
                    onEditTargets = onOpenTargetsTab,
                )
            }

            // 2. Overview card: "Tổng danh sách" (updates to active category filter)
            item {
                TotalMembersOverviewCard(
                    totalMembers = stats.totalMembers,
                    allMembersCount = uiState.allMembers.size,
                    activeCategory = activeCategory,
                )
            }

            // 3. Monthly detail navigator for weekly charts & breakdowns below
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, BorderHairline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        IconButton(
                            onClick = { onShiftMonth(-1) },
                            modifier = Modifier.testTag("stats_prev_month"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                contentDescription = stringResource(R.string.cd_prev_month),
                            )
                        }
                        Text(
                            text = "Chi tiết Tháng ${uiState.selectedMonth} / ${uiState.selectedYear}",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        IconButton(
                            onClick = { onShiftMonth(1) },
                            modifier = Modifier.testTag("stats_next_month"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = stringResource(R.string.cd_next_month),
                            )
                        }
                    }
                }
            }

            if (stats.totalCheckIns == 0) {
                item {
                    EmptyStateView(
                        icon = Icons.Rounded.BarChart,
                        title = stringResource(R.string.empty_stats_title),
                        subtitle = if (activeCategory != null) {
                            "Chưa có lượt điểm danh nào của phân loại ${VietnameseUtils.categoryDisplayLabel(activeCategory)} trong tháng ${uiState.selectedMonth}/${uiState.selectedYear}."
                        } else {
                            stringResource(R.string.empty_stats_subtitle)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                    )
                }
            } else {
                stats.twoWeekComparison?.let { twoWeekComp ->
                    item {
                        TwoRecentWeeksComparisonCard(comparison = twoWeekComp)
                    }
                }
                item {
                    WeeklyAttendanceChartCard(
                        breakdowns = stats.weeklyMeetingBreakdowns,
                        activeWeekNum = uiState.selectedWeek.weekOfMonth,
                    )
                }
                item {
                    MeetingBreakdownCard(meetingStats = stats.meetingStats)
                }
                item {
                    GroupBreakdownCard(groupStats = stats.groupStats)
                }
                item {
                    CategoryBreakdownCard(
                        categoryStats = stats.categoryStats,
                        activeCategory = activeCategory,
                        onSelectCategory = onSelectCategoryFilter,
                    )
                }
            }
        }
    }

    pdfResult?.let { generated ->
        PdfExportReadyDialog(
            result = generated,
            onShareZalo = {
                sharePdfFile(context, generated)
            },
            onOpenPdf = {
                openPdfFile(context, generated)
            },
            onPrintSavePdf = {
                StatsPdfExporter.launchSystemPrintDialog(context, generated)
            },
            onDismiss = { pdfResult = null },
        )
    }
}

@Composable
private fun PdfExportReadyDialog(
    result: PdfExportResult,
    onShareZalo: () -> Unit,
    onOpenPdf: () -> Unit,
    onPrintSavePdf: () -> Unit,
    onDismiss: () -> Unit,
) {
    val kb = (result.sizeBytes / 1024.0).coerceAtLeast(0.1)
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = EmeraldAccent,
                modifier = Modifier.size(36.dp),
            )
        },
        title = {
            Text(
                text = "Đã tạo file PDF A4 ngang",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = result.reportTitle,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = EmeraldPrimary,
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = EmeraldPrimaryContainer.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "${result.fileName} • ${String.format(Locale.US, "%.1f", kb)} KB",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onShareZalo,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("pdf_share_zalo_button"),
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Gửi qua Zalo / Chia sẻ", fontWeight = FontWeight.Bold)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onOpenPdf,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("pdf_open_viewer_button"),
                    ) {
                        Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Xem PDF", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onPrintSavePdf,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("pdf_print_save_button"),
                    ) {
                        Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("In / Lưu", maxLines = 1)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Đóng")
            }
        },
    )
}

private fun sharePdfFile(context: Context, result: PdfExportResult) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = PDF_MIME
        putExtra(Intent.EXTRA_STREAM, result.uri)
        putExtra(Intent.EXTRA_SUBJECT, result.reportTitle)
        putExtra(Intent.EXTRA_TEXT, result.reportTitle)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Gửi báo cáo PDF qua Zalo / Ứng dụng khác"))
}

private fun openPdfFile(context: Context, result: PdfExportResult) {
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(result.uri, PDF_MIME)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    try {
        context.startActivity(Intent.createChooser(intent, "Mở file PDF"))
    } catch (_: Exception) {
        Toast.makeText(
            context,
            "Không tìm thấy trình đọc PDF. Hãy dùng nút In / Lưu hoặc Chia sẻ.",
            Toast.LENGTH_SHORT,
        ).show()
    }
}

@Composable
private fun TotalMembersOverviewCard(
    totalMembers: Int,
    allMembersCount: Int,
    activeCategory: String?,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(EmeraldPrimary, EmeraldAccent),
                )
            )
            .padding(horizontal = 18.dp, vertical = 16.dp)
            .testTag("total_members_overview_card"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (activeCategory != null) {
                        "Tổng danh sách • ${VietnameseUtils.categoryDisplayLabel(activeCategory)}"
                    } else {
                        "Tổng danh sách"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = 0.9f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = totalMembers.toString(),
                        style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (activeCategory != null) {
                            "/ $allMembersCount thành viên"
                        } else {
                            "thành viên"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.padding(bottom = 5.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Groups,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(26.dp),
                )
            }
        }
    }
}

@Composable
private fun MeetingBreakdownCard(meetingStats: List<MeetingStat>) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, BorderHairline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Theo 7 buổi nhóm",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            meetingStats.forEach { stat ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stat.meeting.displayName,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "${stat.totalCheckIns} lượt • ${stat.uniqueMembers} người",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { stat.ratio },
                        color = EmeraldAccent,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                    )
                }
            }
        }
    }
}

@Composable
private fun GroupBreakdownCard(groupStats: List<GroupStat>) {
    val maxCheckIns = (groupStats.maxOfOrNull { it.totalCheckIns } ?: 1).coerceAtLeast(1)
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, BorderHairline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Theo từng Tổ",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            groupStats.forEach { stat ->
                val color = groupColorFor(stat.groupNumber)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            GroupBadge(stat.groupNumber)
                            Text(
                                text = "${stat.memberCount} thành viên",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = "${stat.totalCheckIns} lượt (TB ${String.format(Locale.US, "%.1f", stat.averagePerMember)})",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { stat.totalCheckIns.toFloat() / maxCheckIns },
                        color = color,
                        trackColor = color.copy(alpha = 0.12f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryBreakdownCard(
    categoryStats: List<CategoryStat>,
    activeCategory: String?,
    onSelectCategory: (String?) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, BorderHairline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("stats_category_breakdown_card"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column {
                Text(
                    text = "Theo phân loại chi tiết",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (activeCategory == null) {
                        "Chạm một phân loại để lọc toàn bộ thống kê"
                    } else {
                        "Đang lọc: ${VietnameseUtils.categoryDisplayLabel(activeCategory)} (chạm lại để xem tất cả)"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            val rows = categoryStats.chunked(2)
            rows.forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rowItems.forEach { stat ->
                        val (bg, fg) = categoryBadgeColors(stat.categoryGroup)
                        val (title, subtitle) = VietnameseUtils.categoryCardLabels(stat.categoryGroup)
                        val isSelected = activeCategory == stat.categoryGroup
                        Surface(
                            onClick = {
                                onSelectCategory(if (isSelected) null else stat.categoryGroup)
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = bg,
                            border = if (isSelected) BorderStroke(1.5.dp, fg) else null,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("stats_cat_tile_${stat.categoryGroup.lowercase()}"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = fg,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (subtitle.isNotEmpty()) {
                                        Text(
                                            text = subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = fg.copy(alpha = 0.8f),
                                            maxLines = 1,
                                        )
                                    }
                                    Text(
                                        text = "${stat.memberCount} người",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                        color = fg.copy(alpha = 0.85f),
                                        maxLines = 1,
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "${stat.totalCheckIns}",
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = fg,
                                    )
                                    Text(
                                        text = "lượt",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = fg.copy(alpha = 0.78f),
                                    )
                                }
                            }
                        }
                    }
                    if (rowItems.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

private fun shareMonthlyReport(
    context: Context,
    month: Int,
    year: Int,
    categoryFilter: String?,
    stats: MonthlyStatistics,
) {
    val sb = StringBuilder()
    sb.appendLine("BÁO CÁO ĐIỂM DANH TÂN PHÚ - THÁNG $month/$year")
    if (categoryFilter != null) {
        sb.appendLine("Phân loại: ${VietnameseUtils.categoryDisplayLabel(categoryFilter)}")
    }
    sb.appendLine("─────────────────────────")
    sb.appendLine("• Tổng danh sách: ${stats.totalMembers} thành viên")
    sb.appendLine("• Thành viên tham gia: ${stats.activeMembers}/${stats.totalMembers} người")
    sb.appendLine()
    sb.appendLine("THEO 7 BUỔI NHÓM:")
    stats.meetingStats.forEach {
        sb.appendLine("  - ${it.meeting.displayName}: ${it.totalCheckIns} lượt (${it.uniqueMembers} người)")
    }
    sb.appendLine()
    sb.appendLine("THEO TỔ:")
    stats.groupStats.forEach {
        sb.appendLine("  - ${VietnameseUtils.groupLabel(it.groupNumber)} (${it.memberCount} ng): ${it.totalCheckIns} lượt")
    }
    sb.appendLine()
    sb.appendLine("THEO PHÂN LOẠI:")
    stats.categoryStats.forEach {
        sb.appendLine("  - ${VietnameseUtils.categoryDisplayLabel(it.categoryGroup)} (${it.memberCount} ng): ${it.totalCheckIns} lượt")
    }

    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Báo cáo Điểm Danh Tân Phú - T$month/$year")
        putExtra(Intent.EXTRA_TEXT, sb.toString())
    }
    context.startActivity(Intent.createChooser(intent, "Chia sẻ báo cáo tháng $month/$year"))
}
