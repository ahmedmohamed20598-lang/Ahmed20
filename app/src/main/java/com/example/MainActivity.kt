package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.TableView
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.ReportGroup
import com.example.model.ReportSectionType
import com.example.ui.MainTab
import com.example.ui.ReportUiState
import com.example.ui.ReportViewModel
import com.example.ui.UiEffect
import com.example.ui.components.BatchRateDialog
import com.example.ui.components.HeaderEditorDialog
import com.example.ui.components.RowEditorBottomSheet
import com.example.ui.components.hasSupportedFileMimeOrAny
import com.example.ui.components.rememberFileDropTarget
import com.example.ui.screens.ImportExportScreen
import com.example.ui.screens.OverviewScreen
import com.example.ui.screens.TablesScreen
import com.example.ui.theme.SettlementReportTheme

class MainActivity : ComponentActivity() {
  private val viewModel: ReportViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    handleIncomingIntent(intent)

    setContent {
      SettlementReportTheme {
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        SettlementReportApp(
          uiState = uiState,
          viewModel = viewModel,
        )
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    handleIncomingIntent(intent)
  }

  private fun handleIncomingIntent(intent: Intent?) {
    if (intent?.action == Intent.ACTION_VIEW) {
      val uri: Uri? = intent.data
      if (uri != null) {
        viewModel.importFileUri(uri)
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun SettlementReportApp(
  uiState: ReportUiState,
  viewModel: ReportViewModel,
) {
  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }

  val openDocumentLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        viewModel.importFileUri(uri)
      }
    }

  val savePdfLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
      if (uri != null) {
        viewModel.exportPdfToUri(uri)
      }
    }

  val saveExcelLauncher =
    rememberLauncherForActivityResult(
      ActivityResultContracts.CreateDocument(
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
      )
    ) { uri ->
      if (uri != null) {
        viewModel.exportExcelToUri(uri)
      }
    }

  LaunchedEffect(Unit) {
    viewModel.effects.collect { effect ->
      when (effect) {
        is UiEffect.ShowSnackbar -> {
          snackbarHostState.showSnackbar(effect.message)
        }
        is UiEffect.ShareFile -> {
          val authority = "${context.packageName}.fileprovider"
          val uri = FileProvider.getUriForFile(context, authority, effect.file)
          val shareIntent =
            Intent(Intent.ACTION_SEND).apply {
              type = effect.mimeType
              putExtra(Intent.EXTRA_STREAM, uri)
              addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
          context.startActivity(Intent.createChooser(shareIntent, effect.chooserTitle))
        }
      }
    }
  }

  if (uiState.selectedTab != MainTab.OVERVIEW) {
    BackHandler { viewModel.selectTab(MainTab.OVERVIEW) }
  }

  val launchFilePicker = {
    openDocumentLauncher.launch(
      arrayOf(
        "application/pdf",
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "application/vnd.ms-excel",
        "text/csv",
        "text/comma-separated-values",
        "*/*",
      )
    )
  }

  val launchExportPdf = {
    savePdfLauncher.launch(viewModel.suggestedExportFileName("pdf"))
  }

  val launchExportExcel = {
    saveExcelLauncher.launch(viewModel.suggestedExportFileName("xlsx"))
  }

  val globalDropTarget =
    rememberFileDropTarget(
      onHoverChanged = viewModel::setDragHovering,
      onUriDropped = { uri, label -> viewModel.importFileUri(uri, label) },
    )

  Box(
    modifier =
      Modifier
        .fillMaxSize()
        .dragAndDropTarget(
          shouldStartDragAndDrop = { it.hasSupportedFileMimeOrAny() },
          target = globalDropTarget,
        ),
  ) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
      val isExpandedWidth = maxWidth >= 700.dp

    Scaffold(
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      topBar = {
        TopAppBar(
          title = {
            Text(
              text = stringResource(R.string.app_name),
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
            )
          },
          colors =
            TopAppBarDefaults.topAppBarColors(
              containerColor = MaterialTheme.colorScheme.surface,
              titleContentColor = MaterialTheme.colorScheme.primary,
            ),
          actions = {
            FilledTonalButton(
              onClick = launchExportPdf,
              modifier = Modifier.height(48.dp).padding(vertical = 4.dp).testTag("topbar_export_pdf"),
            ) {
              Icon(
                imageVector = Icons.Rounded.PictureAsPdf,
                contentDescription = stringResource(R.string.btn_export_pdf),
                modifier = Modifier.size(18.dp),
              )
              Spacer(Modifier.width(4.dp))
              Text("PDF", style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.width(6.dp))
            FilledTonalButton(
              onClick = launchExportExcel,
              modifier =
                Modifier
                  .height(48.dp)
                  .padding(vertical = 4.dp, horizontal = 4.dp)
                  .testTag("topbar_export_excel"),
            ) {
              Icon(
                imageVector = Icons.Rounded.TableChart,
                contentDescription = stringResource(R.string.btn_export_excel),
                modifier = Modifier.size(18.dp),
              )
              Spacer(Modifier.width(4.dp))
              Text("Excel", style = MaterialTheme.typography.labelLarge)
            }
          },
        )
      },
      bottomBar = {
        if (!isExpandedWidth) {
          NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
            MainTab.entries.forEach { tab ->
              val selected = uiState.selectedTab == tab
              NavigationBarItem(
                selected = selected,
                onClick = { viewModel.selectTab(tab) },
                icon = {
                  Icon(
                    imageVector = tabIcon(tab, selected),
                    contentDescription = tab.titleAr,
                  )
                },
                label = { Text(tab.titleAr) },
                modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(
        modifier = Modifier.fillMaxSize().padding(innerPadding),
      ) {
        if (isExpandedWidth) {
          NavigationRail(
            containerColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxHeight(),
          ) {
            Spacer(Modifier.height(12.dp))
            MainTab.entries.forEach { tab ->
              val selected = uiState.selectedTab == tab
              NavigationRailItem(
                selected = selected,
                onClick = { viewModel.selectTab(tab) },
                icon = {
                  Icon(
                    imageVector = tabIcon(tab, selected),
                    contentDescription = tab.titleAr,
                  )
                },
                label = { Text(tab.titleAr) },
                modifier = Modifier.testTag("rail_${tab.name.lowercase()}"),
              )
            }
          }
        }

        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
          when (uiState.selectedTab) {
            MainTab.OVERVIEW ->
              OverviewScreen(
                report = uiState.report,
                isHoveringDrop = uiState.isDragHovering,
                onHoverDropChanged = viewModel::setDragHovering,
                onUriDropped = { uri, label -> viewModel.importFileUri(uri, label) },
                onPickFileClick = launchFilePicker,
                onEditHeaderClick = viewModel::openHeaderEditor,
                onGroupClick = { group ->
                  val firstSec =
                    when (group) {
                      ReportGroup.CLOSING -> ReportSectionType.PURCHASES_CLOSING
                      ReportGroup.SETTLED -> ReportSectionType.PURCHASES_SETTLED
                      ReportGroup.UNSETTLED -> ReportSectionType.PURCHASES_UNSETTLED
                    }
                  viewModel.jumpToSection(firstSec)
                },
                onWaterfallSectionClick = { sec -> viewModel.jumpToSection(sec) },
                onExportPdfClick = launchExportPdf,
                onExportExcelClick = launchExportExcel,
                onSharePdfClick = viewModel::sharePdf,
                onShareExcelClick = viewModel::shareExcel,
                onOpenTablesClick = { viewModel.jumpToSection(null) },
              )

            MainTab.TABLES ->
              TablesScreen(
                report = uiState.report,
                selectedSectionFilter = uiState.selectedSectionFilter,
                searchQuery = uiState.searchQuery,
                onSectionFilterSelected = viewModel::setSectionFilter,
                onSearchQueryChanged = viewModel::setSearchQuery,
                onEditRow = { sec, row -> viewModel.openRowEditor(sec, row) },
                onAddRow = { sec -> viewModel.openRowEditor(sec, null) },
                onBatchRateClick = viewModel::openBatchRateEditor,
              )

            MainTab.IMPORT ->
              ImportExportScreen(
                report = uiState.report,
                isHoveringDrop = uiState.isDragHovering,
                pdfFallback = uiState.pdfVisualFallback,
                onHoverDropChanged = viewModel::setDragHovering,
                onUriDropped = { uri, label -> viewModel.importFileUri(uri, label) },
                onPickFileClick = launchFilePicker,
                onDismissPdfFallback = viewModel::dismissPdfVisualFallback,
                onLoadSampleClick = viewModel::loadSampleNovember2026,
                onNewBlankClick = viewModel::createBlankReport,
                onExportPdfClick = launchExportPdf,
                onExportExcelClick = launchExportExcel,
                onSharePdfClick = viewModel::sharePdf,
                onShareExcelClick = viewModel::shareExcel,
              )
          }
        }
      }
    }

    // Global Drag-and-Drop Overlay
    AnimatedVisibility(
      visible = uiState.isDragHovering,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier.fillMaxSize(),
    ) {
      Box(
        modifier =
          Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.88f))
            .padding(32.dp),
        contentAlignment = Alignment.Center,
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
          modifier =
            Modifier
              .border(2.dp, Color.White, RoundedCornerShape(24.dp))
              .padding(36.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.CloudUpload,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(64.dp),
          )
          Text(
            text = stringResource(R.string.drop_zone_active),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = Color.White,
          )
          Text(
            text = "PDF • Excel (.xlsx) • CSV",
            style = MaterialTheme.typography.bodyLarge,
            color = Color(0xFFCCFBF1),
          )
        }
      }
    }

    // Busy Loading Overlay
    AnimatedVisibility(
      visible = uiState.isBusy,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier.fillMaxSize(),
    ) {
      Box(
        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)),
        contentAlignment = Alignment.Center,
      ) {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surface,
          tonalElevation = 6.dp,
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 3.dp)
            Text(
              text = uiState.busyMessage ?: "جارٍ التنفيذ...",
              style = MaterialTheme.typography.titleSmall,
            )
          }
        }
      }
    }
  }
  }

  // Modal Editors
  uiState.editingRowTarget?.let { target ->
    RowEditorBottomSheet(
      target = target,
      onDismiss = viewModel::closeRowEditor,
      onSave = viewModel::upsertRow,
      onDelete = viewModel::deleteRow,
      onDuplicate = viewModel::duplicateRow,
    )
  }

  if (uiState.showHeaderEditor) {
    HeaderEditorDialog(
      report = uiState.report,
      onDismiss = viewModel::closeHeaderEditor,
      onSave = viewModel::updateHeader,
    )
  }

  uiState.batchRateSection?.let { secType ->
    val avgRate = uiState.report.section(secType).averageRate
    BatchRateDialog(
      sectionType = secType,
      initialRate = if (avgRate > 0) avgRate else 56.09,
      onDismiss = viewModel::closeBatchRateEditor,
      onApply = { newRate -> viewModel.updateSectionRate(secType, newRate) },
    )
  }
}

private fun tabIcon(tab: MainTab, selected: Boolean) =
  when (tab) {
    MainTab.OVERVIEW -> if (selected) Icons.Rounded.Assessment else Icons.Outlined.Assessment
    MainTab.TABLES -> if (selected) Icons.Rounded.TableView else Icons.Outlined.TableChart
    MainTab.IMPORT -> if (selected) Icons.Rounded.CloudUpload else Icons.Outlined.CloudUpload
  }
