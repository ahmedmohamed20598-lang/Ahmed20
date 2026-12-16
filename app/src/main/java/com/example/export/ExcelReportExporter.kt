package com.example.export

import android.content.Context
import android.net.Uri
import com.example.model.ReportSectionType
import com.example.model.SettlementReport
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Pure Kotlin .xlsx generator creating a multi-sheet Arabic RTL workbook:
 * - Sheet 1: ملخص التقرير (Executive KPI & Waterfall Summary with live formulas)
 * - Sheet 2: جداول التفصيل الكاملة (All 6 tables with rightToLeft="1" and SUM formulas)
 * - Sheet 3: البيانات الموحدة (Flat table for easy filtering & re-import)
 */
class ExcelReportExporter(private val context: Context) {

  suspend fun exportToUri(report: SettlementReport, destinationUri: Uri): Result<Unit> =
    withContext(Dispatchers.IO) {
      runCatching {
        context.contentResolver.openOutputStream(destinationUri)?.use { out ->
          writeWorkbook(report, out)
        } ?: error("تعذر فتح مسار الحفظ المحدد.")
      }
    }

  suspend fun exportToCacheFile(report: SettlementReport): Result<File> =
    withContext(Dispatchers.IO) {
      runCatching {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val safeName =
          report.title
            .replace(Regex("[\\\\/:*?\"<>|]"), "_")
            .take(40)
            .ifBlank { "settlement_report" }
        val file = File(dir, "$safeName.xlsx")
        FileOutputStream(file).use { out -> writeWorkbook(report, out) }
        file
      }
    }

  private fun writeWorkbook(report: SettlementReport, outputStream: OutputStream) {
    val sheet1Xml = buildSummarySheetXml(report)
    val sheet2Xml = buildDetailsSheetXml(report)
    val sheet3Xml = buildUnifiedSheetXml(report)

    ZipOutputStream(outputStream).use { zip ->
      writeZipEntry(zip, "[Content_Types].xml", contentTypesXml())
      writeZipEntry(zip, "_rels/.rels", rootRelsXml())
      writeZipEntry(zip, "xl/workbook.xml", workbookXml())
      writeZipEntry(zip, "xl/_rels/workbook.xml.rels", workbookRelsXml())
      writeZipEntry(zip, "xl/styles.xml", stylesXml())
      writeZipEntry(zip, "xl/worksheets/sheet1.xml", sheet1Xml)
      writeZipEntry(zip, "xl/worksheets/sheet2.xml", sheet2Xml)
      writeZipEntry(zip, "xl/worksheets/sheet3.xml", sheet3Xml)
    }
  }

  private fun writeZipEntry(zip: ZipOutputStream, name: String, content: String) {
    zip.putNextEntry(ZipEntry(name))
    zip.write(content.toByteArray(Charsets.UTF_8))
    zip.closeEntry()
  }

  // Style indices matching stylesXml():
  // 0: Normal
  // 1: Title (16pt bold)
  // 2: Subtitle (10pt gray)
  // 3: Hero Emerald Banner text (white bold 12pt)
  // 4: Hero Emerald Banner number (white bold 14pt accounting)
  // 5: Section Header (emerald dark text bold 12pt)
  // 6: Table Header (white bold on #134E4A fill, centered)
  // 7: Data Text (bordered, right aligned)
  // 8: Data Text Center (bordered, centered)
  // 9: Data Number 2dec (bordered, accounting)
  // 10: Data Diff Positive (bordered, green accounting)
  // 11: Data Diff Negative (bordered, red accounting)
  // 12: Total Label (bold, #F1F5F9 fill, bordered)
  // 13: Total Number (bold, #F1F5F9 fill, accounting, bordered)
  // 14: Total Diff Positive (bold green, #F1F5F9 fill, accounting)
  // 15: Total Diff Negative (bold red, #F1F5F9 fill, accounting)

  private fun buildSummarySheetXml(report: SettlementReport): String {
    val rows = StringBuilder()
    var r = 1

    rows.append(rowXml(r++, listOf(strCell("A", 1, report.title, 1))))
    rows.append(rowXml(r++, listOf(strCell("A", 2, report.subtitle, 2))))
    r++ // blank row 3

    // Hero row 4
    val heroRow = r++
    rows.append(
      rowXml(
        heroRow,
        listOf(
          strCell("A", heroRow, report.heroTitle, 3),
          numCell("B", heroRow, report.netDifference, 4),
          strCell("C", heroRow, report.heroBreakdownNote, 3),
        ),
        height = 28.0,
      )
    )
    r++ // blank row 6

    // Group Summary Table
    val grpHeaderRow = r++
    rows.append(
      rowXml(
        grpHeaderRow,
        listOf(
          strCell("A", grpHeaderRow, "البند الرئيسي", 6),
          strCell("B", grpHeaderRow, "المشتريات", 6),
          strCell("C", grpHeaderRow, "المبيعات", 6),
          strCell("D", grpHeaderRow, "الصافي", 6),
        ),
      )
    )

    val grpStartRow = r
    report.groupSummaries.forEach { g ->
      val cur = r++
      rows.append(
        rowXml(
          cur,
          listOf(
            strCell("A", cur, g.group.titleAr, 7),
            numCell("B", cur, g.purchasesTotal, if (g.purchasesTotal < -0.005) 11 else 10),
            numCell("C", cur, g.salesTotal, if (g.salesTotal < -0.005) 11 else 10),
            formulaCell("D", cur, "B$cur+C$cur", g.total, if (g.total < -0.005) 15 else 14),
          ),
        )
      )
    }
    val grpEndRow = r - 1
    val netRow = r++
    rows.append(
      rowXml(
        netRow,
        listOf(
          strCell("A", netRow, "صافي فرق ريت السداد المحلي", 12),
          formulaCell("B", netRow, "SUM(B$grpStartRow:B$grpEndRow)", report.closingPurchasesTotal + report.settledPurchasesTotal + report.unsettledPurchasesTotal, 13),
          formulaCell("C", netRow, "SUM(C$grpStartRow:C$grpEndRow)", report.closingSalesTotal + report.settledSalesTotal + report.unsettledSalesTotal, 13),
          formulaCell("D", netRow, "SUM(D$grpStartRow:D$grpEndRow)", report.netDifference, if (report.netDifference < -0.005) 15 else 14),
        ),
      )
    )

    r++
    // Waterfall breakdown table
    val wfTitleRow = r++
    rows.append(rowXml(wfTitleRow, listOf(strCell("A", wfTitleRow, "كيف تكوّن الصافي", 5))))
    val wfHdr = r++
    rows.append(
      rowXml(
        wfHdr,
        listOf(
          strCell("A", wfHdr, "المكوّن", 6),
          strCell("B", wfHdr, "القيمة (جنيه مصري)", 6),
          strCell("C", wfHdr, "النتيجة", 6),
        ),
      )
    )
    val wfStart = r
    report.waterfallItems.dropLast(1).forEach { item ->
      val cur = r++
      val status = if (item.amount < -0.005) "خسارة فرق عملة" else "ربح فرق عملة"
      rows.append(
        rowXml(
          cur,
          listOf(
            strCell("A", cur, item.labelAr, 7),
            numCell("B", cur, item.amount, if (item.amount < -0.005) 11 else 10),
            strCell("C", cur, status, 8),
          ),
        )
      )
    }
    val wfEnd = r - 1
    val wfTot = r++
    rows.append(
      rowXml(
        wfTot,
        listOf(
          strCell("A", wfTot, "الصافي", 12),
          formulaCell("B", wfTot, "SUM(B$wfStart:B$wfEnd)", report.netDifference, if (report.netDifference < -0.005) 15 else 14),
          strCell("C", wfTot, if (report.netDifference < -0.005) "صافي خسارة" else "صافي ربح", 12),
        ),
      )
    )

    return wrapWorksheet(
      colsWidths = listOf(34.0, 20.0, 20.0, 22.0),
      rowsXml = rows.toString(),
    )
  }

  private fun buildDetailsSheetXml(report: SettlementReport): String {
    val rows = StringBuilder()
    var r = 1

    rows.append(rowXml(r++, listOf(strCell("A", 1, report.title, 1))))
    rows.append(rowXml(r++, listOf(strCell("A", 2, "جداول التفصيل الكاملة", 5))))
    r++

    report.sections.forEach { section ->
      val titleRow = r++
      rows.append(rowXml(titleRow, listOf(strCell("A", titleRow, section.type.titleAr, 5))))

      val hdrRow = r++
      rows.append(
        rowXml(
          hdrRow,
          listOf(
            strCell("A", hdrRow, "المركب", 6),
            strCell("B", hdrRow, "البوليصة", 6),
            strCell("C", hdrRow, "الكمية", 6),
            strCell("D", hdrRow, "القيمة $", 6),
            strCell("E", hdrRow, "الريت", 6),
            strCell("F", hdrRow, "الفرق", 6),
          ),
        )
      )

      val dataStart = r
      section.rows.forEach { item ->
        val cur = r++
        val diffStyle = if (item.difference < -0.005) 11 else 10
        rows.append(
          rowXml(
            cur,
            listOf(
              strCell("A", cur, item.vessel, 7),
              strCell("B", cur, item.billOfLading, 8),
              numCell("C", cur, item.quantity, 9),
              numCell("D", cur, item.valueUsd, 9),
              numCell("E", cur, item.rate, 9),
              numCell("F", cur, item.difference, diffStyle),
            ),
          )
        )
      }
      val dataEnd = (r - 1).coerceAtLeast(dataStart)
      val totRow = r++
      val totDiffStyle = if (section.totalDifference < -0.005) 15 else 14
      if (section.rows.isNotEmpty()) {
        rows.append(
          rowXml(
            totRow,
            listOf(
              strCell("A", totRow, "الإجمالي", 12),
              strCell("B", totRow, "", 12),
              formulaCell("C", totRow, "SUM(C$dataStart:C$dataEnd)", section.totalQuantity, 13),
              formulaCell("D", totRow, "SUM(D$dataStart:D$dataEnd)", section.totalValueUsd, 13),
              strCell("E", totRow, "", 12),
              formulaCell("F", totRow, "SUM(F$dataStart:F$dataEnd)", section.totalDifference, totDiffStyle),
            ),
          )
        )
      } else {
        rows.append(
          rowXml(
            totRow,
            listOf(
              strCell("A", totRow, "الإجمالي", 12),
              strCell("B", totRow, "", 12),
              numCell("C", totRow, 0.0, 13),
              numCell("D", totRow, 0.0, 13),
              strCell("E", totRow, "", 12),
              numCell("F", totRow, 0.0, totDiffStyle),
            ),
          )
        )
      }
      r++ // blank separator row
    }

    return wrapWorksheet(
      colsWidths = listOf(24.0, 16.0, 15.0, 18.0, 12.0, 20.0),
      rowsXml = rows.toString(),
    )
  }

  private fun buildUnifiedSheetXml(report: SettlementReport): String {
    val rows = StringBuilder()
    var r = 1
    rows.append(
      rowXml(
        r++,
        listOf(
          strCell("A", 1, "القسم", 6),
          strCell("B", 1, "المركب", 6),
          strCell("C", 1, "البوليصة", 6),
          strCell("D", 1, "الكمية", 6),
          strCell("E", 1, "القيمة $", 6),
          strCell("F", 1, "الريت", 6),
          strCell("G", 1, "الفرق", 6),
        ),
      )
    )
    report.sections.forEach { section ->
      section.rows.forEach { item ->
        val cur = r++
        rows.append(
          rowXml(
            cur,
            listOf(
              strCell("A", cur, section.type.titleAr, 7),
              strCell("B", cur, item.vessel, 7),
              strCell("C", cur, item.billOfLading, 8),
              numCell("D", cur, item.quantity, 9),
              numCell("E", cur, item.valueUsd, 9),
              numCell("F", cur, item.rate, 9),
              numCell("G", cur, item.difference, if (item.difference < -0.005) 11 else 10),
            ),
          )
        )
      }
    }
    return wrapWorksheet(
      colsWidths = listOf(24.0, 22.0, 16.0, 14.0, 18.0, 12.0, 20.0),
      rowsXml = rows.toString(),
    )
  }

  private fun wrapWorksheet(colsWidths: List<Double>, rowsXml: String): String {
    val cols =
      colsWidths.mapIndexed { i, w ->
        """<col min="${i + 1}" max="${i + 1}" width="$w" customWidth="1"/>"""
      }.joinToString("")
    return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <sheetViews>
    <sheetView workbookViewId="0" rightToLeft="1"/>
  </sheetViews>
  <sheetFormatPr defaultRowHeight="20"/>
  <cols>$cols</cols>
  <sheetData>$rowsXml</sheetData>
</worksheet>"""
  }

  private fun rowXml(rowNum: Int, cells: List<String>, height: Double? = null): String {
    val ht = if (height != null) """ ht="$height" customHeight="1"""" else ""
    return """<row r="$rowNum"$ht>${cells.joinToString("")}</row>"""
  }

  private fun strCell(col: String, row: Int, value: String, style: Int): String =
    """<c r="$col$row" t="inlineStr" s="$style"><is><t>${escapeXml(value)}</t></is></c>"""

  private fun numCell(col: String, row: Int, value: Double, style: Int): String =
    """<c r="$col$row" s="$style"><v>$value</v></c>"""

  private fun formulaCell(col: String, row: Int, formula: String, cached: Double, style: Int): String =
    """<c r="$col$row" s="$style"><f>${escapeXml(formula)}</f><v>$cached</v></c>"""

  private fun escapeXml(s: String): String =
    s.replace("&", "&amp;")
      .replace("<", "&lt;")
      .replace(">", "&gt;")
      .replace("\"", "&quot;")
      .replace("'", "&apos;")

  private fun contentTypesXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/worksheets/sheet2.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/worksheets/sheet3.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
</Types>"""

  private fun rootRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

  private fun workbookXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="ملخص التقرير" sheetId="1" r:id="rId1"/>
    <sheet name="جداول التفصيل الكاملة" sheetId="2" r:id="rId2"/>
    <sheet name="البيانات الموحدة" sheetId="3" r:id="rId3"/>
  </sheets>
</workbook>"""

  private fun workbookRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/>
  <Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet3.xml"/>
  <Relationship Id="rId4" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

  private fun stylesXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <numFmts count="1">
    <numFmt numFmtId="164" formatCode="#,##0.00;(#,##0.00);&quot;0.00&quot;"/>
  </numFmts>
  <fonts count="8">
    <font><sz val="11"/><name val="Arial"/><color rgb="FF0F172A"/></font>
    <font><b/><sz val="16"/><name val="Arial"/><color rgb="FF0F172A"/></font>
    <font><sz val="10"/><name val="Arial"/><color rgb="FF475569"/></font>
    <font><b/><sz val="12"/><name val="Arial"/><color rgb="FFFFFFFF"/></font>
    <font><b/><sz val="12"/><name val="Arial"/><color rgb="FF134E4A"/></font>
    <font><b/><sz val="11"/><name val="Arial"/><color rgb="FFFFFFFF"/></font>
    <font><sz val="11"/><name val="Arial"/><color rgb="FF15803D"/></font>
    <font><sz val="11"/><name val="Arial"/><color rgb="FFB91C1C"/></font>
  </fonts>
  <fills count="4">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF134E4A"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFF1F5F9"/></patternFill></fill>
  </fills>
  <borders count="2">
    <border><left/><right/><top/><bottom/><diagonal/></border>
    <border>
      <left style="thin"><color rgb="FFE2E8F0"/></left>
      <right style="thin"><color rgb="FFE2E8F0"/></right>
      <top style="thin"><color rgb="FFE2E8F0"/></top>
      <bottom style="thin"><color rgb="FFE2E8F0"/></bottom>
      <diagonal/>
    </border>
  </borders>
  <cellStyleXfs count="1">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
  </cellStyleXfs>
  <cellXfs count="16">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1" applyAlignment="1"><alignment horizontal="right" vertical="center" readingOrder="2"/></xf>
    <xf numFmtId="0" fontId="2" fillId="0" borderId="0" xfId="0" applyFont="1" applyAlignment="1"><alignment horizontal="right" vertical="center" readingOrder="2"/></xf>
    <xf numFmtId="0" fontId="3" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1" applyAlignment="1"><alignment horizontal="right" vertical="center" readingOrder="2"/></xf>
    <xf numFmtId="164" fontId="3" fillId="2" borderId="0" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyAlignment="1"><alignment horizontal="left" vertical="center"/></xf>
    <xf numFmtId="0" fontId="4" fillId="0" borderId="0" xfId="0" applyFont="1" applyAlignment="1"><alignment horizontal="right" vertical="center" readingOrder="2"/></xf>
    <xf numFmtId="0" fontId="5" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" readingOrder="2"/></xf>
    <xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyBorder="1" applyAlignment="1"><alignment horizontal="right" vertical="center" readingOrder="2"/></xf>
    <xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
    <xf numFmtId="164" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyBorder="1" applyAlignment="1"><alignment horizontal="left" vertical="center"/></xf>
    <xf numFmtId="164" fontId="6" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyBorder="1" applyAlignment="1"><alignment horizontal="left" vertical="center"/></xf>
    <xf numFmtId="164" fontId="7" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyBorder="1" applyAlignment="1"><alignment horizontal="left" vertical="center"/></xf>
    <xf numFmtId="0" fontId="0" fillId="3" borderId="1" xfId="0" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="right" vertical="center" readingOrder="2"/></xf>
    <xf numFmtId="164" fontId="0" fillId="3" borderId="1" xfId="0" applyNumberFormat="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="left" vertical="center"/></xf>
    <xf numFmtId="164" fontId="6" fillId="3" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="left" vertical="center"/></xf>
    <xf numFmtId="164" fontId="7" fillId="3" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="left" vertical="center"/></xf>
  </cellXfs>
</styleSheet>"""
}
