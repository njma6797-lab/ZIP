package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.BuildHistoryEntity
import com.example.ui.components.GlassCard
import com.example.ui.components.formatBytesReadable
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

private enum class HistoryFilter(val labelAr: String) {
  ALL("الكل"),
  SUCCEEDED("الناجحة"),
  FAILED("الفاشلة"),
}

@Composable
fun HistoryScreen(
  history: List<BuildHistoryEntity>,
  onOpenBuild: (BuildHistoryEntity) -> Unit,
  onDeleteBuild: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  var filter by remember { mutableStateOf(HistoryFilter.ALL) }
  val filtered =
    remember(history, filter) {
      when (filter) {
        HistoryFilter.ALL -> history
        HistoryFilter.SUCCEEDED -> history.filter { it.status == "SUCCEEDED" }
        HistoryFilter.FAILED -> history.filter { it.status == "FAILED" }
      }
    }

  Column(modifier = modifier.fillMaxSize().padding(16.dp)) {
    Text(
      text = "سجل المشاريع وعمليات البناء",
      style = MaterialTheme.typography.headlineSmall,
      color = TextPrimary,
    )
    Spacer(modifier = Modifier.height(10.dp))

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      HistoryFilter.entries.forEach { item ->
        FilterChip(
          selected = filter == item,
          onClick = { filter = item },
          label = { Text(item.labelAr) },
          modifier = Modifier.testTag("history_filter_${item.name.lowercase()}"),
        )
      }
    }

    Spacer(modifier = Modifier.height(12.dp))

    if (filtered.isEmpty()) {
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        GlassCard {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              Icons.Filled.History,
              contentDescription = null,
              tint = NeonCyan,
              modifier = Modifier.size(44.dp),
            )
            Text(
              text = "لا توجد عمليات بناء مسجلة في هذا التصنيف",
              style = MaterialTheme.typography.titleMedium,
              color = TextPrimary,
            )
            Text(
              text = "سيتم حفظ كل عملية بناء وتفاصيلها ونتائج APK هنا تلقائياً.",
              style = MaterialTheme.typography.bodyMedium,
              color = TextSecondary,
            )
          }
        }
      }
    } else {
      LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items(filtered, key = { it.buildId }) { item ->
          HistoryItemCard(
            item = item,
            onClick = { onOpenBuild(item) },
            onDelete = { onDeleteBuild(item.buildId) },
          )
        }
      }
    }
  }
}

@Composable
private fun HistoryItemCard(
  item: BuildHistoryEntity,
  onClick: () -> Unit,
  onDelete: () -> Unit,
) {
  val statusColor =
    when (item.status) {
      "SUCCEEDED" -> EmeraldSuccess
      "FAILED" -> CrimsonError
      else -> AmberWarn
    }
  val statusIcon =
    when (item.status) {
      "SUCCEEDED" -> Icons.Filled.CheckCircle
      "FAILED" -> Icons.Filled.Error
      else -> Icons.Filled.Schedule
    }

  GlassCard(modifier = Modifier.clickable(onClick = onClick)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.weight(1f),
      ) {
        Icon(
          imageVector = statusIcon,
          contentDescription = item.status,
          tint = statusColor,
          modifier = Modifier.size(24.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column {
          Text(
            text = "${item.appName} (v${item.versionName})",
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
          )
          Text(
            text = "${item.packageId} • ${item.projectType} • ${item.outputFormat.uppercase()}",
            style = MaterialTheme.typography.labelSmall,
            color = NeonCyan,
          )
          if (item.apkSizeBytes > 0) {
            Text(
              text = "الحجم: ${formatBytesReadable(item.apkSizeBytes)}",
              style = MaterialTheme.typography.bodyMedium,
              color = TextSecondary,
            )
          } else if (!item.errorMessage.isNullOrBlank()) {
            Text(
              text = item.errorMessage,
              style = MaterialTheme.typography.bodyMedium,
              color = CrimsonError,
              maxLines = 2,
            )
          }
        }
      }

      IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
        Icon(
          Icons.Filled.DeleteOutline,
          contentDescription = "حذف السجل",
          tint = TextSecondary,
        )
      }
    }
    Spacer(modifier = Modifier.height(6.dp))
    Surface(
      shape = RoundedCornerShape(8.dp),
      color = statusColor.copy(alpha = 0.14f),
    ) {
      Text(
        text =
          when (item.status) {
            "SUCCEEDED" -> "نجح البناء — اضغط لفتح النتيجة والتحميل"
            "FAILED" -> "فشل البناء — اضغط لعرض سبب الخطأ والسجل"
            else -> "قيد المعالجة (${item.stage})"
          },
        style = MaterialTheme.typography.labelMedium,
        color = statusColor,
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
      )
    }
  }
}
