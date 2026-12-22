package com.example.ui.targets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.prefs.AttendanceTargets
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.EmeraldPrimaryContainer
import com.example.ui.theme.EmeraldSoftSurface
import com.example.ui.viewmodel.MainUiState

@Composable
fun TargetsScreen(
    uiState: MainUiState,
    onShiftMonth: (Int) -> Unit,
    onShiftYear: (Int) -> Unit,
    onSaveMonthTargets: (targets: AttendanceTargets, monthOnly: Boolean) -> Unit,
    onClearMonthOverride: () -> Unit,
    onSaveYearTargets: (year: Int, targets: AttendanceTargets) -> Unit,
    modifier: Modifier = Modifier,
) {
    // 0 = Mục tiêu tháng, 1 = Mục tiêu năm
    var periodTab by remember { mutableIntStateOf(0) }

    // Month mode: 0 = Áp dụng chung (mặc định), 1 = Riêng tháng đang chọn
    var monthScopeIndex by remember(uiState.selectedYear, uiState.selectedMonth, uiState.hasMonthTargetOverride) {
        mutableIntStateOf(if (uiState.hasMonthTargetOverride) 1 else 0)
    }

    val sourceTargets = remember(
        periodTab,
        monthScopeIndex,
        uiState.activeTargets,
        uiState.defaultTargets,
        uiState.yearlyTargets,
        uiState.hasMonthTargetOverride,
    ) {
        if (periodTab == 1) {
            uiState.yearlyTargets
        } else if (monthScopeIndex == 1) {
            uiState.activeTargets
        } else {
            uiState.defaultTargets
        }
    }

    var totalMembers by remember { mutableStateOf(sourceTargets.totalMembers.toString()) }
    var regularMembers by remember { mutableStateOf(sourceTargets.regularMembers.toString()) }
    var baptisms by remember { mutableStateOf(sourceTargets.baptisms.toString()) }
    var cauNguyen by remember { mutableStateOf(sourceTargets.cauNguyen.toString()) }
    var diRaPAm by remember { mutableStateOf(sourceTargets.diRaPAm.toString()) }
    var ndTGia by remember { mutableStateOf(sourceTargets.ndTGia.toString()) }
    var toNho by remember { mutableStateOf(sourceTargets.toNho.toString()) }
    var banChua by remember { mutableStateOf(sourceTargets.banChua.toString()) }
    var ntTri by remember { mutableStateOf(sourceTargets.ntTri.toString()) }
    var ncss by remember { mutableStateOf(sourceTargets.ncss.toString()) }

    LaunchedEffect(sourceTargets, periodTab, monthScopeIndex, uiState.selectedYear, uiState.selectedMonth) {
        totalMembers = sourceTargets.totalMembers.toString()
        regularMembers = sourceTargets.regularMembers.toString()
        baptisms = sourceTargets.baptisms.toString()
        cauNguyen = sourceTargets.cauNguyen.toString()
        diRaPAm = sourceTargets.diRaPAm.toString()
        ndTGia = sourceTargets.ndTGia.toString()
        toNho = sourceTargets.toNho.toString()
        banChua = sourceTargets.banChua.toString()
        ntTri = sourceTargets.ntTri.toString()
        ncss = sourceTargets.ncss.toString()
    }

    fun buildTargetsFromFields(): AttendanceTargets = AttendanceTargets(
        totalMembers = totalMembers.toIntOrNull()?.coerceAtLeast(0) ?: 0,
        cauNguyen = cauNguyen.toIntOrNull()?.coerceAtLeast(0) ?: 0,
        diRaPAm = diRaPAm.toIntOrNull()?.coerceAtLeast(0) ?: 0,
        ndTGia = ndTGia.toIntOrNull()?.coerceAtLeast(0) ?: 0,
        toNho = toNho.toIntOrNull()?.coerceAtLeast(0) ?: 0,
        banChua = banChua.toIntOrNull()?.coerceAtLeast(0) ?: 0,
        ntTri = ntTri.toIntOrNull()?.coerceAtLeast(0) ?: 0,
        ncss = ncss.toIntOrNull()?.coerceAtLeast(0) ?: 0,
        regularMembers = regularMembers.toIntOrNull()?.coerceAtLeast(0) ?: 0,
        baptisms = baptisms.toIntOrNull()?.coerceAtLeast(0) ?: 0,
    )

    Column(modifier = modifier.fillMaxSize()) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.tab_targets),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "Cài đặt mục tiêu Tháng & Năm • tự đồng bộ Sheet",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = EmeraldSoftSurface,
                border = BorderStroke(1.dp, EmeraldPrimaryContainer),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Flag,
                        contentDescription = null,
                        tint = EmeraldPrimary,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = if (periodTab == 0) "Tháng ${uiState.selectedMonth}" else "Năm ${uiState.selectedYear}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = EmeraldPrimary,
                    )
                }
            }
        }

        // Primary period switcher: Mục tiêu tháng | Mục tiêu năm
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
        ) {
            SegmentedButton(
                selected = periodTab == 0,
                onClick = { periodTab = 0 },
                shape = SegmentedButtonDefaults.itemShape(0, 2),
                modifier = Modifier.testTag("targets_period_month"),
            ) {
                Text("Mục tiêu tháng", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            SegmentedButton(
                selected = periodTab == 1,
                onClick = { periodTab = 1 },
                shape = SegmentedButtonDefaults.itemShape(1, 2),
                modifier = Modifier.testTag("targets_period_year"),
            ) {
                Text("Mục tiêu năm", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        // Month or Year Navigator
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, BorderHairline),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(
                    onClick = { if (periodTab == 0) onShiftMonth(-1) else onShiftYear(-1) },
                    modifier = Modifier.testTag("targets_prev_period"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = if (periodTab == 0) {
                            stringResource(R.string.cd_prev_month)
                        } else {
                            stringResource(R.string.cd_prev_year)
                        },
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = if (periodTab == 0) {
                            "Tháng ${uiState.selectedMonth} / ${uiState.selectedYear}"
                        } else {
                            "Năm ${uiState.selectedYear}"
                        },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                IconButton(
                    onClick = { if (periodTab == 0) onShiftMonth(1) else onShiftYear(1) },
                    modifier = Modifier.testTag("targets_next_period"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = if (periodTab == 0) {
                            stringResource(R.string.cd_next_month)
                        } else {
                            stringResource(R.string.cd_next_year)
                        },
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Month scope toggle (Default vs This Month Specific)
            if (periodTab == 0) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, BorderHairline),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Phạm vi áp dụng mục tiêu tháng",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                SegmentedButton(
                                    selected = monthScopeIndex == 0,
                                    onClick = { monthScopeIndex = 0 },
                                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                                    modifier = Modifier.testTag("targets_month_scope_default"),
                                ) {
                                    Text("Áp dụng chung", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                SegmentedButton(
                                    selected = monthScopeIndex == 1,
                                    onClick = { monthScopeIndex = 1 },
                                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                                    modifier = Modifier.testTag("targets_month_scope_specific"),
                                ) {
                                    Text(
                                        "Riêng T${uiState.selectedMonth}/${uiState.selectedYear}",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Text(
                                text = if (monthScopeIndex == 1) {
                                    "Mục tiêu này chỉ áp dụng riêng cho Tháng ${uiState.selectedMonth}/${uiState.selectedYear}."
                                } else {
                                    "Mục tiêu mặc định tự động áp dụng cho mọi tháng chưa thiết lập riêng."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = EmeraldSoftSurface,
                        border = BorderStroke(1.dp, EmeraldPrimaryContainer),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Mục tiêu Năm ${uiState.selectedYear} được dùng để so sánh tiến độ cả năm (Tổng danh sách, Bình quân buổi nhóm trong năm, Nhóm thường xuyên và Tổng báp-tem cả năm) ở tab Thống Kê.",
                            style = MaterialTheme.typography.bodySmall,
                            color = EmeraldPrimary,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            }

            // Section 1: Nhân sự & Phát triển
            item {
                TargetInputSectionCard(
                    title = if (periodTab == 0) "Chỉ tiêu tháng (Nhân sự & Báp-tem)" else "Chỉ tiêu cả năm ${uiState.selectedYear}",
                    subtitle = if (periodTab == 0) "Đơn vị: số người trong tháng" else "Đơn vị: số người mục tiêu cả năm",
                ) {
                    TargetNumericRow(
                        label = if (periodTab == 0) "Tổng danh sách hiện tại" else "Tổng danh sách cuối năm",
                        value = totalMembers,
                        onValueChange = { totalMembers = it },
                        testTag = "target_tab_total_members",
                    )
                    TargetNumericRow(
                        label = "Nhóm thường xuyên",
                        value = regularMembers,
                        onValueChange = { regularMembers = it },
                        testTag = "target_tab_regular_members",
                    )
                    TargetNumericRow(
                        label = if (periodTab == 0) "Số báp-tem (tháng)" else "Tổng số báp-tem (cả năm)",
                        value = baptisms,
                        onValueChange = { baptisms = it },
                        testTag = "target_tab_baptisms",
                    )
                }
            }

            // Section 2: 7 buổi nhóm trung bình tuần
            item {
                TargetInputSectionCard(
                    title = if (periodTab == 0) {
                        "Mục tiêu 7 buổi nhóm (TB / tuần)"
                    } else {
                        "Mục tiêu 7 buổi nhóm năm ${uiState.selectedYear} (TB / tuần)"
                    },
                    subtitle = "Số người tham dự trung bình mỗi tuần",
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        TargetNumericFieldCompact(
                            label = "Nhóm cầu nguyện",
                            value = cauNguyen,
                            onValueChange = { cauNguyen = it },
                            modifier = Modifier.weight(1f),
                            testTag = "target_tab_cau_nguyen",
                        )
                        TargetNumericFieldCompact(
                            label = "Đi ra Phúc Âm",
                            value = diRaPAm,
                            onValueChange = { diRaPAm = it },
                            modifier = Modifier.weight(1f),
                            testTag = "target_tab_di_ra_p_am",
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        TargetNumericFieldCompact(
                            label = "Nhóm tư gia",
                            value = ndTGia,
                            onValueChange = { ndTGia = it },
                            modifier = Modifier.weight(1f),
                            testTag = "target_tab_nd_t_gia",
                        )
                        TargetNumericFieldCompact(
                            label = "Nhóm tổ nhỏ",
                            value = toNho,
                            onValueChange = { toNho = it },
                            modifier = Modifier.weight(1f),
                            testTag = "target_tab_to_nho",
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        TargetNumericFieldCompact(
                            label = "Nhóm Bàn-Chúa",
                            value = banChua,
                            onValueChange = { banChua = it },
                            modifier = Modifier.weight(1f),
                            testTag = "target_tab_ban_chua",
                        )
                        TargetNumericFieldCompact(
                            label = "Nói tiên tri",
                            value = ntTri,
                            onValueChange = { ntTri = it },
                            modifier = Modifier.weight(1f),
                            testTag = "target_tab_nt_tri",
                        )
                    }
                    TargetNumericRow(
                        label = "Đọc NCSS",
                        value = ncss,
                        onValueChange = { ncss = it },
                        testTag = "target_tab_ncss",
                    )
                }
            }

            // Save buttons
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val parsed = buildTargetsFromFields()
                            if (periodTab == 0) {
                                onSaveMonthTargets(parsed, monthScopeIndex == 1)
                            } else {
                                onSaveYearTargets(uiState.selectedYear, parsed)
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldAccent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("save_targets_tab_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(19.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = when {
                                periodTab == 1 -> "Lưu mục tiêu Năm ${uiState.selectedYear}"
                                monthScopeIndex == 1 -> "Lưu mục tiêu Tháng ${uiState.selectedMonth}/${uiState.selectedYear}"
                                else -> "Lưu mục tiêu tháng (mặc định)"
                            },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        )
                    }

                    if (periodTab == 0 && uiState.hasMonthTargetOverride) {
                        OutlinedButton(
                            onClick = onClearMonthOverride,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("clear_month_override_tab_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RestartAlt,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Bỏ riêng Tháng ${uiState.selectedMonth}/${uiState.selectedYear}, dùng mặc định")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TargetInputSectionCard(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, BorderHairline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            content()
        }
    }
}

@Composable
private fun TargetNumericRow(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(12.dp))
        OutlinedTextField(
            value = value,
            onValueChange = { raw -> onValueChange(raw.filter { it.isDigit() }.take(4)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .width(104.dp)
                .testTag(testTag),
        )
    }
}

@Composable
private fun TargetNumericFieldCompact(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { raw -> onValueChange(raw.filter { it.isDigit() }.take(4)) },
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier.testTag(testTag),
    )
}
