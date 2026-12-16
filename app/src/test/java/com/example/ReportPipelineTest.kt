package com.example

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.data.ExcelReportParser
import com.example.data.FileImportResult
import com.example.data.ReportDraftStore
import com.example.data.SampleReportData
import com.example.export.ExcelReportExporter
import com.example.model.NumberFormatters
import com.example.model.ReportSectionType
import java.io.File
import java.util.zip.ZipFile
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReportPipelineTest {

  @Test
  fun `sample november 2026 report matches expected section totals`() {
    val report = SampleReportData.november2026Report()
    assertEquals(
      -19986589.10,
      report.section(ReportSectionType.PURCHASES_CLOSING).totalDifference,
      0.02,
    )
    assertEquals(
      8867774.16,
      report.section(ReportSectionType.SALES_CLOSING).totalDifference,
      0.02,
    )
    assertEquals(
      -5788273.21,
      report.section(ReportSectionType.PURCHASES_SETTLED).totalDifference,
      0.02,
    )
    assertEquals(
      7533116.53,
      report.section(ReportSectionType.SALES_SETTLED).totalDifference,
      0.02,
    )
    assertEquals(
      899437.01,
      report.section(ReportSectionType.PURCHASES_UNSETTLED).totalDifference,
      0.02,
    )
    assertEquals(
      -1615340.47,
      report.section(ReportSectionType.SALES_UNSETTLED).totalDifference,
      0.02,
    )
    assertEquals(-10089875.08, report.netDifference, 0.05)
    assertEquals("(10,089,875.06)", NumberFormatters.formatAccounting(-10089875.06, 2))
  }

  @Test
  fun `json draft serialization preserves all sections and rows`() {
    val original = SampleReportData.november2026Report()
    val json = ReportDraftStore.toJson(original)
    val restored = ReportDraftStore.fromJson(json)
    assertEquals(original.title, restored.title)
    assertEquals(original.totalRowsCount, restored.totalRowsCount)
    assertEquals(original.netDifference, restored.netDifference, 0.001)
  }

  @Test
  fun `excel export generates RTL xlsx and re-imports cleanly`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val report = SampleReportData.november2026Report()
    val exporter = ExcelReportExporter(context)
    val parser = ExcelReportParser(context)

    val fileResult = exporter.exportToCacheFile(report)
    assertTrue(fileResult.isSuccess)
    val file: File = fileResult.getOrThrow()
    assertTrue(file.exists() && file.length() > 1000)

    // Verify rightToLeft="1" is present in sheet XMLs
    ZipFile(file).use { zip ->
      val sheet1 = zip.getInputStream(zip.getEntry("xl/worksheets/sheet1.xml")).bufferedReader().readText()
      val sheet2 = zip.getInputStream(zip.getEntry("xl/worksheets/sheet2.xml")).bufferedReader().readText()
      assertTrue(sheet1.contains("""rightToLeft="1""""))
      assertTrue(sheet2.contains("""rightToLeft="1""""))
    }

    // Re-import exported file via ExcelReportParser
    val imported = parser.parse(Uri.fromFile(file), file.name)
    assertTrue("Expected Success, got $imported", imported is FileImportResult.Success)
    val parsedReport = (imported as FileImportResult.Success).report
    assertEquals(report.totalRowsCount, parsedReport.totalRowsCount)
    assertEquals(report.netDifference, parsedReport.netDifference, 0.05)
  }

  @Test
  fun `accounting formatter handles positive negative zero and Arabic digits`() {
    assertEquals("1,744,843.34", NumberFormatters.formatAccounting(1744843.34, 2))
    assertEquals("(715,903.46)", NumberFormatters.formatAccounting(-715903.46, 2))
    assertEquals("0.00", NumberFormatters.formatAccounting(0.0, 2))
    assertEquals(-1234.56, NumberFormatters.parseFlexibleNumber("(١٬٢٣٤٫٥٦)")!!, 0.001)
  }

  @Test
  fun `csv import parses Arabic rows and recalculates totals`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val parser = ExcelReportParser(context)
    val csvFile = File(context.cacheDir, "test_report.csv")
    csvFile.writeText(
      "\uFEFFالقسم,المركب,البوليصة,الكمية,القيمة $,الريت,الفرق\n" +
        "مشتريات – إقفال الشهر,GOLDEN KIKU,25:34,1000.00,500000.00,56.09,\"(810,000.00)\"\n" +
        "مبيعات – إقفال الشهر,AMIS STAR,44,500.00,250000.00,56.09,405000.00\n",
      Charsets.UTF_8,
    )
    val imported = parser.parse(Uri.fromFile(csvFile), "test_report.csv")
    assertTrue("Expected Success, got $imported", imported is FileImportResult.Success)
    val r = (imported as FileImportResult.Success).report
    assertEquals(2, r.totalRowsCount)
    assertEquals(-405000.0, r.netDifference, 0.01)
  }
}
