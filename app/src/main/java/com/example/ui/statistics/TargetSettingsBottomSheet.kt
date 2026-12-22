package com.example.ui.statistics

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.prefs.AttendanceTargets
import com.example.ui.theme.BorderHairline

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TargetSettingsBottomSheet(
    selectedYear: Int,
    selectedMonth: Int,
    defaultTargets: AttendanceTargets,
    activeTargets: AttendanceTargets,
    hasMonthOverride: Boolean,
    onSave: (targets: AttendanceTargets, monthOnly: Boolean) -> Unit,
    onClearMonthOverride: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var saveMonthOnly by remember(hasMonthOverride) { mutableStateOf(hasMonthOverride) }

    val seed = if (saveMonthOnly) activeTargets else defaultTargets
    var totalMembersText by remember(saveMonthOnly, seed) { mutableStateOf(seed.totalMembers.toString()) }
    var cauNguyenText by remember(saveMonthOnly, seed) { mutableStateOf(seed.cauNguyen.toString()) }
    var diRaPAmText by remember(saveMonthOnly, seed) { mutableStateOf(seed.diRaPAm.toString()) }
    var ndTGiaText by remember(saveMonthOnly, seed) { mutableStateOf(seed.ndTGia.toString()) }
    var toNhoText by remember(saveMonthOnly, seed) { mutableStateOf(seed.toNho.toString()) }
    var banChuaText by remember(saveMonthOnly, seed) { mutableStateOf(seed.banChua.toString()) }
    var ntTriText by remember(saveMonthOnly, seed) { mutableStateOf(seed.ntTri.toString()) }
    var ncssText by remember(saveMonthOnly, seed) { mutableStateOf(seed.ncss.toString()) }
    var regularText by remember(saveMonthOnly, seed) { mutableStateOf(seed.regularMembers.toString()) }
    var baptismsText by remember(saveMonthOnly, seed) { mutableStateOf(seed.baptisms.toString()) }

    fun parseTarget(raw: String): Int = raw.toIntOrNull()?.coerceAtLeast(0) ?: 0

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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Flag,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp),
                )
                Text(
                    text = "Cài đặt Mục tiêu",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Dùng để so sánh trên Tab Thống Kê và tự động điền vào cột Mục tiêu khi xuất Excel.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(14.dp))

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = !saveMonthOnly,
                    onClick = { saveMonthOnly = false },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                    modifier = Modifier.testTag("target_scope_default"),
                ) {
                    Text("Mặc định", maxLines = 1)
                }
                SegmentedButton(
                    selected = saveMonthOnly,
                    onClick = { saveMonthOnly = true },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                    modifier = Modifier.testTag("target_scope_month"),
                ) {
                    Text("Riêng T$selectedMonth/$selectedYear", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            if (hasMonthOverride && saveMonthOnly) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(
                        onClick = onClearMonthOverride,
                        modifier = Modifier.testTag("target_reset_month_override"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Dùng lại mặc định")
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(10.dp))
            }

            // Section A: Monthly headcount targets
            TargetSectionBox(title = "Chỉ tiêu tháng (người)") {
                TargetNumberField(
                    label = "Tổng danh sách hiện tại",
                    value = totalMembersText,
                    onValueChange = { totalMembersText = it },
                    testTag = "target_input_total_members",
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TargetNumberField(
                        label = "Nhóm thường xuyên",
                        value = regularText,
                        onValueChange = { regularText = it },
                        testTag = "target_input_regular",
                        modifier = Modifier.weight(1f),
                    )
                    TargetNumberField(
                        label = "Số báp-tem",
                        value = baptismsText,
                        onValueChange = { baptismsText = it },
                        testTag = "target_input_baptisms",
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Section B: Weekly average targets for 7 meetings
            TargetSectionBox(title = "Chỉ tiêu TB mỗi tuần (7 buổi nhóm)") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TargetNumberField(
                        label = "Cầu nguyện",
                        value = cauNguyenText,
                        onValueChange = { cauNguyenText = it },
                        testTag = "target_input_cau_nguyen",
                        modifier = Modifier.weight(1f),
                    )
                    TargetNumberField(
                        label = "Đi ra Phúc Âm",
                        value = diRaPAmText,
                        onValueChange = { diRaPAmText = it },
                        testTag = "target_input_di_ra_p_am",
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TargetNumberField(
                        label = "Nhóm tư gia",
                        value = ndTGiaText,
                        onValueChange = { ndTGiaText = it },
                        testTag = "target_input_nd_t_gia",
                        modifier = Modifier.weight(1f),
                    )
                    TargetNumberField(
                        label = "Nhóm tổ nhỏ",
                        value = toNhoText,
                        onValueChange = { toNhoText = it },
                        testTag = "target_input_to_nho",
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TargetNumberField(
                        label = "Nhóm Bàn-Chúa",
                        value = banChuaText,
                        onValueChange = { banChuaText = it },
                        testTag = "target_input_ban_chua",
                        modifier = Modifier.weight(1f),
                    )
                    TargetNumberField(
                        label = "Nói tiên tri",
                        value = ntTriText,
                        onValueChange = { ntTriText = it },
                        testTag = "target_input_nt_tri",
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                TargetNumberField(
                    label = "Đọc NCSS",
                    value = ncssText,
                    onValueChange = { ncssText = it },
                    testTag = "target_input_ncss",
                    modifier = Modifier.fillMaxWidth(0.49f),
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Gợi ý: Nhập 0 nếu không muốn đặt mục tiêu cho hạng mục đó.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("target_cancel_button"),
                ) {
                    Text("Hủy")
                }
                Button(
                    onClick = {
                        val saved = AttendanceTargets(
                            totalMembers = parseTarget(totalMembersText),
                            cauNguyen = parseTarget(cauNguyenText),
                            diRaPAm = parseTarget(diRaPAmText),
                            ndTGia = parseTarget(ndTGiaText),
                            toNho = parseTarget(toNhoText),
                            banChua = parseTarget(banChuaText),
                            ntTri = parseTarget(ntTriText),
                            ncss = parseTarget(ncssText),
                            regularMembers = parseTarget(regularText),
                            baptisms = parseTarget(baptismsText),
                        )
                        onSave(saved, saveMonthOnly)
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1.4f)
                        .height(48.dp)
                        .testTag("target_save_button"),
                ) {
                    Text(
                        text = if (saveMonthOnly) "Lưu cho T$selectedMonth/$selectedYear" else "Lưu mục tiêu",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun TargetSectionBox(
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, BorderHairline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
private fun TargetNumberField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { next ->
            if (next.length <= 5 && next.all(Char::isDigit)) {
                onValueChange(next)
            }
        },
        label = {
            Text(
                text = label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.testTag(testTag),
    )
}
