package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.local.CareAction
import com.example.data.local.MeetingType
import com.example.data.local.Member
import com.example.data.local.SeedData
import com.example.data.local.WeeklyAttendance
import com.example.data.prefs.AttendanceTargets
import com.example.data.prefs.TargetPreferencesStore
import com.example.util.VietnameseUtils
import com.example.util.WeekInfo
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.concurrent.ConcurrentHashMap

sealed interface WorkspaceAccessState {
    data object Guest : WorkspaceAccessState
    data object Loading : WorkspaceAccessState
    data class Authorized(
        val workspace: WorkspaceDoc,
        val isAdmin: Boolean,
    ) : WorkspaceAccessState

    data class Unauthorized(
        val userEmail: String,
    ) : WorkspaceAccessState

    data class Error(
        val message: String,
    ) : WorkspaceAccessState
}

data class SyncSnapshotMeta(
    val isFromCache: Boolean = true,
    val hasPendingWrites: Boolean = false,
)

data class MembersSnapshot(
    val members: List<Member> = emptyList(),
    val meta: SyncSnapshotMeta = SyncSnapshotMeta(),
)

data class AttendanceSnapshot(
    val records: List<WeeklyAttendance> = emptyList(),
    val meta: SyncSnapshotMeta = SyncSnapshotMeta(),
)

data class GoalsSnapshot(
    val goalsByScope: Map<String, AttendanceTargets> = emptyMap(),
    val meta: SyncSnapshotMeta = SyncSnapshotMeta(),
)

data class CareActionsSnapshot(
    val actions: List<CareAction> = emptyList(),
    val meta: SyncSnapshotMeta = SyncSnapshotMeta(),
)

class FirestoreAttendanceRepository(
    context: Context,
    val userEmailLower: String,
) {
    private val appContext = context.applicationContext
    val databaseId: String = appContext.getString(R.string.firestore_database_id)

    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(databaseId).apply {
        runCatching {
            firestoreSettings = FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(
                    PersistentCacheSettings.newBuilder()
                        .setSizeBytes(FirebaseFirestoreSettings.CACHE_SIZE_UNLIMITED)
                        .build()
                )
                .build()
        }
    }

    private val workspacesCol get() = db.collection(COL_WORKSPACES)
    private val membersCol get() = db.collection(COL_MEMBERS)
    private val attendanceCol get() = db.collection(COL_ATTENDANCE)
    private val goalsCol get() = db.collection(COL_GOALS)
    private val actionsCol get() = db.collection(COL_ACTIONS)
    private val workspaceRef get() = workspacesCol.document(FirestoreDocIds.WORKSPACE_ID)

    @Volatile
    private var cachedWorkspace: WorkspaceDoc? = null

    private val knownMemberDocIds = ConcurrentHashMap.newKeySet<String>()
    private val knownAttendanceDocIds = ConcurrentHashMap.newKeySet<String>()
    private val knownGoalDocIds = ConcurrentHashMap.newKeySet<String>()
    private val knownActionDocIds = ConcurrentHashMap.newKeySet<String>()

    private val _writeErrors = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val writeErrors: SharedFlow<String> = _writeErrors.asSharedFlow()

    private fun currentAuthorizedEmails(): List<String> {
        val list = cachedWorkspace?.authorizedEmails.orEmpty()
        return if (list.isNotEmpty()) list else listOf(userEmailLower)
    }

    fun observeWorkspace(): Flow<WorkspaceAccessState> = workspaceRef
        .snapshots(MetadataChanges.INCLUDE)
        .map<DocumentSnapshot, WorkspaceAccessState> { snap ->
            if (!snap.exists()) {
                if (userEmailLower == BOOTSTRAP_ADMIN_EMAIL) {
                    WorkspaceAccessState.Loading
                } else {
                    WorkspaceAccessState.Unauthorized(userEmailLower)
                }
            } else {
                val doc = snap.toObject(
                    WorkspaceDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                )
                if (doc == null) {
                    WorkspaceAccessState.Unauthorized(userEmailLower)
                } else {
                    cachedWorkspace = doc
                    val allowed = userEmailLower in doc.authorizedEmails
                    if (allowed) {
                        WorkspaceAccessState.Authorized(
                            workspace = doc,
                            isAdmin = userEmailLower == doc.adminEmail || userEmailLower == BOOTSTRAP_ADMIN_EMAIL,
                        )
                    } else {
                        WorkspaceAccessState.Unauthorized(userEmailLower)
                    }
                }
            }
        }
        .catch { e ->
            handleFirestoreError(e, OperationType.GET, "$COL_WORKSPACES/${FirestoreDocIds.WORKSPACE_ID}")
            if (userEmailLower != BOOTSTRAP_ADMIN_EMAIL) {
                emit(WorkspaceAccessState.Unauthorized(userEmailLower))
            } else {
                emit(WorkspaceAccessState.Error(userFriendlyFirestoreMessage(e)))
            }
        }

    suspend fun ensureBootstrapAndSeedIfAdmin(): Result<Boolean> = runCatching {
        if (userEmailLower != BOOTSTRAP_ADMIN_EMAIL) return@runCatching false

        val existing = runCatching { workspaceRef.get().await() }.getOrNull()
        val workspaceDoc = if (existing == null || !existing.exists()) {
            val initialEmails = listOf(BOOTSTRAP_ADMIN_EMAIL)
            val payload = FirestorePayloads.workspaceCreateMap(
                adminEmail = BOOTSTRAP_ADMIN_EMAIL,
                authorizedEmails = initialEmails,
                seeded = false,
                nextMemberNumber = 113,
            )
            workspaceRef.set(payload).await()
            WorkspaceDoc(
                id = FirestoreDocIds.WORKSPACE_ID,
                name = "Phòng Nhóm Tân Phú",
                adminEmail = BOOTSTRAP_ADMIN_EMAIL,
                authorizedEmails = initialEmails,
                seeded = false,
                nextMemberNumber = 113,
                updatedBy = BOOTSTRAP_ADMIN_EMAIL,
            )
        } else {
            existing.toObject(
                WorkspaceDoc::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            ) ?: return@runCatching false
        }
        cachedWorkspace = workspaceDoc

        if (!workspaceDoc.seeded) {
            seedInitialDataset(workspaceDoc.authorizedEmails)
            true
        } else {
            false
        }
    }.onFailure { e ->
        handleFirestoreError(e, OperationType.WRITE, "$COL_WORKSPACES/${FirestoreDocIds.WORKSPACE_ID}")
    }

    suspend fun seedInitialDataset(authorizedEmails: List<String> = currentAuthorizedEmails()): Result<Int> =
        runCatching {
            val seedMembers = SeedData.buildSeedMembers()
            val seedAttendance = SeedData.buildRealDec2026Attendance()
            val defaultGoals = listOf(
                TargetPreferencesStore.SCOPE_DEFAULT to AttendanceTargets(),
                TargetPreferencesStore.scopeKeyForYear(2026) to TargetPreferencesStore.defaultYearTargets(),
            )

            val ops = mutableListOf<Pair<DocumentReference, Map<String, Any>>>()
            seedMembers.forEach { member ->
                val docId = FirestoreDocIds.memberDocId(member.id)
                ops.add(
                    membersCol.document(docId) to FirestorePayloads.memberCreateMap(
                        member = member,
                        authorizedEmails = authorizedEmails,
                        updatedBy = userEmailLower,
                    )
                )
                knownMemberDocIds.add(docId)
            }
            seedAttendance.forEach { rec ->
                val docId = FirestoreDocIds.attendanceDocId(rec.memberId, rec.year, rec.month, rec.weekOfMonth)
                ops.add(
                    attendanceCol.document(docId) to FirestorePayloads.attendanceCreateMap(
                        record = rec,
                        authorizedEmails = authorizedEmails,
                        updatedBy = userEmailLower,
                    )
                )
                knownAttendanceDocIds.add(docId)
            }
            defaultGoals.forEach { (scopeKey, targets) ->
                val docId = FirestoreDocIds.goalDocId(scopeKey)
                ops.add(
                    goalsCol.document(docId) to FirestorePayloads.goalCreateMap(
                        scopeKey = scopeKey,
                        targets = targets,
                        authorizedEmails = authorizedEmails,
                        updatedBy = userEmailLower,
                    )
                )
                knownGoalDocIds.add(docId)
            }

            commitInChunks(ops)

            val maxId = (seedMembers.maxOfOrNull { it.id } ?: 112) + 1
            workspaceRef.update(
                mapOf(
                    "seeded" to true,
                    "nextMemberNumber" to maxId,
                    "updatedBy" to userEmailLower,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            seedMembers.size
        }.onFailure { e ->
            handleFirestoreError(e, OperationType.WRITE, COL_MEMBERS)
        }

    fun observeMembers(): Flow<MembersSnapshot> = membersCol
        .whereArrayContains("authorizedEmails", userEmailLower)
        .snapshots(MetadataChanges.INCLUDE)
        .map { snap ->
            val list = snap.documents.mapNotNull { doc ->
                knownMemberDocIds.add(doc.id)
                doc.toObject(
                    MemberDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                )?.toDomain()
            }.sortedWith(
                compareBy<Member> { it.groupNumber }
                    .thenBy { it.firstName }
                    .thenBy { it.lastName }
                    .thenBy { it.id }
            )
            MembersSnapshot(
                members = list,
                meta = SyncSnapshotMeta(
                    isFromCache = snap.metadata.isFromCache,
                    hasPendingWrites = snap.metadata.hasPendingWrites(),
                ),
            )
        }
        .catch { e ->
            handleFirestoreError(e, OperationType.LIST, COL_MEMBERS)
            throw e
        }

    fun observeAttendance(): Flow<AttendanceSnapshot> = attendanceCol
        .whereArrayContains("authorizedEmails", userEmailLower)
        .snapshots(MetadataChanges.INCLUDE)
        .map { snap ->
            val list = snap.documents.mapNotNull { doc ->
                knownAttendanceDocIds.add(doc.id)
                doc.toObject(
                    AttendanceDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                )?.toDomain()
            }
            AttendanceSnapshot(
                records = list,
                meta = SyncSnapshotMeta(
                    isFromCache = snap.metadata.isFromCache,
                    hasPendingWrites = snap.metadata.hasPendingWrites(),
                ),
            )
        }
        .catch { e ->
            handleFirestoreError(e, OperationType.LIST, COL_ATTENDANCE)
            throw e
        }

    fun observeGoals(): Flow<GoalsSnapshot> = goalsCol
        .whereArrayContains("authorizedEmails", userEmailLower)
        .snapshots(MetadataChanges.INCLUDE)
        .map { snap ->
            val map = linkedMapOf<String, AttendanceTargets>()
            snap.documents.forEach { doc ->
                knownGoalDocIds.add(doc.id)
                val parsed = doc.toObject(
                    GoalDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                )
                if (parsed != null && parsed.scopeKey.isNotBlank()) {
                    map[parsed.scopeKey] = parsed.toTargets()
                }
            }
            GoalsSnapshot(
                goalsByScope = map,
                meta = SyncSnapshotMeta(
                    isFromCache = snap.metadata.isFromCache,
                    hasPendingWrites = snap.metadata.hasPendingWrites(),
                ),
            )
        }
        .catch { e ->
            handleFirestoreError(e, OperationType.LIST, COL_GOALS)
            throw e
        }

    fun observeCareActions(): Flow<CareActionsSnapshot> = actionsCol
        .whereArrayContains("authorizedEmails", userEmailLower)
        .snapshots(MetadataChanges.INCLUDE)
        .map { snap ->
            val list = snap.documents.mapNotNull { doc ->
                knownActionDocIds.add(doc.id)
                doc.toObject(
                    CareActionDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                )?.toDomain()
            }
            CareActionsSnapshot(
                actions = list,
                meta = SyncSnapshotMeta(
                    isFromCache = snap.metadata.isFromCache,
                    hasPendingWrites = snap.metadata.hasPendingWrites(),
                ),
            )
        }
        .catch { e ->
            handleFirestoreError(e, OperationType.LIST, COL_ACTIONS)
            throw e
        }

    // --- Offline-First Realtime Mutations (Instant local write + automatic background sync) ---

    fun upsertAttendanceRecord(record: WeeklyAttendance) {
        val docId = FirestoreDocIds.attendanceDocId(
            memberNumber = record.memberId,
            year = record.year,
            month = record.month,
            weekOfMonth = record.weekOfMonth,
        )
        val ref = attendanceCol.document(docId)
        val isExisting = docId in knownAttendanceDocIds
        val task = if (isExisting) {
            ref.update(FirestorePayloads.attendanceUpdateMap(record, userEmailLower))
        } else {
            knownAttendanceDocIds.add(docId)
            ref.set(FirestorePayloads.attendanceCreateMap(record, currentAuthorizedEmails(), userEmailLower))
        }
        task.addOnFailureListener { e ->
            val op = if (isExisting) OperationType.UPDATE else OperationType.CREATE
            handleFirestoreError(e, op, "$COL_ATTENDANCE/$docId")
            _writeErrors.tryEmit(userFriendlyFirestoreMessage(e))
        }
    }

    fun upsertAttendanceBatch(
        memberIds: List<Int>,
        week: WeekInfo,
        meetings: Set<MeetingType>,
        markPresent: Boolean,
        existingByMember: Map<Int, WeeklyAttendance>,
    ): List<WeeklyAttendance> {
        val emails = currentAuthorizedEmails()
        val snapshots = mutableListOf<WeeklyAttendance>()
        val batch = db.batch()
        memberIds.forEach { memberId ->
            val existing = existingByMember[memberId]
            val base = existing ?: WeeklyAttendance(
                memberId = memberId,
                year = week.year,
                month = week.month,
                weekOfMonth = week.weekOfMonth,
                weekStartDate = week.startDate,
                weekEndDate = week.endDate,
            )
            snapshots.add(base)
            val updated = base
                .copy(weekStartDate = week.startDate, weekEndDate = week.endDate)
                .withMeetingsValue(meetings, markPresent)
            val docId = FirestoreDocIds.attendanceDocId(memberId, week.year, week.month, week.weekOfMonth)
            val ref = attendanceCol.document(docId)
            if (docId in knownAttendanceDocIds) {
                batch.update(ref, FirestorePayloads.attendanceUpdateMap(updated, userEmailLower))
            } else {
                knownAttendanceDocIds.add(docId)
                batch.set(ref, FirestorePayloads.attendanceCreateMap(updated, emails, userEmailLower))
            }
        }
        batch.commit().addOnFailureListener { e ->
            handleFirestoreError(e, OperationType.WRITE, COL_ATTENDANCE)
            _writeErrors.tryEmit(userFriendlyFirestoreMessage(e))
        }
        return snapshots
    }

    fun restoreAttendanceSnapshots(snapshots: List<WeeklyAttendance>) {
        if (snapshots.isEmpty()) return
        val emails = currentAuthorizedEmails()
        val batch = db.batch()
        snapshots.forEach { snap ->
            val docId = FirestoreDocIds.attendanceDocId(snap.memberId, snap.year, snap.month, snap.weekOfMonth)
            val ref = attendanceCol.document(docId)
            if (docId in knownAttendanceDocIds) {
                batch.update(ref, FirestorePayloads.attendanceUpdateMap(snap, userEmailLower))
            } else {
                knownAttendanceDocIds.add(docId)
                batch.set(ref, FirestorePayloads.attendanceCreateMap(snap, emails, userEmailLower))
            }
        }
        batch.commit().addOnFailureListener { e ->
            handleFirestoreError(e, OperationType.WRITE, COL_ATTENDANCE)
            _writeErrors.tryEmit(userFriendlyFirestoreMessage(e))
        }
    }

    fun addMember(
        nextMemberNumber: Int,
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
    ): Member {
        val trimmedLast = lastName.trim()
        val trimmedFirst = firstName.trim()
        val member = Member(
            id = nextMemberNumber,
            lastName = trimmedLast,
            firstName = trimmedFirst,
            searchNameNoAccent = VietnameseUtils.buildSearchKey(trimmedLast, trimmedFirst),
            isNew = isNew,
            groupNumber = groupNumber,
            birthYear = birthYear,
            gender = gender,
            category = category.trim().uppercase(),
            note = note.trim(),
            baptismDate = baptismDate.trim(),
            occupation = occupation.trim(),
        )
        val docId = FirestoreDocIds.memberDocId(member.id)
        knownMemberDocIds.add(docId)
        val emails = currentAuthorizedEmails()

        val batch = db.batch()
        batch.set(
            membersCol.document(docId),
            FirestorePayloads.memberCreateMap(member, emails, userEmailLower),
        )
        batch.update(
            workspaceRef,
            mapOf(
                "nextMemberNumber" to (nextMemberNumber + 1),
                "updatedBy" to userEmailLower,
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        )
        batch.commit().addOnFailureListener { e ->
            handleFirestoreError(e, OperationType.CREATE, "$COL_MEMBERS/$docId")
            _writeErrors.tryEmit(userFriendlyFirestoreMessage(e))
        }
        return member
    }

    fun updateMember(member: Member) {
        val trimmedLast = member.lastName.trim()
        val trimmedFirst = member.firstName.trim()
        val normalized = member.copy(
            lastName = trimmedLast,
            firstName = trimmedFirst,
            searchNameNoAccent = VietnameseUtils.buildSearchKey(trimmedLast, trimmedFirst),
            category = member.category.trim().uppercase(),
            note = member.note.trim(),
            baptismDate = member.baptismDate.trim(),
            occupation = member.occupation.trim(),
        )
        val docId = FirestoreDocIds.memberDocId(normalized.id)
        membersCol.document(docId)
            .update(FirestorePayloads.memberUpdateMap(normalized, userEmailLower))
            .addOnFailureListener { e ->
                handleFirestoreError(e, OperationType.UPDATE, "$COL_MEMBERS/$docId")
                _writeErrors.tryEmit(userFriendlyFirestoreMessage(e))
            }
    }

    fun deleteMembersAndRelated(
        memberIds: Set<Int>,
        allAttendance: List<WeeklyAttendance>,
        allCareActions: List<CareAction>,
    ) {
        if (memberIds.isEmpty()) return
        val refs = mutableListOf<DocumentReference>()
        memberIds.forEach { mId ->
            val mDocId = FirestoreDocIds.memberDocId(mId)
            knownMemberDocIds.remove(mDocId)
            refs.add(membersCol.document(mDocId))
        }
        allAttendance.filter { it.memberId in memberIds }.forEach { rec ->
            val aDocId = FirestoreDocIds.attendanceDocId(rec.memberId, rec.year, rec.month, rec.weekOfMonth)
            knownAttendanceDocIds.remove(aDocId)
            refs.add(attendanceCol.document(aDocId))
        }
        allCareActions.filter { it.memberId in memberIds }.forEach { act ->
            val cDocId = FirestoreDocIds.careActionDocId(act.memberId, act.weekStartIso)
            knownActionDocIds.remove(cDocId)
            refs.add(actionsCol.document(cDocId))
        }

        refs.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { batch.delete(it) }
            batch.commit().addOnFailureListener { e ->
                handleFirestoreError(e, OperationType.DELETE, COL_MEMBERS)
                _writeErrors.tryEmit(userFriendlyFirestoreMessage(e))
            }
        }
    }

    fun saveGoal(scopeKey: String, targets: AttendanceTargets) {
        val docId = FirestoreDocIds.goalDocId(scopeKey)
        val ref = goalsCol.document(docId)
        val isExisting = docId in knownGoalDocIds
        val task = if (isExisting) {
            ref.update(FirestorePayloads.goalUpdateMap(targets, userEmailLower))
        } else {
            knownGoalDocIds.add(docId)
            ref.set(FirestorePayloads.goalCreateMap(scopeKey, targets, currentAuthorizedEmails(), userEmailLower))
        }
        task.addOnFailureListener { e ->
            val op = if (isExisting) OperationType.UPDATE else OperationType.CREATE
            handleFirestoreError(e, op, "$COL_GOALS/$docId")
            _writeErrors.tryEmit(userFriendlyFirestoreMessage(e))
        }
    }

    fun deleteGoal(scopeKey: String) {
        val docId = FirestoreDocIds.goalDocId(scopeKey)
        knownGoalDocIds.remove(docId)
        goalsCol.document(docId).delete().addOnFailureListener { e ->
            handleFirestoreError(e, OperationType.DELETE, "$COL_GOALS/$docId")
            _writeErrors.tryEmit(userFriendlyFirestoreMessage(e))
        }
    }

    fun saveCareAction(action: CareAction) {
        val docId = FirestoreDocIds.careActionDocId(action.memberId, action.weekStartIso)
        val ref = actionsCol.document(docId)
        val isExisting = docId in knownActionDocIds
        val task = if (isExisting) {
            ref.update(FirestorePayloads.careActionUpdateMap(action, userEmailLower))
        } else {
            knownActionDocIds.add(docId)
            ref.set(FirestorePayloads.careActionCreateMap(action, currentAuthorizedEmails(), userEmailLower))
        }
        task.addOnFailureListener { e ->
            val op = if (isExisting) OperationType.UPDATE else OperationType.CREATE
            handleFirestoreError(e, op, "$COL_ACTIONS/$docId")
            _writeErrors.tryEmit(userFriendlyFirestoreMessage(e))
        }
    }

    fun deleteCareAction(memberId: Int, weekStartIso: String) {
        val docId = FirestoreDocIds.careActionDocId(memberId, weekStartIso)
        knownActionDocIds.remove(docId)
        actionsCol.document(docId).delete().addOnFailureListener { e ->
            handleFirestoreError(e, OperationType.DELETE, "$COL_ACTIONS/$docId")
            _writeErrors.tryEmit(userFriendlyFirestoreMessage(e))
        }
    }

    // --- Admin: Manage 10-Leader Allowlist & Propagate Across Collections ---

    suspend fun updateAuthorizedEmails(
        updatedEmails: List<String>,
        allMembers: List<Member>,
        allAttendance: List<WeeklyAttendance>,
        allGoalScopes: Collection<String>,
        allCareActions: List<CareAction>,
    ): Result<Unit> = runCatching {
        val ws = cachedWorkspace ?: throw IllegalStateException("Chưa tải cấu hình nhóm.")
        val cleaned = (listOf(ws.adminEmail) + updatedEmails)
            .map { it.trim().lowercase() }
            .filter { it.isNotBlank() && "@" in it }
            .distinct()
            .take(MAX_LEADERS)

        require(cleaned.isNotEmpty() && cleaned.size <= MAX_LEADERS) {
            "Danh sách phụ trách cần từ 1 đến $MAX_LEADERS email hợp lệ."
        }

        // 1. Update workspace allowlist first so firestore.rules validates propagation
        workspaceRef.update(
            mapOf(
                "authorizedEmails" to cleaned,
                "updatedBy" to userEmailLower,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()

        cachedWorkspace = ws.copy(authorizedEmails = cleaned)

        // 2. Propagate updated authorizedEmails to all docs in members, attendance, goals, actions
        val updateFields = mapOf(
            "authorizedEmails" to cleaned,
            "updatedBy" to userEmailLower,
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        val refs = mutableListOf<DocumentReference>()
        allMembers.forEach { refs.add(membersCol.document(FirestoreDocIds.memberDocId(it.id))) }
        allAttendance.forEach {
            refs.add(attendanceCol.document(FirestoreDocIds.attendanceDocId(it.memberId, it.year, it.month, it.weekOfMonth)))
        }
        allGoalScopes.forEach { refs.add(goalsCol.document(FirestoreDocIds.goalDocId(it))) }
        allCareActions.forEach {
            refs.add(actionsCol.document(FirestoreDocIds.careActionDocId(it.memberId, it.weekStartIso)))
        }

        refs.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { ref -> batch.update(ref, updateFields) }
            batch.commit().await()
        }
    }.onFailure { e ->
        handleFirestoreError(e, OperationType.UPDATE, "$COL_WORKSPACES/${FirestoreDocIds.WORKSPACE_ID}")
    }

    private suspend fun commitInChunks(ops: List<Pair<DocumentReference, Map<String, Any>>>) {
        ops.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { (ref, payload) -> batch.set(ref, payload) }
            batch.commit().await()
        }
    }

    companion object {
        const val BOOTSTRAP_ADMIN_EMAIL = "ndpn211@gmail.com"
        const val MAX_LEADERS = 10
        const val COL_WORKSPACES = "workspaces"
        const val COL_MEMBERS = "members"
        const val COL_ATTENDANCE = "attendance"
        const val COL_GOALS = "goals"
        const val COL_ACTIONS = "actions"
    }
}
