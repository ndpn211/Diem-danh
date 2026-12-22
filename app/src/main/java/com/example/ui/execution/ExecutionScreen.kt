package com.example.ui.execution

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.Member
import com.example.ui.components.EmptyStateView
import com.example.ui.theme.AmberSecondary
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.EmeraldPrimaryContainer
import com.example.ui.theme.EmeraldSoftSurface
import com.example.ui.viewmodel.MainUiState
import com.example.util.VietnameseUtils

@Composable
fun ExecutionScreen(
    uiState: MainUiState,
    executionState: ExecutionUiState,
    onShiftWeek: (Int) -> Unit,
    onSelectStatusFilter: (CareStatusFilter) -> Unit,
    onSelectGroupFilter: (Int?) -> Unit,
    onToggleDone: (CareCardItem) -> Unit,
    onUpdateCareDetails: (CareCardItem, String, String, String) -> Unit,
    onAddManualCareMember: (Member, String, String, String) -> Unit,
    onRemoveCareAction: (CareCardItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    var editingItem by remember { mutableStateOf<CareCardItem?>(null) }
    var showAddManualSheet by remember { mutableStateOf(false) }

    val week = uiState.selectedWeek
    val progressRatio = if (executionState.totalInScope > 0) {
        executionState.doneInScope.toFloat() / executionState.totalInScope
    } else 0f

    Column(modifier = modifier.fillMaxSize()) {
        // Header + "+ Thêm thủ công"
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.tab_execution),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = if (executionState.evaluatedWeekNumber != null && executionState.heldMeetingCount > 0) {
                        "Tự lọc thành viên vắng ≥ 1 buổi (Tuần ${executionState.evaluatedWeekNumber})"
                    } else {
                        "Tự lọc thành viên vắng ≥ 1 buổi trong tuần"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FilledTonalButton(
                onClick = { showAddManualSheet = true },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier.testTag("add_manual_care_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.PersonAdd,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Thêm thủ công",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                )
            }
        }

        // Week Navigator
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
                    onClick = { onShiftWeek(-1) },
                    modifier = Modifier.testTag("execution_prev_week"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = stringResource(R.string.cd_prev_week),
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Tuần ${week.weekOfMonth} • Tháng ${week.month}/${week.year}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = week.rangeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = { onShiftWeek(1) },
                    modifier = Modifier.testTag("execution_next_week"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = stringResource(R.string.cd_next_week),
                    )
                }
            }
        }

        // Weekly Progress Summary Bar
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = EmeraldSoftSurface,
            border = BorderStroke(1.dp, EmeraldPrimaryContainer),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .testTag("execution_progress_card"),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val scopeSuffix = executionState.groupFilter?.let {
                        " (${VietnameseUtils.groupLabel(it)})"
                    } ?: " tuần này"
                    Text(
                        text = "Đã thực hiện ${executionState.doneInScope} / ${executionState.totalInScope} người$scopeSuffix",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = EmeraldPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    val pct = (progressRatio * 100).toInt()
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = EmeraldPrimaryContainer,
                    ) {
                        Text(
                            text = "$pct%",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = EmeraldPrimary,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }
                LinearProgressIndicator(
                    progress = { progressRatio },
                    color = EmeraldAccent,
                    trackColor = EmeraldPrimaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(4.dp)),
                )
            }
        }

        // Status filter chips: Cần quan tâm | Chưa thực hiện | Đã hoàn thành | Đã đi nhóm lại
        val pendingCount = (executionState.totalInScope - executionState.doneInScope).coerceAtLeast(0)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CareStatusFilter.entries.forEach { filter ->
                val count = when (filter) {
                    CareStatusFilter.ALL -> executionState.totalInScope
                    CareStatusFilter.PENDING -> pendingCount
                    CareStatusFilter.DONE -> executionState.doneInScope
                    CareStatusFilter.RETURNED -> executionState.returnedInScope
                }
                FilterChip(
                    selected = executionState.statusFilter == filter,
                    onClick = { onSelectStatusFilter(filter) },
                    label = {
                        Text(
                            text = "${filter.label} ($count)",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier.testTag("care_status_chip_${filter.name.lowercase()}"),
                )
            }
        }

        // Optional Group filter chips so group leaders can focus on their group
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 1.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FilterChip(
                selected = executionState.groupFilter == null,
                onClick = { onSelectGroupFilter(null) },
                label = { Text("Tất cả tổ", maxLines = 1) },
                modifier = Modifier.testTag("care_group_chip_all"),
            )
            uiState.availableGroups.forEach { groupNum ->
                FilterChip(
                    selected = executionState.groupFilter == groupNum,
                    onClick = { onSelectGroupFilter(groupNum) },
                    label = { Text(VietnameseUtils.groupLabel(groupNum), maxLines = 1) },
                    modifier = Modifier.testTag("care_group_chip_$groupNum"),
                )
            }
        }

        // Compact per-person Care Sheet with STT
        if (executionState.filteredCareItems.isEmpty()) {
            val (emptyTitle, emptySub) = when (executionState.statusFilter) {
                CareStatusFilter.DONE -> "Chưa có ai hoàn thành" to "Tick dấu hoàn thành bên phải mỗi dòng để ghi nhận tiến độ."
                CareStatusFilter.PENDING -> "Tuyệt vời! Đã hoàn thành hết" to "Không còn thành viên nào chưa được chăm sóc trong bộ lọc này."
                CareStatusFilter.RETURNED -> "Chưa có thành viên đi nhóm lại" to "Thành viên đang theo dõi khi đi nhóm đầy đủ sẽ tự động chuyển vào mục này."
                CareStatusFilter.ALL -> "Không có thành viên vắng buổi" to "Mọi thành viên đều đã đi nhóm đầy đủ hoặc chưa có dữ liệu điểm danh tuần này."
            }
            EmptyStateView(
                icon = Icons.Rounded.TaskAlt,
                title = emptyTitle,
                subtitle = emptySub,
                modifier = Modifier.weight(1f),
            )
        } else {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, BorderHairline),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp),
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Compact Sheet Column Header
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 8.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "STT",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.width(34.dp),
                            )
                            Text(
                                text = "Họ và tên • Lý do / Cách chăm sóc",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 4.dp),
                            )
                            Text(
                                text = "Xong",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.width(48.dp),
                            )
                        }
                    }
                    HorizontalDivider(thickness = 1.dp, color = BorderHairline)

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(bottom = 12.dp),
                    ) {
                        itemsIndexed(
                            items = executionState.filteredCareItems,
                            key = { _, item -> "${item.member.id}_${item.weekStartIso}" },
                        ) { index, item ->
                            CompactCareRow(
                                stt = index + 1,
                                item = item,
                                onToggleDone = { onToggleDone(item) },
                                onEdit = { editingItem = item },
                                onRemoveManual = if (item.isManual && !item.isAutoSuggested) {
                                    { onRemoveCareAction(item) }
                                } else null,
                            )
                            if (index < executionState.filteredCareItems.lastIndex) {
                                HorizontalDivider(thickness = 0.5.dp, color = BorderHairline)
                            }
                        }
                    }
                }
            }
        }
    }

    editingItem?.let { current ->
        CareActionEditorSheet(
            item = current,
            knownAssignees = executionState.knownAssignees,
            onSave = { method, assignee, reason ->
                onUpdateCareDetails(current, method, assignee, reason)
                editingItem = null
            },
            onDismiss = { editingItem = null },
        )
    }

    if (showAddManualSheet) {
        val alreadyListedIds = remember(executionState.allWeekCareItems) {
            executionState.allWeekCareItems.map { it.member.id }.toSet()
        }
        AddManualCareMemberSheet(
            allMembers = uiState.allMembers,
            alreadyListedIds = alreadyListedIds,
            knownAssignees = executionState.knownAssignees,
            onAdd = { member, reason, method, assignee ->
                onAddManualCareMember(member, reason, method, assignee)
                showAddManualSheet = false
            },
            onDismiss = { showAddManualSheet = false },
        )
    }
}

@Composable
private fun CompactCareRow(
    stt: Int,
    item: CareCardItem,
    onToggleDone: () -> Unit,
    onEdit: () -> Unit,
    onRemoveManual: (() -> Unit)?,
) {
    val isResolvedVisual = item.isDone || item.hasReturned
    val rowBg = if (isResolvedVisual) {
        EmeraldSoftSurface.copy(alpha = 0.72f)
    } else {
        MaterialTheme.colorScheme.surface
    }

    val careSummary = buildString {
        if (item.method.isNotBlank()) {
            append(item.method)
            if (item.assignee.isNotBlank()) {
                append(" (${item.assignee})")
            }
        } else if (item.assignee.isNotBlank()) {
            append("PT: ${item.assignee}")
        }
        if (item.isDone && item.completedAt.isNotBlank()) {
            if (isNotEmpty()) append(" • ")
            append(item.completedAt)
        }
    }

    Surface(
        color = rowBg,
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (item.isDone) 0.86f else 1f)
            .testTag("care_card_${item.member.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onEdit)
                .padding(start = 8.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
                .testTag("edit_care_details_${item.member.id}"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // STT column
            Box(
                modifier = Modifier.width(34.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "$stt",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (isResolvedVisual) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }

            // Person + compact summary (2 tight lines)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = item.member.fullName,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    val compactMeta = buildString {
                        append("T${item.member.groupNumber}")
                        if (item.member.category.isNotBlank()) {
                            append("·${item.member.category}")
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (isResolvedVisual) {
                            EmeraldPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        },
                    ) {
                        Text(
                            text = compactMeta,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = if (isResolvedVisual) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                        )
                    }
                }

                // Second line: Reason + Method/Assignee (1 compact annotated line)
                val reasonColor = if (isResolvedVisual) EmeraldPrimary else AmberSecondary
                val detailColor = if (careSummary.isNotBlank()) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
                val secondLine = buildAnnotatedString {
                    withStyle(SpanStyle(color = reasonColor, fontWeight = FontWeight.SemiBold)) {
                        append(item.reason)
                    }
                    withStyle(SpanStyle(color = detailColor)) {
                        append(
                            if (careSummary.isNotBlank()) " • $careSummary"
                            else " • Chạm ghi cách chăm sóc"
                        )
                    }
                }
                Text(
                    text = secondLine,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // Optional remove for manual-only entries (48dp touch target)
            if (onRemoveManual != null) {
                IconButton(
                    onClick = onRemoveManual,
                    modifier = Modifier.testTag("remove_care_${item.member.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Bỏ khỏi danh sách cần quan tâm",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            // 1-tap Done toggle (standard 48dp IconButton touch target)
            IconButton(
                onClick = onToggleDone,
                modifier = Modifier.testTag("toggle_care_done_${item.member.id}"),
            ) {
                Icon(
                    imageVector = if (item.isDone) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = if (item.isDone) "Đã thực hiện" else "Đánh dấu đã thực hiện",
                    tint = if (item.isDone) EmeraldAccent else EmeraldPrimary.copy(alpha = 0.65f),
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}
