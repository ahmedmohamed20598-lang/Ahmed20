package com.example.ui

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ExcelReportParser
import com.example.data.FileImportResult
import com.example.data.PdfReportParser
import com.example.data.ReportDraftStore
import com.example.data.SampleReportData
import com.example.export.ExcelReportExporter
import com.example.export.PdfReportExporter
import com.example.model.ReportRow
import com.example.model.ReportSectionType
import com.example.model.SettlementReport
import java.io.File
import java.util.UUID
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class MainTab(val titleAr: String) {
  OVERVIEW("الملخص"),
  TABLES("الجداول"),
  IMPORT("استيراد وتصدير"),
}

data class EditingRowTarget(
  val sectionType: ReportSectionType,
  val row: ReportRow?, // null means adding new row
)

data class ReportUiState(
  val report: SettlementReport = SampleReportData.november2026Report(),
  val selectedTab: MainTab = MainTab.OVERVIEW,
  val selectedSectionFilter: ReportSectionType? = null,
  val searchQuery: String = "",
  val isBusy: Boolean = false,
  val busyMessage: String? = null,
  val pdfVisualFallback: FileImportResult.PdfVisualFallback? = null,
  val editingRowTarget: EditingRowTarget? = null,
  val showHeaderEditor: Boolean = false,
  val batchRateSection: ReportSectionType? = null,
  val isDragHovering: Boolean = false,
)

sealed interface UiEffect {
  data class ShowSnackbar(val message: String, val isError: Boolean = false) : UiEffect
  data class ShareFile(val file: File, val mimeType: String, val chooserTitle: String) : UiEffect
}

class ReportViewModel(application: Application) : AndroidViewModel(application) {
  private val appContext = application.applicationContext
  private val draftStore = ReportDraftStore(appContext)
  private val excelParser = ExcelReportParser(appContext)
  private val pdfParser = PdfReportParser(appContext)
  private val pdfExporter = PdfReportExporter(appContext)
  private val excelExporter = ExcelReportExporter(appContext)

  private val _uiState = MutableStateFlow(ReportUiState())
  val uiState: StateFlow<ReportUiState> = _uiState.asStateFlow()

  private val _effects = MutableSharedFlow<UiEffect>()
  val effects: SharedFlow<UiEffect> = _effects.asSharedFlow()

  init {
    viewModelScope.launch {
      val loaded = draftStore.loadOrDefault()
      _uiState.update { it.copy(report = loaded) }
    }
  }

  fun selectTab(tab: MainTab) {
    _uiState.update { it.copy(selectedTab = tab) }
  }

  fun jumpToSection(sectionType: ReportSectionType?) {
    _uiState.update {
      it.copy(
        selectedTab = MainTab.TABLES,
        selectedSectionFilter = sectionType,
      )
    }
  }

  fun setSectionFilter(sectionType: ReportSectionType?) {
    _uiState.update { it.copy(selectedSectionFilter = sectionType) }
  }

  fun setSearchQuery(query: String) {
    _uiState.update { it.copy(searchQuery = query) }
  }

  fun setDragHovering(hovering: Boolean) {
    _uiState.update { it.copy(isDragHovering = hovering) }
  }

  fun openRowEditor(sectionType: ReportSectionType, row: ReportRow?) {
    _uiState.update { it.copy(editingRowTarget = EditingRowTarget(sectionType, row)) }
  }

  fun closeRowEditor() {
    _uiState.update { it.copy(editingRowTarget = null) }
  }

  fun openHeaderEditor() {
    _uiState.update { it.copy(showHeaderEditor = true) }
  }

  fun closeHeaderEditor() {
    _uiState.update { it.copy(showHeaderEditor = false) }
  }

  fun openBatchRateEditor(sectionType: ReportSectionType) {
    _uiState.update { it.copy(batchRateSection = sectionType) }
  }

  fun closeBatchRateEditor() {
    _uiState.update { it.copy(batchRateSection = null) }
  }

  fun dismissPdfVisualFallback() {
    _uiState.update { it.copy(pdfVisualFallback = null) }
  }

  fun updateHeader(title: String, subtitle: String, heroTitle: String) {
    val updated =
      _uiState.value.report.copy(
        title = title.trim().ifBlank { "تقرير فروق ريت السداد" },
        subtitle = subtitle.trim(),
        heroTitle = heroTitle.trim().ifBlank { "صافي فرق ريت السداد المحلي" },
      )
    commitReport(updated, "تم تحديث بيانات التقرير")
    closeHeaderEditor()
  }

  fun upsertRow(
    originalSection: ReportSectionType,
    targetSection: ReportSectionType,
    row: ReportRow,
  ) {
    val current = _uiState.value.report
    val newSections =
      current.sections.map { sec ->
        val filtered = sec.rows.filterNot { it.id == row.id }
        when {
          sec.type == targetSection && originalSection == targetSection -> {
            val idx = sec.rows.indexOfFirst { it.id == row.id }
            if (idx >= 0) {
              val mutable = sec.rows.toMutableList()
              mutable[idx] = row
              sec.copy(rows = mutable)
            } else {
              sec.copy(rows = sec.rows + row)
            }
          }
          sec.type == targetSection -> sec.copy(rows = filtered + row)
          sec.type == originalSection -> sec.copy(rows = filtered)
          else -> sec
        }
      }
    commitReport(current.copy(sections = newSections), "تم حفظ البند وإعادة حساب الإجماليات")
    closeRowEditor()
  }

  fun deleteRow(sectionType: ReportSectionType, rowId: String) {
    val current = _uiState.value.report
    val newSections =
      current.sections.map { sec ->
        if (sec.type == sectionType) sec.copy(rows = sec.rows.filterNot { it.id == rowId })
        else sec
      }
    commitReport(current.copy(sections = newSections), "تم حذف البند وإعادة حساب الصافي")
    closeRowEditor()
  }

  fun duplicateRow(sectionType: ReportSectionType, row: ReportRow) {
    val current = _uiState.value.report
    val copyRow = row.copy(id = UUID.randomUUID().toString())
    val newSections =
      current.sections.map { sec ->
        if (sec.type == sectionType) {
          val idx = sec.rows.indexOfFirst { it.id == row.id }
          val mutable = sec.rows.toMutableList()
          if (idx >= 0) mutable.add(idx + 1, copyRow) else mutable.add(copyRow)
          sec.copy(rows = mutable)
        } else {
          sec
        }
      }
    commitReport(current.copy(sections = newSections), "تم نسخ البند بنجاح")
    closeRowEditor()
  }

  fun updateSectionRate(sectionType: ReportSectionType, newRate: Double) {
    val current = _uiState.value.report
    val newSections =
      current.sections.map { sec ->
        if (sec.type == sectionType) {
          sec.copy(rows = sec.rows.map { it.copy(rate = newRate) })
        } else {
          sec
        }
      }
    commitReport(current.copy(sections = newSections), "تم تحديث الريت لجميع بنود القسم")
    closeBatchRateEditor()
  }

  fun loadSampleNovember2026(customName: String? = null) {
    val sample =
      SampleReportData.november2026Report().let {
        if (customName != null) it.copy(sourceFileName = customName) else it
      }
    _uiState.update { it.copy(pdfVisualFallback = null, selectedTab = MainTab.OVERVIEW) }
    commitReport(sample, "تم تحميل نموذج تقرير نوفمبر 2026")
  }

  fun createBlankReport(customName: String? = null) {
    val blank =
      SettlementReport.empty(
        title = customName?.substringBeforeLast('.')?.ifBlank { null } ?: "تقرير فروق ريت السداد",
      ).copy(sourceFileName = customName)
    _uiState.update {
      it.copy(
        pdfVisualFallback = null,
        selectedTab = MainTab.TABLES,
        selectedSectionFilter = null,
      )
    }
    commitReport(blank, "تم إنشاء تقرير جديد جاهز لإضافة البنود")
  }

  fun importFileUri(uri: Uri, hintName: String? = null) {
    viewModelScope.launch {
      val resolvedName = resolveFileName(uri) ?: hintName ?: "uploaded_file"
      val mime = appContext.contentResolver.getType(uri).orEmpty().lowercase()
      val lowerName = resolvedName.lowercase()

      _uiState.update {
        it.copy(
          isBusy = true,
          busyMessage = "جارٍ تحليل الملف: $resolvedName",
          pdfVisualFallback = null,
        )
      }

      val isPdf = lowerName.endsWith(".pdf") || mime.contains("pdf")
      val isExcelOrCsv =
        lowerName.endsWith(".xlsx") ||
          lowerName.endsWith(".xls") ||
          lowerName.endsWith(".csv") ||
          lowerName.endsWith(".tsv") ||
          mime.contains("spreadsheet") ||
          mime.contains("excel") ||
          mime.contains("csv")

      val result =
        when {
          isPdf -> pdfParser.parse(uri, resolvedName)
          isExcelOrCsv -> excelParser.parse(uri, resolvedName)
          else -> {
            // Try magic bytes inspection: %PDF vs PK (zip/xlsx)
            val header =
              appContext.contentResolver.openInputStream(uri)?.use { stream ->
                ByteArray(4).also { buf -> stream.read(buf) }
              }
            if (header != null &&
              header[0] == '%'.code.toByte() &&
              header[1] == 'P'.code.toByte() &&
              header[2] == 'D'.code.toByte()
            ) {
              pdfParser.parse(uri, resolvedName)
            } else {
              excelParser.parse(uri, resolvedName)
            }
          }
        }

      _uiState.update { it.copy(isBusy = false, busyMessage = null) }

      when (result) {
        is FileImportResult.Success -> {
          _uiState.update {
            it.copy(
              report = result.report,
              selectedTab = MainTab.OVERVIEW,
              selectedSectionFilter = null,
            )
          }
          draftStore.save(result.report)
          _effects.emit(UiEffect.ShowSnackbar(result.infoMessage))
        }
        is FileImportResult.PdfVisualFallback -> {
          _uiState.update {
            it.copy(
              pdfVisualFallback = result,
              selectedTab = MainTab.IMPORT,
            )
          }
          _effects.emit(
            UiEffect.ShowSnackbar("تم تحميل معاينة الـ PDF (${result.pageCount} صفحات)")
          )
        }
        is FileImportResult.Error -> {
          _effects.emit(UiEffect.ShowSnackbar(result.message, isError = true))
        }
      }
    }
  }

  fun exportPdfToUri(uri: Uri) {
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true, busyMessage = "جارٍ إنشاء ملف PDF باللغة العربية...") }
      val result = pdfExporter.exportToUri(_uiState.value.report, uri)
      _uiState.update { it.copy(isBusy = false, busyMessage = null) }
      if (result.isSuccess) {
        _effects.emit(UiEffect.ShowSnackbar("تم حفظ تقرير PDF بنجاح (RTL عربي)"))
      } else {
        _effects.emit(
          UiEffect.ShowSnackbar(
            "فشل تصدير PDF: ${result.exceptionOrNull()?.localizedMessage ?: ""}",
            isError = true,
          )
        )
      }
    }
  }

  fun sharePdf() {
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true, busyMessage = "جارٍ تجهيز ملف PDF للمشاركة...") }
      val result = pdfExporter.exportToCacheFile(_uiState.value.report)
      _uiState.update { it.copy(isBusy = false, busyMessage = null) }
      result.onSuccess { file ->
        _effects.emit(UiEffect.ShareFile(file, "application/pdf", "مشاركة تقرير PDF"))
      }.onFailure { e ->
        _effects.emit(UiEffect.ShowSnackbar("تعذر إنشاء PDF: ${e.localizedMessage}", isError = true))
      }
    }
  }

  fun exportExcelToUri(uri: Uri) {
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true, busyMessage = "جارٍ إنشاء شيت Excel باللغة العربية...") }
      val result = excelExporter.exportToUri(_uiState.value.report, uri)
      _uiState.update { it.copy(isBusy = false, busyMessage = null) }
      if (result.isSuccess) {
        _effects.emit(UiEffect.ShowSnackbar("تم حفظ ملف Excel (.xlsx) باتجاه من اليمين لليسار بنجاح"))
      } else {
        _effects.emit(
          UiEffect.ShowSnackbar(
            "فشل تصدير Excel: ${result.exceptionOrNull()?.localizedMessage ?: ""}",
            isError = true,
          )
        )
      }
    }
  }

  fun shareExcel() {
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true, busyMessage = "جارٍ تجهيز ملف Excel للمشاركة...") }
      val result = excelExporter.exportToCacheFile(_uiState.value.report)
      _uiState.update { it.copy(isBusy = false, busyMessage = null) }
      result.onSuccess { file ->
        _effects.emit(
          UiEffect.ShareFile(
            file,
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "مشاركة شيت Excel",
          )
        )
      }.onFailure { e ->
        _effects.emit(UiEffect.ShowSnackbar("تعذر إنشاء Excel: ${e.localizedMessage}", isError = true))
      }
    }
  }

  fun suggestedExportFileName(extension: String): String {
    val clean =
      _uiState.value.report.title
        .replace(Regex("[\\\\/:*?\"<>|]"), "_")
        .trim()
        .ifBlank { "تقرير_فروق_السداد" }
    return "$clean.$extension"
  }

  private fun commitReport(report: SettlementReport, toast: String) {
    _uiState.update { it.copy(report = report) }
    viewModelScope.launch {
      draftStore.save(report)
      _effects.emit(UiEffect.ShowSnackbar(toast))
    }
  }

  private fun resolveFileName(uri: Uri): String? {
    runCatching {
      appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { cursor ->
          if (cursor.moveToFirst()) {
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) return cursor.getString(idx)
          }
        }
    }
    return uri.lastPathSegment?.substringAfterLast('/')
  }
}
