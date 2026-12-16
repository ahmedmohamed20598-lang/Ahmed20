package com.example.data

import com.example.model.ReportSectionType
import com.example.model.SettlementReport

sealed interface FileImportResult {
  data class Success(
    val report: SettlementReport,
    val infoMessage: String,
  ) : FileImportResult

  data class PdfVisualFallback(
    val fileName: String,
    val pageCount: Int,
    val previewImagePaths: List<String>,
    val reason: String,
  ) : FileImportResult

  data class Error(val message: String) : FileImportResult
}

internal object SectionKeywordMatcher {
  fun matchSection(text: String): ReportSectionType? {
    val t = text.trim()
      .replace("–", "-")
      .replace("—", "-")
      .replace("أ", "ا")
      .replace("إ", "ا")
      .replace("آ", "ا")
      .replace("ة", "ه")
      .lowercase()

    if (t.isBlank()) return null

    // Direct ID match
    ReportSectionType.fromId(t)?.let { return it }

    val hasPurchases = t.contains("مشتريات") || t.contains("purchase")
    val hasSales = t.contains("مبيعات") || t.contains("sales") || t.contains("sale")
    val hasClosing = t.contains("اقفال") || t.contains("تعلي") || t.contains("closing") || t.contains("accrual")
    val hasUnsettled = t.contains("غير مسدد") || t.contains("غيرمسدد") || t.contains("تقييم") || t.contains("unsettled") || t.contains("open")
    val hasSettled = !hasUnsettled && (t.contains("مسدد") || t.contains("سداد") || t.contains("settled") || t.contains("paid"))

    return when {
      hasPurchases && hasClosing -> ReportSectionType.PURCHASES_CLOSING
      hasSales && hasClosing -> ReportSectionType.SALES_CLOSING
      hasPurchases && hasUnsettled -> ReportSectionType.PURCHASES_UNSETTLED
      hasSales && hasUnsettled -> ReportSectionType.SALES_UNSETTLED
      hasPurchases && hasSettled -> ReportSectionType.PURCHASES_SETTLED
      hasSales && hasSettled -> ReportSectionType.SALES_SETTLED
      else -> null
    }
  }
}
