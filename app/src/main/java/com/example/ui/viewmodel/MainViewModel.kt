package com.example.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.AttendanceSnapshot
import com.example.data.firebase.CareActionsSnapshot
import com.example.data.firebase.FirestoreAttendanceRepository
import com.example.data.firebase.GoalsSnapshot
import com.example.data.firebase.MembersSnapshot
import com.example.data.firebase.WorkspaceAccessState
import com.example.data.firebase.userFriendlyFirestoreMessage
import com.example.data.local.CareAction
import com.example.data.local.LocalGuestStore
import com.example.data.local.MeetingType
import com.example.data.local.Member
import com.example.data.local.WeeklyAttendance
import com.example.data.prefs.AttendanceTargets
import com.example.data.prefs.ExcelExportConfig
import com.example.data.prefs.ExportPreferencesStore
import com.example.data.prefs.TargetComparisonRow
import com.example.data.prefs.TargetPreferencesStore
import com.example.export.ExcelExportResult
import com.example.export.OoxmlXlsxExporter
import com.example.ui.execution.CareCardItem
import com.example.ui.execution.CareStatusFilter
import com.example.ui.execution.ExecutionUiState
import com.example.ui.statistics.QuarterlyReportTableData
import com.example.ui.statistics.StatsPeriodFilter
import com.example.util.NetworkUtils
import com.example.util.VietnameseUtils
import com.example.util.WeekCalendarUtils
import com.example.util.WeekInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

enum class AppTab {
    ATTENDANCE,
    MEMBERS,
    STATISTICS,
    TARGETS,
    EXECUTION,
}

enum class CloudSyncStatus {
    LOCAL_GUEST,
    UNAUTHORIZED_LOCAL,
    ONLINE_SYNCED,
    SYNCING,
    OFFLINE_LOCAL,
}

sealed interface ExcelExportUiState {
    data object Idle : ExcelExportUiState
    data object Exporting : ExcelExportUiState
    data class Success(val result: ExcelExportResult) : ExcelExportUiState
    data class Error(val message: String) : ExcelExportUiState
}

data class SnackbarUndoEvent(
    val message: String,
    val hasUndo: Boolean = false,
)

data class MemberMonthlyRow(
    val member: Member,
    val monthlyTotal: Int,
    val weeklyCount: Int,
)

data class MeetingStat(
    val meeting: MeetingType,
    val totalCheckIns: Int,
    val uniqueMembers: Int,
    val maxPossible: Int,
    val ratio: Float,
)

data class GroupStat(
    val groupNumber: Int,
    val memberCount: Int,
    val totalCheckIns: Int,
    val averagePerMember: Float,
)

data class CategoryStat(
    val categoryGroup: String,
    val memberCount: Int,
    val totalCheckIns: Int,
    val averagePerMember: Float,
)

data class WeeklyTrendPoint(
    val week: WeekInfo,
    val totalCheckIns: Int,
    val uniqueAttendees: Int,
)

data class WeeklyMeetingBreakdown(
    val week: WeekInfo,
    val countsByMeeting: Map<MeetingType, Int>,
    val hasAnyData: Boolean,
)

data class MeetingTwoWeekDelta(
    val meeting: MeetingType,
    val currentCount: Int,
    val prev1Count: Int?,
    val prev2Count: Int?,
) {
    val diffVsPrev1: Int? get() = prev1Count?.let { currentCount - it }
    val pctVsPrev1: Int? get() = prev1Count?.let { base ->
        if (base > 0) (((currentCount - base).toFloat() / base) * 100f).roundToInt()
        else if (currentCount > 0) 100 else 0
    }
    val diffVsPrev2: Int? get() = prev2Count?.let { currentCount - it }
    val pctVsPrev2: Int? get() = prev2Count?.let { base ->
        if (base > 0) (((currentCount - base).toFloat() / base) * 100f).roundToInt()
        else if (currentCount > 0) 100 else 0
    }
}

data class TwoWeekComparisonSummary(
    val currentWeek: WeekInfo,
    val prev1Week: WeekInfo?,
    val prev2Week: WeekInfo?,
    val currentUnique: Int,
    val prev1Unique: Int?,
    val prev2Unique: Int?,
    val currentTotalCheckIns: Int,
    val prev1TotalCheckIns: Int?,
    val prev2TotalCheckIns: Int?,
    val meetingDeltas: List<MeetingTwoWeekDelta>,
) {
    val uniqueDiffVsPrev1: Int? get() = prev1Unique?.let { currentUnique - it }
    val uniquePctVsPrev1: Int? get() = prev1Unique?.let { base ->
        if (base > 0) (((currentUnique - base).toFloat() / base) * 100f).roundToInt()
        else if (currentUnique > 0) 100 else 0
    }
    val uniqueDiffVsPrev2: Int? get() = prev2Unique?.let { currentUnique - it }
    val uniquePctVsPrev2: Int? get() = prev2Unique?.let { base ->
        if (base > 0) (((currentUnique - base).toFloat() / base) * 100f).roundToInt()
        else if (currentUnique > 0) 100 else 0
    }
    val checkInsDiffVsPrev1: Int? get() = prev1TotalCheckIns?.let { currentTotalCheckIns - it }
    val checkInsPctVsPrev1: Int? get() = prev1TotalCheckIns?.let { base ->
        if (base > 0) (((currentTotalCheckIns - base).toFloat() / base) * 100f).roundToInt()
        else if (currentTotalCheckIns > 0) 100 else 0
    }
    val checkInsDiffVsPrev2: Int? get() = prev2TotalCheckIns?.let { currentTotalCheckIns - it }
    val checkInsPctVsPrev2: Int? get() = prev2TotalCheckIns?.let { base ->
        if (base > 0) (((currentTotalCheckIns - base).toFloat() / base) * 100f).roundToInt()
        else if (currentTotalCheckIns > 0) 100 else 0
    }
}

data class MonthlyStatistics(
    val totalMembers: Int = 0,
    val activeMembers: Int = 0,
    val newMembers: Int = 0,
    val totalCheckIns: Int = 0,
    val avgPerMember: Float = 0f,
    val meetingStats: List<MeetingStat> = emptyList(),
    val groupStats: List<GroupStat> = emptyList(),
    val categoryStats: List<CategoryStat> = emptyList(),
    val weeklyTrends: List<WeeklyTrendPoint> = emptyList(),
    val weeklyMeetingBreakdowns: List<WeeklyMeetingBreakdown> = emptyList(),
    val topMembers: List<MemberMonthlyRow> = emptyList(),
    val needsFollowUpMembers: List<MemberMonthlyRow> = emptyList(),
    val targetComparisons: List<TargetComparisonRow> = emptyList(),
    val yearlyTargetComparisons: List<TargetComparisonRow> = emptyList(),
    val twoWeekComparison: TwoWeekComparisonSummary? = null,
)

data class MainUiState(
    val currentTab: AppTab = AppTab.ATTENDANCE,
    val selectedYear: Int = WeekCalendarUtils.defaultSelection().year,
    val selectedMonth: Int = WeekCalendarUtils.defaultSelection().month,
    val weeksInMonth: List<WeekInfo> = WeekCalendarUtils.getWeeksForMonth(
        WeekCalendarUtils.defaultSelection().year,
        WeekCalendarUtils.defaultSelection().month,
    ),
    val selectedWeek: WeekInfo = WeekCalendarUtils.defaultSelection(),
    val selectedMeeting: MeetingType = MeetingType.TO_NHO,
    val attendanceGroupFilter: Int? = null,
    val attendanceSearchQuery: String = "",
    val membersGroupFilter: Int? = null,
    val membersCategoryFilter: String = "Tất cả",
    val membersSearchQuery: String = "",
    val statsCategoryFilter: String? = null,
    val statsPeriodFilter: StatsPeriodFilter = StatsPeriodFilter.fromMonth(WeekCalendarUtils.defaultSelection().month),
    val availableStatsCategories: List<String> = emptyList(),
    val isMultiSelectMode: Boolean = false,
    val selectedMemberIds: Set<Int> = emptySet(),
    val allMembers: List<Member> = emptyList(),
    val availableGroups: List<Int> = listOf(1, 2, 3, 4, 5, 6),
    val filteredAttendanceMembers: List<Member> = emptyList(),
    val filteredMembersTabRows: List<MemberMonthlyRow> = emptyList(),
    val weekAttendanceByMember: Map<Int, WeeklyAttendance> = emptyMap(),
    val monthlyTotalByMember: Map<Int, Int> = emptyMap(),
    val presentCountForSelectedMeetingAll: Int = 0,
    val presentCountForSelectedMeetingFiltered: Int = 0,
    val statistics: MonthlyStatistics = MonthlyStatistics(),
    val quarterlyReport: QuarterlyReportTableData = QuarterlyReportTableData(),
    val activeTargets: AttendanceTargets = AttendanceTargets(),
    val defaultTargets: AttendanceTargets = AttendanceTargets(),
    val yearlyTargets: AttendanceTargets = TargetPreferencesStore.defaultYearTargets(),
    val hasMonthTargetOverride: Boolean = false,
    val isLoading: Boolean = true,
    val streamError: String? = null,
)

private data class FilterSelectionState(
    val tab: AppTab,
    val year: Int,
    val month: Int,
    val week: WeekInfo,
    val meeting: MeetingType,
    val attendanceGroup: Int?,
    val attendanceSearch: String,
    val membersGroup: Int?,
    val membersCategory: String,
    val membersSearch: String,
    val statsCategory: String?,
    val statsPeriod: StatsPeriodFilter,
    val multiSelect: Boolean,
    val selectedIds: Set<Int>,
)

private data class CloudDataBundle(
    val members: List<Member> = emptyList(),
    val attendance: List<WeeklyAttendance> = emptyList(),
    val goals: Map<String, AttendanceTargets> = emptyMap(),
    val careActions: List<CareAction> = emptyList(),
    val hasPendingWrites: Boolean = false,
    val isFromCache: Boolean = true,
    val errorMessage: String? = null,
    val loaded: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    context: Context,
    val userEmail: String?,
    val userDisplayName: String,
) : ViewModel() {

    private val appContext = context.applicationContext
    private val userEmailLower: String? = userEmail?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
    private val repository: FirestoreAttendanceRepository? = userEmailLower?.let {
        FirestoreAttendanceRepository(appContext, it)
    }
    private val localGuestStore = LocalGuestStore(appContext)
    private val exportPrefs = ExportPreferencesStore(appContext)

    val databaseId: String = repository?.databaseId ?: ""

    private val initialWeek = WeekCalendarUtils.defaultSelection()

    private val _currentTab = MutableStateFlow(AppTab.ATTENDANCE)
    private val _selectedYear = MutableStateFlow(initialWeek.year)
    private val _selectedMonth = MutableStateFlow(initialWeek.month)
    private val _selectedWeek = MutableStateFlow(initialWeek)
    private val _selectedMeeting = MutableStateFlow(MeetingType.TO_NHO)
    private val _attendanceGroupFilter = MutableStateFlow<Int?>(null)
    private val _attendanceSearchQuery = MutableStateFlow("")
    private val _membersGroupFilter = MutableStateFlow<Int?>(null)
    private val _membersCategoryFilter = MutableStateFlow("Tất cả")
    private val _membersSearchQuery = MutableStateFlow("")
    private val _statsCategoryFilter = MutableStateFlow<String?>(null)
    private val _statsPeriodFilter = MutableStateFlow(StatsPeriodFilter.fromMonth(initialWeek.month))
    private val _isMultiSelectMode = MutableStateFlow(false)
    private val _selectedMemberIds = MutableStateFlow<Set<Int>>(emptySet())
    private val _careStatusFilter = MutableStateFlow(CareStatusFilter.ALL)
    private val _careGroupFilter = MutableStateFlow<Int?>(null)

    private val _exportConfig = MutableStateFlow(exportPrefs.load())
    val exportConfig: StateFlow<ExcelExportConfig> = _exportConfig.asStateFlow()

    private val _exportState = MutableStateFlow<ExcelExportUiState>(ExcelExportUiState.Idle)
    val exportState: StateFlow<ExcelExportUiState> = _exportState.asStateFlow()

    private val _isUpdatingLeaders = MutableStateFlow(false)
    val isUpdatingLeaders: StateFlow<Boolean> = _isUpdatingLeaders.asStateFlow()

    private val _isSeedingData = MutableStateFlow(false)
    val isSeedingData: StateFlow<Boolean> = _isSeedingData.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<SnackbarUndoEvent>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<SnackbarUndoEvent> = _snackbarEvents.asSharedFlow()

    private var lastUndoSnapshots: List<WeeklyAttendance> = emptyList()

    val isOnline: StateFlow<Boolean> = NetworkUtils.observeOnline(appContext)
        .stateIn(viewModelScope, SharingStarted.Eagerly, NetworkUtils.isOnline(appContext))

    val workspaceAccessState: StateFlow<WorkspaceAccessState> =
        (repository?.observeWorkspace() ?: flowOf(WorkspaceAccessState.Guest))
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = if (repository == null) WorkspaceAccessState.Guest else WorkspaceAccessState.Loading,
            )

    private val activeCloudRepo: FirestoreAttendanceRepository?
        get() = repository?.takeIf { workspaceAccessState.value is WorkspaceAccessState.Authorized }

    private fun <T> Flow<T>.asSafeResult(): Flow<Result<T>> =
        map { Result.success(it) }.catch { e -> emit(Result.failure(e)) }

    private fun observeLocalBundle(): Flow<CloudDataBundle> = combine(
        localGuestStore.members,
        localGuestStore.attendance,
        localGuestStore.goals,
        localGuestStore.careActions,
    ) { members, attendance, goals, actions ->
        CloudDataBundle(
            members = members,
            attendance = attendance,
            goals = goals,
            careActions = actions,
            hasPendingWrites = false,
            isFromCache = true,
            errorMessage = null,
            loaded = true,
        )
    }

    private val _cloudBundleFlow: StateFlow<CloudDataBundle> = workspaceAccessState
        .flatMapLatest { access ->
            val repo = repository
            if (repo != null && access is WorkspaceAccessState.Authorized) {
                combine(
                    repo.observeMembers().asSafeResult(),
                    repo.observeAttendance().asSafeResult(),
                    repo.observeGoals().asSafeResult(),
                    repo.observeCareActions().asSafeResult(),
                ) { membersRes, attRes, goalsRes, actionsRes ->
                    val firstError = listOf(membersRes, attRes, goalsRes, actionsRes)
                        .firstNotNullOfOrNull { it.exceptionOrNull() }
                    val mSnap = membersRes.getOrElse { MembersSnapshot() }
                    val aSnap = attRes.getOrElse { AttendanceSnapshot() }
                    val gSnap = goalsRes.getOrElse { GoalsSnapshot() }
                    val cSnap = actionsRes.getOrElse { CareActionsSnapshot() }
                    CloudDataBundle(
                        members = mSnap.members,
                        attendance = aSnap.records,
                        goals = gSnap.goalsByScope,
                        careActions = cSnap.actions,
                        hasPendingWrites = mSnap.meta.hasPendingWrites ||
                            aSnap.meta.hasPendingWrites ||
                            gSnap.meta.hasPendingWrites ||
                            cSnap.meta.hasPendingWrites,
                        isFromCache = mSnap.meta.isFromCache && aSnap.meta.isFromCache,
                        errorMessage = firstError?.let { userFriendlyFirestoreMessage(it) },
                        loaded = true,
                    )
                }
            } else {
                observeLocalBundle()
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CloudDataBundle())

    val cloudSyncStatus: StateFlow<CloudSyncStatus> = combine(
        isOnline,
        workspaceAccessState,
        _cloudBundleFlow,
    ) { online, access, bundle ->
        when (access) {
            is WorkspaceAccessState.Guest -> CloudSyncStatus.LOCAL_GUEST
            is WorkspaceAccessState.Unauthorized,
            is WorkspaceAccessState.Error -> CloudSyncStatus.UNAUTHORIZED_LOCAL
            is WorkspaceAccessState.Loading -> CloudSyncStatus.SYNCING
            is WorkspaceAccessState.Authorized -> when {
                !online -> CloudSyncStatus.OFFLINE_LOCAL
                bundle.hasPendingWrites -> CloudSyncStatus.SYNCING
                else -> CloudSyncStatus.ONLINE_SYNCED
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = if (repository == null) CloudSyncStatus.LOCAL_GUEST else CloudSyncStatus.SYNCING,
    )

    private val _primaryFiltersFlow = combine(
        _currentTab,
        _selectedYear,
        _selectedMonth,
        _selectedWeek,
        _selectedMeeting,
    ) { tab, year, month, week, meeting -> listOf(tab, year, month, week, meeting) }

    private val _secondaryFiltersFlow = combine(
        _attendanceGroupFilter,
        _attendanceSearchQuery,
        _membersGroupFilter,
        _membersCategoryFilter,
        _membersSearchQuery,
    ) { attGroup, attSearch, memGroup, memCat, memSearch ->
        listOf(attGroup, attSearch, memGroup, memCat, memSearch)
    }

    private val _selectionFiltersFlow = combine(
        _isMultiSelectMode,
        _selectedMemberIds,
        _statsCategoryFilter,
        _statsPeriodFilter,
    ) { multi, ids, statsCat, statsPeriod ->
        listOf(multi, ids, statsCat, statsPeriod)
    }

    @Suppress("UNCHECKED_CAST")
    private val _combinedFiltersFlow = combine(
        _primaryFiltersFlow,
        _secondaryFiltersFlow,
        _selectionFiltersFlow,
    ) { primary, secondary, selection ->
        FilterSelectionState(
            tab = primary[0] as AppTab,
            year = primary[1] as Int,
            month = primary[2] as Int,
            week = primary[3] as WeekInfo,
            meeting = primary[4] as MeetingType,
            attendanceGroup = secondary[0] as Int?,
            attendanceSearch = secondary[1] as String,
            membersGroup = secondary[2] as Int?,
            membersCategory = secondary[3] as String,
            membersSearch = secondary[4] as String,
            statsCategory = selection[2] as String?,
            statsPeriod = selection[3] as StatsPeriodFilter,
            multiSelect = selection[0] as Boolean,
            selectedIds = selection[1] as Set<Int>,
        )
    }

    val uiState: StateFlow<MainUiState> = combine(
        _cloudBundleFlow,
        _combinedFiltersFlow,
    ) { bundle, filters ->
        val members = bundle.members
        val allAttendance = bundle.attendance
        val weeksInMonth = WeekCalendarUtils.getWeeksForMonth(filters.year, filters.month)

        val weekRecords = allAttendance.filter {
            it.year == filters.week.year &&
                it.month == filters.week.month &&
                it.weekOfMonth == filters.week.weekOfMonth
        }
        val monthRecords = allAttendance.filter {
            it.year == filters.year && it.month == filters.month
        }
        val yearRecords = allAttendance.filter { it.year == filters.year }

        val weekMap = weekRecords.associateBy { it.memberId }
        val monthlyTotals = mutableMapOf<Int, Int>()
        monthRecords.forEach { rec ->
            monthlyTotals[rec.memberId] = (monthlyTotals[rec.memberId] ?: 0) + rec.countPresent()
        }

        val groups = (members.map { it.groupNumber } + listOf(1, 2, 3, 4, 5, 6))
            .distinct()
            .sorted()

        val attQueryClean = VietnameseUtils.removeAccents(filters.attendanceSearch)
        val filteredAttendanceMembers = members.filter { member ->
            val groupMatch = filters.attendanceGroup == null || member.groupNumber == filters.attendanceGroup
            val queryMatch = attQueryClean.isEmpty() ||
                member.searchNameNoAccent.contains(attQueryClean) ||
                VietnameseUtils.removeAccents(member.category).contains(attQueryClean)
            groupMatch && queryMatch
        }

        val memQueryClean = VietnameseUtils.removeAccents(filters.membersSearch)
        val filteredMembersTabRows = members.filter { member ->
            val groupMatch = filters.membersGroup == null || member.groupNumber == filters.membersGroup
            val catMatch = filters.membersCategory == "Tất cả" ||
                VietnameseUtils.categoryGroup(member.category) == filters.membersCategory
            val queryMatch = memQueryClean.isEmpty() ||
                member.searchNameNoAccent.contains(memQueryClean) ||
                VietnameseUtils.removeAccents(member.category).contains(memQueryClean)
            groupMatch && catMatch && queryMatch
        }.map { member ->
            MemberMonthlyRow(
                member = member,
                monthlyTotal = monthlyTotals[member.id] ?: 0,
                weeklyCount = weekMap[member.id]?.countPresent() ?: 0,
            )
        }

        val presentAll = members.count { member ->
            weekMap[member.id]?.isPresent(filters.meeting) == true
        }
        val presentFiltered = filteredAttendanceMembers.count { member ->
            weekMap[member.id]?.isPresent(filters.meeting) == true
        }

        val defaultTargets = bundle.goals[TargetPreferencesStore.SCOPE_DEFAULT] ?: AttendanceTargets()
        val monthScopeKey = TargetPreferencesStore.scopeKeyForMonth(filters.year, filters.month)
        val monthOverride = bundle.goals[monthScopeKey]
        val hasMonthOverride = monthOverride != null
        val activeTargets = monthOverride ?: defaultTargets
        val yearlyTargets = bundle.goals[TargetPreferencesStore.scopeKeyForYear(filters.year)]
            ?: TargetPreferencesStore.defaultYearTargets()

        val availableStatsCategories = VietnameseUtils.sortDetailedCategoryCodes(members.map { it.category })
        val effectiveStatsCategory = filters.statsCategory?.takeIf { it in availableStatsCategories }
        val statsMembers = if (effectiveStatsCategory == null) {
            members
        } else {
            members.filter { VietnameseUtils.normalizeCategoryCode(it.category) == effectiveStatsCategory }
        }
        val statsMemberIds = statsMembers.map { it.id }.toSet()
        val statsMonthRecords = if (effectiveStatsCategory == null) monthRecords else monthRecords.filter { it.memberId in statsMemberIds }
        val statsYearRecords = if (effectiveStatsCategory == null) yearRecords else yearRecords.filter { it.memberId in statsMemberIds }
        val statsWeekMap = if (effectiveStatsCategory == null) weekMap else weekMap.filterKeys { it in statsMemberIds }

        val statistics = StatisticsCalculator.computeStatistics(
            members = statsMembers,
            monthRecords = statsMonthRecords,
            yearRecords = statsYearRecords,
            weeksInMonth = weeksInMonth,
            selectedWeek = filters.week,
            monthlyTotals = monthlyTotals,
            weekMap = statsWeekMap,
            year = filters.year,
            month = filters.month,
            targets = activeTargets,
            yearlyTargets = yearlyTargets,
        )

        val nextYearTargets = bundle.goals[TargetPreferencesStore.scopeKeyForYear(filters.year + 1)]
        val quarterlyReport = StatisticsCalculator.computeQuarterlyReport(
            members = statsMembers,
            yearRecords = statsYearRecords,
            year = filters.year,
            period = filters.statsPeriod,
            categoryFilterCode = effectiveStatsCategory,
            currentYearTargets = yearlyTargets,
            nextYearTargets = nextYearTargets,
        )

        val validSelectedIds = filters.selectedIds.intersect(members.map { it.id }.toSet())

        MainUiState(
            currentTab = filters.tab,
            selectedYear = filters.year,
            selectedMonth = filters.month,
            weeksInMonth = weeksInMonth,
            selectedWeek = filters.week,
            selectedMeeting = filters.meeting,
            attendanceGroupFilter = filters.attendanceGroup,
            attendanceSearchQuery = filters.attendanceSearch,
            membersGroupFilter = filters.membersGroup,
            membersCategoryFilter = filters.membersCategory,
            membersSearchQuery = filters.membersSearch,
            statsCategoryFilter = effectiveStatsCategory,
            statsPeriodFilter = filters.statsPeriod,
            availableStatsCategories = availableStatsCategories,
            isMultiSelectMode = filters.multiSelect,
            selectedMemberIds = validSelectedIds,
            allMembers = members,
            availableGroups = groups,
            filteredAttendanceMembers = filteredAttendanceMembers,
            filteredMembersTabRows = filteredMembersTabRows,
            weekAttendanceByMember = weekMap,
            monthlyTotalByMember = monthlyTotals,
            presentCountForSelectedMeetingAll = presentAll,
            presentCountForSelectedMeetingFiltered = presentFiltered,
            statistics = statistics,
            quarterlyReport = quarterlyReport,
            activeTargets = activeTargets,
            defaultTargets = defaultTargets,
            yearlyTargets = yearlyTargets,
            hasMonthTargetOverride = hasMonthOverride,
            isLoading = !bundle.loaded,
            streamError = bundle.errorMessage,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MainUiState())

    val executionState: StateFlow<ExecutionUiState> = combine(
        _cloudBundleFlow,
        _selectedWeek,
        _careStatusFilter,
        _careGroupFilter,
    ) { bundle, week, statusFilter, groupFilter ->
        val weekIso = week.startIsoDate.ifBlank {
            WeekCalendarUtils.mondayIsoDateFor(week.year, week.month, week.weekOfMonth)
        }
        val monthRecords = bundle.attendance.filter {
            it.year == week.year && it.month == week.month
        }
        val savedForWeek = bundle.careActions.filter { it.weekStartIso == weekIso }
        val careResult = StatisticsCalculator.buildWeekCareItems(
            members = bundle.members,
            monthRecords = monthRecords,
            week = week,
            savedCareActions = savedForWeek,
        )
        val groupScoped = if (groupFilter == null) {
            careResult.items
        } else {
            careResult.items.filter { it.member.groupNumber == groupFilter }
        }
        val activeCareItems = groupScoped.filter { !it.hasReturned }
        val returnedItems = groupScoped.filter { it.hasReturned }

        val filtered = when (statusFilter) {
            CareStatusFilter.ALL -> activeCareItems
            CareStatusFilter.PENDING -> activeCareItems.filter { !it.isDone }
            CareStatusFilter.DONE -> activeCareItems.filter { it.isDone }
            CareStatusFilter.RETURNED -> returnedItems
        }
        val dbAssignees = bundle.careActions.map { it.assignee.trim() }.filter { it.isNotBlank() }
        val assignees = (listOfNotNull(userDisplayName.trim().takeIf { it.isNotBlank() }, userEmailLower) + dbAssignees)
            .filter { it.isNotBlank() }
            .distinct()

        ExecutionUiState(
            statusFilter = statusFilter,
            groupFilter = groupFilter,
            evaluatedWeekNumber = careResult.evaluatedWeekNum,
            heldMeetingCount = careResult.heldMeetingCount,
            allWeekCareItems = careResult.items,
            filteredCareItems = filtered,
            totalInScope = activeCareItems.size,
            doneInScope = activeCareItems.count { it.isDone },
            returnedInScope = returnedItems.size,
            knownAssignees = assignees,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ExecutionUiState())

    init {
        val repo = repository
        if (repo != null) {
            viewModelScope.launch {
                repo.writeErrors.collect { msg ->
                    _snackbarEvents.emit(SnackbarUndoEvent(msg))
                }
            }
            viewModelScope.launch {
                _isSeedingData.value = true
                val res = repo.ensureBootstrapAndSeedIfAdmin()
                _isSeedingData.value = false
                if (res.getOrDefault(false)) {
                    _snackbarEvents.emit(
                        SnackbarUndoEvent("Đã đồng bộ dữ liệu khởi tạo (112 thành viên) lên Firebase")
                    )
                }
            }
        }
    }

    // --- Navigation ---
    fun selectTab(tab: AppTab) {
        _currentTab.value = tab
        if (tab != AppTab.ATTENDANCE && _isMultiSelectMode.value) {
            exitMultiSelect()
        }
    }

    // --- Execution / Care Actions ---
    fun setCareStatusFilter(filter: CareStatusFilter) {
        _careStatusFilter.value = filter
    }

    fun setCareGroupFilter(group: Int?) {
        _careGroupFilter.value = group
    }

    fun toggleCareDone(item: CareCardItem) {
        val nextDone = !item.isDone
        val nowStamp = if (nextDone) {
            SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date())
        } else ""
        val fallbackAssignee = if (item.assignee.isBlank() && nextDone) {
            userDisplayName.ifBlank { userEmailLower ?: "" }
        } else item.assignee

        val action = CareAction(
            memberId = item.member.id,
            weekStartIso = item.weekStartIso,
            reason = item.reason,
            method = item.method,
            assignee = fallbackAssignee,
            isDone = nextDone,
            completedAt = nowStamp,
            isManual = item.isManual,
        )
        activeCloudRepo?.saveCareAction(action) ?: localGuestStore.saveCareAction(action)
    }

    fun updateCareDetails(
        item: CareCardItem,
        method: String,
        assignee: String,
        reason: String,
    ) {
        val action = CareAction(
            memberId = item.member.id,
            weekStartIso = item.weekStartIso,
            reason = reason.ifBlank { item.reason },
            method = method,
            assignee = assignee,
            isDone = item.isDone,
            completedAt = item.completedAt,
            isManual = item.isManual,
        )
        activeCloudRepo?.saveCareAction(action) ?: localGuestStore.saveCareAction(action)
    }

    fun addManualCareMember(
        member: Member,
        reason: String,
        method: String,
        assignee: String,
    ) {
        val week = _selectedWeek.value
        val weekIso = week.startIsoDate.ifBlank {
            WeekCalendarUtils.mondayIsoDateFor(week.year, week.month, week.weekOfMonth)
        }
        val action = CareAction(
            memberId = member.id,
            weekStartIso = weekIso,
            reason = reason.ifBlank { "Thêm thủ công" },
            method = method,
            assignee = assignee,
            isDone = false,
            completedAt = "",
            isManual = true,
        )
        activeCloudRepo?.saveCareAction(action) ?: localGuestStore.saveCareAction(action)
        viewModelScope.launch {
            _snackbarEvents.emit(SnackbarUndoEvent("Đã thêm ${member.fullName} vào danh sách Cần quan tâm"))
        }
    }

    fun removeCareAction(item: CareCardItem) {
        activeCloudRepo?.deleteCareAction(item.member.id, item.weekStartIso)
            ?: localGuestStore.deleteCareAction(item.member.id, item.weekStartIso)
    }

    // --- Calendar Controls ---
    fun shiftMonth(delta: Int) {
        val (newYear, newMonth) = WeekCalendarUtils.shiftMonth(_selectedYear.value, _selectedMonth.value, delta)
        val weeks = WeekCalendarUtils.getWeeksForMonth(newYear, newMonth)
        _selectedYear.value = newYear
        _selectedMonth.value = newMonth
        _selectedWeek.value = weeks.first()
    }

    fun shiftYear(delta: Int) {
        val newYear = (_selectedYear.value + delta).coerceIn(2020, 2040)
        val month = _selectedMonth.value
        val weeks = WeekCalendarUtils.getWeeksForMonth(newYear, month)
        _selectedYear.value = newYear
        _selectedWeek.value = weeks.first()
    }

    fun selectWeek(week: WeekInfo) {
        _selectedWeek.value = week
    }

    fun shiftWeek(delta: Int) {
        val weeks = WeekCalendarUtils.getWeeksForMonth(_selectedYear.value, _selectedMonth.value)
        val currentIdx = weeks.indexOfFirst { it.weekOfMonth == _selectedWeek.value.weekOfMonth }
        val targetIdx = currentIdx + delta
        when {
            targetIdx in weeks.indices -> _selectedWeek.value = weeks[targetIdx]
            targetIdx < 0 -> {
                val (prevY, prevM) = WeekCalendarUtils.shiftMonth(_selectedYear.value, _selectedMonth.value, -1)
                val prevWeeks = WeekCalendarUtils.getWeeksForMonth(prevY, prevM)
                _selectedYear.value = prevY
                _selectedMonth.value = prevM
                _selectedWeek.value = prevWeeks.last()
            }
            else -> {
                val (nextY, nextM) = WeekCalendarUtils.shiftMonth(_selectedYear.value, _selectedMonth.value, 1)
                val nextWeeks = WeekCalendarUtils.getWeeksForMonth(nextY, nextM)
                _selectedYear.value = nextY
                _selectedMonth.value = nextM
                _selectedWeek.value = nextWeeks.first()
            }
        }
    }

    // --- Filters ---
    fun selectMeeting(meeting: MeetingType) {
        _selectedMeeting.value = meeting
    }

    fun setAttendanceGroupFilter(group: Int?) {
        _attendanceGroupFilter.value = group
    }

    fun setAttendanceSearchQuery(query: String) {
        _attendanceSearchQuery.value = query
    }

    fun setMembersGroupFilter(group: Int?) {
        _membersGroupFilter.value = group
    }

    fun setMembersCategoryFilter(category: String) {
        _membersCategoryFilter.value = category
    }

    fun setMembersSearchQuery(query: String) {
        _membersSearchQuery.value = query
    }

    fun setStatsCategoryFilter(categoryCode: String?) {
        _statsCategoryFilter.value = categoryCode
    }

    fun setStatsPeriodFilter(period: StatsPeriodFilter) {
        _statsPeriodFilter.value = period
    }

    // --- Attendance Actions (Local guest mode OR realtime Firestore sync when signed in) ---
    fun toggleSingleAttendance(member: Member) {
        val week = _selectedWeek.value
        val meeting = _selectedMeeting.value
        val existing = uiState.value.weekAttendanceByMember[member.id]
        val base = existing ?: WeeklyAttendance(
            memberId = member.id,
            year = week.year,
            month = week.month,
            weekOfMonth = week.weekOfMonth,
            weekStartDate = week.startDate,
            weekEndDate = week.endDate,
        )
        val updated = base
            .copy(weekStartDate = week.startDate, weekEndDate = week.endDate)
            .withMeetingValue(meeting, !base.isPresent(meeting))
        activeCloudRepo?.upsertAttendanceRecord(updated) ?: localGuestStore.upsertAttendanceRecord(updated)
    }

    fun saveFullWeekAttendance(memberId: Int, record: WeeklyAttendance) {
        val week = _selectedWeek.value
        val toSave = record.copy(
            memberId = memberId,
            year = week.year,
            month = week.month,
            weekOfMonth = week.weekOfMonth,
            weekStartDate = week.startDate,
            weekEndDate = week.endDate,
        )
        activeCloudRepo?.upsertAttendanceRecord(toSave) ?: localGuestStore.upsertAttendanceRecord(toSave)
        viewModelScope.launch {
            _snackbarEvents.emit(
                SnackbarUndoEvent("Đã lưu điểm danh Tuần ${week.weekOfMonth} (${toSave.countPresent()}/7 buổi)")
            )
        }
    }

    // --- Multi-Select Mode ---
    fun toggleMultiSelectMode() {
        if (_isMultiSelectMode.value) exitMultiSelect() else _isMultiSelectMode.value = true
    }

    fun startMultiSelectWith(memberId: Int) {
        _isMultiSelectMode.value = true
        _selectedMemberIds.value = setOf(memberId)
    }

    fun toggleMemberSelection(memberId: Int) {
        val current = _selectedMemberIds.value
        _selectedMemberIds.value = if (memberId in current) current - memberId else current + memberId
    }

    fun selectAllVisible() {
        _selectedMemberIds.value = uiState.value.filteredAttendanceMembers.map { it.id }.toSet()
    }

    fun clearSelection() {
        _selectedMemberIds.value = emptySet()
    }

    fun exitMultiSelect() {
        _isMultiSelectMode.value = false
        _selectedMemberIds.value = emptySet()
    }

    fun applyQuickBatchCheckIn() {
        val selectedIds = _selectedMemberIds.value.toList()
        if (selectedIds.isEmpty()) return
        applyBatchAttendance(selectedIds, setOf(_selectedMeeting.value), true)
    }

    fun applyBatchAttendance(
        memberIds: List<Int>,
        meetings: Set<MeetingType>,
        markPresent: Boolean,
    ) {
        if (memberIds.isEmpty() || meetings.isEmpty()) return
        val week = _selectedWeek.value
        val repo = activeCloudRepo
        val snapshots = if (repo != null) {
            repo.upsertAttendanceBatch(
                memberIds = memberIds,
                week = week,
                meetings = meetings,
                markPresent = markPresent,
                existingByMember = uiState.value.weekAttendanceByMember,
            )
        } else {
            localGuestStore.upsertAttendanceBatch(
                memberIds = memberIds,
                week = week,
                meetings = meetings,
                markPresent = markPresent,
            )
        }
        lastUndoSnapshots = snapshots
        exitMultiSelect()

        val actionLabel = if (markPresent) "có mặt" else "bỏ đánh dấu"
        val meetingLabel = if (meetings.size == 1) meetings.first().displayName else "${meetings.size} buổi nhóm"
        viewModelScope.launch {
            _snackbarEvents.emit(
                SnackbarUndoEvent(
                    message = "Đã $actionLabel $meetingLabel cho ${memberIds.size} người",
                    hasUndo = true,
                )
            )
        }
    }

    fun undoLastBatch() {
        val snapshots = lastUndoSnapshots
        if (snapshots.isEmpty()) return
        lastUndoSnapshots = emptyList()
        activeCloudRepo?.restoreAttendanceSnapshots(snapshots)
            ?: localGuestStore.restoreAttendanceSnapshots(snapshots)
        viewModelScope.launch {
            _snackbarEvents.emit(SnackbarUndoEvent("Đã hoàn tác thao tác hàng loạt"))
        }
    }

    // --- Member CRUD ---
    fun addMember(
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
    ) {
        val repo = activeCloudRepo
        if (repo != null) {
            val wsNext = (workspaceAccessState.value as? WorkspaceAccessState.Authorized)
                ?.workspace?.nextMemberNumber ?: 1
            val maxExisting = (_cloudBundleFlow.value.members.maxOfOrNull { it.id } ?: 0) + 1
            val nextId = maxOf(wsNext, maxExisting)

            repo.addMember(
                nextMemberNumber = nextId,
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
        } else {
            localGuestStore.addMember(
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
        }
        viewModelScope.launch {
            _snackbarEvents.emit(SnackbarUndoEvent("Đã thêm $lastName $firstName"))
        }
    }

    fun updateMember(member: Member) {
        activeCloudRepo?.updateMember(member) ?: localGuestStore.updateMember(member)
        viewModelScope.launch {
            _snackbarEvents.emit(SnackbarUndoEvent("Đã cập nhật ${member.fullName}"))
        }
    }

    fun deleteMember(member: Member) {
        deleteMembers(setOf(member.id), label = member.fullName)
    }

    fun deleteMembers(memberIds: Set<Int>, label: String? = null) {
        if (memberIds.isEmpty()) return
        val bundle = _cloudBundleFlow.value
        activeCloudRepo?.deleteMembersAndRelated(
            memberIds = memberIds,
            allAttendance = bundle.attendance,
            allCareActions = bundle.careActions,
        ) ?: localGuestStore.deleteMembers(memberIds)
        viewModelScope.launch {
            val msg = if (label != null && memberIds.size == 1) {
                "Đã xóa $label"
            } else {
                "Đã xóa ${memberIds.size} thành viên"
            }
            _snackbarEvents.emit(SnackbarUndoEvent(msg))
        }
    }

    // --- Targets (Mục tiêu tháng & năm) ---
    fun saveTargets(targets: AttendanceTargets, monthOnly: Boolean) {
        val year = _selectedYear.value
        val month = _selectedMonth.value
        val scopeKey = if (monthOnly) {
            TargetPreferencesStore.scopeKeyForMonth(year, month)
        } else {
            TargetPreferencesStore.SCOPE_DEFAULT
        }
        activeCloudRepo?.saveGoal(scopeKey, targets) ?: localGuestStore.saveGoal(scopeKey, targets)
        viewModelScope.launch {
            val msg = if (monthOnly) {
                "Đã lưu mục tiêu riêng cho Tháng $month/$year"
            } else {
                "Đã lưu mục tiêu mặc định"
            }
            _snackbarEvents.emit(SnackbarUndoEvent(msg))
        }
    }

    fun clearMonthTargetOverride() {
        val year = _selectedYear.value
        val month = _selectedMonth.value
        val scopeKey = TargetPreferencesStore.scopeKeyForMonth(year, month)
        activeCloudRepo?.deleteGoal(scopeKey) ?: localGuestStore.deleteGoal(scopeKey)
        viewModelScope.launch {
            _snackbarEvents.emit(SnackbarUndoEvent("Tháng $month/$year đã quay về mục tiêu mặc định"))
        }
    }

    fun saveYearTargets(year: Int, targets: AttendanceTargets) {
        val scopeKey = TargetPreferencesStore.scopeKeyForYear(year)
        activeCloudRepo?.saveGoal(scopeKey, targets) ?: localGuestStore.saveGoal(scopeKey, targets)
        viewModelScope.launch {
            _snackbarEvents.emit(SnackbarUndoEvent("Đã lưu mục tiêu Năm $year"))
        }
    }

    // --- Admin: 10-Leader Allowlist & Seed ---
    fun addLeaderEmail(rawEmail: String, onError: (String) -> Unit, onSuccess: () -> Unit) {
        val cleaned = rawEmail.trim().lowercase()
        if (cleaned.isBlank() || !cleaned.contains("@") || !cleaned.contains(".")) {
            onError("Vui lòng nhập địa chỉ email Google hợp lệ.")
            return
        }
        if (!isOnline.value) {
            onError("Cần có kết nối mạng để cập nhật danh sách 10 người phụ trách.")
            return
        }
        val authorized = workspaceAccessState.value as? WorkspaceAccessState.Authorized ?: return
        val current = authorized.workspace.authorizedEmails
        if (cleaned in current) {
            onError("Email này đã có trong danh sách phụ trách.")
            return
        }
        if (current.size >= FirestoreAttendanceRepository.MAX_LEADERS) {
            onError("Đã đạt tối đa ${FirestoreAttendanceRepository.MAX_LEADERS} người phụ trách.")
            return
        }
        updateLeaderEmailsInternal(current + cleaned, onError, onSuccess, "Đã thêm $cleaned vào danh sách phụ trách")
    }

    fun removeLeaderEmail(emailToRemove: String, onError: (String) -> Unit) {
        if (!isOnline.value) {
            onError("Cần có kết nối mạng để cập nhật danh sách 10 người phụ trách.")
            return
        }
        val authorized = workspaceAccessState.value as? WorkspaceAccessState.Authorized ?: return
        if (emailToRemove.equals(authorized.workspace.adminEmail, ignoreCase = true)) {
            onError("Không thể xóa tài khoản quản trị chính.")
            return
        }
        val updated = authorized.workspace.authorizedEmails.filterNot { it.equals(emailToRemove, ignoreCase = true) }
        updateLeaderEmailsInternal(updated, onError, {}, "Đã gỡ quyền truy cập của $emailToRemove")
    }

    private fun updateLeaderEmailsInternal(
        newEmails: List<String>,
        onError: (String) -> Unit,
        onSuccess: () -> Unit,
        successToast: String,
    ) {
        val repo = activeCloudRepo ?: return
        val bundle = _cloudBundleFlow.value
        viewModelScope.launch {
            _isUpdatingLeaders.value = true
            val result = repo.updateAuthorizedEmails(
                updatedEmails = newEmails,
                allMembers = bundle.members,
                allAttendance = bundle.attendance,
                allGoalScopes = bundle.goals.keys,
                allCareActions = bundle.careActions,
            )
            _isUpdatingLeaders.value = false
            result.onSuccess {
                onSuccess()
                _snackbarEvents.emit(SnackbarUndoEvent(successToast))
            }.onFailure { e ->
                onError(userFriendlyFirestoreMessage(e))
            }
        }
    }

    fun triggerSeedInitialData() {
        val repo = activeCloudRepo ?: return
        if (!isOnline.value) {
            viewModelScope.launch {
                _snackbarEvents.emit(SnackbarUndoEvent("Cần kết nối mạng để khởi tạo dữ liệu mẫu lên Firebase."))
            }
            return
        }
        viewModelScope.launch {
            _isSeedingData.value = true
            val res = repo.seedInitialDataset()
            _isSeedingData.value = false
            res.onSuccess { count ->
                _snackbarEvents.emit(SnackbarUndoEvent("Đã đồng bộ $count thành viên mẫu lên Firebase"))
            }.onFailure { e ->
                _snackbarEvents.emit(SnackbarUndoEvent(userFriendlyFirestoreMessage(e)))
            }
        }
    }

    // --- Excel (.xlsx) Export (100% preserved) ---
    fun resetExportState() {
        _exportState.value = ExcelExportUiState.Idle
    }

    fun runExcelExport(
        config: ExcelExportConfig,
        targetYear: Int,
        targetMonth: Int,
        rangeStartMillis: Long,
        rangeEndMillis: Long,
    ) {
        exportPrefs.save(config)
        _exportConfig.value = config

        viewModelScope.launch {
            _exportState.value = ExcelExportUiState.Exporting
            try {
                val bundle = _cloudBundleFlow.value
                val monthScopeKey = TargetPreferencesStore.scopeKeyForMonth(targetYear, targetMonth)
                val monthTargets = bundle.goals[monthScopeKey]
                    ?: bundle.goals[TargetPreferencesStore.SCOPE_DEFAULT]
                    ?: AttendanceTargets()
                val selectedWk = uiState.value.selectedWeek
                val careItemsSnapshot = executionState.value.allWeekCareItems
                val careWeekLabel = "Tuần ${selectedWk.weekOfMonth} • Tháng ${selectedWk.month}/${selectedWk.year} (${selectedWk.rangeLabel})"
                val result = withContext(Dispatchers.IO) {
                    OoxmlXlsxExporter.export(
                        context = appContext,
                        config = config,
                        targetYear = targetYear,
                        targetMonth = targetMonth,
                        rangeStartMillis = rangeStartMillis,
                        rangeEndMillis = rangeEndMillis,
                        allMembers = bundle.members,
                        allAttendance = bundle.attendance,
                        targets = monthTargets,
                        careItems = careItemsSnapshot,
                        careWeekLabel = careWeekLabel,
                    )
                }
                _exportState.value = ExcelExportUiState.Success(result)
            } catch (e: Exception) {
                _exportState.value = ExcelExportUiState.Error(
                    "Không thể xuất file Excel: ${e.message ?: "Lỗi không xác định"}"
                )
            }
        }
    }
}
