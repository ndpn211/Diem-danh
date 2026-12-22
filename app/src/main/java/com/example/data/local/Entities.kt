package com.example.data.local

data class Member(
    val id: Int = 0,
    val lastName: String,
    val firstName: String,
    val searchNameNoAccent: String,
    val isNew: Boolean = false,
    val groupNumber: Int,
    val birthYear: Int,
    val gender: String, // "Nam" | "Nữ"
    val category: String, // SV1, SV2, SV4, SV5, SV6, TNDL, GDT, TLAO, TEEN...
    val note: String = "",
    val baptismDate: String = "",
    val occupation: String = "",
) {
    val fullName: String get() = "$lastName $firstName".trim()
}

data class WeeklyAttendance(
    val id: Int = 0,
    val memberId: Int,
    val year: Int,
    val month: Int,
    val weekOfMonth: Int,
    val weekStartDate: String,
    val weekEndDate: String,
    val cauNguyen: Boolean = false,
    val diRaPAm: Boolean = false,
    val ncss: Boolean = false,
    val ndTGia: Boolean = false,
    val toNho: Boolean = false,
    val banChua: Boolean = false,
    val ntTri: Boolean = false,
) {
    fun countPresent(): Int {
        var count = 0
        if (cauNguyen) count++
        if (diRaPAm) count++
        if (ncss) count++
        if (ndTGia) count++
        if (toNho) count++
        if (banChua) count++
        if (ntTri) count++
        return count
    }

    fun isPresent(meeting: MeetingType): Boolean = when (meeting) {
        MeetingType.CAU_NGUYEN -> cauNguyen
        MeetingType.DI_RA_P_AM -> diRaPAm
        MeetingType.NCSS -> ncss
        MeetingType.ND_T_GIA -> ndTGia
        MeetingType.TO_NHO -> toNho
        MeetingType.BAN_CHUA -> banChua
        MeetingType.NT_TRI -> ntTri
    }

    fun withMeetingValue(meeting: MeetingType, value: Boolean): WeeklyAttendance = when (meeting) {
        MeetingType.CAU_NGUYEN -> copy(cauNguyen = value)
        MeetingType.DI_RA_P_AM -> copy(diRaPAm = value)
        MeetingType.NCSS -> copy(ncss = value)
        MeetingType.ND_T_GIA -> copy(ndTGia = value)
        MeetingType.TO_NHO -> copy(toNho = value)
        MeetingType.BAN_CHUA -> copy(banChua = value)
        MeetingType.NT_TRI -> copy(ntTri = value)
    }

    fun withMeetingsValue(meetings: Set<MeetingType>, value: Boolean): WeeklyAttendance {
        var updated = this
        meetings.forEach { updated = updated.withMeetingValue(it, value) }
        return updated
    }
}

enum class MeetingType(
    val displayName: String,
    val shortName: String,
    val sheetKey: String,
    val statsFormLabel: String,
) {
    CAU_NGUYEN("Cầu Nguyện", "Cầu Nguyện", "cauNguyen", "Nhóm cầu nguyện"),
    DI_RA_P_AM("Đi ra P. Âm", "P. Âm", "diRaPAm", "Đi ra Phúc Âm"),
    NCSS("NCSS", "NCSS", "ncss", "Đọc NCSS"),
    ND_T_GIA("N. D. - T. Gia", "ND-TG", "ndTGia", "Nhóm tư gia"),
    TO_NHO("Tổ Nhỏ", "Tổ Nhỏ", "toNho", "Nhóm tổ nhỏ"),
    BAN_CHUA("Bàn Chúa", "Bàn Chúa", "banChua", "Nhóm Bàn-Chúa"),
    NT_TRI("N. T. Tri", "NT Tri", "ntTri", "Nói tiên tri");

    companion object {
        // Exact order required by PHIẾU THỐNG KÊ SỐ LIỆU (STT 2..8)
        val statsFormOrder: List<MeetingType> = listOf(
            CAU_NGUYEN,
            DI_RA_P_AM,
            ND_T_GIA,
            TO_NHO,
            BAN_CHUA,
            NT_TRI,
            NCSS,
        )
    }
}

data class CareAction(
    val id: Int = 0,
    val memberId: Int,
    val weekStartIso: String, // yyyy-MM-dd (Monday of target week)
    val reason: String = "",
    val method: String = "",
    val assignee: String = "",
    val isDone: Boolean = false,
    val completedAt: String = "",
    val isManual: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis(),
)
