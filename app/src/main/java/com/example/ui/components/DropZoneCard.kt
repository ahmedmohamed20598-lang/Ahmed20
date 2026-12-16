package com.example.ui.components

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.mimeTypes
import androidx.compose.ui.draganddrop.toAndroidDragEvent
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R

fun Context.findActivity(): Activity? {
  var cur: Context? = this
  while (cur is ContextWrapper) {
    if (cur is Activity) return cur
    cur = cur.baseContext
  }
  return null
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun rememberFileDropTarget(
  onHoverChanged: (Boolean) -> Unit,
  onUriDropped: (Uri, String?) -> Unit,
): DragAndDropTarget {
  val context = LocalContext.current
  return remember(context) {
    object : DragAndDropTarget {
      override fun onEntered(event: DragAndDropEvent) {
        onHoverChanged(true)
      }

      override fun onExited(event: DragAndDropEvent) {
        onHoverChanged(false)
      }

      override fun onEnded(event: DragAndDropEvent) {
        onHoverChanged(false)
      }

      override fun onDrop(event: DragAndDropEvent): Boolean {
        onHoverChanged(false)
        val androidEvent = event.toAndroidDragEvent()
        val clipData: ClipData = androidEvent.clipData ?: return false
        if (clipData.itemCount <= 0) return false
        val uri = clipData.getItemAt(0).uri ?: return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
          context.findActivity()?.requestDragAndDropPermissions(androidEvent)
        }
        val label = clipData.description?.label?.toString()
        onUriDropped(uri, label)
        return true
      }
    }
  }
}

fun DragAndDropEvent.hasSupportedFileMimeOrAny(): Boolean {
  val mimes = mimeTypes()
  if (mimes.isEmpty()) return true
  return mimes.any { mime ->
    val m = mime.lowercase()
    m.contains("pdf") ||
      m.contains("spreadsheet") ||
      m.contains("excel") ||
      m.contains("csv") ||
      m.contains("text/") ||
      m == "*/*" ||
      m == "application/octet-stream"
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileDropZoneCard(
  isHovering: Boolean,
  compact: Boolean = false,
  onHoverChanged: (Boolean) -> Unit,
  onUriDropped: (Uri, String?) -> Unit,
  onPickFileClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val dropTarget = rememberFileDropTarget(onHoverChanged, onUriDropped)
  val borderColor by
    animateColorAsState(
      targetValue =
        if (isHovering) MaterialTheme.colorScheme.secondary
        else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
      animationSpec = tween(200),
      label = "dropBorderColor",
    )
  val containerColor by
    animateColorAsState(
      targetValue =
        if (isHovering) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        else MaterialTheme.colorScheme.surface,
      animationSpec = tween(200),
      label = "dropBgColor",
    )

  val shape = RoundedCornerShape(16.dp)

  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(shape)
        .background(containerColor)
        .dragAndDropTarget(
          shouldStartDragAndDrop = { it.hasSupportedFileMimeOrAny() },
          target = dropTarget,
        )
        .drawBehind {
          val strokeWidth = if (isHovering) 2.5.dp.toPx() else 1.5.dp.toPx()
          drawRoundRect(
            color = borderColor,
            cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx()),
            style =
              Stroke(
                width = strokeWidth,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 12f), 0f),
              ),
          )
        }
        .clickable(onClick = onPickFileClick)
        .padding(if (compact) 14.dp else 24.dp)
        .testTag("file_drop_zone"),
  ) {
    if (compact) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.primaryContainer,
          modifier = Modifier.size(44.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Rounded.CloudUpload,
              contentDescription = stringResource(R.string.btn_choose_file),
              tint = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.size(22.dp),
            )
          }
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text =
              if (isHovering) stringResource(R.string.drop_zone_active)
              else stringResource(R.string.drop_zone_title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = stringResource(R.string.drop_zone_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Button(
          onClick = onPickFileClick,
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
          modifier = Modifier.testTag("compact_pick_file_button"),
        ) {
          Text(stringResource(R.string.btn_choose_file))
        }
      }
    } else {
      Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.primaryContainer,
          modifier = Modifier.size(64.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Rounded.CloudUpload,
              contentDescription = stringResource(R.string.drop_zone_title),
              tint = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.size(32.dp),
            )
          }
        }
        Spacer(Modifier.height(14.dp))
        Text(
          text =
            if (isHovering) stringResource(R.string.drop_zone_active)
            else stringResource(R.string.drop_zone_title),
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          textAlign = TextAlign.Center,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(4.dp))
        Text(
          text = stringResource(R.string.drop_zone_subtitle),
          style = MaterialTheme.typography.bodyMedium,
          textAlign = TextAlign.Center,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(14.dp))
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          FormatBadge(icon = Icons.Rounded.Description, label = "PDF")
          FormatBadge(icon = Icons.Rounded.TableChart, label = "Excel (.xlsx)")
          FormatBadge(icon = Icons.Rounded.TableChart, label = "CSV")
        }
        Spacer(Modifier.height(16.dp))
        Button(
          onClick = onPickFileClick,
          modifier = Modifier.testTag("pick_file_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.CloudUpload,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(8.dp))
          Text(stringResource(R.string.btn_choose_file))
        }
      }
    }
  }
}

@Composable
private fun FormatBadge(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
) {
  Surface(
    shape = RoundedCornerShape(8.dp),
    color = MaterialTheme.colorScheme.surfaceVariant,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(14.dp),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}
