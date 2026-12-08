package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.BuildStage
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GlassBorderCyan
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.GlassCardBg
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun CinematicBackground(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(ObsidianBg)
        .drawBehind {
          drawCircle(
            brush =
              Brush.radialGradient(
                colors = listOf(ElectricBlue.copy(alpha = 0.22f), Color.Transparent),
                center = Offset(size.width * 0.85f, size.height * 0.08f),
                radius = size.maxDimension * 0.55f,
              )
          )
          drawCircle(
            brush =
              Brush.radialGradient(
                colors = listOf(NeonCyan.copy(alpha = 0.14f), Color.Transparent),
                center = Offset(size.width * 0.12f, size.height * 0.65f),
                radius = size.maxDimension * 0.5f,
              )
          )
        }
  ) {
    content()
  }
}

@Composable
fun GlassCard(
  modifier: Modifier = Modifier,
  highlighted: Boolean = false,
  content: @Composable ColumnScope.() -> Unit,
) {
  val borderColor = if (highlighted) GlassBorderCyan else GlassBorderSubtle
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(20.dp),
    color = GlassCardBg,
    border =
      BorderStroke(
        width = if (highlighted) 1.25.dp else 1.dp,
        brush =
          Brush.linearGradient(
            listOf(borderColor, ElectricBlue.copy(alpha = 0.25f))
          ),
      ),
    tonalElevation = 4.dp,
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      content = content,
    )
  }
}

@Composable
fun StatMetricCard(
  title: String,
  value: String,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(16.dp),
    color = ObsidianElevated.copy(alpha = 0.8f),
    border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = value,
        style = MaterialTheme.typography.headlineSmall,
        color = accent,
        fontWeight = FontWeight.Bold,
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        color = TextSecondary,
      )
    }
  }
}

@Composable
fun StagePipelineRow(
  stage: BuildStage,
  currentStage: BuildStage,
  isFailed: Boolean,
) {
  val isDone =
    currentStage == BuildStage.SUCCEEDED ||
      (!isFailed && currentStage.stepNumber > stage.stepNumber)
  val isActive = !isFailed && currentStage == stage
  val isFailedHere = isFailed && currentStage == stage

  val pulse = rememberInfiniteTransition(label = "stage_pulse")
  val alpha by
    pulse.animateFloat(
      initialValue = 0.45f,
      targetValue = 1f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(750, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "alpha_pulse",
    )

  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .background(
          when {
            isActive -> ElectricBlue.copy(alpha = 0.16f)
            isFailedHere -> CrimsonError.copy(alpha = 0.14f)
            else -> Color.Transparent
          }
        )
        .then(
          if (isActive) {
            Modifier.border(1.dp, NeonCyan.copy(alpha = alpha * 0.6f), RoundedCornerShape(12.dp))
          } else {
            Modifier
          }
        )
        .padding(horizontal = 12.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
      when {
        isDone ->
          Icon(
            imageVector = Icons.Filled.CheckCircle,
            contentDescription = stage.labelAr,
            tint = EmeraldSuccess,
            modifier = Modifier.size(20.dp),
          )
        isFailedHere ->
          Icon(
            imageVector = Icons.Filled.Error,
            contentDescription = stage.labelAr,
            tint = CrimsonError,
            modifier = Modifier.size(20.dp),
          )
        isActive ->
          Box(
            modifier =
              Modifier.size(20.dp)
                .clip(CircleShape)
                .background(NeonCyan.copy(alpha = alpha))
          )
        else ->
          Icon(
            imageVector = Icons.Outlined.RadioButtonUnchecked,
            contentDescription = stage.labelAr,
            tint = TextMuted,
            modifier = Modifier.size(20.dp),
          )
      }
      Spacer(modifier = Modifier.width(12.dp))
      Text(
        text = "${stage.stepNumber}. ${stage.labelAr}",
        style = MaterialTheme.typography.bodyLarge,
        color =
          when {
            isDone -> EmeraldSuccess
            isActive -> TextPrimary
            isFailedHere -> CrimsonError
            else -> TextMuted
          },
        fontWeight = if (isActive || isDone) FontWeight.SemiBold else FontWeight.Normal,
      )
    }
    Text(
      text =
        when {
          isDone -> "تم"
          isFailedHere -> "خطأ"
          isActive -> "جارٍ"
          else -> "انتظار"
        },
      style = MaterialTheme.typography.labelSmall,
      color =
        when {
          isDone -> EmeraldSuccess
          isFailedHere -> CrimsonError
          isActive -> NeonCyan
          else -> TextMuted
        },
    )
  }
}

fun formatBytesReadable(bytes: Long): String {
  if (bytes <= 0L) return "0 B"
  val kb = bytes / 1024.0
  val mb = kb / 1024.0
  return when {
    mb >= 1.0 -> String.format("%.2f MB", mb)
    kb >= 1.0 -> String.format("%.1f KB", kb)
    else -> "$bytes B"
  }
}
