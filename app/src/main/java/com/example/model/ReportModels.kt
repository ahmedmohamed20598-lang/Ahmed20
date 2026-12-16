package com.example.model

import java.util.UUID
import kotlin.math.abs

enum class ReportGroup(val titleAr: String, val shortAr: String) {
  CLOSING("تعلية المستندات (إقفال الشهر)", "التعلية"),
  SETTLED("فرق السداد عن المسدد", "فرق السداد"),
  UNSETTLED("إعادة تقييم غير المسدد", "إعادة تقييم غير المسدد"),
}

enum class ReportSectionType(
  val id: String,
  val titleAr: String,
  val waterfallLabelAr: String,
  val group: ReportGroup,
  val isPurchases: Boolean,
) {
  PURCHASES_CLOSING(
    id = "purchases_closing",
    titleAr = "مشتريات – إقفال الشهر",
    waterfallLabelAr = "تعلية مشتريات",
    group = ReportGroup.CLOSING,
    isPurchases = true,
  ),
  SALES_CLOSING(
    id = "sales_closing",
    titleAr = "مبيعات – إقفال الشهر",
    waterfallLabelAr = "تعلية مبيعات",
    group = ReportGroup.CLOSING,
    isPurchases = false,
  ),
  PURCHASES_SETTLED(
    id = "purchases_settled",
    titleAr = "مشتريات – مسددة",
    waterfallLabelAr = "فرق سداد مشتريات",
    group = ReportGroup.SETTLED,
    isPurchases = true,
  ),
  SALES_SETTLED(
    id = "sales_settled",
    titleAr = "مبيعات – مسددة",
    waterfallLabelAr = "فرق سداد مبيعات",
    group = ReportGroup.SETTLED,
    isPurchases = false,
  ),
  PURCHASES_UNSETTLED(
    id = "purchases_unsettled",
    titleAr = "مشتريات – غير مسددة",
    waterfallLabelAr = "تقييم مشتريات غير مسددة",
    group = ReportGroup.UNSETTLED,
    isPurchases = true,
  ),
  SALES_UNSETTLED(
    id = "sales_unsettled",
    titleAr = "مبيعات – غير مسددة",
    waterfallLabelAr = "تقييم مبيعات غير مسددة",
    group = ReportGroup.UNSETTLED,
    isPurchases = false,
  );

  companion object {
    fun fromId(id: String): ReportSectionType? = entries.firstOrNull { it.id == id }
  }
}

data class ReportRow(
  val id: String = UUID.randomUUID().toString(),
  val vessel: String,
  val billOfLading: String,
  val quantity: Double,
  val valueUsd: Double,
  val rate: Double,
  val difference: Double,
)

data class ReportSection(
  val type: ReportSectionType,
  val rows: List<ReportRow>,
) {
  val totalQuantity: Double
    get() = rows.sumOf { it.quantity }

  val totalValueUsd: Double
    get() = rows.sumOf { it.valueUsd }

  val totalDifference: Double
    get() = rows.sumOf { it.difference }

  val averageRate: Double
    get() = if (rows.isEmpty()) 0.0 else rows.map { it.rate }.average()
}

data class WaterfallItem(
  val labelAr: String,
  val amount: Double,
  val isTotal: Boolean = false,
)

data class GroupSummary(
  val group: ReportGroup,
  val total: Double,
  val purchasesTotal: Double,
  val salesTotal: Double,
)

data class SettlementReport(
  val title: String,
  val subtitle: String,
  val heroTitle: String = "صافي فرق ريت السداد المحلي",
  val sections: List<ReportSection>,
  val sourceFileName: String? = null,
) {
  fun section(type: ReportSectionType): ReportSection =
    sections.firstOrNull { it.type == type } ?: ReportSection(type, emptyList())

  val closingPurchasesTotal: Double
    get() = section(ReportSectionType.PURCHASES_CLOSING).totalDifference

  val closingSalesTotal: Double
    get() = section(ReportSectionType.SALES_CLOSING).totalDifference

  val closingTotal: Double
    get() = closingPurchasesTotal + closingSalesTotal

  val settledPurchasesTotal: Double
    get() = section(ReportSectionType.PURCHASES_SETTLED).totalDifference

  val settledSalesTotal: Double
    get() = section(ReportSectionType.SALES_SETTLED).totalDifference

  val settledTotal: Double
    get() = settledPurchasesTotal + settledSalesTotal

  val unsettledPurchasesTotal: Double
    get() = section(ReportSectionType.PURCHASES_UNSETTLED).totalDifference

  val unsettledSalesTotal: Double
    get() = section(ReportSectionType.SALES_UNSETTLED).totalDifference

  val unsettledTotal: Double
    get() = unsettledPurchasesTotal + unsettledSalesTotal

  val netDifference: Double
    get() = closingTotal + settledTotal + unsettledTotal

  val groupSummaries: List<GroupSummary>
    get() =
      listOf(
        GroupSummary(
          group = ReportGroup.CLOSING,
          total = closingTotal,
          purchasesTotal = closingPurchasesTotal,
          salesTotal = closingSalesTotal,
        ),
        GroupSummary(
          group = ReportGroup.SETTLED,
          total = settledTotal,
          purchasesTotal = settledPurchasesTotal,
          salesTotal = settledSalesTotal,
        ),
        GroupSummary(
          group = ReportGroup.UNSETTLED,
          total = unsettledTotal,
          purchasesTotal = unsettledPurchasesTotal,
          salesTotal = unsettledSalesTotal,
        ),
      )

  val waterfallItems: List<WaterfallItem>
    get() =
      ReportSectionType.entries.map { type ->
        WaterfallItem(
          labelAr = type.waterfallLabelAr,
          amount = section(type).totalDifference,
          isTotal = false,
        )
      } + WaterfallItem(labelAr = "الصافي", amount = netDifference, isTotal = true)

  val heroBreakdownNote: String
    get() =
      "مجموع التعلية (${formatMillionsWord(closingTotal)}) وفرق السداد (${formatMillionsWord(settledTotal)}) وإعادة تقييم غير المسدد (${formatMillionsWord(unsettledTotal)})."

  val totalRowsCount: Int
    get() = sections.sumOf { it.rows.size }

  companion object {
    fun empty(title: String = "تقرير فروق ريت السداد"): SettlementReport =
      SettlementReport(
        title = title,
        subtitle = "المشتريات والمبيعات: تعلية عند إقفال الشهر، فروق السداد، وإعادة تقييم غير المسدد (بالجنيه المصري)",
        sections = ReportSectionType.entries.map { ReportSection(it, emptyList()) },
      )

    fun formatMillionsWord(value: Double): String {
      val m = abs(value) / 1_000_000.0
      val sign = if (value < -0.005) "-" else if (value > 0.005) "+" else ""
      return String.format(java.util.Locale.US, "%.2f مليون%s", m, sign)
    }
  }
}
