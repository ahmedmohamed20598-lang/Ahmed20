package com.example.ui.screens

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.data.FileImportResult
import com.example.model.SettlementReport
import com.example.ui.components.FileDropZoneCard
import com.example.ui.theme.EmeraldSecondary

@Composable
fun ImportExportScreen(
  report: SettlementReport,
  isHoveringDrop: Boolean,
  pdfFallback: FileImportResult.PdfVisualFallback?,
  onHoverDropChanged: (Boolean) -> Unit,
  onUriDropped: (Uri, String?) -> Unit,
  onPickFileClick: () -> Unit,
  onDismissPdfFallback: () -> Unit,
  onLoadSampleClick: (String?) -> Unit,
  onNewBlankClick: (String?) -> Unit,
  onExportPdfClick: () -> Unit,
  onExportExcelClick: () -> Unit,
  onSharePdfClick: () -> Unit,
  onShareExcelClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var zoomedPagePath by remember { mutableStateOf<String?>(null) }

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier.widthIn(max = 860.dp).fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      // 1. Main Drag & Drop Zone
      item {
        FileDropZoneCard(
          isHovering = isHoveringDrop,
          compact = false,
          onHoverChanged = onHoverDropChanged,
          onUriDropped = onUriDropped,
          onPickFileClick = onPickFileClick,
        )
      }

      // 2. Visual PDF Fallback (if uploaded PDF has no extractable text layer)
      if (pdfFallback != null) {
        item {
          PdfFallbackCard(
            fallback = pdfFallback,
            onZoomPage = { zoomedPagePath = it },
            onApplyReferenceTemplate = { onLoadSampleClick(pdfFallback.fileName) },
            onStartBlankFromPdf = { onNewBlankClick(pdfFallback.fileName) },
            onPickExcelAlternative = onPickFileClick,
            onDismiss = onDismissPdfFallback,
          )
        }
      }

      // 3. Export Center
      item {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surface,
          modifier =
            Modifier
              .fillMaxWidth()
              .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp)),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Text(
              text = "تصدير التقرير الحالي (${report.totalRowsCount} بند)",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "يتم توليد الملفات باللغة العربية الكاملة مع اتجاه من اليمين لليسار (RTL) وتنسيق الأرقام المحاسبية.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // PDF Export Block
            ExportOptionTile(
              title = "تقرير PDF عربي متكامل",
              subtitle = "يشمل البطاقة الرئيسية، 3 بطاقات ملخص، رسم تكوّن الصافي، وجداول التفصيل الكاملة",
              icon = Icons.Rounded.PictureAsPdf,
              accentColor = MaterialTheme.colorScheme.primary,
              onSaveClick = onExportPdfClick,
              onShareClick = onSharePdfClick,
              saveTestTag = "export_pdf_button",
            )

            // Excel Export Block
            ExportOptionTile(
              title = "ملف Excel (.xlsx) باتجاه RTL",
              subtitle = "3 أوراق عمل (ملخص التقرير، جداول التفصيل، البيانات الموحدة) مع معادلات SUM تلقائية",
              icon = Icons.Rounded.TableChart,
              accentColor = EmeraldSecondary,
              onSaveClick = onExportExcelClick,
              onShareClick = onShareExcelClick,
              saveTestTag = "export_excel_button",
            )
          }
        }
      }

      // 4. Templates & Quick Reset
      item {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surface,
          modifier =
            Modifier
              .fillMaxWidth()
              .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp)),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text = "القوالب والبدء السريع",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
            OutlinedButton(
              onClick = { onLoadSampleClick(null) },
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("load_sample_button"),
            ) {
              Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(8.dp))
              Text(stringResource(R.string.btn_load_sample))
            }
            OutlinedButton(
              onClick = { onNewBlankClick(null) },
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("new_blank_button"),
            ) {
              Icon(Icons.Rounded.AddCircleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(8.dp))
              Text(stringResource(R.string.btn_new_blank))
            }
          }
        }
      }

      item { Spacer(Modifier.height(16.dp)) }
    }
  }

  if (zoomedPagePath != null) {
    Dialog(onDismissRequest = { zoomedPagePath = null }) {
      val bmp = remember(zoomedPagePath) { BitmapFactory.decodeFile(zoomedPagePath) }
      Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface) {
        Column(modifier = Modifier.padding(12.dp)) {
          if (bmp != null) {
            Image(
              bitmap = bmp.asImageBitmap(),
              contentDescription = "معاينة صفحة PDF",
              contentScale = ContentScale.Fit,
              modifier = Modifier.fillMaxWidth().aspectRatio(0.71f),
            )
          }
          TextButton(
            onClick = { zoomedPagePath = null },
            modifier = Modifier.align(Alignment.End),
          ) {
            Text("إغلاق")
          }
        }
      }
    }
  }
}

@Composable
private fun ExportOptionTile(
  title: String,
  subtitle: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  accentColor: androidx.compose.ui.graphics.Color,
  onSaveClick: () -> Unit,
  onShareClick: () -> Unit,
  saveTestTag: String,
) {
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = accentColor,
          modifier = Modifier.size(28.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
          Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
          Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Button(
          onClick = onSaveClick,
          colors = ButtonDefaults.buttonColors(containerColor = accentColor),
          modifier = Modifier.weight(1f).height(48.dp).testTag(saveTestTag),
        ) {
          Icon(Icons.Rounded.SaveAlt, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("حفظ في الجهاز")
        }
        OutlinedButton(
          onClick = onShareClick,
          modifier = Modifier.weight(1f).height(48.dp),
        ) {
          Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("مشاركة")
        }
      }
    }
  }
}

@Composable
private fun PdfFallbackCard(
  fallback: FileImportResult.PdfVisualFallback,
  onZoomPage: (String) -> Unit,
  onApplyReferenceTemplate: () -> Unit,
  onStartBlankFromPdf: () -> Unit,
  onPickExcelAlternative: () -> Unit,
  onDismiss: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface,
    modifier =
      Modifier
        .fillMaxWidth()
        .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), RoundedCornerShape(16.dp)),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "معاينة ملف PDF: ${fallback.fileName}",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onDismiss) { Text("إخفاء") }
      }
      Text(
        text = fallback.reason,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      if (fallback.previewImagePaths.isNotEmpty()) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          itemsIndexed(fallback.previewImagePaths) { idx, path ->
            val bmp = remember(path) { BitmapFactory.decodeFile(path) }
            if (bmp != null) {
              Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Image(
                  bitmap = bmp.asImageBitmap(),
                  contentDescription = "صفحة ${idx + 1}",
                  contentScale = ContentScale.Crop,
                  modifier =
                    Modifier
                      .width(120.dp)
                      .aspectRatio(0.71f)
                      .clip(RoundedCornerShape(8.dp))
                      .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                      .clickable { onZoomPage(path) },
                )
                Spacer(Modifier.height(4.dp))
                Text("صفحة ${idx + 1}", style = MaterialTheme.typography.labelSmall)
              }
            }
          }
        }
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Button(
          onClick = onApplyReferenceTemplate,
          modifier = Modifier.weight(1f).height(48.dp),
        ) {
          Text("استخدام هيكل التقرير")
        }
        OutlinedButton(
          onClick = onStartBlankFromPdf,
          modifier = Modifier.weight(1f).height(48.dp),
        ) {
          Text("تعديل يدوي فارغ")
        }
      }
      TextButton(onClick = onPickExcelAlternative, modifier = Modifier.align(Alignment.End)) {
        Text("أو اختر شيت Excel بدلاً من PDF")
      }
    }
  }
}
