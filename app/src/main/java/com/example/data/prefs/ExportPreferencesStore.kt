package com.example.data.prefs

import android.content.Context
import com.example.data.local.MeetingType

enum class ExportTimeScope {
    MONTH_YEAR,
    DATE_RANGE,
}

enum class ExportMemberScope {
    ALL,
    GROUP,
    CATEGORY,
    NEW_ONLY,
}

data class ExcelExportConfig(
    // 1. Sheets to export
    val includeStatsFormSheet: Boolean = true, // PHIẾU THỐNG KÊ SỐ LIỆU (mẫu chuẩn)
    val includeMonthlySummary: Boolean = true, // Tổng hợp tháng
    val includeWeeklyDetail: Boolean = true,   // Chi tiết từng tuần
    val includeExecutionSheet: Boolean = true, // Thực hiện chăm sóc (tóm gọn có STT)
    val includeAbsentList: Boolean = false,    // Danh sách vắng mặt (0 buổi)

    // 2. Member columns (STT, Họ, Tên luôn khóa bật)
    val showGroup: Boolean = true,
    val showIsNew: Boolean = true,
    val showCategory: Boolean = true,
    val showBirthYearAndAge: Boolean = false,
    val showGender: Boolean = false,
    val showMonthlyTotal: Boolean = true,

    // 3. Meetings to include
    val selectedMeetings: Set<MeetingType> = MeetingType.entries.toSet(),

    // 4. Filter scope
    val timeScope: ExportTimeScope = ExportTimeScope.MONTH_YEAR,
    val memberScope: ExportMemberScope = ExportMemberScope.ALL,
    val selectedGroupFilter: Int = 1,
    val selectedCategoryFilter: String = "SV", // SV, TNDL, GDT, TLAO

    // Optional overrides for Bảng 1 Row 1a/1b/1c (Phiếu thống kê số liệu)
    val removedCount: Int = 0,
    val addedCountOverride: Int? = null,
    val previousTotalOverride: Int? = null,
) {
    val hasAnySheet: Boolean
        get() = includeStatsFormSheet || includeMonthlySummary || includeWeeklyDetail || includeExecutionSheet || includeAbsentList
}

class ExportPreferencesStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): ExcelExportConfig {
        val meetingsRaw = prefs.getStringSet(KEY_MEETINGS, null)
        val parsedMeetings = if (meetingsRaw == null) {
            MeetingType.entries.toSet()
        } else {
            meetingsRaw.mapNotNull { name ->
                MeetingType.entries.firstOrNull { it.name == name }
            }.toSet()
        }

        val timeScopeName = prefs.getString(KEY_TIME_SCOPE, ExportTimeScope.MONTH_YEAR.name)
        val memberScopeName = prefs.getString(KEY_MEMBER_SCOPE, ExportMemberScope.ALL.name)

        return ExcelExportConfig(
            includeStatsFormSheet = prefs.getBoolean(KEY_SHEET_STATS_FORM, true),
            includeMonthlySummary = prefs.getBoolean(KEY_SHEET_MONTHLY, true),
            includeWeeklyDetail = prefs.getBoolean(KEY_SHEET_WEEKLY, true),
            includeExecutionSheet = prefs.getBoolean(KEY_SHEET_EXECUTION, true),
            includeAbsentList = prefs.getBoolean(KEY_SHEET_ABSENT, false),
            showGroup = prefs.getBoolean(KEY_COL_GROUP, true),
            showIsNew = prefs.getBoolean(KEY_COL_NEW, true),
            showCategory = prefs.getBoolean(KEY_COL_CATEGORY, true),
            showBirthYearAndAge = prefs.getBoolean(KEY_COL_BIRTH_AGE, false),
            showGender = prefs.getBoolean(KEY_COL_GENDER, false),
            showMonthlyTotal = prefs.getBoolean(KEY_COL_TOTAL, true),
            selectedMeetings = parsedMeetings,
            timeScope = ExportTimeScope.entries.firstOrNull { it.name == timeScopeName }
                ?: ExportTimeScope.MONTH_YEAR,
            memberScope = ExportMemberScope.entries.firstOrNull { it.name == memberScopeName }
                ?: ExportMemberScope.ALL,
            selectedGroupFilter = prefs.getInt(KEY_FILTER_GROUP, 1),
            selectedCategoryFilter = prefs.getString(KEY_FILTER_CATEGORY, "SV") ?: "SV",
        )
    }

    fun save(config: ExcelExportConfig) {
        prefs.edit()
            .putBoolean(KEY_SHEET_STATS_FORM, config.includeStatsFormSheet)
            .putBoolean(KEY_SHEET_MONTHLY, config.includeMonthlySummary)
            .putBoolean(KEY_SHEET_WEEKLY, config.includeWeeklyDetail)
            .putBoolean(KEY_SHEET_EXECUTION, config.includeExecutionSheet)
            .putBoolean(KEY_SHEET_ABSENT, config.includeAbsentList)
            .putBoolean(KEY_COL_GROUP, config.showGroup)
            .putBoolean(KEY_COL_NEW, config.showIsNew)
            .putBoolean(KEY_COL_CATEGORY, config.showCategory)
            .putBoolean(KEY_COL_BIRTH_AGE, config.showBirthYearAndAge)
            .putBoolean(KEY_COL_GENDER, config.showGender)
            .putBoolean(KEY_COL_TOTAL, config.showMonthlyTotal)
            .putStringSet(KEY_MEETINGS, config.selectedMeetings.map { it.name }.toSet())
            .putString(KEY_TIME_SCOPE, config.timeScope.name)
            .putString(KEY_MEMBER_SCOPE, config.memberScope.name)
            .putInt(KEY_FILTER_GROUP, config.selectedGroupFilter)
            .putString(KEY_FILTER_CATEGORY, config.selectedCategoryFilter)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "tan_phu_export_prefs"
        private const val KEY_SHEET_STATS_FORM = "sheet_stats_form"
        private const val KEY_SHEET_MONTHLY = "sheet_monthly"
        private const val KEY_SHEET_WEEKLY = "sheet_weekly"
        private const val KEY_SHEET_EXECUTION = "sheet_execution"
        private const val KEY_SHEET_ABSENT = "sheet_absent"
        private const val KEY_COL_GROUP = "col_group"
        private const val KEY_COL_NEW = "col_new"
        private const val KEY_COL_CATEGORY = "col_category"
        private const val KEY_COL_BIRTH_AGE = "col_birth_age"
        private const val KEY_COL_GENDER = "col_gender"
        private const val KEY_COL_TOTAL = "col_total"
        private const val KEY_MEETINGS = "selected_meetings"
        private const val KEY_TIME_SCOPE = "time_scope"
        private const val KEY_MEMBER_SCOPE = "member_scope"
        private const val KEY_FILTER_GROUP = "filter_group"
        private const val KEY_FILTER_CATEGORY = "filter_category"
    }
}
