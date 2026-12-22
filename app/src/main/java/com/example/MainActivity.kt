package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.firebase.AuthHelper
import com.example.data.firebase.GoogleSignInOutcome
import com.example.data.firebase.WorkspaceAccessState
import com.example.ui.attendance.AttendanceScreen
import com.example.ui.execution.ExecutionScreen
import com.example.ui.export.ExcelExportBottomSheet
import com.example.ui.members.MembersScreen
import com.example.ui.statistics.StatisticsScreen
import com.example.ui.sync.FirebaseSettingsBottomSheet
import com.example.ui.sync.FirebaseStatusStrip
import com.example.ui.sync.SignInSyncBottomSheet
import com.example.ui.sync.SignOutConfirmDialog
import com.example.ui.sync.UnauthorizedInfoBottomSheet
import com.example.ui.targets.TargetsScreen
import com.example.ui.theme.TanPhuTheme
import com.example.ui.viewmodel.AppTab
import com.example.ui.viewmodel.MainViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TanPhuTheme {
                TanPhuRoot()
            }
        }
    }
}

@Composable
private fun TanPhuRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }
    var isSigningIn by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }
    var showSignInSheet by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    // Silent auto sign-in for returning authorized leaders; guests remain in local mode without interruption
    LaunchedEffect(Unit) {
        if (Firebase.auth.currentUser == null) {
            AuthHelper.trySilentGoogleSignIn(context)
        }
    }

    val user = currentUser
    val sessionKey = user?.uid ?: "guest_local"

    key(sessionKey) {
        val viewModel: MainViewModel = viewModel(
            key = sessionKey,
            factory = viewModelFactory {
                initializer {
                    MainViewModel(
                        context = context.applicationContext,
                        userEmail = user?.email,
                        userDisplayName = user?.displayName.orEmpty(),
                    )
                }
            },
        )
        TanPhuMainScaffold(
            viewModel = viewModel,
            onRequestSignIn = {
                authError = null
                showSignInSheet = true
            },
            onSignOut = {
                scope.launch {
                    AuthHelper.signOut(context)
                    currentUser = null
                }
            },
        )
    }

    if (showSignInSheet && currentUser == null) {
        SignInSyncBottomSheet(
            isSigningIn = isSigningIn,
            errorMessage = authError,
            onGoogleSignInClick = {
                if (isSigningIn) return@SignInSyncBottomSheet
                scope.launch {
                    isSigningIn = true
                    authError = null
                    when (val outcome = AuthHelper.signInWithGoogleInteractive(context)) {
                        is GoogleSignInOutcome.Success -> {
                            currentUser = outcome.user
                            showSignInSheet = false
                        }
                        is GoogleSignInOutcome.Cancelled -> Unit
                        is GoogleSignInOutcome.Failure -> {
                            authError = outcome.message
                        }
                    }
                    isSigningIn = false
                }
            },
            onDismiss = {
                if (!isSigningIn) {
                    authError = null
                    showSignInSheet = false
                }
            },
        )
    }
}

@Composable
private fun TanPhuMainScaffold(
    viewModel: MainViewModel,
    onRequestSignIn: () -> Unit,
    onSignOut: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val executionState by viewModel.executionState.collectAsStateWithLifecycle()
    val workspaceAccess by viewModel.workspaceAccessState.collectAsStateWithLifecycle()
    val cloudSyncStatus by viewModel.cloudSyncStatus.collectAsStateWithLifecycle()
    val isUpdatingLeaders by viewModel.isUpdatingLeaders.collectAsStateWithLifecycle()
    val isSeedingData by viewModel.isSeedingData.collectAsStateWithLifecycle()
    val exportConfig by viewModel.exportConfig.collectAsStateWithLifecycle()
    val exportState by viewModel.exportState.collectAsStateWithLifecycle()

    var showFirebaseSettingsSheet by remember { mutableStateOf(false) }
    var showUnauthorizedSheet by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }
    var showExcelExportSheet by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    val undoLabel = stringResource(R.string.undo)

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { event ->
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = event.message,
                actionLabel = if (event.hasUndo) undoLabel else null,
                duration = if (event.hasUndo) SnackbarDuration.Long else SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed && event.hasUndo) {
                viewModel.undoLastBatch()
            }
        }
    }

    if (uiState.currentTab != AppTab.ATTENDANCE && !uiState.isMultiSelectMode) {
        BackHandler { viewModel.selectTab(AppTab.ATTENDANCE) }
    }

    val authorizedAccess = workspaceAccess as? WorkspaceAccessState.Authorized

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState)
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
            ) {
                NavigationBarItem(
                    selected = uiState.currentTab == AppTab.ATTENDANCE,
                    onClick = { viewModel.selectTab(AppTab.ATTENDANCE) },
                    icon = {
                        Icon(
                            imageVector = if (uiState.currentTab == AppTab.ATTENDANCE) {
                                Icons.Rounded.FactCheck
                            } else {
                                Icons.Outlined.FactCheck
                            },
                            contentDescription = stringResource(R.string.tab_attendance),
                        )
                    },
                    label = {
                        Text(
                            text = stringResource(R.string.tab_attendance),
                            fontSize = 10.sp,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = if (uiState.currentTab == AppTab.ATTENDANCE) {
                                FontWeight.SemiBold
                            } else {
                                FontWeight.Normal
                            },
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                    modifier = Modifier.testTag("nav_tab_attendance"),
                )
                NavigationBarItem(
                    selected = uiState.currentTab == AppTab.MEMBERS,
                    onClick = { viewModel.selectTab(AppTab.MEMBERS) },
                    icon = {
                        Icon(
                            imageVector = if (uiState.currentTab == AppTab.MEMBERS) {
                                Icons.Rounded.People
                            } else {
                                Icons.Outlined.People
                            },
                            contentDescription = stringResource(R.string.tab_members),
                        )
                    },
                    label = {
                        Text(
                            text = stringResource(R.string.tab_members),
                            fontSize = 10.sp,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = if (uiState.currentTab == AppTab.MEMBERS) {
                                FontWeight.SemiBold
                            } else {
                                FontWeight.Normal
                            },
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                    modifier = Modifier.testTag("nav_tab_members"),
                )
                NavigationBarItem(
                    selected = uiState.currentTab == AppTab.STATISTICS,
                    onClick = { viewModel.selectTab(AppTab.STATISTICS) },
                    icon = {
                        Icon(
                            imageVector = if (uiState.currentTab == AppTab.STATISTICS) {
                                Icons.Rounded.BarChart
                            } else {
                                Icons.Outlined.BarChart
                            },
                            contentDescription = stringResource(R.string.tab_statistics),
                        )
                    },
                    label = {
                        Text(
                            text = stringResource(R.string.tab_statistics),
                            fontSize = 10.sp,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = if (uiState.currentTab == AppTab.STATISTICS) {
                                FontWeight.SemiBold
                            } else {
                                FontWeight.Normal
                            },
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                    modifier = Modifier.testTag("nav_tab_statistics"),
                )
                NavigationBarItem(
                    selected = uiState.currentTab == AppTab.TARGETS,
                    onClick = { viewModel.selectTab(AppTab.TARGETS) },
                    icon = {
                        Icon(
                            imageVector = if (uiState.currentTab == AppTab.TARGETS) {
                                Icons.Rounded.Flag
                            } else {
                                Icons.Outlined.Flag
                            },
                            contentDescription = stringResource(R.string.tab_targets),
                        )
                    },
                    label = {
                        Text(
                            text = stringResource(R.string.tab_targets),
                            fontSize = 10.sp,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = if (uiState.currentTab == AppTab.TARGETS) {
                                FontWeight.SemiBold
                            } else {
                                FontWeight.Normal
                            },
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                    modifier = Modifier.testTag("nav_tab_targets"),
                )
                NavigationBarItem(
                    selected = uiState.currentTab == AppTab.EXECUTION,
                    onClick = { viewModel.selectTab(AppTab.EXECUTION) },
                    icon = {
                        Icon(
                            imageVector = if (uiState.currentTab == AppTab.EXECUTION) {
                                Icons.Rounded.TaskAlt
                            } else {
                                Icons.Outlined.TaskAlt
                            },
                            contentDescription = stringResource(R.string.tab_execution),
                        )
                    },
                    label = {
                        Text(
                            text = stringResource(R.string.tab_execution),
                            fontSize = 10.sp,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = if (uiState.currentTab == AppTab.EXECUTION) {
                                FontWeight.SemiBold
                            } else {
                                FontWeight.Normal
                            },
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                    modifier = Modifier.testTag("nav_tab_execution"),
                )
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            FirebaseStatusStrip(
                syncStatus = cloudSyncStatus,
                userEmail = viewModel.userEmail,
                isAdmin = authorizedAccess?.isAdmin == true,
                leaderCount = authorizedAccess?.workspace?.authorizedEmails?.size ?: 0,
                onRequestSignIn = onRequestSignIn,
                onOpenSettings = {
                    if (authorizedAccess != null) {
                        showFirebaseSettingsSheet = true
                    } else if (!viewModel.userEmail.isNullOrBlank()) {
                        showUnauthorizedSheet = true
                    } else {
                        onRequestSignIn()
                    }
                },
                onRequestSignOut = { showSignOutDialog = true },
            )

            Box(modifier = Modifier.weight(1f)) {
                when (uiState.currentTab) {
                    AppTab.ATTENDANCE -> AttendanceScreen(
                        uiState = uiState,
                        onShiftWeek = viewModel::shiftWeek,
                        onShiftMonth = viewModel::shiftMonth,
                        onSelectWeek = viewModel::selectWeek,
                        onSelectMeeting = viewModel::selectMeeting,
                        onSelectGroup = viewModel::setAttendanceGroupFilter,
                        onSearchChange = viewModel::setAttendanceSearchQuery,
                        onToggleSingle = viewModel::toggleSingleAttendance,
                        onSaveFullWeek = viewModel::saveFullWeekAttendance,
                        onToggleMultiSelectMode = viewModel::toggleMultiSelectMode,
                        onStartMultiSelectWith = viewModel::startMultiSelectWith,
                        onToggleMemberSelection = viewModel::toggleMemberSelection,
                        onSelectAllVisible = viewModel::selectAllVisible,
                        onClearSelection = viewModel::clearSelection,
                        onExitMultiSelect = viewModel::exitMultiSelect,
                        onQuickBatchCheckIn = viewModel::applyQuickBatchCheckIn,
                        onApplyBatchAttendance = viewModel::applyBatchAttendance,
                    )

                    AppTab.MEMBERS -> MembersScreen(
                        uiState = uiState,
                        onSelectGroup = viewModel::setMembersGroupFilter,
                        onSelectCategory = viewModel::setMembersCategoryFilter,
                        onSearchChange = viewModel::setMembersSearchQuery,
                        onAddMember = viewModel::addMember,
                        onUpdateMember = viewModel::updateMember,
                        onDeleteMember = viewModel::deleteMember,
                        onDeleteMembers = { ids -> viewModel.deleteMembers(ids) },
                    )

                    AppTab.STATISTICS -> StatisticsScreen(
                        uiState = uiState,
                        onShiftMonth = viewModel::shiftMonth,
                        onShiftYear = viewModel::shiftYear,
                        onSelectPeriod = viewModel::setStatsPeriodFilter,
                        onSelectCategoryFilter = viewModel::setStatsCategoryFilter,
                        onOpenExcelExport = {
                            viewModel.resetExportState()
                            showExcelExportSheet = true
                        },
                        onOpenTargetsTab = { viewModel.selectTab(AppTab.TARGETS) },
                    )

                    AppTab.TARGETS -> TargetsScreen(
                        uiState = uiState,
                        onShiftMonth = viewModel::shiftMonth,
                        onShiftYear = viewModel::shiftYear,
                        onSaveMonthTargets = viewModel::saveTargets,
                        onClearMonthOverride = viewModel::clearMonthTargetOverride,
                        onSaveYearTargets = viewModel::saveYearTargets,
                    )

                    AppTab.EXECUTION -> ExecutionScreen(
                        uiState = uiState,
                        executionState = executionState,
                        onShiftWeek = viewModel::shiftWeek,
                        onSelectStatusFilter = viewModel::setCareStatusFilter,
                        onSelectGroupFilter = viewModel::setCareGroupFilter,
                        onToggleDone = viewModel::toggleCareDone,
                        onUpdateCareDetails = viewModel::updateCareDetails,
                        onAddManualCareMember = viewModel::addManualCareMember,
                        onRemoveCareAction = viewModel::removeCareAction,
                    )
                }
            }
        }
    }

    if (showFirebaseSettingsSheet && authorizedAccess != null && !viewModel.userEmail.isNullOrBlank()) {
        FirebaseSettingsBottomSheet(
            workspace = authorizedAccess.workspace,
            databaseId = viewModel.databaseId,
            userEmail = viewModel.userEmail,
            isAdmin = authorizedAccess.isAdmin,
            syncStatus = cloudSyncStatus,
            memberCount = uiState.allMembers.size,
            isUpdatingLeaders = isUpdatingLeaders,
            isSeedingData = isSeedingData,
            onAddLeaderEmail = viewModel::addLeaderEmail,
            onRemoveLeaderEmail = viewModel::removeLeaderEmail,
            onTriggerSeed = viewModel::triggerSeedInitialData,
            onSignOut = {
                showFirebaseSettingsSheet = false
                showSignOutDialog = true
            },
            onDismiss = { showFirebaseSettingsSheet = false },
        )
    }

    if (showUnauthorizedSheet && !viewModel.userEmail.isNullOrBlank()) {
        UnauthorizedInfoBottomSheet(
            userEmail = viewModel.userEmail,
            onSignOut = {
                showUnauthorizedSheet = false
                onSignOut()
            },
            onDismiss = { showUnauthorizedSheet = false },
        )
    }

    if (showSignOutDialog && !viewModel.userEmail.isNullOrBlank()) {
        SignOutConfirmDialog(
            userEmail = viewModel.userEmail,
            onConfirm = {
                showSignOutDialog = false
                onSignOut()
            },
            onDismiss = { showSignOutDialog = false },
        )
    }

    if (showExcelExportSheet) {
        ExcelExportBottomSheet(
            initialConfig = exportConfig,
            defaultYear = uiState.selectedYear,
            defaultMonth = uiState.selectedMonth,
            availableGroups = uiState.availableGroups,
            exportState = exportState,
            onExport = { config, year, month, startMillis, endMillis ->
                viewModel.runExcelExport(config, year, month, startMillis, endMillis)
            },
            onResetState = viewModel::resetExportState,
            onDismiss = { showExcelExportSheet = false },
        )
    }
}
