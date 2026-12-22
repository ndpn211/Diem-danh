package com.example.ui.attendance

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.PeopleOutline
import androidx.compose.material.icons.rounded.PlaylistAddCheck
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.MeetingType
import com.example.data.local.Member
import com.example.data.local.WeeklyAttendance
import com.example.ui.components.CategoryBadge
import com.example.ui.components.EmptyStateView
import com.example.ui.components.GroupBadge
import com.example.ui.components.SearchInputField
import com.example.ui.components.groupColorFor
import com.example.ui.theme.AmberSecondary
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.EmeraldSoftSurface
import com.example.ui.viewmodel.MainUiState
import com.example.util.VietnameseUtils
import com.example.util.WeekInfo

@Composable
fun AttendanceScreen(
    uiState: MainUiState,
    onShiftWeek: (Int) -> Unit,
    onShiftMonth: (Int) -> Unit,
    onSelectWeek: (WeekInfo) -> Unit,
    onSelectMeeting: (MeetingType) -> Unit,
    onSelectGroup: (Int?) -> Unit,
    onSearchChange: (String) -> Unit,
    onToggleSingle: (Member) -> Unit,
    onSaveFullWeek: (Int, WeeklyAttendance) -> Unit,
    onToggleMultiSelectMode: () -> Unit,
    onStartMultiSelectWith: (Int) -> Unit,
    onToggleMemberSelection: (Int) -> Unit,
    onSelectAllVisible: () -> Unit,
    onClearSelection: () -> Unit,
    onExitMultiSelect: () -> Unit,
    onQuickBatchCheckIn: () -> Unit,
    onApplyBatchAttendance: (List<Int>, Set<MeetingType>, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    var editingMember by remember { mutableStateOf<Member?>(null) }
    var showBatchPicker by remember { mutableStateOf(false) }
    var showMonthWeekPicker by remember { mutableStateOf(false) }

    if (uiState.isMultiSelectMode) {
        BackHandler { onExitMultiSelect() }
    }

    val meetingCounts = remember(uiState.allMembers, uiState.weekAttendanceByMember) {
        MeetingType.entries.associateWith { meeting ->
            uiState.allMembers.count { m ->
                uiState.weekAttendanceByMember[m.id]?.isPresent(meeting) == true
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // --- Top Bar (Normal vs Multi-select) ---
            AnimatedContent(
                targetState = uiState.isMultiSelectMode,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "attendance_top_bar",
            ) { multiMode ->
                if (multiMode) {
                    MultiSelectTopBar(
                        selectedCount = uiState.selectedMemberIds.size,
                        allVisibleSelected = uiState.filteredAttendanceMembers.isNotEmpty() &&
                            uiState.filteredAttendanceMembers.all { it.id in uiState.selectedMemberIds },
                        onSelectAll = onSelectAllVisible,
                        onClearSelection = onClearSelection,
                        onCancel = onExitMultiSelect,
                    )
                } else {
                    NormalAttendanceTopBar(
                        selectedWeek = uiState.selectedWeek,
                        onOpenPicker = { showMonthWeekPicker = true },
                        onEnterMultiSelect = onToggleMultiSelectMode,
                    )
                }
            }

            // --- Compact Week Switcher ---
            WeekNavigatorStrip(
                week = uiState.selectedWeek,
                onPrevWeek = { onShiftWeek(-1) },
                onNextWeek = { onShiftWeek(1) },
                onOpenPicker = { showMonthWeekPicker = true },
            )

            // --- 7 Meetings Chip Bar ---
            MeetingChipRow(
                selectedMeeting = uiState.selectedMeeting,
                meetingCounts = meetingCounts,
                onSelectMeeting = onSelectMeeting,
            )

            // --- Group Filter Chips ---
            GroupFilterRow(
                groups = uiState.availableGroups,
                selectedGroup = uiState.attendanceGroupFilter,
                onSelectGroup = onSelectGroup,
            )

            // --- Search Box (no-accent supported) ---
            SearchInputField(
                query = uiState.attendanceSearchQuery,
                onQueryChange = onSearchChange,
                placeholder = stringResource(R.string.search_placeholder),
                testTag = "attendance_search_input",
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
            )

            // --- Compact 2-Column Attendance Grid ---
            if (uiState.filteredAttendanceMembers.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Rounded.PeopleOutline,
                    title = stringResource(R.string.empty_members_title),
                    subtitle = stringResource(R.string.empty_members_subtitle),
                    modifier = Modifier.weight(1f),
                )
            } else {
                BoxWithConstraints(modifier = Modifier.weight(1f)) {
                    val columns = when {
                        maxWidth >= 840.dp -> 4
                        maxWidth >= 600.dp -> 3
                        else -> 2
                    }
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columns),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 10.dp,
                            end = 10.dp,
                            top = 2.dp,
                            bottom = if (uiState.isMultiSelectMode) 120.dp else 78.dp,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        items(
                            items = uiState.filteredAttendanceMembers,
                            key = { it.id },
                        ) { member ->
                            val record = uiState.weekAttendanceByMember[member.id]
                            val isPresent = record?.isPresent(uiState.selectedMeeting) == true
                            val isSelected = member.id in uiState.selectedMemberIds

                            AttendanceMemberGridTile(
                                member = member,
                                record = record,
                                isPresent = isPresent,
                                isMultiSelectMode = uiState.isMultiSelectMode,
                                isSelected = isSelected,
                                onCardClick = {
                                    if (uiState.isMultiSelectMode) {
                                        onToggleMemberSelection(member.id)
                                    } else {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onToggleSingle(member)
                                    }
                                },
                                onCardLongClick = {
                                    if (!uiState.isMultiSelectMode) {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onStartMultiSelectWith(member.id)
                                    }
                                },
                                onOpenWeekSheet = { editingMember = member },
                                onToggleSelect = { onToggleMemberSelection(member.id) },
                            )
                        }
                    }
                }
            }
        }

        // --- Bottom Summary Bar (Normal Mode) ---
        AnimatedVisibility(
            visible = !uiState.isMultiSelectMode,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            AttendanceBottomSummaryBar(
                meeting = uiState.selectedMeeting,
                presentAll = uiState.presentCountForSelectedMeetingAll,
                totalAll = uiState.allMembers.size,
                presentFiltered = uiState.presentCountForSelectedMeetingFiltered,
                totalFiltered = uiState.filteredAttendanceMembers.size,
                isFiltered = uiState.attendanceGroupFilter != null ||
                    uiState.attendanceSearchQuery.isNotBlank(),
            )
        }

        // --- Floating Multi-Select Batch Action Bar ---
        AnimatedVisibility(
            visible = uiState.isMultiSelectMode,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            MultiSelectBottomActionBar(
                selectedCount = uiState.selectedMemberIds.size,
                selectedMeeting = uiState.selectedMeeting,
                onQuickCheckIn = onQuickBatchCheckIn,
                onOpenMeetingPicker = { showBatchPicker = true },
            )
        }
    }

    // --- Bottom Sheets ---
    editingMember?.let { member ->
        MemberWeekAttendanceSheet(
            member = member,
            week = uiState.selectedWeek,
            initialRecord = uiState.weekAttendanceByMember[member.id],
            monthlyTotal = uiState.monthlyTotalByMember[member.id] ?: 0,
            onDismiss = { editingMember = null },
            onSave = { updated ->
                onSaveFullWeek(member.id, updated)
                editingMember = null
            },
        )
    }

    if (showBatchPicker && uiState.selectedMemberIds.isNotEmpty()) {
        BatchMeetingPickerSheet(
            selectedMemberCount = uiState.selectedMemberIds.size,
            defaultMeeting = uiState.selectedMeeting,
            week = uiState.selectedWeek,
            onDismiss = { showBatchPicker = false },
            onApply = { meetings, markPresent ->
                showBatchPicker = false
                onApplyBatchAttendance(
                    uiState.selectedMemberIds.toList(),
                    meetings,
                    markPresent,
                )
            },
        )
    }

    if (showMonthWeekPicker) {
        MonthWeekPickerSheet(
            selectedYear = uiState.selectedYear,
            selectedMonth = uiState.selectedMonth,
            weeksInMonth = uiState.weeksInMonth,
            selectedWeek = uiState.selectedWeek,
            onShiftMonth = onShiftMonth,
            onSelectWeek = onSelectWeek,
            onDismiss = { showMonthWeekPicker = false },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AttendanceMemberGridTile(
    member: Member,
    record: WeeklyAttendance?,
    isPresent: Boolean,
    isMultiSelectMode: Boolean,
    isSelected: Boolean,
    onCardClick: () -> Unit,
    onCardLongClick: () -> Unit,
    onOpenWeekSheet: () -> Unit,
    onToggleSelect: () -> Unit,
) {
    val bgColor by animateColorAsState(
        targetValue = when {
            isMultiSelectMode && isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
            isPresent -> EmeraldSoftSurface
            else -> MaterialTheme.colorScheme.surface
        },
        label = "tile_bg",
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isMultiSelectMode && isSelected -> MaterialTheme.colorScheme.primary
            isPresent -> EmeraldAccent.copy(alpha = 0.5f)
            else -> BorderHairline
        },
        label = "tile_border",
    )
    val groupAccent = groupColorFor(member.groupNumber)
    val weeklyCount = record?.countPresent() ?: 0

    val stateDesc = if (isPresent) stringResource(R.string.present) else "Vắng"

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bgColor,
        border = BorderStroke(if ((isMultiSelectMode && isSelected) || isPresent) 1.4.dp else 0.8.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .semantics {
                selected = if (isMultiSelectMode) isSelected else isPresent
                stateDescription = stateDesc
            }
            .combinedClickable(
                onClick = onCardClick,
                onLongClick = onCardLongClick,
            )
            .testTag("member_row_${member.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            // Clean vertical group/status accent bar
            Box(
                modifier = Modifier
                    .width(if (isPresent) 4.dp else 3.dp)
                    .fillMaxHeight()
                    .background(if (isPresent) EmeraldAccent else groupAccent.copy(alpha = 0.6f)),
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 7.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                // Row 1: Full Vietnamese name without abbreviation or ellipsis clipping
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = member.fullName,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = 13.sp,
                                lineHeight = 16.5.sp,
                                fontWeight = if (isPresent) FontWeight.Bold else FontWeight.SemiBold,
                            ),
                            color = if (isPresent) EmeraldPrimary else MaterialTheme.colorScheme.onSurface,
                            softWrap = true,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (member.isNew) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(AmberSecondary),
                            )
                        }
                    }

                    if (isMultiSelectMode) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Box(modifier = Modifier.size(22.dp), contentAlignment = Alignment.Center) {
                            Checkbox(
                                checked = isSelected,
                                onCheckedChange = { onToggleSelect() },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = MaterialTheme.colorScheme.primary,
                                ),
                                modifier = Modifier.testTag("member_select_checkbox_${member.id}"),
                            )
                        }
                    }
                }

                // Row 2: Tổ + Category + compact [x/7▸] week detail button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f, fill = false),
                    ) {
                        GroupBadge(member.groupNumber)
                        CategoryBadge(member.category)
                    }

                    Surface(
                        onClick = onOpenWeekSheet,
                        shape = RoundedCornerShape(6.dp),
                        color = if (weeklyCount > 0) {
                            EmeraldAccent.copy(alpha = 0.16f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        modifier = Modifier.testTag("open_week_sheet_${member.id}"),
                    ) {
                        Text(
                            text = "$weeklyCount/7▸",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = if (weeklyCount > 0) {
                                EmeraldPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NormalAttendanceTopBar(
    selectedWeek: WeekInfo,
    onOpenPicker: () -> Unit,
    onEnterMultiSelect: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 8.dp, top = 4.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onOpenPicker),
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = selectedWeek.headerLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            FilledTonalButton(
                onClick = onEnterMultiSelect,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("toggle_multi_select_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Checklist,
                    contentDescription = stringResource(R.string.cd_multi_select),
                    modifier = Modifier.size(17.dp),
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = "Chọn nhiều",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun MultiSelectTopBar(
    selectedCount: Int,
    allVisibleSelected: Boolean,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onCancel: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onCancel,
                modifier = Modifier.testTag("multi_select_cancel_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cancel),
                    tint = MaterialTheme.colorScheme.onPrimary,
                )
            }
            Text(
                text = "Đã chọn $selectedCount",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.weight(1f),
                maxLines = 1,
            )
            TextButton(
                onClick = if (allVisibleSelected) onClearSelection else onSelectAll,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier.testTag("multi_select_all_button"),
            ) {
                Text(
                    text = if (allVisibleSelected) {
                        stringResource(R.string.clear_selection)
                    } else {
                        stringResource(R.string.select_all)
                    },
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun WeekNavigatorStrip(
    week: WeekInfo,
    onPrevWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onOpenPicker: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, BorderHairline),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 3.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(
                onClick = onPrevWeek,
                modifier = Modifier.testTag("prev_week_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = stringResource(R.string.cd_prev_week),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpenPicker)
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "T${week.month}/${week.year} • Tuần ${week.weekOfMonth} (${week.rangeLabel})",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(
                onClick = onNextWeek,
                modifier = Modifier.testTag("next_week_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = stringResource(R.string.cd_next_week),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun MeetingChipRow(
    selectedMeeting: MeetingType,
    meetingCounts: Map<MeetingType, Int>,
    onSelectMeeting: (MeetingType) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        MeetingType.entries.forEach { meeting ->
            val selected = meeting == selectedMeeting
            val count = meetingCounts[meeting] ?: 0
            Surface(
                onClick = { onSelectMeeting(meeting) },
                shape = RoundedCornerShape(10.dp),
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    1.dp,
                    if (selected) MaterialTheme.colorScheme.primary else BorderHairline,
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("meeting_chip_${meeting.name.lowercase()}"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = meeting.displayName,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.22f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                    ) {
                        Text(
                            text = count.toString(),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (selected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupFilterRow(
    groups: List<Int>,
    selectedGroup: Int?,
    onSelectGroup: (Int?) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        FilterChip(
            selected = selectedGroup == null,
            onClick = { onSelectGroup(null) },
            label = { Text(stringResource(R.string.filter_all)) },
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
            modifier = Modifier.testTag("att_group_filter_all"),
        )
        groups.forEach { groupNum ->
            val accent = groupColorFor(groupNum)
            val isSelected = selectedGroup == groupNum
            FilterChip(
                selected = isSelected,
                onClick = { onSelectGroup(groupNum) },
                label = { Text(VietnameseUtils.groupLabel(groupNum)) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = accent.copy(alpha = 0.16f),
                    selectedLabelColor = accent,
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = isSelected,
                    selectedBorderColor = accent.copy(alpha = 0.5f),
                ),
                modifier = Modifier.testTag("att_group_filter_$groupNum"),
            )
        }
    }
}

@Composable
private fun AttendanceBottomSummaryBar(
    meeting: MeetingType,
    presentAll: Int,
    totalAll: Int,
    presentFiltered: Int,
    totalFiltered: Int,
    isFiltered: Boolean,
) {
    val progress = if (totalAll > 0) presentAll.toFloat() / totalAll else 0f
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        shadowElevation = 6.dp,
        border = BorderStroke(1.dp, BorderHairline),
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 7.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = meeting.displayName,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (isFiltered) {
                            "Đang lọc: $presentFiltered/$totalFiltered người có mặt"
                        } else {
                            "Chạm ô để điểm danh • Giữ chọn nhiều • [x/7▸] cả tuần"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = "$presentAll",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = " / $totalAll",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 2.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(5.dp))
            LinearProgressIndicator(
                progress = { progress },
                color = EmeraldAccent,
                trackColor = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(4.dp)),
            )
        }
    }
}

@Composable
private fun MultiSelectBottomActionBar(
    selectedCount: Int,
    selectedMeeting: MeetingType,
    onQuickCheckIn: () -> Unit,
    onOpenMeetingPicker: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.onBackground,
        contentColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        shadowElevation = 10.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Text(
                text = "Đã chọn $selectedCount người",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.surface,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onQuickCheckIn,
                    enabled = selectedCount > 0,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldAccent,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("batch_quick_checkin_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DoneAll,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.quick_check_in),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
                FilledTonalButton(
                    onClick = onOpenMeetingPicker,
                    enabled = selectedCount > 0,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("batch_choose_meetings_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlaylistAddCheck,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.choose_meetings),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
            if (selectedCount > 0) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Điểm danh nhanh áp dụng cho: ${selectedMeeting.displayName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
