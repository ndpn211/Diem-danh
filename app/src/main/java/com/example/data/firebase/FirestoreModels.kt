package com.example.data.firebase

import androidx.annotation.Keep
import com.example.data.local.CareAction
import com.example.data.local.Member
import com.example.data.local.WeeklyAttendance
import com.example.data.prefs.AttendanceTargets
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

@Keep
@IgnoreExtraProperties
data class WorkspaceDoc(
    @DocumentId val id: String = "",
    val name: String = "Phòng Nhóm Tân Phú",
    val adminEmail: String = "",
    val authorizedEmails: List<String> = emptyList(),
    val seeded: Boolean = false,
    val nextMemberNumber: Int = 113,
    val updatedBy: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class MemberDoc(
    @DocumentId val id: String = "",
    val memberNumber: Int = 0,
    val lastName: String = "",
    val firstName: String = "",
    val searchNameNoAccent: String = "",
    val newMember: Boolean = false,
    val groupNumber: Int = 1,
    val birthYear: Int = 2000,
    val gender: String = "Nam",
    val category: String = "TNDL",
    val note: String = "",
    val baptismDate: String = "",
    val occupation: String = "",
    val authorizedEmails: List<String> = emptyList(),
    val updatedBy: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    fun toDomain(): Member = Member(
        id = memberNumber,
        lastName = lastName,
        firstName = firstName,
        searchNameNoAccent = searchNameNoAccent,
        isNew = newMember,
        groupNumber = groupNumber,
        birthYear = birthYear,
        gender = gender,
        category = category,
        note = note,
        baptismDate = baptismDate,
        occupation = occupation,
    )
}

@Keep
@IgnoreExtraProperties
data class AttendanceDoc(
    @DocumentId val id: String = "",
    val memberNumber: Int = 0,
    val year: Int = 2026,
    val month: Int = 12,
    val weekOfMonth: Int = 1,
    val weekStartDate: String = "",
    val weekEndDate: String = "",
    val cauNguyen: Boolean = false,
    val diRaPAm: Boolean = false,
    val ncss: Boolean = false,
    val ndTGia: Boolean = false,
    val toNho: Boolean = false,
    val banChua: Boolean = false,
    val ntTri: Boolean = false,
    val authorizedEmails: List<String> = emptyList(),
    val updatedBy: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    fun toDomain(): WeeklyAttendance = WeeklyAttendance(
        id = memberNumber * 10000 + year % 100 * 100 + month * 10 + weekOfMonth,
        memberId = memberNumber,
        year = year,
        month = month,
        weekOfMonth = weekOfMonth,
        weekStartDate = weekStartDate,
        weekEndDate = weekEndDate,
        cauNguyen = cauNguyen,
        diRaPAm = diRaPAm,
        ncss = ncss,
        ndTGia = ndTGia,
        toNho = toNho,
        banChua = banChua,
        ntTri = ntTri,
    )
}

@Keep
@IgnoreExtraProperties
data class GoalDoc(
    @DocumentId val id: String = "",
    val scopeKey: String = "",
    val totalMembers: Int = 0,
    val cauNguyen: Int = 0,
    val diRaPAm: Int = 0,
    val ndTGia: Int = 0,
    val toNho: Int = 0,
    val banChua: Int = 0,
    val ntTri: Int = 0,
    val ncss: Int = 0,
    val regularMembers: Int = 0,
    val baptisms: Int = 0,
    val authorizedEmails: List<String> = emptyList(),
    val updatedBy: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    fun toTargets(): AttendanceTargets = AttendanceTargets(
        totalMembers = totalMembers,
        cauNguyen = cauNguyen,
        diRaPAm = diRaPAm,
        ndTGia = ndTGia,
        toNho = toNho,
        banChua = banChua,
        ntTri = ntTri,
        ncss = ncss,
        regularMembers = regularMembers,
        baptisms = baptisms,
    )
}

@Keep
@IgnoreExtraProperties
data class CareActionDoc(
    @DocumentId val id: String = "",
    val memberNumber: Int = 0,
    val weekStartIso: String = "",
    val reason: String = "",
    val method: String = "",
    val assignee: String = "",
    val done: Boolean = false,
    val completedAt: String = "",
    val manual: Boolean = false,
    val authorizedEmails: List<String> = emptyList(),
    val updatedBy: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    fun toDomain(): CareAction = CareAction(
        id = (memberNumber.toString() + "_" + weekStartIso).hashCode(),
        memberId = memberNumber,
        weekStartIso = weekStartIso,
        reason = reason,
        method = method,
        assignee = assignee,
        isDone = done,
        completedAt = completedAt,
        isManual = manual,
        updatedAt = updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
    )
}

object FirestoreDocIds {
    const val WORKSPACE_ID = "tan_phu"

    fun memberDocId(memberNumber: Int): String = "m_$memberNumber"

    fun attendanceDocId(memberNumber: Int, year: Int, month: Int, weekOfMonth: Int): String =
        "a_${memberNumber}_${year}_${month}_$weekOfMonth"

    fun goalDocId(scopeKey: String): String = scopeKey

    fun careActionDocId(memberNumber: Int, weekStartIso: String): String =
        "c_${memberNumber}_$weekStartIso"
}

object FirestorePayloads {
    fun workspaceCreateMap(
        adminEmail: String,
        authorizedEmails: List<String>,
        seeded: Boolean,
        nextMemberNumber: Int,
    ): Map<String, Any> = mapOf(
        "name" to "Phòng Nhóm Tân Phú",
        "adminEmail" to adminEmail,
        "authorizedEmails" to authorizedEmails,
        "seeded" to seeded,
        "nextMemberNumber" to nextMemberNumber,
        "updatedBy" to adminEmail,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    fun memberCreateMap(
        member: Member,
        authorizedEmails: List<String>,
        updatedBy: String,
    ): Map<String, Any> = mapOf(
        "memberNumber" to member.id,
        "lastName" to member.lastName.trim().take(80),
        "firstName" to member.firstName.trim().take(60),
        "searchNameNoAccent" to member.searchNameNoAccent.take(160),
        "newMember" to member.isNew,
        "groupNumber" to member.groupNumber.coerceIn(0, 999),
        "birthYear" to member.birthYear.coerceIn(1900, 2100),
        "gender" to if (member.gender == "Nữ") "Nữ" else "Nam",
        "category" to member.category.trim().uppercase().ifBlank { "TNDL" }.take(30),
        "note" to member.note.trim().take(500),
        "baptismDate" to member.baptismDate.trim().take(30),
        "occupation" to member.occupation.trim().take(100),
        "authorizedEmails" to authorizedEmails,
        "updatedBy" to updatedBy,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    fun memberUpdateMap(
        member: Member,
        updatedBy: String,
    ): Map<String, Any> = mapOf(
        "lastName" to member.lastName.trim().take(80),
        "firstName" to member.firstName.trim().take(60),
        "searchNameNoAccent" to member.searchNameNoAccent.take(160),
        "newMember" to member.isNew,
        "groupNumber" to member.groupNumber.coerceIn(0, 999),
        "birthYear" to member.birthYear.coerceIn(1900, 2100),
        "gender" to if (member.gender == "Nữ") "Nữ" else "Nam",
        "category" to member.category.trim().uppercase().ifBlank { "TNDL" }.take(30),
        "note" to member.note.trim().take(500),
        "baptismDate" to member.baptismDate.trim().take(30),
        "occupation" to member.occupation.trim().take(100),
        "updatedBy" to updatedBy,
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    fun attendanceCreateMap(
        record: WeeklyAttendance,
        authorizedEmails: List<String>,
        updatedBy: String,
    ): Map<String, Any> = mapOf(
        "memberNumber" to record.memberId,
        "year" to record.year.coerceIn(2020, 2100),
        "month" to record.month.coerceIn(1, 12),
        "weekOfMonth" to record.weekOfMonth.coerceIn(1, 6),
        "weekStartDate" to record.weekStartDate.take(20),
        "weekEndDate" to record.weekEndDate.take(20),
        "cauNguyen" to record.cauNguyen,
        "diRaPAm" to record.diRaPAm,
        "ncss" to record.ncss,
        "ndTGia" to record.ndTGia,
        "toNho" to record.toNho,
        "banChua" to record.banChua,
        "ntTri" to record.ntTri,
        "authorizedEmails" to authorizedEmails,
        "updatedBy" to updatedBy,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    fun attendanceUpdateMap(
        record: WeeklyAttendance,
        updatedBy: String,
    ): Map<String, Any> = mapOf(
        "weekStartDate" to record.weekStartDate.take(20),
        "weekEndDate" to record.weekEndDate.take(20),
        "cauNguyen" to record.cauNguyen,
        "diRaPAm" to record.diRaPAm,
        "ncss" to record.ncss,
        "ndTGia" to record.ndTGia,
        "toNho" to record.toNho,
        "banChua" to record.banChua,
        "ntTri" to record.ntTri,
        "updatedBy" to updatedBy,
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    fun goalCreateMap(
        scopeKey: String,
        targets: AttendanceTargets,
        authorizedEmails: List<String>,
        updatedBy: String,
    ): Map<String, Any> = mapOf(
        "scopeKey" to scopeKey.take(32),
        "totalMembers" to targets.totalMembers.coerceIn(0, 100_000),
        "cauNguyen" to targets.cauNguyen.coerceIn(0, 100_000),
        "diRaPAm" to targets.diRaPAm.coerceIn(0, 100_000),
        "ndTGia" to targets.ndTGia.coerceIn(0, 100_000),
        "toNho" to targets.toNho.coerceIn(0, 100_000),
        "banChua" to targets.banChua.coerceIn(0, 100_000),
        "ntTri" to targets.ntTri.coerceIn(0, 100_000),
        "ncss" to targets.ncss.coerceIn(0, 100_000),
        "regularMembers" to targets.regularMembers.coerceIn(0, 100_000),
        "baptisms" to targets.baptisms.coerceIn(0, 100_000),
        "authorizedEmails" to authorizedEmails,
        "updatedBy" to updatedBy,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    fun goalUpdateMap(
        targets: AttendanceTargets,
        updatedBy: String,
    ): Map<String, Any> = mapOf(
        "totalMembers" to targets.totalMembers.coerceIn(0, 100_000),
        "cauNguyen" to targets.cauNguyen.coerceIn(0, 100_000),
        "diRaPAm" to targets.diRaPAm.coerceIn(0, 100_000),
        "ndTGia" to targets.ndTGia.coerceIn(0, 100_000),
        "toNho" to targets.toNho.coerceIn(0, 100_000),
        "banChua" to targets.banChua.coerceIn(0, 100_000),
        "ntTri" to targets.ntTri.coerceIn(0, 100_000),
        "ncss" to targets.ncss.coerceIn(0, 100_000),
        "regularMembers" to targets.regularMembers.coerceIn(0, 100_000),
        "baptisms" to targets.baptisms.coerceIn(0, 100_000),
        "updatedBy" to updatedBy,
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    fun careActionCreateMap(
        action: CareAction,
        authorizedEmails: List<String>,
        updatedBy: String,
    ): Map<String, Any> = mapOf(
        "memberNumber" to action.memberId,
        "weekStartIso" to action.weekStartIso,
        "reason" to action.reason.trim().take(300),
        "method" to action.method.trim().take(200),
        "assignee" to action.assignee.trim().take(120),
        "done" to action.isDone,
        "completedAt" to action.completedAt.trim().take(40),
        "manual" to action.isManual,
        "authorizedEmails" to authorizedEmails,
        "updatedBy" to updatedBy,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    fun careActionUpdateMap(
        action: CareAction,
        updatedBy: String,
    ): Map<String, Any> = mapOf(
        "reason" to action.reason.trim().take(300),
        "method" to action.method.trim().take(200),
        "assignee" to action.assignee.trim().take(120),
        "done" to action.isDone,
        "completedAt" to action.completedAt.trim().take(40),
        "manual" to action.isManual,
        "updatedBy" to updatedBy,
        "updatedAt" to FieldValue.serverTimestamp(),
    )
}
