package com.example.export

import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Minimal, zero-dependency, spec-compliant Office Open XML (.xlsx) builder.
 * Supports:
 * - Multiple sheets with Vietnamese Unicode inline strings (zero sharedStrings index bugs)
 * - Rich styles (fonts, bold, italic, colors, fills, thin black borders, alignments, wrapText)
 * - Merged cells
 * - Excel formulas (=SUM(...), =IFERROR(ROUND(AVERAGE(...),0),0), etc.)
 * - Explicit column widths, row heights, frozen panes
 * - Print setup (A4 Landscape fit-to-1-page)
 */
object XlsxStyle {
    const val DEFAULT = 0
    const val TITLE_LARGE = 1           // 15pt Bold, Left, No border
    const val TITLE_CENTER = 2          // 13pt Bold, Center, No border
    const val LABEL_BOLD = 3            // 10pt Bold, Left, No border
    const val LABEL_RED_BOLD = 4        // 11pt Bold Red (#C00000), Left, No border
    const val HEADER_BORDER = 5         // 10pt Bold, Center, Wrap, Light gray-green fill, Thin black border
    const val CELL_CENTER_BORDER = 6    // 10pt Regular, Center, Thin border
    const val CELL_LEFT_BORDER = 7      // 10pt Regular, Left, Wrap, Thin border
    const val CELL_RIGHT_BORDER = 8     // 10pt Regular, Right, Wrap, Thin border
    const val CELL_BOLD_LEFT_BORDER = 9 // 10pt Bold, Left, Wrap, Thin border
    const val CELL_PURPLE_BOLD = 10     // 10pt Bold, Center, Light purple (#E4DFEC), Thin border
    const val CELL_PURPLE_RED_BOLD = 11 // 10pt Bold Red, Center, Light purple (#E4DFEC), Thin border
    const val CELL_YELLOW_BOLD = 12     // 10pt Bold, Center, Bright yellow (#FFFF00), Thin border
    const val CELL_RED_NOTE_BORDER = 13 // 9pt Italic Red, Left, Wrap, Thin border
    const val CELL_PINK_CENTER = 14     // 10pt Regular, Center, Very light pink (#FCE4EC), Thin border
    const val CELL_PINK_LEFT = 15       // 10pt Regular, Left, Very light pink (#FCE4EC), Thin border
    const val SECTION_TITLE = 16        // 14pt Bold, Left, No border
    const val NOTE_ITALIC_RED = 17      // 9.5pt Italic Red, Left, No border
    const val EMERALD_HEADER = 18       // 10pt Bold White, Center, Wrap, Emerald (#0F5C4D), Thin border
    const val TOTAL_ROW_BOLD = 19       // 10pt Bold, Center, Soft mint (#D6EFE8), Thin border
    const val TOTAL_ROW_LEFT = 20       // 10pt Bold, Left, Soft mint (#D6EFE8), Thin border
    const val CELL_CENTER_BOLD = 21     // 10pt Bold, Center, Thin border
    const val HEADER_BLUE_GRAY = 22     // 10pt Bold, Center, Wrap, Soft header (#E8EEF5), Thin border
    const val CELL_STATUS_GREEN = 23    // 10pt Bold Dark Green (#15803D), Center, Light green (#DCFCE7), Thin border
    const val CELL_STATUS_AMBER = 24    // 10pt Bold Dark Amber (#B45309), Center, Light amber (#FEF3C7), Thin border
    const val CELL_STATUS_RED = 25      // 10pt Bold Dark Red (#B91C1C), Center, Light red (#FEE2E2), Thin border
}

sealed interface CellValue {
    data class Text(val value: String) : CellValue
    data class Number(val value: Double) : CellValue
    data class Formula(
        val formula: String,
        val cachedNumber: Double? = null,
        val cachedText: String? = null,
    ) : CellValue
    data object Blank : CellValue
}

data class StyledCell(
    val colIndex: Int, // 0-based (0 = A)
    val value: CellValue,
    val styleId: Int = XlsxStyle.DEFAULT,
)

data class StyledRow(
    val rowIndex: Int, // 1-based
    val heightPt: Float? = null,
    val cells: List<StyledCell>,
)

data class MergeRange(
    val startRow: Int, // 1-based
    val startCol: Int, // 0-based
    val endRow: Int,   // 1-based
    val endCol: Int,   // 0-based
) {
    fun toRef(): String = "${colLetter(startCol)}$startRow:${colLetter(endCol)}$endRow"
}

data class SheetSpec(
    val name: String,
    val columnWidths: List<Double>,
    val rows: List<StyledRow>,
    val merges: List<MergeRange> = emptyList(),
    val freezeRows: Int = 0,
    val landscapeA4FitOnePage: Boolean = true,
)

fun colLetter(colIndex: Int): String {
    var index = colIndex
    val sb = StringBuilder()
    while (index >= 0) {
        val rem = index % 26
        sb.append(('A'.code + rem).toChar())
        index = (index / 26) - 1
    }
    return sb.reverse().toString()
}

fun xmlEscape(text: String): String = buildString(text.length) {
    for (ch in text) {
        when (ch) {
            '&' -> append("&amp;")
            '<' -> append("&lt;")
            '>' -> append("&gt;")
            '"' -> append("&quot;")
            '\'' -> append("&apos;")
            else -> {
                // Filter invalid XML 1.0 control chars
                if (ch.code == 0x9 || ch.code == 0xA || ch.code == 0xD || ch.code >= 0x20) {
                    append(ch)
                }
            }
        }
    }
}

fun sanitizeSheetName(raw: String): String {
    val cleaned = raw.replace(Regex("[\\\\/*?:\\[\\]]"), " ").trim()
    return if (cleaned.length > 31) cleaned.take(31) else cleaned.ifEmpty { "Sheet" }
}

class OoxmlWorkbookBuilder {

    fun writeTo(sheets: List<SheetSpec>, outputStream: OutputStream) {
        ZipOutputStream(outputStream).use { zip ->
            addEntry(zip, "[Content_Types].xml", buildContentTypes(sheets.size))
            addEntry(zip, "_rels/.rels", buildRootRels())
            addEntry(zip, "xl/workbook.xml", buildWorkbook(sheets))
            addEntry(zip, "xl/_rels/workbook.xml.rels", buildWorkbookRels(sheets.size))
            addEntry(zip, "xl/styles.xml", buildStyles())
            sheets.forEachIndexed { idx, sheet ->
                addEntry(zip, "xl/worksheets/sheet${idx + 1}.xml", buildWorksheet(sheet))
            }
        }
    }

    private fun addEntry(zip: ZipOutputStream, name: String, content: String) {
        val entry = ZipEntry(name)
        zip.putNextEntry(entry)
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun buildContentTypes(sheetCount: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
        append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
        append("""<Default Extension="xml" ContentType="application/xml"/>""")
        append("""<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""")
        append("""<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""")
        for (i in 1..sheetCount) {
            append("""<Override PartName="/xl/worksheets/sheet$i.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
        }
        append("""</Types>""")
    }

    private fun buildRootRels(): String =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
            """<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>""" +
            """</Relationships>"""

    private fun buildWorkbook(sheets: List<SheetSpec>): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""")
        append("""<sheets>""")
        sheets.forEachIndexed { idx, sheet ->
            val safeName = xmlEscape(sanitizeSheetName(sheet.name))
            append("""<sheet name="$safeName" sheetId="${idx + 1}" r:id="rId${idx + 1}"/>""")
        }
        append("""</sheets>""")
        append("""</workbook>""")
    }

    private fun buildWorkbookRels(sheetCount: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        for (i in 1..sheetCount) {
            append("""<Relationship Id="rId$i" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet$i.xml"/>""")
        }
        append("""<Relationship Id="rId${sheetCount + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
        append("""</Relationships>""")
    }

    private fun buildStyles(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
          <fonts count="13">
            <font><sz val="10"/><color rgb="FF000000"/><name val="Arial"/></font>
            <font><b/><sz val="15"/><color rgb="FF000000"/><name val="Arial"/></font>
            <font><b/><sz val="13"/><color rgb="FF000000"/><name val="Arial"/></font>
            <font><b/><sz val="10"/><color rgb="FF000000"/><name val="Arial"/></font>
            <font><b/><sz val="11"/><color rgb="FFC00000"/><name val="Arial"/></font>
            <font><b/><sz val="10"/><color rgb="FFC00000"/><name val="Arial"/></font>
            <font><i/><sz val="9"/><color rgb="FFC00000"/><name val="Arial"/></font>
            <font><b/><sz val="14"/><color rgb="FF000000"/><name val="Arial"/></font>
            <font><b/><sz val="10"/><color rgb="FFFFFFFF"/><name val="Arial"/></font>
            <font><i/><sz val="9.5"/><color rgb="FFC00000"/><name val="Arial"/></font>
            <font><b/><sz val="10"/><color rgb="FF15803D"/><name val="Arial"/></font>
            <font><b/><sz val="10"/><color rgb="FFB45309"/><name val="Arial"/></font>
            <font><b/><sz val="10"/><color rgb="FFB91C1C"/><name val="Arial"/></font>
          </fonts>
          <fills count="11">
            <fill><patternFill patternType="none"/></fill>
            <fill><patternFill patternType="gray125"/></fill>
            <fill><patternFill patternType="solid"><fgColor rgb="FFF2F2F2"/><bgColor indexed="64"/></patternFill></fill>
            <fill><patternFill patternType="solid"><fgColor rgb="FFE4DFEC"/><bgColor indexed="64"/></patternFill></fill>
            <fill><patternFill patternType="solid"><fgColor rgb="FFFFFF00"/><bgColor indexed="64"/></patternFill></fill>
            <fill><patternFill patternType="solid"><fgColor rgb="FFFCE4EC"/><bgColor indexed="64"/></patternFill></fill>
            <fill><patternFill patternType="solid"><fgColor rgb="FF0F5C4D"/><bgColor indexed="64"/></patternFill></fill>
            <fill><patternFill patternType="solid"><fgColor rgb="FFD6EFE8"/><bgColor indexed="64"/></patternFill></fill>
            <fill><patternFill patternType="solid"><fgColor rgb="FFDCFCE7"/><bgColor indexed="64"/></patternFill></fill>
            <fill><patternFill patternType="solid"><fgColor rgb="FFFEF3C7"/><bgColor indexed="64"/></patternFill></fill>
            <fill><patternFill patternType="solid"><fgColor rgb="FFFEE2E2"/><bgColor indexed="64"/></patternFill></fill>
          </fills>
          <borders count="2">
            <border><left/><right/><top/><bottom/><diagonal/></border>
            <border>
              <left style="thin"><color rgb="FF000000"/></left>
              <right style="thin"><color rgb="FF000000"/></right>
              <top style="thin"><color rgb="FF000000"/></top>
              <bottom style="thin"><color rgb="FF000000"/></bottom>
              <diagonal/>
            </border>
          </borders>
          <cellStyleXfs count="1">
            <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
          </cellStyleXfs>
          <cellXfs count="26">
            <!-- 0: DEFAULT -->
            <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
            <!-- 1: TITLE_LARGE -->
            <xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1" applyAlignment="1"><alignment horizontal="left" vertical="center"/></xf>
            <!-- 2: TITLE_CENTER -->
            <xf numFmtId="0" fontId="2" fillId="0" borderId="0" xfId="0" applyFont="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
            <!-- 3: LABEL_BOLD -->
            <xf numFmtId="0" fontId="3" fillId="0" borderId="0" xfId="0" applyFont="1" applyAlignment="1"><alignment horizontal="left" vertical="center"/></xf>
            <!-- 4: LABEL_RED_BOLD -->
            <xf numFmtId="0" fontId="4" fillId="0" borderId="0" xfId="0" applyFont="1" applyAlignment="1"><alignment horizontal="left" vertical="center"/></xf>
            <!-- 5: HEADER_BORDER -->
            <xf numFmtId="0" fontId="3" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
            <!-- 6: CELL_CENTER_BORDER -->
            <xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyFont="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
            <!-- 7: CELL_LEFT_BORDER -->
            <xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyFont="1" applyBorder="1" applyAlignment="1"><alignment horizontal="left" vertical="center" wrapText="1"/></xf>
            <!-- 8: CELL_RIGHT_BORDER -->
            <xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyFont="1" applyBorder="1" applyAlignment="1"><alignment horizontal="right" vertical="center" wrapText="1"/></xf>
            <!-- 9: CELL_BOLD_LEFT_BORDER -->
            <xf numFmtId="0" fontId="3" fillId="0" borderId="1" xfId="0" applyFont="1" applyBorder="1" applyAlignment="1"><alignment horizontal="left" vertical="center" wrapText="1"/></xf>
            <!-- 10: CELL_PURPLE_BOLD -->
            <xf numFmtId="0" fontId="3" fillId="3" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
            <!-- 11: CELL_PURPLE_RED_BOLD -->
            <xf numFmtId="0" fontId="5" fillId="3" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
            <!-- 12: CELL_YELLOW_BOLD -->
            <xf numFmtId="0" fontId="3" fillId="4" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
            <!-- 13: CELL_RED_NOTE_BORDER -->
            <xf numFmtId="0" fontId="6" fillId="0" borderId="1" xfId="0" applyFont="1" applyBorder="1" applyAlignment="1"><alignment horizontal="left" vertical="center" wrapText="1"/></xf>
            <!-- 14: CELL_PINK_CENTER -->
            <xf numFmtId="0" fontId="0" fillId="5" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
            <!-- 15: CELL_PINK_LEFT -->
            <xf numFmtId="0" fontId="0" fillId="5" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="left" vertical="center" wrapText="1"/></xf>
            <!-- 16: SECTION_TITLE -->
            <xf numFmtId="0" fontId="7" fillId="0" borderId="0" xfId="0" applyFont="1" applyAlignment="1"><alignment horizontal="left" vertical="center"/></xf>
            <!-- 17: NOTE_ITALIC_RED -->
            <xf numFmtId="0" fontId="9" fillId="0" borderId="0" xfId="0" applyFont="1" applyAlignment="1"><alignment horizontal="left" vertical="center"/></xf>
            <!-- 18: EMERALD_HEADER -->
            <xf numFmtId="0" fontId="8" fillId="6" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
            <!-- 19: TOTAL_ROW_BOLD -->
            <xf numFmtId="0" fontId="3" fillId="7" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
            <!-- 20: TOTAL_ROW_LEFT -->
            <xf numFmtId="0" fontId="3" fillId="7" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="left" vertical="center"/></xf>
            <!-- 21: CELL_CENTER_BOLD -->
            <xf numFmtId="0" fontId="3" fillId="0" borderId="1" xfId="0" applyFont="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
            <!-- 22: HEADER_BLUE_GRAY -->
            <xf numFmtId="0" fontId="3" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
            <!-- 23: CELL_STATUS_GREEN -->
            <xf numFmtId="0" fontId="10" fillId="8" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
            <!-- 24: CELL_STATUS_AMBER -->
            <xf numFmtId="0" fontId="11" fillId="9" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
            <!-- 25: CELL_STATUS_RED -->
            <xf numFmtId="0" fontId="12" fillId="10" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
          </cellXfs>
          <cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles>
        </styleSheet>
    """.trimIndent()

    private fun buildWorksheet(sheet: SheetSpec): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")

        if (sheet.landscapeA4FitOnePage) {
            append("""<sheetPr><pageSetUpPr fitToPage="1"/></sheetPr>""")
        }

        append("""<sheetViews><sheetView workbookViewId="0">""")
        if (sheet.freezeRows > 0) {
            append("""<pane ySplit="${sheet.freezeRows}" topLeftCell="A${sheet.freezeRows + 1}" activePane="bottomLeft" state="frozen"/>""")
        }
        append("""</sheetView></sheetViews>""")

        if (sheet.columnWidths.isNotEmpty()) {
            append("""<cols>""")
            sheet.columnWidths.forEachIndexed { idx, width ->
                val colNum = idx + 1
                append("""<col min="$colNum" max="$colNum" width="${"%.2f".format(java.util.Locale.US, width)}" customWidth="1"/>""")
            }
            append("""</cols>""")
        }

        append("""<sheetData>""")
        sheet.rows.sortedBy { it.rowIndex }.forEach { row ->
            val htAttr = if (row.heightPt != null) {
                """ ht="${"%.1f".format(java.util.Locale.US, row.heightPt)}" customHeight="1""""
            } else ""
            append("""<row r="${row.rowIndex}"$htAttr>""")
            row.cells.sortedBy { it.colIndex }.forEach { cell ->
                val ref = "${colLetter(cell.colIndex)}${row.rowIndex}"
                val s = cell.styleId
                when (val v = cell.value) {
                    is CellValue.Blank -> {
                        append("""<c r="$ref" s="$s"/>""")
                    }
                    is CellValue.Text -> {
                        append("""<c r="$ref" s="$s" t="inlineStr"><is><t xml:space="preserve">${xmlEscape(v.value)}</t></is></c>""")
                    }
                    is CellValue.Number -> {
                        val numStr = if (v.value % 1.0 == 0.0) {
                            v.value.toLong().toString()
                        } else {
                            v.value.toString()
                        }
                        append("""<c r="$ref" s="$s"><v>$numStr</v></c>""")
                    }
                    is CellValue.Formula -> {
                        if (v.cachedText != null) {
                            append("""<c r="$ref" s="$s" t="str"><f>${xmlEscape(v.formula)}</f><v>${xmlEscape(v.cachedText)}</v></c>""")
                        } else {
                            append("""<c r="$ref" s="$s"><f>${xmlEscape(v.formula)}</f>""")
                            if (v.cachedNumber != null) {
                                val cached = if (v.cachedNumber % 1.0 == 0.0) {
                                    v.cachedNumber.toLong().toString()
                                } else {
                                    v.cachedNumber.toString()
                                }
                                append("""<v>$cached</v>""")
                            }
                            append("""</c>""")
                        }
                    }
                }
            }
            append("""</row>""")
        }
        append("""</sheetData>""")

        if (sheet.merges.isNotEmpty()) {
            append("""<mergeCells count="${sheet.merges.size}">""")
            sheet.merges.forEach { merge ->
                append("""<mergeCell ref="${merge.toRef()}"/>""")
            }
            append("""</mergeCells>""")
        }

        append("""<pageMargins left="0.3" right="0.3" top="0.4" bottom="0.4" header="0.2" footer="0.2"/>""")
        if (sheet.landscapeA4FitOnePage) {
            append("""<pageSetup paperSize="9" orientation="landscape" fitToWidth="1" fitToHeight="1"/>""")
        } else {
            append("""<pageSetup paperSize="9" orientation="landscape" fitToWidth="1" fitToHeight="0"/>""")
        }
        append("""</worksheet>""")
    }
}
