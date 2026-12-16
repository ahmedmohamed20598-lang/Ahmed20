package com.example.export

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.model.NumberFormatters
import com.example.model.ReportSection
import com.example.model.SettlementReport
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class PdfReportExporter(private val context: Context) {

  private val pageWidth = 595
  private val pageHeight = 842
  private val marginH = 28f
  private val marginTop = 30f
  private val marginBottom = 34f
  private val contentWidth = pageWidth - marginH * 2
  private val contentRight = pageWidth - marginH
  private val contentLeft = marginH

  private val emeraldDark = Color.parseColor("#134E4A")
  private val emeraldText = Color.parseColor("#047857")
  private val greenPositive = Color.parseColor("#15803D")
  private val redNegative = Color.parseColor("#B91C1C")
  private val slate900 = Color.parseColor("#0F172A")
  private val slate600 = Color.parseColor("#475569")
  private val slate400 = Color.parseColor("#94A3B8")
  private val borderGray = Color.parseColor("#E2E8F0")
  private val cardBg = Color.parseColor("#FFFFFF")
  private val totalRowBg = Color.parseColor("#F8FAFC")

  suspend fun exportToUri(report: SettlementReport, destinationUri: Uri): Result<Unit> =
    withContext(Dispatchers.IO) {
      runCatching {
        context.contentResolver.openOutputStream(destinationUri)?.use { out ->
          writeReportPdf(report, out)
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
        val file = File(dir, "$safeName.pdf")
        FileOutputStream(file).use { out -> writeReportPdf(report, out) }
        file
      }
    }

  private fun writeReportPdf(report: SettlementReport, outputStream: java.io.OutputStream) {
    val regularTypeface =
      runCatching { ResourcesCompat.getFont(context, R.font.cairo) }.getOrNull()
        ?: Typeface.DEFAULT
    val boldTypeface = Typeface.create(regularTypeface, Typeface.BOLD)

    val doc = PdfDocument()
    var pageNumber = 1
    var currentPage = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
    var canvas = currentPage.canvas
    var y = marginTop

    fun startNewPage() {
      drawPageFooter(canvas, pageNumber, report.title, regularTypeface)
      doc.finishPage(currentPage)
      pageNumber++
      currentPage = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
      canvas = currentPage.canvas
      y = marginTop
    }

    fun ensureSpace(neededHeight: Float): Boolean {
      return if (y + neededHeight > pageHeight - marginBottom) {
        startNewPage()
        true
      } else {
        false
      }
    }

    // 1. Report Title & Subtitle (RTL)
    y = drawRtlText(canvas, report.title, contentRight, y, contentWidth, 19f, slate900, boldTypeface, Layout.Alignment.ALIGN_NORMAL)
    y += 4f
    y = drawRtlText(canvas, report.subtitle, contentRight, y, contentWidth, 9.5f, slate600, regularTypeface, Layout.Alignment.ALIGN_NORMAL)
    y += 14f

    // 2. Hero Emerald Card
    val heroHeight = 76f
    val heroRect = RectF(contentLeft, y, contentRight, y + heroHeight)
    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = emeraldDark }
    canvas.drawRoundRect(heroRect, 12f, 12f, fillPaint)

    // Right side of hero card (RTL): heroTitle + net figure
    drawRtlText(
      canvas = canvas,
      text = report.heroTitle,
      rightX = contentRight - 16f,
      topY = y + 12f,
      maxWidth = 250f,
      textSize = 9.5f,
      color = Color.parseColor("#CCFBF1"),
      typeface = regularTypeface,
    )
    drawRtlText(
      canvas = canvas,
      text = NumberFormatters.formatAccounting(report.netDifference, 2),
      rightX = contentRight - 16f,
      topY = y + 30f,
      maxWidth = 260f,
      textSize = 21f,
      color = Color.WHITE,
      typeface = boldTypeface,
    )
    // Left side of hero card: summary note
    drawRtlText(
      canvas = canvas,
      text = report.heroBreakdownNote,
      rightX = contentLeft + 250f,
      topY = y + 20f,
      maxWidth = 235f,
      textSize = 9f,
      color = Color.parseColor("#E2E8F0"),
      typeface = regularTypeface,
    )
    y += heroHeight + 12f

    // 3. Three Summary Cards (RTL: Closing on right, Settled center, Unsettled left)
    val cardGap = 10f
    val cardWidth = (contentWidth - cardGap * 2) / 3f
    val cardHeight = 68f
    val strokePaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1f
        color = borderGray
      }
    val cardFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardBg }

    val summaries = report.groupSummaries
    summaries.forEachIndexed { idx, summary ->
      // idx 0 is rightmost in RTL
      val cardRight = contentRight - idx * (cardWidth + cardGap)
      val cardLeft = cardRight - cardWidth
      val rect = RectF(cardLeft, y, cardRight, y + cardHeight)
      canvas.drawRoundRect(rect, 10f, 10f, cardFillPaint)
      canvas.drawRoundRect(rect, 10f, 10f, strokePaint)

      val centerX = (cardLeft + cardRight) / 2f
      drawCenteredText(canvas, summary.group.titleAr, centerX, y + 19f, 8.5f, slate600, regularTypeface)
      val valColor = if (summary.total < -0.005) redNegative else greenPositive
      drawCenteredText(
        canvas,
        NumberFormatters.formatAccounting(summary.total, 2),
        centerX,
        y + 39f,
        13.5f,
        valColor,
        boldTypeface,
      )
      drawCenteredText(
        canvas,
        NumberFormatters.formatGroupBreakdown(summary.purchasesTotal, summary.salesTotal),
        centerX,
        y + 56f,
        7.8f,
        slate600,
        regularTypeface,
      )
    }
    y += cardHeight + 12f

    // 4. Waterfall Chart Card
    val wfItems = report.waterfallItems
    val wfRowH = 22f
    val wfHeight = 52f + wfItems.size * wfRowH + 14f
    val wfRect = RectF(contentLeft, y, contentRight, y + wfHeight)
    canvas.drawRoundRect(wfRect, 10f, 10f, cardFillPaint)
    canvas.drawRoundRect(wfRect, 10f, 10f, strokePaint)

    drawRtlText(canvas, "كيف تكوّن الصافي", contentRight - 14f, y + 10f, 240f, 12.5f, slate900, boldTypeface)
    drawRtlText(canvas, "الأعمدة الحمراء خسائر والخضراء أرباح فروق عملة", contentRight - 14f, y + 28f, 320f, 8.5f, slate600, regularTypeface)

    val maxAbs = max(1.0, wfItems.maxOfOrNull { abs(it.amount) } ?: 1.0)
    val chartCenterX = contentLeft + 255f
    val maxHalfBar = 95f
    val axisPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = slate400
        strokeWidth = 0.8f
      }
    val rowStartY = y + 48f
    canvas.drawLine(chartCenterX, rowStartY, chartCenterX, rowStartY + wfItems.size * wfRowH - 4f, axisPaint)

    wfItems.forEachIndexed { idx, item ->
      val ry = rowStartY + idx * wfRowH
      if (item.isTotal) {
        val sepPaint = Paint().apply {
          color = borderGray
          strokeWidth = 1f
        }
        canvas.drawLine(contentLeft + 14f, ry - 2f, contentRight - 14f, ry - 2f, sepPaint)
      }
      val rowTypeface = if (item.isTotal) boldTypeface else regularTypeface
      val labelColor = if (item.isTotal) slate900 else slate600
      val valColor = if (item.amount < -0.005) redNegative else emeraldText

      // Label on right (RTL)
      drawRightAlignedBaselineText(
        canvas,
        item.labelAr,
        contentRight - 14f,
        ry + 13f,
        9.5f,
        labelColor,
        rowTypeface,
      )

      // Value on left
      drawLeftAlignedBaselineText(
        canvas,
        NumberFormatters.formatAccounting(item.amount, 0),
        contentLeft + 14f,
        ry + 13f,
        9.5f,
        valColor,
        boldTypeface,
      )

      // Diverging horizontal bar
      val barW = ((abs(item.amount) / maxAbs) * maxHalfBar).toFloat().coerceAtLeast(2f)
      val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = valColor }
      val barRect =
        if (item.amount < 0) {
          RectF(chartCenterX - barW, ry + 3f, chartCenterX, ry + 15f)
        } else {
          RectF(chartCenterX, ry + 3f, chartCenterX + barW, ry + 15f)
        }
      canvas.drawRoundRect(barRect, 2f, 2f, barPaint)
    }
    y += wfHeight + 18f

    // 5. Detailed Tables Heading
    ensureSpace(50f)
    y = drawRtlText(canvas, "جداول التفصيل الكاملة", contentRight, y, contentWidth, 13.5f, slate900, boldTypeface)
    y += 10f

    // Column geometry (RTL from right to left)
    // Total contentWidth = 539f
    val colDiffW = 92f
    val colRateW = 54f
    val colUsdW = 92f
    val colQtyW = 76f
    val colBillW = 85f
    val colVesselW = contentWidth - (colDiffW + colRateW + colUsdW + colQtyW + colBillW) // 140f

    val colVesselR = contentRight
    val colBillCenter = colVesselR - colVesselW - colBillW / 2f
    val colQtyR = colVesselR - colVesselW - colBillW - 10f
    val colUsdR = colVesselR - colVesselW - colBillW - colQtyW - 10f
    val colRateCenter = colVesselR - colVesselW - colBillW - colQtyW - colUsdW - colRateW / 2f
    val colDiffL = contentLeft

    val dividerPaint =
      Paint().apply {
        color = borderGray
        strokeWidth = 0.7f
      }
    val headerLinePaint =
      Paint().apply {
        color = slate400
        strokeWidth = 1f
      }
    val totalFillPaint = Paint().apply { color = totalRowBg }

    fun drawTableHeader(section: ReportSection, continued: Boolean) {
      val headerTitle = if (continued) "${section.type.titleAr} (تابع)" else section.type.titleAr
      y = drawRtlText(canvas, headerTitle, contentRight, y, contentWidth, 11.5f, slate900, boldTypeface)
      y += 6f

      val hy = y + 12f
      drawRightAlignedBaselineText(canvas, "المركب", colVesselR, hy, 8.5f, slate600, boldTypeface)
      drawCenteredText(canvas, "البوليصة", colBillCenter, hy, 8.5f, slate600, boldTypeface)
      drawRightAlignedBaselineText(canvas, "الكمية", colQtyR, hy, 8.5f, slate600, boldTypeface)
      drawRightAlignedBaselineText(canvas, "القيمة $", colUsdR, hy, 8.5f, slate600, boldTypeface)
      drawCenteredText(canvas, "الريت", colRateCenter, hy, 8.5f, slate600, boldTypeface)
      drawLeftAlignedBaselineText(canvas, "الفرق", colDiffL, hy, 8.5f, slate600, boldTypeface)

      y += 18f
      canvas.drawLine(contentLeft, y, contentRight, y, headerLinePaint)
      y += 2f
    }

    report.sections.forEach { section ->
      if (ensureSpace(74f)) {
        // started new page cleanly
      }
      drawTableHeader(section, continued = false)

      val rowHeight = 19f
      section.rows.forEach { row ->
        if (y + rowHeight > pageHeight - marginBottom) {
          startNewPage()
          drawTableHeader(section, continued = true)
        }
        val baseline = y + 13f
        val diffColor = if (row.difference < -0.005) redNegative else greenPositive

        drawRightAlignedBaselineText(
          canvas,
          truncateText(row.vessel, 22),
          colVesselR,
          baseline,
          8.2f,
          slate900,
          regularTypeface,
        )
        drawCenteredText(
          canvas,
          truncateText(row.billOfLading, 14),
          colBillCenter,
          baseline,
          8.2f,
          slate600,
          regularTypeface,
        )
        drawRightAlignedBaselineText(
          canvas,
          NumberFormatters.formatPlain(row.quantity, 2),
          colQtyR,
          baseline,
          8.2f,
          slate900,
          regularTypeface,
        )
        drawRightAlignedBaselineText(
          canvas,
          NumberFormatters.formatPlain(row.valueUsd, 2),
          colUsdR,
          baseline,
          8.2f,
          slate900,
          regularTypeface,
        )
        drawCenteredText(
          canvas,
          NumberFormatters.formatPlain(row.rate, 2),
          colRateCenter,
          baseline,
          8.2f,
          slate600,
          regularTypeface,
        )
        drawLeftAlignedBaselineText(
          canvas,
          NumberFormatters.formatAccounting(row.difference, 2),
          colDiffL,
          baseline,
          8.2f,
          diffColor,
          regularTypeface,
        )

        y += rowHeight
        canvas.drawLine(contentLeft, y, contentRight, y, dividerPaint)
      }

      // Total row
      if (y + 24f > pageHeight - marginBottom) {
        startNewPage()
        drawTableHeader(section, continued = true)
      }
      canvas.drawRect(contentLeft, y, contentRight, y + 21f, totalFillPaint)
      val tBase = y + 14.5f
      val totDiffColor = if (section.totalDifference < -0.005) redNegative else greenPositive
      drawRightAlignedBaselineText(canvas, "الإجمالي", colVesselR, tBase, 8.8f, slate900, boldTypeface)
      drawRightAlignedBaselineText(
        canvas,
        NumberFormatters.formatPlain(section.totalQuantity, 2),
        colQtyR,
        tBase,
        8.8f,
        slate900,
        boldTypeface,
      )
      drawRightAlignedBaselineText(
        canvas,
        NumberFormatters.formatPlain(section.totalValueUsd, 2),
        colUsdR,
        tBase,
        8.8f,
        slate900,
        boldTypeface,
      )
      drawLeftAlignedBaselineText(
        canvas,
        NumberFormatters.formatAccounting(section.totalDifference, 2),
        colDiffL,
        tBase,
        8.8f,
        totDiffColor,
        boldTypeface,
      )
      y += 22f
      canvas.drawLine(contentLeft, y, contentRight, y, headerLinePaint)
      y += 16f
    }

    drawPageFooter(canvas, pageNumber, report.title, regularTypeface)
    doc.finishPage(currentPage)
    doc.writeTo(outputStream)
    doc.close()
  }

  private fun drawPageFooter(canvas: Canvas, pageNum: Int, title: String, typeface: Typeface) {
    val paint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.typeface = typeface
        textSize = 8f
        color = slate400
      }
    paint.textAlign = Paint.Align.LEFT
    canvas.drawText("صفحة $pageNum", contentLeft, pageHeight - 14f, paint)
    paint.textAlign = Paint.Align.RIGHT
    canvas.drawText(title, contentRight, pageHeight - 14f, paint)
  }

  private fun drawRtlText(
    canvas: Canvas,
    text: String,
    rightX: Float,
    topY: Float,
    maxWidth: Float,
    textSize: Float,
    color: Int,
    typeface: Typeface,
    alignment: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL,
  ): Float {
    val tp =
      TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        this.textSize = textSize
        this.color = color
        this.typeface = typeface
      }
    val layout =
      StaticLayout.Builder.obtain(text, 0, text.length, tp, maxWidth.toInt().coerceAtLeast(10))
        .setAlignment(alignment)
        .setTextDirection(TextDirectionHeuristics.RTL)
        .setLineSpacing(0f, 1.1f)
        .setIncludePad(false)
        .build()
    canvas.save()
    canvas.translate(rightX - maxWidth, topY)
    layout.draw(canvas)
    canvas.restore()
    return topY + layout.height
  }

  private fun drawCenteredText(
    canvas: Canvas,
    text: String,
    centerX: Float,
    baselineY: Float,
    textSize: Float,
    color: Int,
    typeface: Typeface,
  ) {
    val paint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.textSize = textSize
        this.color = color
        this.typeface = typeface
        this.textAlign = Paint.Align.CENTER
      }
    canvas.drawText(text, centerX, baselineY, paint)
  }

  private fun drawRightAlignedBaselineText(
    canvas: Canvas,
    text: String,
    rightX: Float,
    baselineY: Float,
    textSize: Float,
    color: Int,
    typeface: Typeface,
  ) {
    val paint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.textSize = textSize
        this.color = color
        this.typeface = typeface
        this.textAlign = Paint.Align.RIGHT
      }
    canvas.drawText(text, rightX, baselineY, paint)
  }

  private fun drawLeftAlignedBaselineText(
    canvas: Canvas,
    text: String,
    leftX: Float,
    baselineY: Float,
    textSize: Float,
    color: Int,
    typeface: Typeface,
  ) {
    val paint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.textSize = textSize
        this.color = color
        this.typeface = typeface
        this.textAlign = Paint.Align.LEFT
      }
    canvas.drawText(text, leftX, baselineY, paint)
  }

  private fun truncateText(text: String, maxChars: Int): String =
    if (text.length <= maxChars) text else text.take(maxChars - 1) + "…"
}
