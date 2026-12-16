package com.example.ui.screens

import android.net.Uri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.TableView
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.GroupSummary
import com.example.model.NumberFormatters
import com.example.model.ReportGroup
import com.example.model.ReportSectionType
import com.example.model.SettlementReport
import com.example.model.WaterfallItem
import com.example.ui.components.FileDropZoneCard
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.EmeraldSecondary
import com.example.ui.theme.LossRed
import com.example.ui.theme.ProfitGreen
import kotlin.math.abs
import kotlin.math.max

@Composable
fun OverviewScreen(
  report: SettlementReport,
  isHoveringDrop: Boolean,
  onHoverDropChanged: (Boolean) -> Unit,
  onUriDropped: (Uri, String?) -> Unit,
  onPickFileClick: () -> Unit,
  onEditHeaderClick: () -> Unit,
  onGroupClick: (ReportGroup) -> Unit,
  onWaterfallSectionClick: (ReportSectionType?) -> Unit,
  onExportPdfClick: () -> Unit,
  onExportExcelClick: () -> Unit,
  onSharePdfClick: () -> Unit,
  onShareExcelClick: () -> Unit,
  onOpenTablesClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier.widthIn(max = 860.dp).fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // 1. Report Title + Edit Button
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.Top,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = report.title,
              style = MaterialTheme.typography.headlineSmall,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(2.dp))
            Text(
              text = report.subtitle,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!report.sourceFileName.isNullOrBlank()) {
              Spacer(Modifier.height(6.dp))
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
              ) {
                Text(
                  text = "المصدر: ${report.sourceFileName} • ${report.totalRowsCount} بند",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
              }
            }
          }
          IconButton(
            onClick = onEditHeaderClick,
            modifier = Modifier.testTag("edit_header_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Edit,
              contentDescription = stringResource(R.string.btn_edit_header),
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(22.dp),
            )
          }
        }
      }

      // 2. Compact Drag & Drop + File Upload Banner
      item {
        FileDropZoneCard(
          isHovering = isHoveringDrop,
          compact = true,
          onHoverChanged = onHoverDropChanged,
          onUriDropped = onUriDropped,
          onPickFileClick = onPickFileClick,
        )
      }

      // 3. Hero KPI Banner (matching PDF dark emerald card)
      item {
        HeroKpiCard(report = report)
      }

      // 4. Three Summary Cards
      item {
        SummaryCardsGrid(
          summaries = report.groupSummaries,
          onGroupClick = onGroupClick,
        )
      }

      // 5. Waterfall Diverging Bar Chart ("كيف تكوّن الصافي")
      item {
        WaterfallCard(
          items = report.waterfallItems,
          onItemClick = { idx ->
            val targetSection = ReportSectionType.entries.getOrNull(idx)
            onWaterfallSectionClick(targetSection)
          },
        )
      }

      // 6. Quick Export & Edit Actions Bar
      item {
        QuickExportActionsCard(
          onExportPdfClick = onExportPdfClick,
          onExportExcelClick = onExportExcelClick,
          onSharePdfClick = onSharePdfClick,
          onShareExcelClick = onShareExcelClick,
          onOpenTablesClick = onOpenTablesClick,
        )
      }

      item { Spacer(Modifier.height(16.dp)) }
    }
  }
}

@Composable
private fun HeroKpiCard(report: SettlementReport) {
  val gradient =
    Brush.horizontalGradient(
      colors = listOf(EmeraldPrimary, Color(0xFF0F3F3C), EmeraldPrimary),
    )
  Surface(
    shape = RoundedCornerShape(16.dp),
    shadowElevation = 2.dp,
    modifier = Modifier.fillMaxWidth().testTag("hero_kpi_card"),
  ) {
    Box(
      modifier =
        Modifier
          .fillMaxWidth()
          .background(gradient)
          .padding(horizontal = 20.dp, vertical = 18.dp),
    ) {
      BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        if (maxWidth >= 520.dp) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1.1f)) {
              Text(
                text = report.heroTitle,
                style = MaterialTheme.typography.labelLarge,
                color = Color(0xFFCCFBF1),
              )
              Spacer(Modifier.height(4.dp))
              Text(
                text = NumberFormatters.formatAccounting(report.netDifference, 2),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
              )
            }
            Spacer(Modifier.width(16.dp))
            Text(
              text = report.heroBreakdownNote,
              style = MaterialTheme.typography.bodyMedium,
              color = Color(0xFFE2E8F0),
              modifier = Modifier.weight(1f),
            )
          }
        } else {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = report.heroTitle,
              style = MaterialTheme.typography.labelLarge,
              color = Color(0xFFCCFBF1),
            )
            Text(
              text = NumberFormatters.formatAccounting(report.netDifference, 2),
              style = MaterialTheme.typography.headlineMedium,
              fontWeight = FontWeight.Bold,
              color = Color.White,
            )
            Text(
              text = report.heroBreakdownNote,
              style = MaterialTheme.typography.bodySmall,
              color = Color(0xFFE2E8F0),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun SummaryCardsGrid(
  summaries: List<GroupSummary>,
  onGroupClick: (ReportGroup) -> Unit,
) {
  BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
    if (maxWidth >= 560.dp) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        summaries.forEach { summary ->
          SummaryStatCard(
            summary = summary,
            onClick = { onGroupClick(summary.group) },
            modifier = Modifier.weight(1f),
          )
        }
      }
    } else {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        summaries.forEach { summary ->
          SummaryStatCard(
            summary = summary,
            onClick = { onGroupClick(summary.group) },
            modifier = Modifier.fillMaxWidth(),
          )
        }
      }
    }
  }
}

@Composable
private fun SummaryStatCard(
  summary: GroupSummary,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val valueColor = if (summary.total < -0.005) LossRed else ProfitGreen
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surface,
    modifier =
      modifier
        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
        .clip(RoundedCornerShape(14.dp))
        .clickable(onClick = onClick),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = summary.group.titleAr,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(Modifier.height(6.dp))
      Text(
        text = NumberFormatters.formatAccounting(summary.total, 2),
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        color = valueColor,
      )
      Spacer(Modifier.height(4.dp))
      Text(
        text = NumberFormatters.formatGroupBreakdown(summary.purchasesTotal, summary.salesTotal),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
    }
  }
}

@Composable
private fun WaterfallCard(
  items: List<WaterfallItem>,
  onItemClick: (Int) -> Unit,
) {
  val maxAbs = max(1.0, items.maxOfOrNull { abs(it.amount) } ?: 1.0)
  val axisColor = MaterialTheme.colorScheme.outline

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface,
    modifier =
      Modifier
        .fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp)),
  ) {
    Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
      Text(
        text = stringResource(R.string.waterfall_title),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = stringResource(R.string.waterfall_subtitle),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(Modifier.height(14.dp))

      items.forEachIndexed { idx, item ->
        if (item.isTotal) {
          HorizontalDivider(
            modifier = Modifier.padding(vertical = 6.dp),
            color = MaterialTheme.colorScheme.outline,
          )
        }
        val barColor = if (item.amount < -0.005) LossRed else EmeraldSecondary
        val fraction by
          animateFloatAsState(
            targetValue = (abs(item.amount) / maxAbs).toFloat().coerceIn(0.02f, 1f),
            animationSpec = tween(450),
            label = "wfBar$idx",
          )

        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(8.dp))
              .clickable { if (!item.isTotal) onItemClick(idx) }
              .padding(vertical = 6.dp, horizontal = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          // Label on Right (RTL start)
          Text(
            text = item.labelAr,
            style =
              if (item.isTotal) MaterialTheme.typography.labelLarge
              else MaterialTheme.typography.bodySmall,
            fontWeight = if (item.isTotal) FontWeight.Bold else FontWeight.Medium,
            color =
              if (item.isTotal) MaterialTheme.colorScheme.onSurface
              else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1.15f),
          )

          // Center diverging bar canvas (LTR visual coordinates inside Canvas!)
          Canvas(
            modifier = Modifier.weight(1.3f).height(18.dp),
          ) {
            val midX = size.width / 2f
            drawLine(
              color = axisColor,
              start = Offset(midX, 0f),
              end = Offset(midX, size.height),
              strokeWidth = 1.dp.toPx(),
            )
            val halfW = (size.width / 2f) - 4.dp.toPx()
            val barW = (halfW * fraction).coerceAtLeast(3.dp.toPx())
            val barTop = 2.dp.toPx()
            val barH = size.height - 4.dp.toPx()
            val leftX = if (item.amount < 0) midX - barW else midX
            drawRoundRect(
              color = barColor,
              topLeft = Offset(leftX, barTop),
              size = Size(barW, barH),
              cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
            )
          }

          // Numeric value on Left (RTL end)
          Text(
            text = NumberFormatters.formatAccounting(item.amount, 0),
            style =
              if (item.isTotal) MaterialTheme.typography.labelLarge
              else MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = barColor,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.85f),
          )
        }
      }
    }
  }
}

@Composable
private fun QuickExportActionsCard(
  onExportPdfClick: () -> Unit,
  onExportExcelClick: () -> Unit,
  onSharePdfClick: () -> Unit,
  onShareExcelClick: () -> Unit,
  onOpenTablesClick: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface,
    modifier =
      Modifier
        .fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp)),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "التعديل والتصدير النهائي (RTL عربي)",
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
        OutlinedButton(
          onClick = onOpenTablesClick,
          modifier = Modifier.height(48.dp).testTag("open_tables_button"),
        ) {
          Icon(Icons.Rounded.TableView, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("تعديل الجداول")
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Button(
          onClick = onExportPdfClick,
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
          modifier = Modifier.weight(1f).height(48.dp).testTag("overview_export_pdf_button"),
        ) {
          Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text(stringResource(R.string.btn_export_pdf))
        }
        Button(
          onClick = onExportExcelClick,
          colors = ButtonDefaults.buttonColors(containerColor = EmeraldSecondary),
          modifier = Modifier.weight(1f).height(48.dp).testTag("overview_export_excel_button"),
        ) {
          Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text(stringResource(R.string.btn_export_excel))
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedButton(
          onClick = onSharePdfClick,
          modifier = Modifier.weight(1f).height(48.dp),
        ) {
          Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(17.dp))
          Spacer(Modifier.width(6.dp))
          Text(stringResource(R.string.btn_share_pdf))
        }
        OutlinedButton(
          onClick = onShareExcelClick,
          modifier = Modifier.weight(1f).height(48.dp),
        ) {
          Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(17.dp))
          Spacer(Modifier.width(6.dp))
          Text(stringResource(R.string.btn_share_excel))
        }
      }
    }
  }
}
