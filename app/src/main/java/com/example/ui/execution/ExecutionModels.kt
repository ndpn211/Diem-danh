package com.example.ui.execution

import com.example.data.local.Member

enum class CareStatusFilter(val label: String) {
    ALL("Cần quan tâm"),
    PENDING("Chưa thực hiện"),
    DONE("Đã hoàn thành"),
    RETURNED("Đã đi nhóm lại"),
}

data class CareCardItem(
    val member: Member,
    val weekStartIso: String,
    val reason: String,
    val priority: Int,
    val method: String,
    val assignee: String,
    val isDone: Boolean,
    val completedAt: String,
    val isManual: Boolean,
    val isAutoSuggested: Boolean,
    val hasReturned: Boolean = false,
)

data class ExecutionUiState(
    val statusFilter: CareStatusFilter = CareStatusFilter.ALL,
    val groupFilter: Int? = null,
    val evaluatedWeekNumber: Int? = null,
    val heldMeetingCount: Int = 0,
    val allWeekCareItems: List<CareCardItem> = emptyList(),
    val filteredCareItems: List<CareCardItem> = emptyList(),
    val totalInScope: Int = 0,
    val doneInScope: Int = 0,
    val returnedInScope: Int = 0,
    val knownAssignees: List<String> = emptyList(),
)

object CareQuickSuggestions {
    val METHODS: List<String> = listOf(
        "Gọi điện hỏi thăm",
        "Nhắn tin động viên",
        "Đến thăm trực tiếp",
        "Chở đi nhóm",
        "Mời cà phê",
        "Cầu nguyện cùng",
    )
}
