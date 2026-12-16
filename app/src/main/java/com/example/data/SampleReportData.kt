package com.example.data

import com.example.model.ReportRow
import com.example.model.ReportSection
import com.example.model.ReportSectionType
import com.example.model.SettlementReport

object SampleReportData {
  fun november2026Report(): SettlementReport {
    val purchasesClosing =
      listOf(
        row("GOLDEN KIKU", "25:34", 4626.74, 2070836.29, 56.09, -3354754.79),
        row("CORE IMPERIAL", "14,15", 5029.58, 2457503.08, 56.09, -3981155.00),
        row("CORE IMPERIAL", "26", 785.29, 383700.55, 56.09, -621594.89),
        row("NORD AGANO - ARG", "22:24", 1977.32, 907708.52, 56.09, -1470487.80),
        row("NORD AGANO - URY", "22:24", 368.34, 169090.16, 56.09, -273926.06),
        row("NORD AGANO - URY", "25,26", 1096.48, 503350.11, 56.09, -815427.18),
        row("KOUROS GLORY", "18:20", 2903.74, 1382760.99, 56.09, -2240072.80),
        row("KOUROS GLORY", "21:22", 1920.10, 914351.62, 56.09, -1481249.62),
        row("POSEIDON", "22 & 21", 610.22, 305738.53, 56.09, -495296.41),
        row("SeaHeaven", "21:24", 3183.92, 1570850.61, 56.09, -2544777.99),
        row("CL HUAIHUA", "22", 1741.70, 834448.47, 56.09, -1351806.52),
        row("NAVIOS CELESTIAL", "21 & 20", 1494.94, 837061.75, 56.09, -1356040.04),
      )

    val salesClosing =
      listOf(
        row("AQUAGEMINI", "15,16,18,19", 1850.48, 845243.75, 56.09, 1369294.87),
        row("AQUAGEMINI", "15,16,18,19", 73.80, 33709.63, 56.09, 54609.59),
        row("ARUNA CENGIZ", "25...3", 206.46, 93526.38, 56.09, 151512.74),
        row("Tramp Lady", "15:17 ,1", 1832.66, 857684.88, 56.09, 1389449.51),
        row("AMIS YOUTH", "9", 969.58, 480775.94, 56.09, 778857.02),
        row("SeaHeaven", "29", 42.20, 20946.81, 56.09, 33933.84),
        row("AMIS STAR", "44", 247.97, 137846.52, 56.09, 223311.37),
        row("AMIS STAR", "45", 247.97, 137846.52, 56.09, 223311.37),
        row("AMIS YOUTH", "13", 530.66, 263133.07, 56.09, 426275.57),
        row("AMIS YOUTH", "14", 625.38, 310100.93, 56.09, 502363.50),
        row("AMIS YOUTH", "15", 648.90, 321763.55, 56.09, 521256.96),
        row("AMIS YOUTH", "15", 148.88, 73823.64, 56.09, 119594.29),
        row("CL HUAIHUA", "4", 251.74, 120608.63, 56.09, 195385.99),
        row("CL HUAIHUA", "5", 83.94, 40215.65, 56.09, 65149.36),
        row("CL HUAIHUA", "6", 223.60, 107126.76, 56.09, 173545.35),
        row("CL HUAIHUA", "11", 265.48, 127191.47, 56.09, 206050.18),
        row("CL HUAIHUA", "12", 101.74, 48743.63, 56.09, 78964.69),
        row("CL HUAIHUA", "14", 191.22, 91613.50, 56.09, 148413.87),
        row("CL HUAIHUA", "15", 705.78, 338139.20, 56.09, 547785.50),
        row("CL HUAIHUA", "16", 478.96, 229469.74, 56.09, 371740.97),
        row("CL HUAIHUA", "17", 962.60, 461181.66, 56.09, 747114.29),
        row("CL HUAIHUA", "18", 695.56, 333242.80, 56.09, 539853.33),
      )

    val purchasesSettled =
      listOf(
        row("CL FOSHAN", "36:38", 3000.00, 1474200.00, 55.41, -1007256.00),
        row("CL FOSHAN", "12", 980.93, 482029.00, 55.41, -329349.21),
        row("POSEIDON", "14", 1436.94, 719950.05, 54.48, -1155757.41),
        row("POSEIDON", "15", 3000.00, 1503090.00, 55.86, -347739.87),
        row("SeaHeaven", "17", 2575.68, 1270763.24, 53.77, -2948170.72),
      )

    val salesSettled =
      listOf(
        row("KOUROS GLORY", "15", 1296.22, 613371.30, 55.48, 374156.50),
        row("KOUROS GLORY", "16", 837.20, 396163.04, 55.48, 241659.45),
        row("POSEIDON", "2", 472.03, 236501.19, 55.65, 104060.52),
        row("POSEIDON", "3", 472.03, 236501.19, 55.65, 104060.52),
        row("POSEIDON", "2", 91.15, 45668.88, 55.65, 20094.31),
        row("POSEIDON", "3", 91.15, 45668.88, 55.65, 20094.31),
        row("NORD AGANO - ARG", "3", 388.67, 177256.84, 54.00, 370466.80),
        row("NORD AGANO - ARG", "4", 58.66, 26752.48, 54.00, 55912.68),
        row("NORD AGANO - ARG", "6", 381.22, 173859.19, 53.46, 457249.68),
        row("AMIS YOUTH", "11", 592.98, 294035.06, 54.59, 441052.59),
        row("AMIS YOUTH", "1", 395.32, 196023.38, 53.87, 435171.89),
        row("AMIS YOUTH", "2", 502.94, 249387.83, 53.87, 553640.98),
        row("AMIS YOUTH", "3", 502.94, 249387.83, 54.41, 418971.55),
        row("AMIS YOUTH", "4", 502.94, 249387.83, 54.41, 418971.55),
        row("AMIS YOUTH", "5", 396.32, 196519.24, 54.60, 292813.66),
        row("AMIS YOUTH", "6", 396.32, 196519.24, 54.60, 292813.66),
        row("AMIS YOUTH", "7", 453.23, 224738.63, 54.22, 420261.23),
        row("AMIS YOUTH", "8", 453.23, 224738.63, 54.22, 420261.23),
        row("CL HUAIHUA", "1", 43.86, 21013.33, 54.39, 35722.65),
        row("CL HUAIHUA", "2", 56.38, 27011.66, 54.39, 45919.82),
        row("CL HUAIHUA", "8", 246.98, 118328.12, 54.39, 201157.80),
        row("SeaHeaven", "10", 101.50, 50077.06, 53.56, 126694.95),
        row("SeaHeaven", "11", 784.06, 386831.68, 53.73, 912922.77),
        row("SeaHeaven", "12", 660.44, 325841.28, 53.73, 768985.43),
      )

    val purchasesUnsettled =
      listOf(
        row("CL HUAIHUA", "19", 540.76, 259078.12, 55.49, -264259.68),
        row("AMIS STAR", "42", 2199.92, 1216335.77, 54.27, 243267.15),
        row("NAVIOS CELESTIAL", "14", 1949.30, 1085623.65, 54.47, 0.00),
        row("OCEAN AZURE", "22", 2399.32, 1314899.34, 53.77, 920429.54),
      )

    val salesUnsettled =
      listOf(
        row("CL HUAIHUA", "7", 392.38, 187989.26, 55.49, 191749.04),
        row("CL HUAIHUA", "13", 145.60, 69756.96, 55.49, 71152.10),
        row("AMIS STAR", "36", 312.48, 172770.19, 54.77, 51831.06),
        row("AMIS STAR", "37", 362.66, 200514.71, 53.97, -100257.36),
        row("AMIS STAR", "38", 505.66, 279579.41, 53.73, -206888.77),
        row("NAVIOS CELESTIAL", "3", 617.74, 344037.94, 53.37, -378441.73),
        row("NAVIOS CELESTIAL", "9", 395.14, 220065.32, 53.49, -215664.01),
        row("NAVIOS CELESTIAL", "13", 226.56, 126178.06, 53.84, -79492.18),
        row("OCEAN AZURE", "2", 488.58, 267756.50, 53.73, -198139.81),
        row("OCEAN AZURE", "5", 1010.42, 553740.47, 53.60, -481754.21),
        row("OCEAN AZURE", "11 ,9", 635.02, 349915.07, 53.70, -269434.60),
      )

    return SettlementReport(
      title = "فروق ريت السداد – نوفمبر 2026",
      subtitle =
        "المشتريات والمبيعات: تعلية عند إقفال الشهر، فروق السداد، وإعادة تقييم غير المسدد (بالجنيه المصري)",
      heroTitle = "صافي فرق ريت السداد المحلي",
      sections =
        listOf(
          ReportSection(ReportSectionType.PURCHASES_CLOSING, purchasesClosing),
          ReportSection(ReportSectionType.SALES_CLOSING, salesClosing),
          ReportSection(ReportSectionType.PURCHASES_SETTLED, purchasesSettled),
          ReportSection(ReportSectionType.SALES_SETTLED, salesSettled),
          ReportSection(ReportSectionType.PURCHASES_UNSETTLED, purchasesUnsettled),
          ReportSection(ReportSectionType.SALES_UNSETTLED, salesUnsettled),
        ),
      sourceFileName = "نموذج_فروق_ريت_السداد_نوفمبر_2026.pdf",
    )
  }

  private fun row(
    vessel: String,
    bill: String,
    qty: Double,
    usd: Double,
    rate: Double,
    diff: Double,
  ) =
    ReportRow(
      vessel = vessel,
      billOfLading = bill,
      quantity = qty,
      valueUsd = usd,
      rate = rate,
      difference = diff,
    )
}
