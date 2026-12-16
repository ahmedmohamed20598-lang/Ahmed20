package com.example.data

import android.content.Context
import android.net.Uri
import android.util.Xml
import com.example.model.NumberFormatters
import com.example.model.ReportRow
import com.example.model.ReportSection
import com.example.model.ReportSectionType
import com.example.model.SettlementReport
import java.io.BufferedReader
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.util.zip.ZipInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser

class ExcelReportParser(private val context: Context) {

  suspend fun parse(uri: Uri, fileName: String): FileImportResult =
    withContext(Dispatchers.IO) {
      runCatching {
        val bytes =
          context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: return@withContext FileImportResult.Error("تعذر قراءة الملف المحدد.")

        val lower = fileName.lowercase()
        val isZip = bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()

        if (isZip || lower.endsWith(".xlsx")) {
          parseXlsx(bytes, fileName)
        } else if (lower.endsWith(".csv") || lower.endsWith(".tsv") || lower.endsWith(".txt")) {
          parseCsv(ByteArrayInputStream(bytes), fileName)
        } else if (lower.endsWith(".xls")) {
          FileImportResult.Error(
            "صيغة Excel القديمة (.xls) غير مدعومة مباشرة. يرجى حفظ الملف بصيغة .xlsx أو .csv ثم إعادة المحاولة."
          )
        } else {
          // Try CSV as fallback
          parseCsv(ByteArrayInputStream(bytes), fileName)
        }
      }.getOrElse { e ->
        FileImportResult.Error("تعذر تحليل ملف Excel: ${e.localizedMessage ?: "خطأ غير متوقع"}")
      }
    }

  private fun parseXlsx(bytes: ByteArray, fileName: String): FileImportResult {
    val entries = mutableMapOf<String, ByteArray>()
    ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
      var entry = zis.nextEntry
      while (entry != null) {
        if (!entry.isDirectory) {
          entries[entry.name] = zis.readBytes()
        }
        zis.closeEntry()
        entry = zis.nextEntry
      }
    }

    val sharedStrings =
      entries["xl/sharedStrings.xml"]?.let { parseSharedStrings(it) } ?: emptyList()

    val sheetMeta = parseWorkbookSheetNames(entries)
    val orderedSheets: List<Pair<String, ByteArray>> =
      if (sheetMeta.isNotEmpty()) {
        sheetMeta.mapNotNull { (name, path) ->
          val normalized = path.removePrefix("/")
          val data = entries[normalized] ?: entries["xl/$normalized"]
          if (data != null) name to data else null
        }
      } else {
        entries.entries
          .filter { it.key.startsWith("xl/worksheets/sheet") && it.key.endsWith(".xml") }
          .sortedBy { it.key }
          .map { it.key.substringAfterLast("/") to it.value }
      }

    if (orderedSheets.isEmpty()) {
      return FileImportResult.Error("لم يتم العثور على أوراق عمل داخل ملف Excel.")
    }

    val sheetsRows =
      orderedSheets.map { (name, data) -> name to parseWorksheetRows(data, sharedStrings) }

    return buildReportFromSheets(sheetsRows, fileName)
  }

  private fun parseCsv(input: InputStream, fileName: String): FileImportResult {
    val rows = mutableListOf<List<String>>()
    BufferedReader(InputStreamReader(input, Charsets.UTF_8)).use { reader ->
      var line = reader.readLine()
      var first = true
      while (line != null) {
        if (first) {
          line = line.removePrefix("\uFEFF")
          first = false
        }
        if (line.isNotBlank()) {
          val delimiter = if (line.count { it == ';' } > line.count { it == ',' }) ';' else ','
          rows.add(parseCsvLine(line, delimiter))
        }
        line = reader.readLine()
      }
    }
    return buildReportFromSheets(listOf("CSV" to rows), fileName)
  }

  private fun parseCsvLine(line: String, delimiter: Char): List<String> {
    val out = mutableListOf<String>()
    val sb = StringBuilder()
    var inQuotes = false
    var i = 0
    while (i < line.length) {
      val c = line[i]
      if (c == '"') {
        if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
          sb.append('"')
          i++
        } else {
          inQuotes = !inQuotes
        }
      } else if (c == delimiter && !inQuotes) {
        out.add(sb.toString().trim())
        sb.setLength(0)
      } else {
        sb.append(c)
      }
      i++
    }
    out.add(sb.toString().trim())
    return out
  }

  private fun buildReportFromSheets(
    sheets: List<Pair<String, List<List<String>>>>,
    fileName: String,
  ): FileImportResult {
    // Prefer unified flat sheet if present ("البيانات الموحدة"), else detailed sheets, else all sheets
    val prioritized =
      sheets.firstOrNull { it.first.contains("البيانات الموحدة") }?.let { listOf(it) }
        ?: sheets.filter { !it.first.contains("ملخص التقرير") }.ifEmpty { sheets }

    var detectedTitle: String? = null
    var detectedSubtitle: String? = null

    // Inspect summary sheet if exists for title/subtitle
    sheets.firstOrNull { it.first.contains("ملخص") }?.second?.forEach { row ->
      val firstNonBlank = row.firstOrNull { it.isNotBlank() }?.trim() ?: return@forEach
      if (detectedTitle == null && firstNonBlank.contains("فروق")) {
        detectedTitle = firstNonBlank
      } else if (detectedSubtitle == null &&
        (firstNonBlank.contains("المشتريات") || firstNonBlank.contains("تعلية"))
      ) {
        detectedSubtitle = firstNonBlank
      }
    }

    val buckets = ReportSectionType.entries.associateWith { mutableListOf<ReportRow>() }

    for ((sheetName, sheetRows) in prioritized) {
      var currentSection: ReportSectionType =
        SectionKeywordMatcher.matchSection(sheetName) ?: ReportSectionType.PURCHASES_CLOSING
      var colMap: ColumnMap? = null

      for (row in sheetRows) {
        val nonBlank = row.filter { it.isNotBlank() }
        if (nonBlank.isEmpty()) continue

        val joined = nonBlank.joinToString(" ")

        // Detect title if still empty
        if (detectedTitle == null &&
          nonBlank.size == 1 &&
          (joined.contains("فروق") || joined.contains("تقرير"))
        ) {
          detectedTitle = joined
          continue
        }

        // Skip total rows
        if (nonBlank.any {
            val clean = it.trim()
            clean == "الإجمالي" || clean.equals("Total", ignoreCase = true) || clean == "الصافي"
          }
        ) {
          continue
        }

        // Check if this row is a section header (1-2 cells matching section keywords and no numeric values)
        val hasNumbers = nonBlank.count { NumberFormatters.parseFlexibleNumber(it) != null } >= 3
        if (!hasNumbers) {
          val matchedSec = SectionKeywordMatcher.matchSection(joined)
          if (matchedSec != null && nonBlank.size <= 3) {
            currentSection = matchedSec
            continue
          }
        }

        // Check if this row is a table header row
        val detectedHeader = detectColumnMap(row)
        if (detectedHeader != null) {
          colMap = detectedHeader
          continue
        }

        // Parse data row
        val parsedRow = parseDataRow(row, colMap, currentSection)
        if (parsedRow != null) {
          val (targetSection, reportRow) = parsedRow
          buckets[targetSection]?.add(reportRow)
        }
      }
    }

    val totalImported = buckets.values.sumOf { it.size }
    if (totalImported == 0) {
      return FileImportResult.Error(
        "لم يتم العثور على صفوف بيانات صالحة داخل الملف. تأكد من وجود أعمدة المركب، البوليصة، الكمية، القيمة، الريت، والفرق."
      )
    }

    val baseTitle =
      detectedTitle
        ?: fileName.substringBeforeLast('.').replace('_', ' ').ifBlank { "تقرير فروق ريت السداد" }
    val report =
      SettlementReport(
        title = baseTitle,
        subtitle =
          detectedSubtitle
            ?: "المشتريات والمبيعات: تعلية عند إقفال الشهر، فروق السداد، وإعادة تقييم غير المسدد (بالجنيه المصري)",
        sections = ReportSectionType.entries.map { type -> ReportSection(type, buckets[type] ?: emptyList()) },
        sourceFileName = fileName,
      )

    return FileImportResult.Success(
      report = report,
      infoMessage = "تم استيراد $totalImported بند بنجاح من $fileName",
    )
  }

  private data class ColumnMap(
    val sectionCol: Int? = null,
    val vesselCol: Int,
    val billCol: Int,
    val qtyCol: Int,
    val usdCol: Int,
    val rateCol: Int,
    val diffCol: Int,
  )

  private fun detectColumnMap(row: List<String>): ColumnMap? {
    var sectionCol: Int? = null
    var vesselCol: Int? = null
    var billCol: Int? = null
    var qtyCol: Int? = null
    var usdCol: Int? = null
    var rateCol: Int? = null
    var diffCol: Int? = null

    row.forEachIndexed { idx, raw ->
      val cell = raw.trim().lowercase()
      when {
        cell.contains("القسم") || cell.contains("section") || cell.contains("category") || cell == "النوع" ->
          sectionCol = idx
        cell.contains("المركب") || cell.contains("vessel") || cell.contains("الباخر") ->
          vesselCol = idx
        cell.contains("البوليص") || cell.contains("bill") || cell == "bl" || cell == "b/l" ->
          billCol = idx
        cell.contains("الكمي") || cell.contains("qty") || cell.contains("quantity") ->
          qtyCol = idx
        cell.contains("القيم") || cell.contains("usd") || cell.contains("$") || cell.contains("value") || cell.contains("amount") ->
          usdCol = idx
        cell.contains("الريت") || cell.contains("rate") ->
          rateCol = idx
        cell.contains("الفرق") || cell.contains("diff") ->
          diffCol = idx
      }
    }

    val matchedCount = listOfNotNull(vesselCol, billCol, qtyCol, usdCol, rateCol, diffCol).size
    if (matchedCount >= 3 && diffCol != null && (vesselCol != null || usdCol != null)) {
      return ColumnMap(
        sectionCol = sectionCol,
        vesselCol = vesselCol ?: 0,
        billCol = billCol ?: 1,
        qtyCol = qtyCol ?: 2,
        usdCol = usdCol ?: 3,
        rateCol = rateCol ?: 4,
        diffCol = diffCol!!,
      )
    }
    return null
  }

  private fun parseDataRow(
    row: List<String>,
    colMap: ColumnMap?,
    defaultSection: ReportSectionType,
  ): Pair<ReportSectionType, ReportRow>? {
    if (colMap != null) {
      val vessel = row.getOrNull(colMap.vesselCol)?.trim().orEmpty()
      val bill = row.getOrNull(colMap.billCol)?.trim().orEmpty()
      val qty = NumberFormatters.parseFlexibleNumber(row.getOrNull(colMap.qtyCol))
      val usd = NumberFormatters.parseFlexibleNumber(row.getOrNull(colMap.usdCol))
      val rate = NumberFormatters.parseFlexibleNumber(row.getOrNull(colMap.rateCol))
      val diff = NumberFormatters.parseFlexibleNumber(row.getOrNull(colMap.diffCol))

      if (vessel.isBlank() && bill.isBlank()) return null
      if (usd == null && diff == null && qty == null) return null

      val sec =
        colMap.sectionCol?.let { idx ->
          row.getOrNull(idx)?.let { SectionKeywordMatcher.matchSection(it) }
        } ?: defaultSection

      return sec to
        ReportRow(
          vessel = vessel.ifBlank { "-" },
          billOfLading = bill.ifBlank { "-" },
          quantity = qty ?: 0.0,
          valueUsd = usd ?: 0.0,
          rate = rate ?: 0.0,
          difference = diff ?: 0.0,
        )
    }

    // Heuristic fallback when no header was detected:
    // Look for at least 3 numeric cells and at least 1 text cell (vessel)
    val trimmed = row.map { it.trim() }
    val nums = trimmed.mapNotNull { NumberFormatters.parseFlexibleNumber(it) }
    val texts = trimmed.filter { it.isNotBlank() && NumberFormatters.parseFlexibleNumber(it) == null }
    if (nums.size >= 4 && texts.isNotEmpty()) {
      // Check if first text is section name
      val secFromText = texts.firstOrNull()?.let { SectionKeywordMatcher.matchSection(it) }
      val vesselText = if (secFromText != null && texts.size > 1) texts[1] else texts.first()
      val billText = if (secFromText != null && texts.size > 2) texts[2] else texts.getOrElse(1) { "-" }
      val lastFour = nums.takeLast(4)
      return (secFromText ?: defaultSection) to
        ReportRow(
          vessel = vesselText,
          billOfLading = billText,
          quantity = lastFour[0],
          valueUsd = lastFour[1],
          rate = lastFour[2],
          difference = lastFour[3],
        )
    }
    return null
  }

  private fun parseSharedStrings(xmlBytes: ByteArray): List<String> {
    val list = mutableListOf<String>()
    val parser = Xml.newPullParser()
    parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
    var inSi = false
    var inT = false
    val sb = StringBuilder()
    var event = parser.eventType
    while (event != XmlPullParser.END_DOCUMENT) {
      when (event) {
        XmlPullParser.START_TAG -> {
          when (parser.name) {
            "si" -> {
              inSi = true
              sb.setLength(0)
            }
            "t" -> if (inSi) inT = true
          }
        }
        XmlPullParser.TEXT -> {
          if (inSi && inT) sb.append(parser.text)
        }
        XmlPullParser.END_TAG -> {
          when (parser.name) {
            "t" -> inT = false
            "si" -> {
              inSi = false
              list.add(sb.toString())
            }
          }
        }
      }
      event = parser.next()
    }
    return list
  }

  private fun parseWorkbookSheetNames(entries: Map<String, ByteArray>): List<Pair<String, String>> {
    val workbookBytes = entries["xl/workbook.xml"] ?: return emptyList()
    val relsBytes = entries["xl/_rels/workbook.xml.rels"]

    val relMap = mutableMapOf<String, String>()
    if (relsBytes != null) {
      val parser = Xml.newPullParser()
      parser.setInput(ByteArrayInputStream(relsBytes), "UTF-8")
      var event = parser.eventType
      while (event != XmlPullParser.END_DOCUMENT) {
        if (event == XmlPullParser.START_TAG && parser.name == "Relationship") {
          val id = parser.getAttributeValue(null, "Id")
          val target = parser.getAttributeValue(null, "Target")
          if (id != null && target != null) {
            relMap[id] = target
          }
        }
        event = parser.next()
      }
    }

    val sheets = mutableListOf<Pair<String, String>>()
    val parser = Xml.newPullParser()
    parser.setInput(ByteArrayInputStream(workbookBytes), "UTF-8")
    var event = parser.eventType
    var index = 1
    while (event != XmlPullParser.END_DOCUMENT) {
      if (event == XmlPullParser.START_TAG && parser.name == "sheet") {
        val name = parser.getAttributeValue(null, "name") ?: "Sheet$index"
        var rId: String? = null
        for (i in 0 until parser.attributeCount) {
          if (parser.getAttributeName(i) == "id" || parser.getAttributeName(i).endsWith(":id")) {
            rId = parser.getAttributeValue(i)
          }
        }
        val target = rId?.let { relMap[it] } ?: "worksheets/sheet$index.xml"
        sheets.add(name to target)
        index++
      }
      event = parser.next()
    }
    return sheets
  }

  private fun parseWorksheetRows(
    xmlBytes: ByteArray,
    sharedStrings: List<String>,
  ): List<List<String>> {
    val allRows = mutableListOf<List<String>>()
    val parser = Xml.newPullParser()
    parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")

    var currentRowCells = sortedMapOf<Int, String>()
    var inRow = false
    var currentColIdx = 0
    var currentType: String? = null
    var inValue = false
    var inInlineT = false
    val valueSb = StringBuilder()

    var event = parser.eventType
    while (event != XmlPullParser.END_DOCUMENT) {
      when (event) {
        XmlPullParser.START_TAG -> {
          when (parser.name) {
            "row" -> {
              inRow = true
              currentRowCells = sortedMapOf()
              currentColIdx = 0
            }
            "c" -> if (inRow) {
              val ref = parser.getAttributeValue(null, "r")
              currentColIdx = if (ref != null) colRefToIndex(ref) else currentColIdx
              currentType = parser.getAttributeValue(null, "t")
              valueSb.setLength(0)
            }
            "v" -> if (inRow) {
              inValue = true
              valueSb.setLength(0)
            }
            "t" -> if (inRow && currentType == "inlineStr") {
              inInlineT = true
              valueSb.setLength(0)
            }
          }
        }
        XmlPullParser.TEXT -> {
          if (inValue || inInlineT) {
            valueSb.append(parser.text)
          }
        }
        XmlPullParser.END_TAG -> {
          when (parser.name) {
            "v" -> inValue = false
            "t" -> inInlineT = false
            "c" -> if (inRow) {
              val rawVal = valueSb.toString()
              val resolved =
                when (currentType) {
                  "s" -> {
                    val idx = rawVal.trim().toIntOrNull()
                    if (idx != null && idx in sharedStrings.indices) sharedStrings[idx] else rawVal
                  }
                  else -> rawVal
                }
              currentRowCells[currentColIdx] = resolved.trim()
              currentColIdx++
            }
            "row" -> {
              inRow = false
              if (currentRowCells.isNotEmpty()) {
                val maxCol = currentRowCells.lastKey()
                val dense = MutableList(maxCol + 1) { "" }
                currentRowCells.forEach { (idx, v) -> dense[idx] = v }
                allRows.add(dense)
              }
            }
          }
        }
      }
      event = parser.next()
    }
    return allRows
  }

  private fun colRefToIndex(ref: String): Int {
    var col = 0
    for (ch in ref) {
      if (ch in 'A'..'Z') {
        col = col * 26 + (ch - 'A' + 1)
      } else if (ch in 'a'..'z') {
        col = col * 26 + (ch - 'a' + 1)
      } else {
        break
      }
    }
    return (col - 1).coerceAtLeast(0)
  }
}
