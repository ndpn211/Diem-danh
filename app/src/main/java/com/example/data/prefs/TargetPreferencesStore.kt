package com.example.data.prefs

import android.content.Context
import com.example.data.local.MeetingType
import kotlin.math.roundToInt

/**
 * Editable targets (Mục tiêu) for monthly/weekly statistics and Excel export.
 * - `totalMembers`, `regularMembers`, `baptisms`: monthly headcount targets.
 * - 7 meeting targets: average weekly attendance targets (matching "Tổng & Tr.bình" in PHIẾU THỐNG KÊ SỐ LIỆU).
 */
data class AttendanceTargets(
    val totalMembers: Int = 112,
    val cauNguyen: Int = 15,
    val diRaPAm: Int = 5,
    val ndTGia: Int = 18,
    val toNho: Int = 20,
    val banChua: Int = 25,
    val ntTri: Int = 20,
    val ncss: Int = 18,
    val regularMembers: Int = 35,
    val baptisms: Int = 2,
) {
    fun forMeeting(meeting: MeetingType): Int = when (meeting) {
        MeetingType.CAU_NGUYEN -> cauNguyen
        MeetingType.DI_RA_P_AM -> diRaPAm
        MeetingType.ND_T_GIA -> ndTGia
        MeetingType.TO_NHO -> toNho
        MeetingType.BAN_CHUA -> banChua
        MeetingType.NT_TRI -> ntTri
        MeetingType.NCSS -> ncss
    }

    fun countConfigured(): Int {
        var count = 0
        if (totalMembers > 0) count++
        if (cauNguyen > 0) count++
        if (diRaPAm > 0) count++
        if (ndTGia > 0) count++
        if (toNho > 0) count++
        if (banChua > 0) count++
        if (ntTri > 0) count++
        if (ncss > 0) count++
        if (regularMembers > 0) count++
        if (baptisms > 0) count++
        return count
    }
}

enum class TargetStatus {
    UNSET,
    ACHIEVED, // >= 100%
    NEAR,     // 80% .. <100%
    BELOW,    // < 80%
}

data class TargetComparisonRow(
    val key: String,
    val label: String,
    val unitLabel: String, // "Tháng" | "TB/tuần"
    val actual: Int,
    val target: Int,
) {
    val diff: Int get() = actual - target
    val percent: Int
        get() = if (target > 0) ((actual.toFloat() / target) * 100f).roundToInt() else 0
    val progressRatio: Float
        get() = if (target > 0) (actual.toFloat() / target).coerceIn(0f, 1f) else 0f
    val status: TargetStatus
        get() = when {
            target <= 0 -> TargetStatus.UNSET
            actual >= target -> TargetStatus.ACHIEVED
            percent >= 80 -> TargetStatus.NEAR
            else -> TargetStatus.BELOW
        }

    val diffFormatted: String
        get() = when {
            diff > 0 -> "+$diff"
            else -> diff.toString()
        }

    val excelComparisonText: String
        get() = if (target > 0) "$percent% ($diffFormatted)" else ""
}

class TargetPreferencesStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadDefault(): AttendanceTargets = readWithPrefix("default_")

    fun hasMonthOverride(year: Int, month: Int): Boolean =
        prefs.getBoolean(monthOverrideFlag(year, month), false)

    fun loadForMonth(year: Int, month: Int): AttendanceTargets {
        return if (hasMonthOverride(year, month)) {
            readWithPrefix(monthPrefix(year, month))
        } else {
            loadDefault()
        }
    }

    fun hasYearSaved(year: Int): Boolean =
        prefs.getBoolean(yearSavedFlag(year), false)

    fun loadForYear(year: Int): AttendanceTargets {
        return if (hasYearSaved(year)) {
            readWithPrefix(yearPrefix(year), defaultYearTargets())
        } else {
            defaultYearTargets()
        }
    }

    fun saveDefault(targets: AttendanceTargets) {
        writeWithPrefix("default_", targets).apply()
    }

    fun saveForMonth(year: Int, month: Int, targets: AttendanceTargets) {
        writeWithPrefix(monthPrefix(year, month), targets)
            .putBoolean(monthOverrideFlag(year, month), true)
            .apply()
    }

    fun saveForYear(year: Int, targets: AttendanceTargets) {
        writeWithPrefix(yearPrefix(year), targets)
            .putBoolean(yearSavedFlag(year), true)
            .apply()
    }

    fun clearMonthOverride(year: Int, month: Int) {
        val p = monthPrefix(year, month)
        prefs.edit()
            .remove(monthOverrideFlag(year, month))
            .remove("${p}total_members")
            .remove("${p}cau_nguyen")
            .remove("${p}di_ra_p_am")
            .remove("${p}nd_t_gia")
            .remove("${p}to_nho")
            .remove("${p}ban_chua")
            .remove("${p}nt_tri")
            .remove("${p}ncss")
            .remove("${p}regular_members")
            .remove("${p}baptisms")
            .apply()
    }

    fun exportAllForSync(): List<Pair<String, AttendanceTargets>> {
        val result = mutableListOf<Pair<String, AttendanceTargets>>()
        result.add(SCOPE_DEFAULT to loadDefault())
        prefs.all.keys.forEach { key ->
            when {
                key.startsWith("has_override_") && prefs.getBoolean(key, false) -> {
                    val parts = key.removePrefix("has_override_").split("_")
                    val year = parts.getOrNull(0)?.toIntOrNull()
                    val month = parts.getOrNull(1)?.toIntOrNull()
                    if (year != null && month != null) {
                        result.add(scopeKeyForMonth(year, month) to readWithPrefix(monthPrefix(year, month)))
                    }
                }
                key.startsWith("has_year_") && prefs.getBoolean(key, false) -> {
                    val year = key.removePrefix("has_year_").toIntOrNull()
                    if (year != null) {
                        result.add(scopeKeyForYear(year) to readWithPrefix(yearPrefix(year), defaultYearTargets()))
                    }
                }
            }
        }
        return result
    }

    fun mergeRemoteTargets(
        remoteTargets: List<Pair<String, AttendanceTargets>>,
        pendingScopeKeys: Set<String>,
    ) {
        remoteTargets.forEach { (scopeKey, targets) ->
            if (scopeKey in pendingScopeKeys) return@forEach
            when {
                scopeKey == SCOPE_DEFAULT -> saveDefault(targets)
                scopeKey.startsWith(YEAR_SCOPE_PREFIX) -> {
                    val year = scopeKey.removePrefix(YEAR_SCOPE_PREFIX).toIntOrNull()
                    if (year != null) {
                        saveForYear(year, targets)
                    }
                }
                else -> {
                    val parts = scopeKey.split("-")
                    val year = parts.getOrNull(0)?.toIntOrNull()
                    val month = parts.getOrNull(1)?.toIntOrNull()
                    if (year != null && month != null) {
                        saveForMonth(year, month, targets)
                    }
                }
            }
        }
    }

    private fun readWithPrefix(
        prefix: String,
        defaults: AttendanceTargets = AttendanceTargets(),
    ): AttendanceTargets {
        return AttendanceTargets(
            totalMembers = prefs.getInt("${prefix}total_members", defaults.totalMembers),
            cauNguyen = prefs.getInt("${prefix}cau_nguyen", defaults.cauNguyen),
            diRaPAm = prefs.getInt("${prefix}di_ra_p_am", defaults.diRaPAm),
            ndTGia = prefs.getInt("${prefix}nd_t_gia", defaults.ndTGia),
            toNho = prefs.getInt("${prefix}to_nho", defaults.toNho),
            banChua = prefs.getInt("${prefix}ban_chua", defaults.banChua),
            ntTri = prefs.getInt("${prefix}nt_tri", defaults.ntTri),
            ncss = prefs.getInt("${prefix}ncss", defaults.ncss),
            regularMembers = prefs.getInt("${prefix}regular_members", defaults.regularMembers),
            baptisms = prefs.getInt("${prefix}baptisms", defaults.baptisms),
        )
    }

    private fun writeWithPrefix(prefix: String, targets: AttendanceTargets) =
        prefs.edit()
            .putInt("${prefix}total_members", targets.totalMembers.coerceAtLeast(0))
            .putInt("${prefix}cau_nguyen", targets.cauNguyen.coerceAtLeast(0))
            .putInt("${prefix}di_ra_p_am", targets.diRaPAm.coerceAtLeast(0))
            .putInt("${prefix}nd_t_gia", targets.ndTGia.coerceAtLeast(0))
            .putInt("${prefix}to_nho", targets.toNho.coerceAtLeast(0))
            .putInt("${prefix}ban_chua", targets.banChua.coerceAtLeast(0))
            .putInt("${prefix}nt_tri", targets.ntTri.coerceAtLeast(0))
            .putInt("${prefix}ncss", targets.ncss.coerceAtLeast(0))
            .putInt("${prefix}regular_members", targets.regularMembers.coerceAtLeast(0))
            .putInt("${prefix}baptisms", targets.baptisms.coerceAtLeast(0))

    private fun monthPrefix(year: Int, month: Int) = "m_${year}_${month}_"
    private fun monthOverrideFlag(year: Int, month: Int) = "has_override_${year}_${month}"
    private fun yearPrefix(year: Int) = "y_${year}_"
    private fun yearSavedFlag(year: Int) = "has_year_$year"

    companion object {
        private const val PREFS_NAME = "tan_phu_target_prefs"
        const val SCOPE_DEFAULT = "default"
        private const val YEAR_SCOPE_PREFIX = "year_"

        fun scopeKeyForMonth(year: Int, month: Int): String =
            "$year-${month.toString().padStart(2, '0')}"

        fun scopeKeyForYear(year: Int): String = "$YEAR_SCOPE_PREFIX$year"

        fun defaultYearTargets(): AttendanceTargets = AttendanceTargets(
            totalMembers = 130,
            cauNguyen = 18,
            diRaPAm = 8,
            ndTGia = 22,
            toNho = 25,
            banChua = 30,
            ntTri = 25,
            ncss = 22,
            regularMembers = 45,
            baptisms = 15,
        )
    }
}
