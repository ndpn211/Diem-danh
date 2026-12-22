package com.example.ui.export

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.MeetingType
import com.example.data.prefs.ExcelExportConfig
import com.example.data.prefs.ExportMemberScope
import com.example.data.prefs.ExportTimeScope
import com.example.export.ExcelExportResult
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.EmeraldSoftSurface
import com.example.ui.viewmodel.ExcelExportUiState
import com.example.util.VietnameseUtils
import com.example.util.WeekCalendarUtils
import java.util.Locale

private const val XLSX_MIME = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ExcelExportBottomSheet(
    initialConfig: ExcelExportConfig,
    defaultYear: Int,
    defaultMonth: Int,
    availableGroups: List<Int>,
    exportState: ExcelExportUiState,
    onExport: (
        config: ExcelExportConfig,
        year: Int,
        month: Int,
        startMillis: Long,
        endMillis: Long,
    ) -> Unit,
    onResetState: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var config by remember(initialConfig) { mutableStateOf(initialConfig) }
    var targetYear by remember(defaultYear) { mutableIntStateOf(defaultYear) }
    var targetMonth by remember(defaultMonth) { mutableIntStateOf(defaultMonth) }

    val (defaultStart, defaultEnd) = remember(defaultYear, defaultMonth) {
        WeekCalendarUtils.monthBoundsMillis(defaultYear, defaultMonth)
    }
    var rangeStartMillis by remember { mutableLongStateOf(defaultStart) }
    var rangeEndMillis by remember { mutableLongStateOf(defaultEnd) }
    var pickingStartDate by remember { mutableStateOf(false) }
    var pickingEndDate by remember { mutableStateOf(false) }

    var prevTotalText by remember { mutableStateOf("") }
    var addedText by remember { mutableStateOf("") }
    var removedText by remember { mutableStateOf("0") }

    val canExport = config.hasAnySheet &&
        config.selectedMeetings.isNotEmpty() &&
        (config.timeScope == ExportTimeScope.MONTH_YEAR || rangeStartMillis <= rangeEndMillis)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = "Xuất báo cáo Excel (.xlsx)",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "PhieuThongKe_TanPhu_Thang${targetMonth}_${targetYear}.xlsx • Sẵn sàng in A4 ngang",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Success view after file generation
            if (exportState is ExcelExportUiState.Success) {
                ExportSuccessCard(
                    result = exportState.result,
                    onOpen = { openExcelFile(context, exportState.result) },
                    onShare = { shareExcelFile(context, exportState.result) },
                    onEditAgain = onResetState,
                )
            } else {
                // --- 1. Chọn loại báo cáo (Sheets) ---
                SectionCard(title = "1. Chọn loại báo cáo (Sheet muốn xuất)") {
                    CheckRow(
                        label = "Phiếu thống kê số liệu (mẫu chuẩn + Báp-tem)",
                        checked = config.includeStatsFormSheet,
                        onToggle = { config = config.copy(includeStatsFormSheet = it) },
                        testTag = "export_sheet_stats_form",
                    )
                    CheckRow(
                        label = "Tổng hợp tháng",
                        checked = config.includeMonthlySummary,
                        onToggle = { config = config.copy(includeMonthlySummary = it) },
                        testTag = "export_sheet_monthly",
                    )
                    CheckRow(
                        label = "Chi tiết từng tuần (1 / để trống)",
                        checked = config.includeWeeklyDetail,
                        onToggle = { config = config.copy(includeWeeklyDetail = it) },
                        testTag = "export_sheet_weekly",
                    )
                    CheckRow(
                        label = "Thực hiện chăm sóc (tóm gọn từng người, có STT)",
                        checked = config.includeExecutionSheet,
                        onToggle = { config = config.copy(includeExecutionSheet = it) },
                        testTag = "export_sheet_execution",
                    )
                    CheckRow(
                        label = "Danh sách vắng mặt (0 buổi)",
                        checked = config.includeAbsentList,
                        onToggle = { config = config.copy(includeAbsentList = it) },
                        testTag = "export_sheet_absent",
                    )
                }

                // Optional overrides for Table 1 Row 1a/1b/1c
                AnimatedVisibility(visible = config.includeStatsFormSheet) {
                    Column {
                        Spacer(modifier = Modifier.height(10.dp))
                        SectionCard(title = "Biến động đầu bảng (STT 1 — để trống nếu tự tính)") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedTextField(
                                    value = prevTotalText,
                                    onValueChange = { if (it.all(Char::isDigit)) prevTotalText = it },
                                    label = { Text("Tháng trước", maxLines = 1) },
                                    placeholder = { Text("Tự tính") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f),
                                )
                                OutlinedTextField(
                                    value = addedText,
                                    onValueChange = { if (it.all(Char::isDigit)) addedText = it },
                                    label = { Text("Thêm vào", maxLines = 1) },
                                    placeholder = { Text("Tự tính") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f),
                                )
                                OutlinedTextField(
                                    value = removedText,
                                    onValueChange = { if (it.all(Char::isDigit)) removedText = it },
                                    label = { Text("Giảm đi", maxLines = 1) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // --- 2. Cột thông tin thành viên ---
                SectionCard(
                    title = "2. Cột thông tin thành viên",
                    trailing = {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(
                                onClick = {
                                    config = config.copy(
                                        showGroup = true,
                                        showIsNew = true,
                                        showCategory = true,
                                        showBirthYearAndAge = true,
                                        showGender = true,
                                        showMonthlyTotal = true,
                                    )
                                },
                                modifier = Modifier.testTag("export_cols_select_all"),
                            ) { Text("Chọn tất cả", style = MaterialTheme.typography.labelSmall) }
                            TextButton(
                                onClick = {
                                    config = config.copy(
                                        showGroup = false,
                                        showIsNew = false,
                                        showCategory = false,
                                        showBirthYearAndAge = false,
                                        showGender = false,
                                        showMonthlyTotal = false,
                                    )
                                },
                                modifier = Modifier.testTag("export_cols_clear_all"),
                            ) { Text("Bỏ chọn", style = MaterialTheme.typography.labelSmall) }
                        }
                    },
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        // Locked STT, Họ, Tên
                        FilterChip(
                            selected = true,
                            onClick = {},
                            enabled = false,
                            leadingIcon = { Icon(Icons.Rounded.Lock, null, modifier = Modifier.size(14.dp)) },
                            label = { Text("STT, Họ, Tên") },
                        )
                        FilterChip(
                            selected = config.showGroup,
                            onClick = { config = config.copy(showGroup = !config.showGroup) },
                            label = { Text("Tổ") },
                        )
                        FilterChip(
                            selected = config.showIsNew,
                            onClick = { config = config.copy(showIsNew = !config.showIsNew) },
                            label = { Text("Mới") },
                        )
                        FilterChip(
                            selected = config.showCategory,
                            onClick = { config = config.copy(showCategory = !config.showCategory) },
                            label = { Text("Phân loại (TN/TNSV)") },
                        )
                        FilterChip(
                            selected = config.showBirthYearAndAge,
                            onClick = { config = config.copy(showBirthYearAndAge = !config.showBirthYearAndAge) },
                            label = { Text("Năm sinh & Tuổi") },
                        )
                        FilterChip(
                            selected = config.showGender,
                            onClick = { config = config.copy(showGender = !config.showGender) },
                            label = { Text("Giới tính") },
                        )
                        FilterChip(
                            selected = config.showMonthlyTotal,
                            onClick = { config = config.copy(showMonthlyTotal = !config.showMonthlyTotal) },
                            label = { Text("Tổng buổi (N. T. Xuyên)") },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // --- 3. Chọn các mục điểm danh ---
                SectionCard(title = "3. Mục điểm danh đưa vào báo cáo") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        MeetingType.entries.forEach { mt ->
                            val checked = mt in config.selectedMeetings
                            FilterChip(
                                selected = checked,
                                onClick = {
                                    val next = if (checked) config.selectedMeetings - mt else config.selectedMeetings + mt
                                    config = config.copy(selectedMeetings = next)
                                },
                                label = { Text(mt.displayName) },
                                modifier = Modifier.testTag("export_meeting_${mt.name.lowercase()}"),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // --- 4. Bộ lọc phạm vi dữ liệu ---
                SectionCard(title = "4. Bộ lọc phạm vi dữ liệu") {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = config.timeScope == ExportTimeScope.MONTH_YEAR,
                            onClick = { config = config.copy(timeScope = ExportTimeScope.MONTH_YEAR) },
                            shape = SegmentedButtonDefaults.itemShape(0, 2),
                            modifier = Modifier.testTag("export_scope_month"),
                        ) { Text("Tháng/Năm") }
                        SegmentedButton(
                            selected = config.timeScope == ExportTimeScope.DATE_RANGE,
                            onClick = { config = config.copy(timeScope = ExportTimeScope.DATE_RANGE) },
                            shape = SegmentedButtonDefaults.itemShape(1, 2),
                            modifier = Modifier.testTag("export_scope_range"),
                        ) { Text("Khoảng ngày") }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    if (config.timeScope == ExportTimeScope.MONTH_YEAR) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, BorderHairline),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                IconButton(
                                    onClick = {
                                        val (ny, nm) = WeekCalendarUtils.shiftMonth(targetYear, targetMonth, -1)
                                        targetYear = ny
                                        targetMonth = nm
                                    },
                                ) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Tháng trước") }
                                Text(
                                    text = "Tháng $targetMonth / $targetYear",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                IconButton(
                                    onClick = {
                                        val (ny, nm) = WeekCalendarUtils.shiftMonth(targetYear, targetMonth, 1)
                                        targetYear = ny
                                        targetMonth = nm
                                    },
                                ) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Tháng sau") }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = { pickingStartDate = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(48.dp),
                            ) {
                                Icon(Icons.Rounded.CalendarToday, null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = WeekCalendarUtils.formatMillisAsVnDate(rangeStartMillis),
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                )
                            }
                            OutlinedButton(
                                onClick = { pickingEndDate = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(48.dp),
                            ) {
                                Icon(Icons.Rounded.CalendarToday, null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = WeekCalendarUtils.formatMillisAsVnDate(rangeEndMillis),
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Nhóm người:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FilterChip(
                            selected = config.memberScope == ExportMemberScope.ALL,
                            onClick = { config = config.copy(memberScope = ExportMemberScope.ALL) },
                            label = { Text("Tất cả") },
                        )
                        FilterChip(
                            selected = config.memberScope == ExportMemberScope.GROUP,
                            onClick = { config = config.copy(memberScope = ExportMemberScope.GROUP) },
                            label = { Text("Theo Tổ") },
                        )
                        FilterChip(
                            selected = config.memberScope == ExportMemberScope.CATEGORY,
                            onClick = { config = config.copy(memberScope = ExportMemberScope.CATEGORY) },
                            label = { Text("Phân loại") },
                        )
                        FilterChip(
                            selected = config.memberScope == ExportMemberScope.NEW_ONLY,
                            onClick = { config = config.copy(memberScope = ExportMemberScope.NEW_ONLY) },
                            label = { Text("Chỉ người Mới") },
                        )
                    }

                    if (config.memberScope == ExportMemberScope.GROUP) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            availableGroups.forEach { g ->
                                FilterChip(
                                    selected = config.selectedGroupFilter == g,
                                    onClick = { config = config.copy(selectedGroupFilter = g) },
                                    label = { Text(VietnameseUtils.groupLabel(g)) },
                                )
                            }
                        }
                    } else if (config.memberScope == ExportMemberScope.CATEGORY) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf("SV" to "SV (TNSV)", "TEEN" to "TEEN", "TNDL" to "TNDL", "GDT" to "GDT", "TLAO" to "TLAO")
                                .forEach { (key, label) ->
                                    FilterChip(
                                        selected = config.selectedCategoryFilter == key,
                                        onClick = { config = config.copy(selectedCategoryFilter = key) },
                                        label = { Text(label) },
                                    )
                                }
                        }
                    }
                }

                if (exportState is ExcelExportUiState.Error) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = exportState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                if (!canExport) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Vui lòng chọn ít nhất 1 sheet, 1 buổi nhóm và khoảng ngày hợp lệ.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = {
                        val finalConfig = config.copy(
                            previousTotalOverride = prevTotalText.toIntOrNull(),
                            addedCountOverride = addedText.toIntOrNull(),
                            removedCount = removedText.toIntOrNull() ?: 0,
                        )
                        onExport(finalConfig, targetYear, targetMonth, rangeStartMillis, rangeEndMillis)
                    },
                    enabled = canExport && exportState !is ExcelExportUiState.Exporting,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("confirm_export_excel_button"),
                ) {
                    if (exportState is ExcelExportUiState.Exporting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Đang tạo file Excel...")
                    } else {
                        Icon(Icons.Rounded.Description, null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Xuất file Excel")
                    }
                }
            }
        }
    }

    if (pickingStartDate) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = rangeStartMillis)
        DatePickerDialog(
            onDismissRequest = { pickingStartDate = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { rangeStartMillis = it }
                        pickingStartDate = false
                    }
                ) { Text("Chọn") }
            },
            dismissButton = {
                TextButton(onClick = { pickingStartDate = false }) { Text("Hủy") }
            },
        ) { DatePicker(state = pickerState) }
    }

    if (pickingEndDate) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = rangeEndMillis)
        DatePickerDialog(
            onDismissRequest = { pickingEndDate = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { rangeEndMillis = it }
                        pickingEndDate = false
                    }
                ) { Text("Chọn") }
            },
            dismissButton = {
                TextButton(onClick = { pickingEndDate = false }) { Text("Hủy") }
            },
        ) { DatePicker(state = pickerState) }
    }
}

@Composable
private fun SectionCard(
    title: String,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, BorderHairline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                trailing?.invoke()
            }
            Spacer(modifier = Modifier.height(6.dp))
            content()
        }
    }
}

@Composable
private fun CheckRow(
    label: String,
    checked: Boolean,
    onToggle: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle(!checked) }
            .padding(vertical = 2.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onToggle,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun ExportSuccessCard(
    result: ExcelExportResult,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onEditAgain: () -> Unit,
) {
    val kb = (result.sizeBytes / 1024.0).coerceAtLeast(0.1)
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = EmeraldSoftSurface,
        border = BorderStroke(1.dp, EmeraldAccent.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = EmeraldAccent,
                modifier = Modifier.size(44.dp),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Xuất file thành công!",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = result.fileName,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${result.sheetCount} sheet • ${result.memberCount} thành viên • ${String.format(Locale.US, "%.1f", kb)} KB",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onOpen,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("excel_open_file_button"),
                ) {
                    Icon(Icons.Rounded.OpenInNew, null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Mở file")
                }
                Button(
                    onClick = onShare,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("excel_share_file_button"),
                ) {
                    Icon(Icons.Rounded.Share, null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Chia sẻ")
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            TextButton(onClick = onEditAgain) {
                Text("Chỉnh tùy chọn & xuất lại")
            }
        }
    }
}

private fun openExcelFile(context: Context, result: ExcelExportResult) {
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(result.uri, XLSX_MIME)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    try {
        context.startActivity(Intent.createChooser(intent, "Mở bằng ứng dụng bảng tính"))
    } catch (_: Exception) {
        Toast.makeText(
            context,
            "Không tìm thấy ứng dụng đọc Excel. Hãy dùng nút Chia sẻ.",
            Toast.LENGTH_SHORT,
        ).show()
    }
}

private fun shareExcelFile(context: Context, result: ExcelExportResult) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = XLSX_MIME
        putExtra(Intent.EXTRA_STREAM, result.uri)
        putExtra(Intent.EXTRA_SUBJECT, result.fileName)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Chia sẻ file Excel"))
}
