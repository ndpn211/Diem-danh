package com.example.ui.members

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PeopleOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.Member
import com.example.ui.components.CategoryBadge
import com.example.ui.components.EmptyStateView
import com.example.ui.components.GroupBadge
import com.example.ui.components.SearchInputField
import com.example.ui.components.groupColorFor
import com.example.ui.theme.AmberSecondary
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.EmeraldAccent
import com.example.ui.viewmodel.MainUiState
import com.example.ui.viewmodel.MemberMonthlyRow
import com.example.util.VietnameseUtils

@Composable
fun MembersScreen(
    uiState: MainUiState,
    onSelectGroup: (Int?) -> Unit,
    onSelectCategory: (String) -> Unit,
    onSearchChange: (String) -> Unit,
    onAddMember: (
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
    onUpdateMember: (Member) -> Unit,
    onDeleteMember: (Member) -> Unit,
    onDeleteMembers: (Set<Int>) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showFormSheet by remember { mutableStateOf(false) }
    var editingMember by remember { mutableStateOf<Member?>(null) }
    var memberToDelete by remember { mutableStateOf<Member?>(null) }
    var selectedIds by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var showBatchDeleteConfirm by remember { mutableStateOf(false) }

    // Keep selection pruned to existing members
    val allMemberIds = remember(uiState.allMembers) { uiState.allMembers.map { it.id }.toSet() }
    LaunchedEffect(allMemberIds) {
        val pruned = selectedIds.intersect(allMemberIds)
        if (pruned.size != selectedIds.size) {
            selectedIds = pruned
        }
    }

    val visibleIds = remember(uiState.filteredMembersTabRows) {
        uiState.filteredMembersTabRows.map { it.member.id }.toSet()
    }
    val allVisibleSelected = visibleIds.isNotEmpty() && visibleIds.all { it in selectedIds }

    if (selectedIds.isNotEmpty()) {
        BackHandler { selectedIds = emptySet() }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header with "Chọn tất cả" button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 10.dp, top = 6.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.tab_members),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = if (selectedIds.isNotEmpty()) {
                            "Đã chọn ${selectedIds.size} thành viên"
                        } else {
                            val newCount = uiState.allMembers.count { it.isNew }
                            "T${uiState.selectedMonth}/${uiState.selectedYear} • ${uiState.filteredMembersTabRows.size}/${uiState.allMembers.size} người • $newCount mới"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = if (selectedIds.isNotEmpty()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                FilledTonalButton(
                    onClick = {
                        selectedIds = if (allVisibleSelected) {
                            selectedIds - visibleIds
                        } else {
                            selectedIds + visibleIds
                        }
                    },
                    enabled = visibleIds.isNotEmpty(),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("members_select_all_button"),
                ) {
                    Icon(
                        imageVector = if (allVisibleSelected) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                        contentDescription = if (allVisibleSelected) "Bỏ chọn tất cả" else "Chọn tất cả",
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (allVisibleSelected) "Bỏ chọn hết" else stringResource(R.string.select_all),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                    )
                }
            }

            // Group Filter Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilterChip(
                    selected = uiState.membersGroupFilter == null,
                    onClick = { onSelectGroup(null) },
                    label = { Text(stringResource(R.string.filter_all)) },
                    modifier = Modifier.testTag("members_group_all"),
                )
                uiState.availableGroups.forEach { groupNum ->
                    val accent = groupColorFor(groupNum)
                    val isSelected = uiState.membersGroupFilter == groupNum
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
                        modifier = Modifier.testTag("members_group_$groupNum"),
                    )
                }
            }

            // Category (TN + TNSV) Filter Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                VietnameseUtils.categoryFilterOptions.forEach { cat ->
                    val selected = uiState.membersCategoryFilter == cat
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectCategory(cat) },
                        label = {
                            Text(if (cat == "Tất cả") "Mọi loại" else cat)
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        ),
                        modifier = Modifier.testTag("members_cat_${cat.lowercase()}"),
                    )
                }
            }

            // Search Field
            SearchInputField(
                query = uiState.membersSearchQuery,
                onQueryChange = onSearchChange,
                placeholder = stringResource(R.string.search_placeholder),
                testTag = "members_search_input",
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )

            // 2-Column Member Grid with leading Checkbox on every item
            if (uiState.filteredMembersTabRows.isEmpty()) {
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
                            top = 4.dp,
                            bottom = if (selectedIds.isNotEmpty()) 104.dp else 92.dp,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(
                            items = uiState.filteredMembersTabRows,
                            key = { it.member.id },
                        ) { row ->
                            val isSelected = row.member.id in selectedIds
                            MemberGridTile(
                                row = row,
                                isSelected = isSelected,
                                onToggleSelect = {
                                    selectedIds = if (isSelected) {
                                        selectedIds - row.member.id
                                    } else {
                                        selectedIds + row.member.id
                                    }
                                },
                                onClick = {
                                    if (selectedIds.isNotEmpty()) {
                                        selectedIds = if (isSelected) {
                                            selectedIds - row.member.id
                                        } else {
                                            selectedIds + row.member.id
                                        }
                                    } else {
                                        editingMember = row.member
                                        showFormSheet = true
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }

        // FAB to add a new member (hidden while batch delete bar is active)
        AnimatedVisibility(
            visible = selectedIds.isEmpty(),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 16.dp),
        ) {
            FloatingActionButton(
                onClick = {
                    editingMember = null
                    showFormSheet = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.testTag("add_member_fab"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.cd_add_member),
                )
            }
        }

        // Prominent Batch Delete Action Bar when >= 1 member selected
        AnimatedVisibility(
            visible = selectedIds.isNotEmpty(),
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Surface(
                color = MaterialTheme.colorScheme.onBackground,
                contentColor = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(18.dp),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("members_batch_action_bar"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 6.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        IconButton(
                            onClick = { selectedIds = emptySet() },
                            modifier = Modifier.testTag("members_clear_selection_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.clear_selection),
                                tint = MaterialTheme.colorScheme.surface,
                            )
                        }
                        Text(
                            text = "Đã chọn ${selectedIds.size}",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.surface,
                            maxLines = 1,
                        )
                    }

                    Button(
                        onClick = { showBatchDeleteConfirm = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = Color.White,
                        ),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("members_delete_selected_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Xóa đã chọn (${selectedIds.size})",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }

    if (showFormSheet) {
        MemberFormSheet(
            editingMember = editingMember,
            availableGroups = uiState.availableGroups,
            onDismiss = {
                showFormSheet = false
                editingMember = null
            },
            onSave = { lastName, firstName, groupNumber, birthYear, gender, category, isNew, note, baptismDate, occupation ->
                val currentEditing = editingMember
                if (currentEditing == null) {
                    onAddMember(
                        lastName,
                        firstName,
                        groupNumber,
                        birthYear,
                        gender,
                        category,
                        isNew,
                        note,
                        baptismDate,
                        occupation,
                    )
                } else {
                    onUpdateMember(
                        currentEditing.copy(
                            lastName = lastName,
                            firstName = firstName,
                            groupNumber = groupNumber,
                            birthYear = birthYear,
                            gender = gender,
                            category = category,
                            isNew = isNew,
                            note = note,
                            baptismDate = baptismDate,
                            occupation = occupation,
                        )
                    )
                }
                showFormSheet = false
                editingMember = null
            },
            onDelete = editingMember?.let { target ->
                {
                    showFormSheet = false
                    editingMember = null
                    memberToDelete = target
                }
            },
        )
    }

    memberToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { memberToDelete = null },
            title = { Text("Xóa thành viên?") },
            text = {
                Text(
                    "Bạn có chắc chắn muốn xóa ${target.fullName} (${VietnameseUtils.groupLabel(target.groupNumber)})? " +
                        "Tất cả lịch sử điểm danh của thành viên này cũng sẽ bị xóa."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteMember(target)
                        memberToDelete = null
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier.testTag("confirm_delete_member_button"),
                ) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { memberToDelete = null },
                    modifier = Modifier.testTag("cancel_delete_member_button"),
                ) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showBatchDeleteConfirm && selectedIds.isNotEmpty()) {
        val count = selectedIds.size
        AlertDialog(
            onDismissRequest = { showBatchDeleteConfirm = false },
            title = { Text("Xóa $count thành viên đã chọn?") },
            text = {
                Text(
                    "Thao tác này sẽ xóa $count thành viên cùng toàn bộ dữ liệu điểm danh và chăm sóc liên quan. Bạn có chắc chắn muốn tiếp tục không?"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val toDelete = selectedIds
                        selectedIds = emptySet()
                        showBatchDeleteConfirm = false
                        onDeleteMembers(toDelete)
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier.testTag("confirm_batch_delete_members_button"),
                ) {
                    Text("Xóa ($count)")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showBatchDeleteConfirm = false },
                    modifier = Modifier.testTag("cancel_batch_delete_members_button"),
                ) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun MemberGridTile(
    row: MemberMonthlyRow,
    isSelected: Boolean,
    onToggleSelect: () -> Unit,
    onClick: () -> Unit,
) {
    val member = row.member
    val groupAccent = groupColorFor(member.groupNumber)
    val bgColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        label = "member_tile_bg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.error else BorderHairline,
        label = "member_tile_border",
    )

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        border = BorderStroke(if (isSelected) 1.4.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag("directory_member_card_${member.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(3.5.dp)
                    .fillMaxHeight()
                    .background(if (isSelected) MaterialTheme.colorScheme.error else groupAccent.copy(alpha = 0.7f)),
            )

            // Leading checkbox (guaranteed >= 48dp touch area)
            Checkbox(
                checked = isSelected,
                onCheckedChange = { onToggleSelect() },
                colors = CheckboxDefaults.colors(
                    checkedColor = MaterialTheme.colorScheme.error,
                    uncheckedColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                ),
                modifier = Modifier.testTag("member_dir_checkbox_${member.id}"),
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 7.dp, top = 6.dp, bottom = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = member.fullName,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 12.5.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        softWrap = true,
                        modifier = Modifier.weight(1f),
                    )
                    if (member.isNew) {
                        Spacer(modifier = Modifier.width(3.dp))
                        Box(
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(AmberSecondary),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        GroupBadge(member.groupNumber)
                        CategoryBadge(member.category)
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (row.monthlyTotal > 0) {
                            EmeraldAccent.copy(alpha = 0.14f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                    ) {
                        Text(
                            text = "${row.monthlyTotal}b",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = if (row.monthlyTotal > 0) {
                                EmeraldAccent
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
