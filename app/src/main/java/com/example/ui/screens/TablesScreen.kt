package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Percent
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.NumberFormatters
import com.example.model.ReportRow
import com.example.model.ReportSection
import com.example.model.ReportSectionType
import com.example.model.SettlementReport
import com.example.ui.theme.LossRed
import com.example.ui.theme.ProfitGreen

@Composable
fun TablesScreen(
  report: SettlementReport,
  selectedSectionFilter: ReportSectionType?,
  searchQuery: String,
  onSectionFilterSelected: (ReportSectionType?) -> Unit,
  onSearchQueryChanged: (String) -> Unit,
  onEditRow: (ReportSectionType, ReportRow) -> Unit,
  onAddRow: (ReportSectionType) -> Unit,
  onBatchRateClick: (ReportSectionType) -> Unit,
  modifier: Modifier = Modifier,
) {
  val visibleSections =
    report.sections.filter { section ->
      selectedSectionFilter == null || section.type == selectedSectionFilter
    }

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier.widthIn(max = 960.dp).fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Search & Section Filter
      item {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChanged,
            placeholder = { Text("ابحث بالمركب أو البوليصة...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
              if (searchQuery.isNotEmpty()) {
                IconButton(onClick = { onSearchQueryChanged("") }) {
                  Icon(Icons.Rounded.Close, contentDescription = "مسح البحث")
                }
              }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("tables_search_input"),
          )

          Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            FilterChip(
              selected = selectedSectionFilter == null,
              onClick = { onSectionFilterSelected(null) },
              label = { Text("الكل (${report.totalRowsCount})") },
            )
            report.sections.forEach { sec ->
              FilterChip(
                selected = selectedSectionFilter == sec.type,
                onClick = { onSectionFilterSelected(sec.type) },
                label = { Text("${sec.type.titleAr} (${sec.rows.size})") },
              )
            }
          }
        }
      }

      // Section Cards
      visibleSections.forEach { section ->
        val filteredRows =
          if (searchQuery.isBlank()) section.rows
          else {
            val q = searchQuery.trim().lowercase()
            section.rows.filter {
              it.vessel.lowercase().contains(q) || it.billOfLading.lowercase().contains(q)
            }
          }

        item(key = section.type.id) {
          SectionTableCard(
            section = section,
            displayedRows = filteredRows,
            isFiltered = searchQuery.isNotBlank(),
            onEditRow = { row -> onEditRow(section.type, row) },
            onAddRow = { onAddRow(section.type) },
            onBatchRateClick = { onBatchRateClick(section.type) },
          )
        }
      }

      item { Spacer(Modifier.height(16.dp)) }
    }
  }
}

@Composable
private fun SectionTableCard(
  section: ReportSection,
  displayedRows: List<ReportRow>,
  isFiltered: Boolean,
  onEditRow: (ReportRow) -> Unit,
  onAddRow: () -> Unit,
  onBatchRateClick: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface,
    modifier =
      Modifier
        .fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp)),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      // Section Header
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = section.type.titleAr,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "${section.rows.size} بند • اضغط على أي سطر للتعديل",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
          if (section.rows.isNotEmpty()) {
            TextButton(
              onClick = onBatchRateClick,
              modifier = Modifier.height(48.dp),
            ) {
              Icon(Icons.Rounded.Percent, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text("الريت")
            }
          }
          OutlinedButton(
            onClick = onAddRow,
            modifier = Modifier.height(48.dp).testTag("add_row_${section.type.id}"),
          ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text(stringResource(R.string.btn_add_row))
          }
        }
      }

      if (displayedRows.isEmpty()) {
        Box(
          modifier = Modifier.fillMaxWidth().padding(24.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = if (isFiltered) "لا توجد بنود مطابقة للبحث في هذا القسم." else "لا توجد بنود بعد. اضغط «إضافة بند».",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      } else {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
          val isWide = maxWidth >= 560.dp
          Column(modifier = Modifier.fillMaxWidth()) {
            if (isWide) {
              WideTableHeader()
            }
            displayedRows.forEach { row ->
              if (isWide) {
                WideTableRow(row = row, onClick = { onEditRow(row) })
              } else {
                CompactLedgerRow(row = row, onClick = { onEditRow(row) })
              }
              HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
            }
          }
        }
      }

      // Section Totals Footer
      val totDiffColor = if (section.totalDifference < -0.005) LossRed else ProfitGreen
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = stringResource(R.string.row_total),
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Row(
          horizontalArrangement = Arrangement.spacedBy(14.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TotalMetric(label = "كمية", value = NumberFormatters.formatPlain(section.totalQuantity, 2))
          TotalMetric(label = "$", value = NumberFormatters.formatPlain(section.totalValueUsd, 2))
          Text(
            text = NumberFormatters.formatAccounting(section.totalDifference, 2),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = totDiffColor,
          )
        }
      }
    }
  }
}

@Composable
private fun TotalMetric(label: String, value: String) {
  Column(horizontalAlignment = Alignment.End) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
      text = value,
      style = MaterialTheme.typography.labelMedium,
      fontWeight = FontWeight.Bold,
      color = MaterialTheme.colorScheme.onSurface,
    )
  }
}

@Composable
private fun WideTableHeader() {
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
        .padding(horizontal = 14.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text("المركب", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.4f))
    Text("البوليصة", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.weight(0.9f))
    Text("الكمية", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.weight(0.9f))
    Text("القيمة $", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.weight(1.1f))
    Text("الريت", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.weight(0.7f))
    Text("الفرق", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.weight(1.1f))
    Spacer(Modifier.width(36.dp))
  }
  HorizontalDivider(color = MaterialTheme.colorScheme.outline)
}

@Composable
private fun WideTableRow(row: ReportRow, onClick: () -> Unit) {
  val diffColor = if (row.difference < -0.005) LossRed else ProfitGreen
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .clickable(onClick = onClick)
        .padding(horizontal = 14.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = row.vessel,
      style = MaterialTheme.typography.bodyMedium,
      fontWeight = FontWeight.Medium,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1.4f),
    )
    Text(
      text = row.billOfLading,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(0.9f),
    )
    Text(
      text = NumberFormatters.formatPlain(row.quantity, 2),
      style = MaterialTheme.typography.bodySmall,
      textAlign = TextAlign.End,
      modifier = Modifier.weight(0.9f),
    )
    Text(
      text = NumberFormatters.formatPlain(row.valueUsd, 2),
      style = MaterialTheme.typography.bodySmall,
      textAlign = TextAlign.End,
      modifier = Modifier.weight(1.1f),
    )
    Text(
      text = NumberFormatters.formatPlain(row.rate, 2),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
      modifier = Modifier.weight(0.7f),
    )
    Text(
      text = NumberFormatters.formatAccounting(row.difference, 2),
      style = MaterialTheme.typography.bodyMedium,
      fontWeight = FontWeight.SemiBold,
      color = diffColor,
      textAlign = TextAlign.End,
      modifier = Modifier.weight(1.1f),
    )
    Icon(
      imageVector = Icons.Rounded.Edit,
      contentDescription = "تعديل",
      tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
      modifier = Modifier.padding(start = 10.dp).size(18.dp),
    )
  }
}

@Composable
private fun CompactLedgerRow(row: ReportRow, onClick: () -> Unit) {
  val diffColor = if (row.difference < -0.005) LossRed else ProfitGreen
  Column(
    modifier =
      Modifier
        .fillMaxWidth()
        .clickable(onClick = onClick)
        .padding(horizontal = 14.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        modifier = Modifier.weight(1f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = row.vessel,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Surface(
          shape = RoundedCornerShape(6.dp),
          color = MaterialTheme.colorScheme.surfaceVariant,
        ) {
          Text(
            text = "بوليصة ${row.billOfLading}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
          )
        }
      }
      Spacer(Modifier.width(8.dp))
      Text(
        text = NumberFormatters.formatAccounting(row.difference, 2),
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = diffColor,
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "الكمية: ${NumberFormatters.formatPlain(row.quantity, 2)}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = "القيمة $: ${NumberFormatters.formatPlain(row.valueUsd, 2)}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = "الريت: ${NumberFormatters.formatPlain(row.rate, 2)}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Medium,
      )
    }
  }
}
