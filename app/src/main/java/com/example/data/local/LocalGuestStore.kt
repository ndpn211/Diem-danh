package com.example.data.local

import android.content.Context
import com.example.data.prefs.AttendanceTargets
import com.example.data.prefs.TargetPreferencesStore
import com.example.util.VietnameseUtils
import com.example.util.WeekInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * Device-local JSON store used when the user has not signed in (or is not yet in the 10-leader allowlist).
 * Lets anyone interact with all 5 tabs and export Excel immediately without touching Firebase Firestore.
 */
class LocalGuestStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _members = MutableStateFlow(loadMembers())
    val members: StateFlow<List<Member>> = _members.asStateFlow()

    private val _attendance = MutableStateFlow(loadAttendance())
    val attendance: StateFlow<List<WeeklyAttendance>> = _attendance.asStateFlow()

    private val _goals = MutableStateFlow(loadGoals())
    val goals: StateFlow<Map<String, AttendanceTargets>> = _goals.asStateFlow()

    private val _careActions = MutableStateFlow(loadCareActions())
    val careActions: StateFlow<List<CareAction>> = _careActions.asStateFlow()

    fun upsertAttendanceRecord(record: WeeklyAttendance) {
        val list = _attendance.value.toMutableList()
        val idx = list.indexOfFirst {
            it.memberId == record.memberId &&
                it.year == record.year &&
                it.month == record.month &&
                it.weekOfMonth == record.weekOfMonth
        }
        if (idx >= 0) list[idx] = record else list.add(record)
        _attendance.value = list
        saveAttendance(list)
    }

    fun upsertAttendanceBatch(
        memberIds: List<Int>,
        week: WeekInfo,
        meetings: Set<MeetingType>,
        markPresent: Boolean,
    ): List<WeeklyAttendance> {
        val list = _attendance.value.toMutableList()
        val snapshots = mutableListOf<WeeklyAttendance>()
        memberIds.forEach { memberId ->
            val idx = list.indexOfFirst {
                it.memberId == memberId &&
                    it.year == week.year &&
                    it.month == week.month &&
                    it.weekOfMonth == week.weekOfMonth
            }
            val base = if (idx >= 0) {
                list[idx]
            } else {
                WeeklyAttendance(
                    memberId = memberId,
                    year = week.year,
                    month = week.month,
                    weekOfMonth = week.weekOfMonth,
                    weekStartDate = week.startDate,
                    weekEndDate = week.endDate,
                )
            }
            snapshots.add(base)
            val updated = base
                .copy(weekStartDate = week.startDate, weekEndDate = week.endDate)
                .withMeetingsValue(meetings, markPresent)
            if (idx >= 0) list[idx] = updated else list.add(updated)
        }
        _attendance.value = list
        saveAttendance(list)
        return snapshots
    }

    fun restoreAttendanceSnapshots(snapshots: List<WeeklyAttendance>) {
        if (snapshots.isEmpty()) return
        val list = _attendance.value.toMutableList()
        snapshots.forEach { snap ->
            val idx = list.indexOfFirst {
                it.memberId == snap.memberId &&
                    it.year == snap.year &&
                    it.month == snap.month &&
                    it.weekOfMonth == snap.weekOfMonth
            }
            if (idx >= 0) list[idx] = snap else list.add(snap)
        }
        _attendance.value = list
        saveAttendance(list)
    }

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
    ): Member {
        val nextId = (_members.value.maxOfOrNull { it.id } ?: 0) + 1
        val trimmedLast = lastName.trim()
        val trimmedFirst = firstName.trim()
        val member = Member(
            id = nextId,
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
        val updated = (_members.value + member).sortedWith(
            compareBy<Member> { it.groupNumber }
                .thenBy { it.firstName }
                .thenBy { it.lastName }
                .thenBy { it.id }
        )
        _members.value = updated
        saveMembers(updated)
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
        val updated = _members.value.map { if (it.id == normalized.id) normalized else it }
            .sortedWith(
                compareBy<Member> { it.groupNumber }
                    .thenBy { it.firstName }
                    .thenBy { it.lastName }
                    .thenBy { it.id }
            )
        _members.value = updated
        saveMembers(updated)
    }

    fun deleteMembers(memberIds: Set<Int>) {
        if (memberIds.isEmpty()) return
        val nextMembers = _members.value.filterNot { it.id in memberIds }
        val nextAtt = _attendance.value.filterNot { it.memberId in memberIds }
        val nextCare = _careActions.value.filterNot { it.memberId in memberIds }
        _members.value = nextMembers
        _attendance.value = nextAtt
        _careActions.value = nextCare
        saveMembers(nextMembers)
        saveAttendance(nextAtt)
        saveCareActions(nextCare)
    }

    fun saveGoal(scopeKey: String, targets: AttendanceTargets) {
        val map = _goals.value.toMutableMap()
        map[scopeKey] = targets
        _goals.value = map
        saveGoals(map)
    }

    fun deleteGoal(scopeKey: String) {
        val map = _goals.value.toMutableMap()
        map.remove(scopeKey)
        _goals.value = map
        saveGoals(map)
    }

    fun saveCareAction(action: CareAction) {
        val list = _careActions.value.toMutableList()
        val idx = list.indexOfFirst {
            it.memberId == action.memberId && it.weekStartIso == action.weekStartIso
        }
        if (idx >= 0) list[idx] = action else list.add(action)
        _careActions.value = list
        saveCareActions(list)
    }

    fun deleteCareAction(memberId: Int, weekStartIso: String) {
        val next = _careActions.value.filterNot {
            it.memberId == memberId && it.weekStartIso == weekStartIso
        }
        _careActions.value = next
        saveCareActions(next)
    }

    private fun loadMembers(): List<Member> {
        val raw = prefs.getString(KEY_MEMBERS, null) ?: return SeedData.buildSeedMembers()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val last = o.optString("lastName", "")
                    val first = o.optString("firstName", "")
                    add(
                        Member(
                            id = o.optInt("id", i + 1),
                            lastName = last,
                            firstName = first,
                            searchNameNoAccent = o.optString(
                                "searchNameNoAccent",
                                VietnameseUtils.buildSearchKey(last, first),
                            ),
                            isNew = o.optBoolean("isNew", false),
                            groupNumber = o.optInt("groupNumber", 1),
                            birthYear = o.optInt("birthYear", 2000),
                            gender = o.optString("gender", "Nam"),
                            category = o.optString("category", "TNDL"),
                            note = o.optString("note", ""),
                            baptismDate = o.optString("baptismDate", ""),
                            occupation = o.optString("occupation", ""),
                        )
                    )
                }
            }
        }.getOrElse { SeedData.buildSeedMembers() }
    }

    private fun saveMembers(members: List<Member>) {
        val arr = JSONArray()
        members.forEach { m ->
            arr.put(
                JSONObject().apply {
                    put("id", m.id)
                    put("lastName", m.lastName)
                    put("firstName", m.firstName)
                    put("searchNameNoAccent", m.searchNameNoAccent)
                    put("isNew", m.isNew)
                    put("groupNumber", m.groupNumber)
                    put("birthYear", m.birthYear)
                    put("gender", m.gender)
                    put("category", m.category)
                    put("note", m.note)
                    put("baptismDate", m.baptismDate)
                    put("occupation", m.occupation)
                }
            )
        }
        prefs.edit().putString(KEY_MEMBERS, arr.toString()).apply()
    }

    private fun loadAttendance(): List<WeeklyAttendance> {
        val raw = prefs.getString(KEY_ATTENDANCE, null) ?: return SeedData.buildRealDec2026Attendance()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        WeeklyAttendance(
                            id = o.optInt("id", i + 1),
                            memberId = o.optInt("memberId", 0),
                            year = o.optInt("year", 2026),
                            month = o.optInt("month", 12),
                            weekOfMonth = o.optInt("weekOfMonth", 1),
                            weekStartDate = o.optString("weekStartDate", ""),
                            weekEndDate = o.optString("weekEndDate", ""),
                            cauNguyen = o.optBoolean("cauNguyen", false),
                            diRaPAm = o.optBoolean("diRaPAm", false),
                            ncss = o.optBoolean("ncss", false),
                            ndTGia = o.optBoolean("ndTGia", false),
                            toNho = o.optBoolean("toNho", false),
                            banChua = o.optBoolean("banChua", false),
                            ntTri = o.optBoolean("ntTri", false),
                        )
                    )
                }
            }
        }.getOrElse { SeedData.buildRealDec2026Attendance() }
    }

    private fun saveAttendance(records: List<WeeklyAttendance>) {
        val arr = JSONArray()
        records.forEach { r ->
            arr.put(
                JSONObject().apply {
                    put("id", r.id)
                    put("memberId", r.memberId)
                    put("year", r.year)
                    put("month", r.month)
                    put("weekOfMonth", r.weekOfMonth)
                    put("weekStartDate", r.weekStartDate)
                    put("weekEndDate", r.weekEndDate)
                    put("cauNguyen", r.cauNguyen)
                    put("diRaPAm", r.diRaPAm)
                    put("ncss", r.ncss)
                    put("ndTGia", r.ndTGia)
                    put("toNho", r.toNho)
                    put("banChua", r.banChua)
                    put("ntTri", r.ntTri)
                }
            )
        }
        prefs.edit().putString(KEY_ATTENDANCE, arr.toString()).apply()
    }

    private fun loadGoals(): Map<String, AttendanceTargets> {
        val defaults = mapOf(
            TargetPreferencesStore.SCOPE_DEFAULT to AttendanceTargets(),
            TargetPreferencesStore.scopeKeyForYear(2026) to TargetPreferencesStore.defaultYearTargets(),
        )
        val raw = prefs.getString(KEY_GOALS, null) ?: return defaults
        return runCatching {
            val root = JSONObject(raw)
            val result = linkedMapOf<String, AttendanceTargets>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val o = root.getJSONObject(key)
                result[key] = AttendanceTargets(
                    totalMembers = o.optInt("totalMembers", 0),
                    cauNguyen = o.optInt("cauNguyen", 0),
                    diRaPAm = o.optInt("diRaPAm", 0),
                    ndTGia = o.optInt("ndTGia", 0),
                    toNho = o.optInt("toNho", 0),
                    banChua = o.optInt("banChua", 0),
                    ntTri = o.optInt("ntTri", 0),
                    ncss = o.optInt("ncss", 0),
                    regularMembers = o.optInt("regularMembers", 0),
                    baptisms = o.optInt("baptisms", 0),
                )
            }
            if (result.isEmpty()) defaults else result
        }.getOrElse { defaults }
    }

    private fun saveGoals(goals: Map<String, AttendanceTargets>) {
        val root = JSONObject()
        goals.forEach { (scopeKey, t) ->
            root.put(
                scopeKey,
                JSONObject().apply {
                    put("totalMembers", t.totalMembers)
                    put("cauNguyen", t.cauNguyen)
                    put("diRaPAm", t.diRaPAm)
                    put("ndTGia", t.ndTGia)
                    put("toNho", t.toNho)
                    put("banChua", t.banChua)
                    put("ntTri", t.ntTri)
                    put("ncss", t.ncss)
                    put("regularMembers", t.regularMembers)
                    put("baptisms", t.baptisms)
                },
            )
        }
        prefs.edit().putString(KEY_GOALS, root.toString()).apply()
    }

    private fun loadCareActions(): List<CareAction> {
        val raw = prefs.getString(KEY_CARE_ACTIONS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        CareAction(
                            id = o.optInt("id", i + 1),
                            memberId = o.optInt("memberId", 0),
                            weekStartIso = o.optString("weekStartIso", ""),
                            reason = o.optString("reason", ""),
                            method = o.optString("method", ""),
                            assignee = o.optString("assignee", ""),
                            isDone = o.optBoolean("isDone", false),
                            completedAt = o.optString("completedAt", ""),
                            isManual = o.optBoolean("isManual", false),
                            updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
                        )
                    )
                }
            }
        }.getOrElse { emptyList() }
    }

    private fun saveCareActions(actions: List<CareAction>) {
        val arr = JSONArray()
        actions.forEach { a ->
            arr.put(
                JSONObject().apply {
                    put("id", a.id)
                    put("memberId", a.memberId)
                    put("weekStartIso", a.weekStartIso)
                    put("reason", a.reason)
                    put("method", a.method)
                    put("assignee", a.assignee)
                    put("isDone", a.isDone)
                    put("completedAt", a.completedAt)
                    put("isManual", a.isManual)
                    put("updatedAt", a.updatedAt)
                }
            )
        }
        prefs.edit().putString(KEY_CARE_ACTIONS, arr.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "tan_phu_local_guest_store"
        private const val KEY_MEMBERS = "members_json"
        private const val KEY_ATTENDANCE = "attendance_json"
        private const val KEY_GOALS = "goals_json"
        private const val KEY_CARE_ACTIONS = "care_actions_json"
    }
}
