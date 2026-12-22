package com.example.util

import java.text.Normalizer
import java.util.Calendar
import java.util.regex.Pattern

object VietnameseUtils {
    private val COMBINING_DIACRITICS = Pattern.compile("\\p{InCombiningDiacriticalMarks}+")

    fun removeAccents(input: String): String {
        val replacedD = input
            .replace('đ', 'd')
            .replace('Đ', 'D')
        val normalized = Normalizer.normalize(replacedD, Normalizer.Form.NFD)
        return COMBINING_DIACRITICS.matcher(normalized)
            .replaceAll("")
            .lowercase()
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun buildSearchKey(lastName: String, firstName: String): String {
        return removeAccents("$lastName $firstName")
    }

    fun currentYear(): Int {
        return Calendar.getInstance().get(Calendar.YEAR)
    }

    fun ageFromBirthYear(birthYear: Int): Int {
        return (currentYear() - birthYear).coerceAtLeast(0)
    }

    fun initials(lastName: String, firstName: String): String {
        val firstInitial = firstName.trim().firstOrNull()?.uppercaseChar() ?: 'T'
        val lastWord = lastName.trim().split(Regex("\\s+")).lastOrNull()
        val lastInitial = lastWord?.firstOrNull()?.uppercaseChar() ?: 'P'
        return "$lastInitial$firstInitial"
    }

    /**
     * Compact Vietnamese name for 2-column grid tiles:
     * "Lê Huỳnh Như", "An" -> "L. Như An"
     * "Nguyễn Thị Linh", "An" -> "N. Linh An"
     * "Lý Văn", "Công" -> "L. Văn Công"
     */
    fun shortDisplayName(lastName: String, firstName: String): String {
        val cleanFirst = firstName.trim()
        val parts = lastName.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (parts.isEmpty()) return cleanFirst
        if (parts.size == 1) {
            return "${parts[0].first().uppercaseChar()}. $cleanFirst"
        }
        val surnameInitial = parts.first().first().uppercaseChar()
        val middleNearFirst = parts.last()
        return "$surnameInitial. $middleNearFirst $cleanFirst"
    }

    fun groupLabel(groupNumber: Int): String =
        if (groupNumber == 0) "Chưa tổ" else "Tổ $groupNumber"

    fun categoryGroup(category: String): String {
        val upper = category.trim().uppercase()
        return when {
            upper.startsWith("SV") -> "SV"
            upper.startsWith("TEEN") -> "TEEN"
            upper.startsWith("TNDL") -> "TNDL"
            upper.startsWith("GDT") -> "GDT"
            upper.startsWith("TLAO") -> "TLAO"
            else -> upper
        }
    }

    /**
     * Exact normalized category code (keeps SV1, SV2, SV3... separated).
     */
    fun normalizeCategoryCode(category: String): String {
        val upper = category.trim().uppercase()
        return when {
            upper.isEmpty() -> "KHAC"
            upper.startsWith("TEEN") -> "TEEN"
            upper.startsWith("GDT") -> "GDT"
            upper.startsWith("TLAO") -> "TLAO"
            upper.startsWith("TNDL") -> "TNDL"
            else -> upper
        }
    }

    /**
     * Friendly full display label for Statistics cards, filters, and reports:
     * - TEEN -> "Thiếu niên (Teen)"
     * - SV1 -> "SV1 (Sinh viên)" (supports any SV code dynamically)
     * - TNDL -> "Thanh niên đi làm (TNDL)"
     * - GDT -> "Gia đình trẻ (GDT)"
     * - TLAO -> "Trung lão (TLAO)"
     */
    fun categoryDisplayLabel(code: String): String {
        val norm = normalizeCategoryCode(code)
        return when {
            norm == "TEEN" -> "Thiếu niên (Teen)"
            norm == "GDT" -> "Gia đình trẻ (GDT)"
            norm == "TLAO" -> "Trung lão (TLAO)"
            norm == "TNDL" -> "Thanh niên đi làm (TNDL)"
            norm == "KHAC" -> "Khác"
            norm.startsWith("SV") -> "$norm (Sinh viên)"
            else -> norm
        }
    }

    /**
     * Compact 2-line friendly title & subtitle pair for breakdown tiles.
     */
    fun categoryCardLabels(code: String): Pair<String, String> {
        val norm = normalizeCategoryCode(code)
        return when {
            norm == "TEEN" -> "Thiếu niên" to "Teen"
            norm == "GDT" -> "Gia đình trẻ" to "GDT"
            norm == "TLAO" -> "Trung lão" to "TLAO"
            norm == "TNDL" -> "TN đi làm" to "TNDL"
            norm == "KHAC" -> "Khác" to ""
            norm.startsWith("SV") -> norm to "Sinh viên"
            else -> norm to ""
        }
    }

    /**
     * Sorts distinct detailed category codes logically:
     * TEEN -> SV1, SV2, SV3... (natural numeric order) -> TNDL -> GDT -> TLAO -> others alphabetically.
     */
    fun sortDetailedCategoryCodes(codes: Collection<String>): List<String> {
        return codes
            .map { normalizeCategoryCode(it) }
            .distinct()
            .sortedWith(
                compareBy<String> { code ->
                    when {
                        code == "TEEN" -> 0
                        code.startsWith("SV") -> 1
                        code == "TNDL" -> 2
                        code == "GDT" -> 3
                        code == "TLAO" -> 4
                        code == "KHAC" -> 99
                        else -> 50
                    }
                }.thenBy { code ->
                    if (code.startsWith("SV")) {
                        code.removePrefix("SV").toIntOrNull() ?: Int.MAX_VALUE
                    } else 0
                }.thenBy { it }
            )
    }

    val allCategoryOptions = listOf(
        "SV1", "SV2", "SV3", "SV4", "SV5", "SV6", "TEEN", "TNDL", "GDT", "TLAO"
    )

    val categoryFilterOptions = listOf(
        "Tất cả", "SV", "TEEN", "TNDL", "GDT", "TLAO"
    )
}
