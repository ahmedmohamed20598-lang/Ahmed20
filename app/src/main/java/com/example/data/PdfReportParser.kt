package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.example.model.NumberFormatters
import com.example.model.ReportRow
import com.example.model.ReportSection
import com.example.model.ReportSectionType
import com.example.model.SettlementReport
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.File
import java.io.FileOutputStream
import java.text.Normalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class PdfReportParser(private val context: Context) {

  suspend fun parse(uri: Uri, fileName: String): FileImportResult =
    withContext(Dispatchers.IO) {
      runCatching {
        PDFBoxResourceLoader.init(context.applicationContext)

        val tempPdf = File(context.cacheDir, "imported_temp_${System.currentTimeMillis()}.pdf")
        context.contentResolver.openInputStream(uri)?.use { input ->
          FileOutputStream(tempPdf).use { output -> input.copyTo(output) }
        } ?: return@withContext FileImportResult.Error("تعذر فتح ملف PDF المحدد.")

        try {
          val extractedText: String
          val pageCount: Int
          PDDocument.load(tempPdf).use { doc ->
            pageCount = doc.numberOfPages
            val stripper = PDFTextStripper().apply { sortByPosition = true }
            extractedText = stripper.getText(doc).orEmpty()
          }

          val cleanedText = normalizeArabicPdfText(extractedText)
          if (cleanedText.isNotBlank()) {
            val parsedReport = parseTextIntoReport(cleanedText, fileName)
            if (parsedReport != null && parsedReport.totalRowsCount > 0) {
              return@withContext FileImportResult.Success(
                report = parsedReport,
                infoMessage =
                  "تم استخراج ${parsedReport.totalRowsCount} بند من ملف PDF ($pageCount صفحات)",
              )
            }
          }

          // Fallback: PDF is outlined/scanned or uses non-extractable glyphs -> render previews
          val previewPaths = renderPdfPreviews(tempPdf)
          FileImportResult.PdfVisualFallback(
            fileName = fileName,
            pageCount = pageCount,
            previewImagePaths = previewPaths,
            reason =
              if (cleanedText.isBlank()) {
                "هذا الـ PDF مرسوم كأشكال/صور بدون طبقة نصية قابلة للاستخراج. يمكنك معاينة صفحاته أدناه أو استخدام هيكل التقرير المرجعي وتعبئة البيانات أو رفع ملف Excel."
              } else {
                "تمت قراءة النص ولكن لم تتطابق الجداول تلقائياً مع الأعمدة القياسية. يمكنك معاينة صفحات الـ PDF أدناه أو التعديل مباشرة."
              },
          )
        } finally {
          tempPdf.delete()
        }
      }.getOrElse { e ->
        FileImportResult.Error("تعذر تحليل ملف PDF: ${e.localizedMessage ?: "خطأ غير متوقع"}")
      }
    }

  private fun normalizeArabicPdfText(raw: String): String {
    val nfkc = Normalizer.normalize(raw, Normalizer.Form.NFKC)
    return nfkc
      .replace("\u200F", "")
      .replace("\u200E", "")
      .replace("\u202A", "")
      .replace("\u202B", "")
      .replace("\u202C", "")
      .replace("\uFEFF", "")
      .trim()
  }

  private fun parseTextIntoReport(text: String, fileName: String): SettlementReport? {
    val lines = text.lines().map { it.trim() }.filter { it.isNotBlank() }
    if (lines.isEmpty()) return null

    var title: String? = null
    var subtitle: String? = null
    val buckets = ReportSectionType.entries.associateWith { mutableListOf<ReportRow>() }
    var currentSection = ReportSectionType.PURCHASES_CLOSING

    val numberTokenRegex = Regex("""\(?-?[\d,]+(?:\.\d+)?\)?""")

    for (line in lines) {
      val reversedWords = line.split(Regex("\\s+")).reversed().joinToString(" ")
      val candidateText = "$line $reversedWords"

      if (title == null && (line.contains("فروق") || reversedWords.contains("فروق"))) {
        title = if (line.contains("فروق")) line else reversedWords
        continue
      }
      if (subtitle == null && (line.contains("تعلية") || reversedWords.contains("تعلية")) && !line.contains("مشتريات –")) {
        subtitle = if (line.contains("المشتريات")) line else reversedWords
        continue
      }

      val secMatch =
        SectionKeywordMatcher.matchSection(line)
          ?: SectionKeywordMatcher.matchSection(reversedWords)
      if (secMatch != null && numberTokenRegex.findAll(line).count() < 3) {
        currentSection = secMatch
        continue
      }

      if (candidateText.contains("الإجمالي") || candidateText.contains("الصافي")) {
        continue
      }

      // Extract trailing/leading numeric groups in a table line
      val tokens = line.split(Regex("\\s+"))
      // Find contiguous numeric tokens (Diff, Rate, USD, Qty)
      val numericIndices =
        tokens.indices.filter { idx ->
          val tok = tokens[idx]
          NumberFormatters.parseFlexibleNumber(tok) != null &&
            (tok.contains(".") || tok.contains(",") || tok.startsWith("("))
        }

      if (numericIndices.size >= 4) {
        // Support both RTL PDF visual order (diff, rate, usd, qty, bill, vessel)
        // and LTR logical order (vessel, bill, qty, usd, rate, diff)
        val firstNum = numericIndices.first()
        val lastNum = numericIndices.last()

        val n0 = NumberFormatters.parseFlexibleNumber(tokens[numericIndices[0]]) ?: 0.0
        val n1 = NumberFormatters.parseFlexibleNumber(tokens[numericIndices[1]]) ?: 0.0
        val n2 = NumberFormatters.parseFlexibleNumber(tokens[numericIndices[2]]) ?: 0.0
        val n3 = NumberFormatters.parseFlexibleNumber(tokens[numericIndices[3]]) ?: 0.0

        val nonNumBefore = tokens.subList(0, firstNum).joinToString(" ").trim()
        val nonNumAfter = tokens.subList(lastNum + 1, tokens.size).joinToString(" ").trim()

        val (vessel, bill, qty, usd, rate, diff) =
          if (nonNumAfter.isNotBlank() && nonNumBefore.isBlank()) {
            // Visual RTL order from PDFBox: [diff] [rate] [usd] [qty] [bill] [vessel...]
            val parts = splitBillAndVessel(nonNumAfter)
            RowTuple(parts.second, parts.first, n3, n2, n1, n0)
          } else {
            // Logical order: [vessel...] [bill] [qty] [usd] [rate] [diff]
            val textPart = if (nonNumBefore.isNotBlank()) nonNumBefore else nonNumAfter
            val parts = splitVesselAndBill(textPart)
            RowTuple(parts.first, parts.second, n0, n1, n2, n3)
          }

        if (vessel.isNotBlank()) {
          buckets[currentSection]?.add(
            ReportRow(
              vessel = vessel,
              billOfLading = bill,
              quantity = qty,
              valueUsd = usd,
              rate = rate,
              difference = diff,
            )
          )
        }
      }
    }

    val total = buckets.values.sumOf { it.size }
    if (total == 0) return null

    return SettlementReport(
      title = title ?: fileName.substringBeforeLast('.'),
      subtitle =
        subtitle
          ?: "المشتريات والمبيعات: تعلية عند إقفال الشهر، فروق السداد، وإعادة تقييم غير المسدد (بالجنيه المصري)",
      sections = ReportSectionType.entries.map { ReportSection(it, buckets[it] ?: emptyList()) },
      sourceFileName = fileName,
    )
  }

  private fun splitBillAndVessel(after: String): Pair<String, String> {
    val tokens = after.split(Regex("\\s+")).filter { it.isNotBlank() }
    if (tokens.size <= 1) return "-" to after.ifBlank { "-" }
    return tokens.first() to tokens.drop(1).joinToString(" ")
  }

  private fun splitVesselAndBill(before: String): Pair<String, String> {
    val tokens = before.split(Regex("\\s+")).filter { it.isNotBlank() }
    if (tokens.size <= 1) return before.ifBlank { "-" } to "-"
    return tokens.dropLast(1).joinToString(" ") to tokens.last()
  }

  private fun renderPdfPreviews(pdfFile: File): List<String> {
    val outDir = File(context.cacheDir, "pdf_previews").apply {
      if (exists()) deleteRecursively()
      mkdirs()
    }
    val paths = mutableListOf<String>()
    ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
      PdfRenderer(pfd).use { renderer ->
        val maxPages = renderer.pageCount.coerceAtMost(6)
        for (i in 0 until maxPages) {
          renderer.openPage(i).use { page ->
            val scale = 2
            val bmp = Bitmap.createBitmap(page.width * scale, page.height * scale, Bitmap.Config.ARGB_8888)
            Canvas(bmp).drawColor(Color.WHITE)
            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            val outFile = File(outDir, "page_${i + 1}.png")
            FileOutputStream(outFile).use { fos ->
              bmp.compress(Bitmap.CompressFormat.PNG, 90, fos)
            }
            bmp.recycle()
            paths.add(outFile.absolutePath)
          }
        }
      }
    }
    return paths
  }

  private data class RowTuple(
    val vessel: String,
    val bill: String,
    val qty: Double,
    val usd: Double,
    val rate: Double,
    val diff: Double,
  )
}
