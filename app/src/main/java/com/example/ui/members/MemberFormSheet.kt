package com.example.ui.members

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.Member
import com.example.ui.components.groupColorFor
import com.example.ui.theme.BorderHairline
import com.example.util.VietnameseUtils

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MemberFormSheet(
    editingMember: Member?,
    availableGroups: List<Int>,
    onDismiss: () -> Unit,
    onSave: (
        lastName: String,
        firstName: String,
        groupNumber: Int,
        birthYear: Int,
        gender: String,
        category: String,
        isNew: Boolean,
        note: String,
        baptismDate: String,
        occupation: String,
    ) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var lastName by remember(editingMember) { mutableStateOf(editingMember?.lastName ?: "") }
    var firstName by remember(editingMember) { mutableStateOf(editingMember?.firstName ?: "") }
    var groupNumber by remember(editingMember) { mutableIntStateOf(editingMember?.groupNumber ?: 1) }
    var birthYearText by remember(editingMember) {
        mutableStateOf((editingMember?.birthYear ?: 2004).toString())
    }
    var gender by remember(editingMember) { mutableStateOf(editingMember?.gender ?: "Nam") }
    var category by remember(editingMember) { mutableStateOf(editingMember?.category ?: "SV2") }
    var isNew by remember(editingMember) { mutableStateOf(editingMember?.isNew ?: false) }
    var baptismDate by remember(editingMember) { mutableStateOf(editingMember?.baptismDate ?: "") }
    var occupation by remember(editingMember) { mutableStateOf(editingMember?.occupation ?: "") }
    var note by remember(editingMember) { mutableStateOf(editingMember?.note ?: "") }

    val parsedYear = birthYearText.toIntOrNull()
    val validYear = parsedYear != null && parsedYear in 1920..VietnameseUtils.currentYear()
    val canSave = lastName.isNotBlank() && firstName.isNotBlank() && validYear && category.isNotBlank()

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
                text = if (editingMember == null) "Thêm thành viên mới" else "Sửa thông tin thành viên",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = lastName,
                    onValueChange = { lastName = it },
                    label = { Text("Họ và tên lót") },
                    placeholder = { Text("VD: Nguyễn Thị") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1.45f)
                        .testTag("member_last_name_input"),
                )
                OutlinedTextField(
                    value = firstName,
                    onValueChange = { firstName = it },
                    label = { Text("Tên") },
                    placeholder = { Text("VD: An") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("member_first_name_input"),
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top,
            ) {
                OutlinedTextField(
                    value = birthYearText,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) birthYearText = it },
                    label = { Text("Năm sinh") },
                    supportingText = {
                        Text(
                            if (validYear) "Tuổi: ${VietnameseUtils.ageFromBirthYear(parsedYear!!)}"
                            else "Nhập năm hợp lệ"
                        )
                    },
                    isError = birthYearText.isNotEmpty() && !validYear,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("member_birth_year_input"),
                )
                Column(modifier = Modifier.weight(1.1f)) {
                    Text(
                        text = "Giới tính",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        listOf("Nam", "Nữ").forEachIndexed { idx, option ->
                            SegmentedButton(
                                selected = gender == option,
                                onClick = { gender = option },
                                shape = SegmentedButtonDefaults.itemShape(index = idx, count = 2),
                                modifier = Modifier.testTag("member_gender_${option.lowercase()}"),
                            ) {
                                Text(option)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Tổ sinh hoạt",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                availableGroups.forEach { group ->
                    val accent = groupColorFor(group)
                    val isSelected = groupNumber == group
                    FilterChip(
                        selected = isSelected,
                        onClick = { groupNumber = group },
                        label = { Text(VietnameseUtils.groupLabel(group)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accent.copy(alpha = 0.16f),
                            selectedLabelColor = accent,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            selectedBorderColor = accent.copy(alpha = 0.55f),
                        ),
                        modifier = Modifier.testTag("member_form_group_$group"),
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Phân loại (TN + TNSV)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                VietnameseUtils.allCategoryOptions.forEach { option ->
                    FilterChip(
                        selected = category == option,
                        onClick = { category = option },
                        label = { Text(option) },
                        modifier = Modifier.testTag("member_form_cat_${option.lowercase()}"),
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, BorderHairline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            text = "Thành viên mới",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Hiển thị nhãn \"Mới\" để dễ quan tâm",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = isNew,
                        onCheckedChange = { isNew = it },
                        modifier = Modifier.testTag("member_form_is_new_switch"),
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = baptismDate,
                    onValueChange = { baptismDate = it },
                    label = { Text("Ngày báp-tem") },
                    placeholder = { Text("dd/MM/yyyy") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("member_form_baptism_date"),
                )
                OutlinedTextField(
                    value = occupation,
                    onValueChange = { occupation = it },
                    label = { Text("Nghề nghiệp") },
                    placeholder = { Text("Sinh viên...") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("member_form_occupation"),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Ghi chú (tùy chọn)") },
                singleLine = false,
                maxLines = 2,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("member_form_note"),
            )

            Spacer(modifier = Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("member_form_cancel"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text(stringResource(R.string.cancel))
                }
                Button(
                    onClick = {
                        onSave(
                            lastName.trim(),
                            firstName.trim(),
                            groupNumber,
                            parsedYear!!,
                            gender,
                            category,
                            isNew,
                            note.trim(),
                            baptismDate.trim(),
                            occupation.trim(),
                        )
                    },
                    enabled = canSave,
                    modifier = Modifier
                        .weight(1.4f)
                        .height(48.dp)
                        .testTag("member_form_save"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text(stringResource(R.string.save))
                }
            }

            if (editingMember != null && onDelete != null) {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onDelete,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("member_form_delete_button"),
                ) {
                    Text(
                        text = "Xóa thành viên này",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}
