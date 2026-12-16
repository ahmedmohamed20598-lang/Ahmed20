package com.example.data

import android.content.Context
import com.example.model.ReportRow
import com.example.model.ReportSection
import com.example.model.ReportSectionType
import com.example.model.SettlementReport
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class ReportDraftStore(private val context: Context) {
  private val draftFile: File
    get() = File(context.filesDir, "active_settlement_report.json")

  suspend fun loadOrDefault(): SettlementReport =
    withContext(Dispatchers.IO) {
      if (draftFile.exists()) {
        runCatching { fromJson(draftFile.readText(Charsets.UTF_8)) }.getOrNull()
          ?: SampleReportData.november2026Report()
      } else {
        SampleReportData.november2026Report()
      }
    }

  suspend fun save(report: SettlementReport) =
    withContext(Dispatchers.IO) {
      runCatching {
        draftFile.writeText(toJson(report), Charsets.UTF_8)
      }
    }

  companion object {
    fun toJson(report: SettlementReport): String {
      val root = JSONObject()
      root.put("title", report.title)
      root.put("subtitle", report.subtitle)
      root.put("heroTitle", report.heroTitle)
      root.put("sourceFileName", report.sourceFileName ?: JSONObject.NULL)
      val sectionsArr = JSONArray()
      report.sections.forEach { section ->
        val secObj = JSONObject()
        secObj.put("type", section.type.id)
        val rowsArr = JSONArray()
        section.rows.forEach { row ->
          val rObj = JSONObject()
          rObj.put("id", row.id)
          rObj.put("vessel", row.vessel)
          rObj.put("billOfLading", row.billOfLading)
          rObj.put("quantity", row.quantity)
          rObj.put("valueUsd", row.valueUsd)
          rObj.put("rate", row.rate)
          rObj.put("difference", row.difference)
          rowsArr.put(rObj)
        }
        secObj.put("rows", rowsArr)
        sectionsArr.put(secObj)
      }
      root.put("sections", sectionsArr)
      return root.toString()
    }

    fun fromJson(json: String): SettlementReport {
      val root = JSONObject(json)
      val title = root.optString("title", "فروق ريت السداد")
      val subtitle = root.optString("subtitle", "")
      val heroTitle = root.optString("heroTitle", "صافي فرق ريت السداد المحلي")
      val sourceFileName =
        if (root.isNull("sourceFileName")) null else root.optString("sourceFileName")
      val sectionsArr = root.optJSONArray("sections") ?: JSONArray()
      val parsedMap = mutableMapOf<ReportSectionType, List<ReportRow>>()
      for (i in 0 until sectionsArr.length()) {
        val secObj = sectionsArr.getJSONObject(i)
        val type = ReportSectionType.fromId(secObj.optString("type")) ?: continue
        val rowsArr = secObj.optJSONArray("rows") ?: JSONArray()
        val rows = mutableListOf<ReportRow>()
        for (j in 0 until rowsArr.length()) {
          val rObj = rowsArr.getJSONObject(j)
          rows.add(
            ReportRow(
              id = rObj.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
              vessel = rObj.optString("vessel"),
              billOfLading = rObj.optString("billOfLading"),
              quantity = rObj.optDouble("quantity", 0.0),
              valueUsd = rObj.optDouble("valueUsd", 0.0),
              rate = rObj.optDouble("rate", 0.0),
              difference = rObj.optDouble("difference", 0.0),
            )
          )
        }
        parsedMap[type] = rows
      }
      val sections =
        ReportSectionType.entries.map { type ->
          ReportSection(type, parsedMap[type] ?: emptyList())
        }
      return SettlementReport(
        title = title,
        subtitle = subtitle,
        heroTitle = heroTitle,
        sections = sections,
        sourceFileName = sourceFileName,
      )
    }
  }
}
