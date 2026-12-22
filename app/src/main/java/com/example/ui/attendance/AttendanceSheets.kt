package com.example.ui.attendance

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.MeetingType
import com.example.data.local.Member
import com.example.data.local.WeeklyAttendance
import com.example.ui.components.CategoryBadge
import com.example.ui.components.GroupBadge
import com.example.ui.components.MemberAvatar
import com.example.ui.components.NewMemberBadge
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.EmeraldSoftSurface
import com.example.util.VietnameseUtils
import com.example.util.WeekInfo

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemberWeekAttendanceSheet(
    member: Member,
    week: WeekInfo,
    initialRecord: WeeklyAttendance?,
    monthlyTotal: Int,
    onDismiss: () -> Unit,
    onSave: (WeeklyAttendance) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var draft by remember(member.id, week, initialRecord) {
        mutableStateOf(
            initialRecord ?: WeeklyAttendance(
                memberId = member.id,
                year = week.year,
                month = week.month,
                weekOfMonth = week.weekOfMonth,
                weekStartDate = week.startDate,
                weekEndDate = week.endDate,
            )
        )
    }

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
                .padding(bottom = 20.dp),
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                MemberAvatar(
                    lastName = member.lastName,
                    firstName = member.firstName,
                    groupNumber = member.groupNumber,
                    size = 48.dp,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = member.fullName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (member.isNew) {
                            Spacer(modifier = Modifier.width(6.dp))
                            NewMemberBadge()
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        GroupBadge(member.groupNumber)
                        CategoryBadge(member.category)
                        Text(
                            text = "${member.gender} • ${VietnameseUtils.ageFromBirthYear(member.birthYear)}t",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Week info pill + count
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "Tuần ${week.weekOfMonth} • Tháng ${week.month}/${week.year}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "${week.rangeLabel} • N. T. Xuyên tháng: $monthlyTotal",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text(
                            text = "${draft.countPresent()}/7 buổi",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Quick mark all / clear all buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextButton(
                    onClick = {
                        draft = draft.withMeetingsValue(MeetingType.entries.toSet(), true)
                    },
                    modifier = Modifier.testTag("sheet_mark_all_week"),
                ) {
                    Text("Tick cả 7 buổi")
                }
                TextButton(
                    onClick = {
                        draft = draft.withMeetingsValue(MeetingType.entries.toSet(), false)
                    },
                    modifier = Modifier.testTag("sheet_clear_all_week"),
                ) {
                    Text(
                        text = "Bỏ chọn hết",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // 7 Meeting Toggles
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MeetingType.entries.forEach { meeting ->
                    val checked = draft.isPresent(meeting)
                    Surface(
                        onClick = { draft = draft.withMeetingValue(meeting, !checked) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (checked) EmeraldSoftSurface else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (checked) EmeraldAccent.copy(alpha = 0.45f) else BorderHairline,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sheet_meeting_${meeting.name.lowercase()}"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (checked) EmeraldAccent
                                            else MaterialTheme.colorScheme.surfaceContainer
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (checked) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    } else {
                                        Text(
                                            text = "0",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = meeting.displayName,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Switch(
                                checked = checked,
                                onCheckedChange = { draft = draft.withMeetingValue(meeting, it) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                    checkedTrackColor = EmeraldAccent,
                                ),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("sheet_cancel_button"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text(stringResource(R.string.cancel))
                }
                Button(
                    onClick = { onSave(draft) },
                    modifier = Modifier
                        .weight(1.4f)
                        .height(48.dp)
                        .testTag("sheet_save_button"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text("Lưu (${draft.countPresent()}/7)")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatchMeetingPickerSheet(
    selectedMemberCount: Int,
    defaultMeeting: MeetingType,
    week: WeekInfo,
    onDismiss: () -> Unit,
    onApply: (Set<MeetingType>, Boolean) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var chosenMeetings by remember { mutableStateOf(setOf(defaultMeeting)) }
    var markPresent by remember { mutableStateOf(true) }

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
                .padding(bottom = 20.dp),
        ) {
            Text(
                text = "Điểm danh hàng loạt",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Áp dụng cho $selectedMemberCount người đang chọn • Tuần ${week.weekOfMonth} (${week.rangeLabel})",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Mode toggle: Mark Present (1) vs Clear Mark (0)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = markPresent,
                    onClick = { markPresent = true },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    modifier = Modifier.testTag("batch_mode_present"),
                ) {
                    Text(
                        text = stringResource(R.string.mark_present),
                        maxLines = 1,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
                SegmentedButton(
                    selected = !markPresent,
                    onClick = { markPresent = false },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.RemoveCircleOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    modifier = Modifier.testTag("batch_mode_clear"),
                ) {
                    Text(
                        text = stringResource(R.string.clear_mark),
                        maxLines = 1,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Chọn 1 hoặc nhiều buổi nhóm:",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                TextButton(
                    onClick = {
                        chosenMeetings = if (chosenMeetings.size == MeetingType.entries.size) {
                            emptySet()
                        } else {
                            MeetingType.entries.toSet()
                        }
                    },
                    modifier = Modifier.testTag("batch_toggle_all_meetings"),
                ) {
                    Text(
                        if (chosenMeetings.size == MeetingType.entries.size) "Bỏ chọn" else "Chọn cả 7"
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MeetingType.entries.forEach { meeting ->
                    val isSelected = meeting in chosenMeetings
                    Surface(
                        onClick = {
                            chosenMeetings = if (isSelected) {
                                chosenMeetings - meeting
                            } else {
                                chosenMeetings + meeting
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = when {
                            isSelected && markPresent -> EmeraldSoftSurface
                            isSelected && !markPresent -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
                            else -> MaterialTheme.colorScheme.surface
                        },
                        border = BorderStroke(
                            1.dp,
                            when {
                                isSelected && markPresent -> EmeraldAccent.copy(alpha = 0.5f)
                                isSelected && !markPresent -> MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                                else -> BorderHairline
                            },
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("batch_meeting_${meeting.name.lowercase()}"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = isSelected,
                                onCheckedChange = {
                                    chosenMeetings = if (it) {
                                        chosenMeetings + meeting
                                    } else {
                                        chosenMeetings - meeting
                                    }
                                },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = if (markPresent) EmeraldAccent else MaterialTheme.colorScheme.error,
                                ),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = meeting.displayName,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("batch_cancel_button"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text(stringResource(R.string.cancel))
                }
                Button(
                    onClick = { onApply(chosenMeetings, markPresent) },
                    enabled = chosenMeetings.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (markPresent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier
                        .weight(1.6f)
                        .height(48.dp)
                        .testTag("batch_apply_button"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text(
                        text = if (markPresent) {
                            "Áp dụng (${chosenMeetings.size} buổi)"
                        } else {
                            "Xóa dấu (${chosenMeetings.size} buổi)"
                        },
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonthWeekPickerSheet(
    selectedYear: Int,
    selectedMonth: Int,
    weeksInMonth: List<WeekInfo>,
    selectedWeek: WeekInfo,
    onShiftMonth: (Int) -> Unit,
    onSelectWeek: (WeekInfo) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = "Chọn Tháng & Tuần",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(14.dp))

            // Month switcher bar
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(
                        onClick = { onShiftMonth(-1) },
                        modifier = Modifier.testTag("picker_prev_month"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = stringResource(R.string.cd_prev_month),
                        )
                    }
                    Text(
                        text = "Tháng $selectedMonth / $selectedYear",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    IconButton(
                        onClick = { onShiftMonth(1) },
                        modifier = Modifier.testTag("picker_next_month"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = stringResource(R.string.cd_next_month),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                weeksInMonth.forEach { week ->
                    val isSelected = week.year == selectedWeek.year &&
                        week.month == selectedWeek.month &&
                        week.weekOfMonth == selectedWeek.weekOfMonth
                    Surface(
                        onClick = {
                            onSelectWeek(week)
                            onDismiss()
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) MaterialTheme.colorScheme.primary else BorderHairline,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("picker_week_${week.weekOfMonth}"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(
                                    text = "Tuần ${week.weekOfMonth}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Từ ${week.startDate} đến ${week.endDate}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
