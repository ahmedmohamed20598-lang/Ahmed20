package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.NumberFormatters
import com.example.model.ReportRow
import com.example.model.ReportSectionType
import com.example.model.SettlementReport
import com.example.ui.EditingRowTarget
import java.util.Locale
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RowEditorBottomSheet(
  target: EditingRowTarget,
  onDismiss: () -> Unit,
  onSave: (originalSection: ReportSectionType, targetSection: ReportSectionType, row: ReportRow) -> Unit,
  onDelete: (sectionType: ReportSectionType, rowId: String) -> Unit,
  onDuplicate: (sectionType: ReportSectionType, row: ReportRow) -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val isEditing = target.row != null

  var selectedSection by remember(target) { mutableStateOf(target.sectionType) }
  var vessel by remember(target) { mutableStateOf(target.row?.vessel ?: "") }
  var bill by remember(target) { mutableStateOf(target.row?.billOfLading ?: "") }
  var qtyText by remember(target) {
    mutableStateOf(target.row?.quantity?.let { formatRawInput(it) } ?: "")
  }
  var usdText by remember(target) {
    mutableStateOf(target.row?.valueUsd?.let { formatRawInput(it) } ?: "")
  }
  var rateText by remember(target) {
    mutableStateOf(target.row?.rate?.let { formatRawInput(it) } ?: "56.09")
  }
  var diffText by remember(target) {
    mutableStateOf(target.row?.difference?.let { formatRawInput(it) } ?: "")
  }
  var showCalculator by remember { mutableStateOf(false) }
  var bookingRateText by remember { mutableStateOf("") }
  var validationError by remember { mutableStateOf<String?>(null) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp)
          .padding(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = if (isEditing) "تعديل بيانات البند" else "إضافة بند جديد",
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface,
      )

      Text(
        text = "القسم",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        ReportSectionType.entries.forEach { sec ->
          FilterChip(
            selected = selectedSection == sec,
            onClick = { selectedSection = sec },
            label = { Text(sec.titleAr) },
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = vessel,
          onValueChange = { vessel = it; validationError = null },
          label = { Text(stringResource(R.string.col_vessel)) },
          singleLine = true,
          modifier = Modifier.weight(1.4f).testTag("edit_vessel_input"),
        )
        OutlinedTextField(
          value = bill,
          onValueChange = { bill = it },
          label = { Text(stringResource(R.string.col_bl)) },
          singleLine = true,
          modifier = Modifier.weight(1f).testTag("edit_bill_input"),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = qtyText,
          onValueChange = { qtyText = it },
          label = { Text(stringResource(R.string.col_qty)) },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.weight(1f).testTag("edit_qty_input"),
        )
        OutlinedTextField(
          value = usdText,
          onValueChange = { usdText = it },
          label = { Text(stringResource(R.string.col_value_usd)) },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.weight(1.2f).testTag("edit_usd_input"),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = rateText,
          onValueChange = { rateText = it },
          label = { Text(stringResource(R.string.col_rate)) },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.weight(0.9f).testTag("edit_rate_input"),
        )
        OutlinedTextField(
          value = diffText,
          onValueChange = { diffText = it; validationError = null },
          label = { Text("${stringResource(R.string.col_diff)} (ج.م)") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
          modifier = Modifier.weight(1.3f).testTag("edit_diff_input"),
        )
      }

      // Optional Rate Difference Helper
      TextButton(
        onClick = { showCalculator = !showCalculator },
        modifier = Modifier.align(Alignment.Start),
      ) {
        Icon(Icons.Rounded.Calculate, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(if (showCalculator) "إخفاء حاسبة الفرق" else "حساب الفرق تلقائياً من سعر الأساس")
      }

      AnimatedVisibility(visible = showCalculator) {
        Surface(
          shape = MaterialTheme.shapes.medium,
          color = MaterialTheme.colorScheme.surfaceVariant,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = "أدخل سعر الأساس (الريت الأصلي) لحساب الفرق = ±(الريت - سعر الأساس) × القيمة $",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              OutlinedTextField(
                value = bookingRateText,
                onValueChange = { bookingRateText = it },
                label = { Text("سعر الأساس") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f),
              )
              Button(
                onClick = {
                  val usd = NumberFormatters.parseFlexibleNumber(usdText) ?: 0.0
                  val curRate = NumberFormatters.parseFlexibleNumber(rateText) ?: 0.0
                  val baseRate = NumberFormatters.parseFlexibleNumber(bookingRateText) ?: 0.0
                  // Purchases lose when closing rate rises above booking rate; Sales gain when closing rate rises
                  val computed =
                    if (selectedSection.isPurchases) (baseRate - curRate) * usd
                    else (curRate - baseRate) * usd
                  diffText = formatRawInput(computed)
                },
              ) {
                Text("احسب")
              }
            }
          }
        }
      }

      if (validationError != null) {
        Text(
          text = validationError!!,
          color = MaterialTheme.colorScheme.error,
          style = MaterialTheme.typography.bodySmall,
        )
      }

      Spacer(Modifier.height(4.dp))

      Button(
        onClick = {
          if (vessel.isBlank()) {
            validationError = "يرجى إدخال اسم المركب"
            return@Button
          }
          val qty = NumberFormatters.parseFlexibleNumber(qtyText) ?: 0.0
          val usd = NumberFormatters.parseFlexibleNumber(usdText) ?: 0.0
          val rate = NumberFormatters.parseFlexibleNumber(rateText) ?: 0.0
          val diff = NumberFormatters.parseFlexibleNumber(diffText) ?: 0.0
          val updated =
            ReportRow(
              id = target.row?.id ?: UUID.randomUUID().toString(),
              vessel = vessel.trim(),
              billOfLading = bill.trim().ifBlank { "-" },
              quantity = qty,
              valueUsd = usd,
              rate = rate,
              difference = diff,
            )
          onSave(target.sectionType, selectedSection, updated)
        },
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_row_button"),
      ) {
        Text(stringResource(R.string.btn_save), fontWeight = FontWeight.Bold)
      }

      if (isEditing && target.row != null) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedButton(
            onClick = { onDuplicate(target.sectionType, target.row) },
            modifier = Modifier.weight(1f).height(48.dp),
          ) {
            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("نسخ البند")
          }
          OutlinedButton(
            onClick = { onDelete(target.sectionType, target.row.id) },
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            modifier = Modifier.weight(1f).height(48.dp).testTag("delete_row_button"),
          ) {
            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.btn_delete))
          }
        }
      }
    }
  }
}

@Composable
fun HeaderEditorDialog(
  report: SettlementReport,
  onDismiss: () -> Unit,
  onSave: (title: String, subtitle: String, heroTitle: String) -> Unit,
) {
  var title by remember(report) { mutableStateOf(report.title) }
  var subtitle by remember(report) { mutableStateOf(report.subtitle) }
  var heroTitle by remember(report) { mutableStateOf(report.heroTitle) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("تعديل بيانات التقرير") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = title,
          onValueChange = { title = it },
          label = { Text("عنوان التقرير") },
          modifier = Modifier.fillMaxWidth().testTag("header_title_input"),
        )
        OutlinedTextField(
          value = subtitle,
          onValueChange = { subtitle = it },
          label = { Text("الوصف الفرعي") },
          minLines = 2,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = heroTitle,
          onValueChange = { heroTitle = it },
          label = { Text("عنوان بطاقة الصافي") },
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onSave(title, subtitle, heroTitle) },
        modifier = Modifier.testTag("save_header_button"),
      ) {
        Text(stringResource(R.string.btn_save))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.btn_cancel))
      }
    },
  )
}

@Composable
fun BatchRateDialog(
  sectionType: ReportSectionType,
  initialRate: Double,
  onDismiss: () -> Unit,
  onApply: (Double) -> Unit,
) {
  var rateText by remember(sectionType) { mutableStateOf(formatRawInput(initialRate)) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("تحديث الريت — ${sectionType.titleAr}") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "سيتم تطبيق الريت الجديد على جميع بنود هذا القسم دفعة واحدة.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = rateText,
          onValueChange = { rateText = it },
          label = { Text("الريت الجديد") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val parsed = NumberFormatters.parseFlexibleNumber(rateText)
          if (parsed != null) onApply(parsed)
        },
      ) {
        Text("تطبيق على القسم")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.btn_cancel))
      }
    },
  )
}

private fun formatRawInput(value: Double): String =
  String.format(Locale.US, "%.2f", value)
