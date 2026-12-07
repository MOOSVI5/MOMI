package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RichTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoNormalizationInfoTooltip(
    modifier: Modifier = Modifier,
    showHelperLabel: Boolean = true,
    testTag: String = "video_normalization_info_tooltip"
) {
    val tooltipState = rememberTooltipState(isPersistent = true)
    val scope = rememberCoroutineScope()
    val hintText = stringResource(R.string.video_normalization_hint)
    val tooltipTitle = stringResource(R.string.video_normalization_tooltip_title)
    val tooltipBody = stringResource(R.string.video_normalization_tooltip_body)
    val infoContentDescription = stringResource(R.string.video_normalization_info_cd)
    val dismissLabel = stringResource(R.string.video_normalization_tooltip_dismiss)

    val toggleTooltip: () -> Unit = {
        scope.launch {
            if (tooltipState.isVisible) {
                tooltipState.dismiss()
            } else {
                tooltipState.show()
            }
        }
    }

    TooltipBox(
        positionProvider = TooltipDefaults.rememberRichTooltipPositionProvider(),
        tooltip = {
            RichTooltip(
                title = {
                    Text(
                        text = tooltipTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                },
                action = {
                    TextButton(
                        onClick = { scope.launch { tooltipState.dismiss() } }
                    ) {
                        Text(dismissLabel)
                    }
                }
            ) {
                Text(
                    text = tooltipBody,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        },
        state = tooltipState,
        modifier = modifier
    ) {
        if (showHelperLabel) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = toggleTooltip)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
                    .testTag(testTag)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = infoContentDescription,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = hintText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "Why?",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        } else {
            IconButton(
                onClick = toggleTooltip,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(testTag)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = infoContentDescription,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoPreviewOptimizationOverlay(
    estimate: com.example.util.VideoOptimizationEstimate,
    modifier: Modifier = Modifier,
    testTag: String = "video_preview_optimization_overlay"
) {
    val tooltipState = rememberTooltipState(isPersistent = true)
    val scope = rememberCoroutineScope()
    val dismissLabel = stringResource(R.string.video_normalization_tooltip_dismiss)
    val titleLabel = stringResource(R.string.video_preview_opt_tooltip_title)
    val contentDesc = stringResource(R.string.video_preview_opt_cd)

    val currentRes = if (estimate.sourceWidthPx > 0 && estimate.sourceHeightPx > 0) {
        "${estimate.sourceWidthPx}×${estimate.sourceHeightPx}"
    } else {
        "Auto"
    }
    val currentFps = com.example.util.MediaAssets.formatFrameRate(estimate.sourceFps)
    val currentSize = com.example.util.MediaAssets.formatFileSize(estimate.sourceSizeBytes)
    val targetRes = if (estimate.targetWidthPx > 0 && estimate.targetHeightPx > 0) {
        "${estimate.targetWidthPx}×${estimate.targetHeightPx}"
    } else {
        "1080p"
    }
    val targetFps = com.example.util.MediaAssets.formatFrameRate(estimate.targetFps)
    val estimatedSize = com.example.util.MediaAssets.formatFileSize(estimate.estimatedOutputBytes)

    val overlayLine = if (estimate.willTranscode) {
        "$currentRes · $currentFps → Est. $estimatedSize ($targetRes · $targetFps)"
    } else {
        "$currentRes · $currentFps · Est. $estimatedSize (Optimal)"
    }

    val tooltipBody = buildString {
        append("Current: ")
        append(currentRes)
        append(" · ")
        append(currentFps)
        if (estimate.sourceSizeBytes > 0L) {
            append(" · ")
            append(currentSize)
        }
        append("\n")
        if (estimate.willTranscode) {
            append("After transcoding: ")
            append(targetRes)
            append(" · ")
            append(targetFps)
            append(" · ~")
            append(estimatedSize)
            append("\n\nNormalizing resolution and frame rate keeps playback smooth and server sync consistent.")
        } else {
            append("After transcoding: ~")
            append(estimatedSize)
            append(" (already meets 1080p / 30 fps H.264 specs for fast direct upload).")
        }
    }

    TooltipBox(
        positionProvider = TooltipDefaults.rememberRichTooltipPositionProvider(),
        tooltip = {
            RichTooltip(
                title = {
                    Text(
                        text = titleLabel,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                },
                action = {
                    TextButton(onClick = { scope.launch { tooltipState.dismiss() } }) {
                        Text(dismissLabel)
                    }
                }
            ) {
                Text(
                    text = tooltipBody,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        },
        state = tooltipState,
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(12.dp))
                .background(Color.Black.copy(alpha = 0.72f))
                .clickable {
                    scope.launch {
                        if (tooltipState.isVisible) tooltipState.dismiss() else tooltipState.show()
                    }
                }
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .testTag(testTag)
        ) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = contentDesc,
                tint = Color.White,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = overlayLine,
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                maxLines = 2
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoSummaryStripBelowPreview(
    estimate: com.example.util.VideoOptimizationEstimate,
    durationMs: Long,
    modifier: Modifier = Modifier,
    testTag: String = "studio_video_summary_strip"
) {
    val tooltipState = rememberTooltipState(isPersistent = true)
    val scope = rememberCoroutineScope()
    val dismissLabel = stringResource(R.string.video_normalization_tooltip_dismiss)
    val titleLabel = stringResource(R.string.video_preview_opt_tooltip_title)
    val contentDesc = stringResource(R.string.video_preview_opt_cd)

    val currentRes = if (estimate.sourceWidthPx > 0 && estimate.sourceHeightPx > 0) {
        "${estimate.sourceWidthPx}×${estimate.sourceHeightPx}"
    } else {
        "Auto"
    }
    val currentFps = com.example.util.MediaAssets.formatFrameRate(estimate.sourceFps)
    val currentSize = com.example.util.MediaAssets.formatFileSize(estimate.sourceSizeBytes)
    val targetRes = if (estimate.targetWidthPx > 0 && estimate.targetHeightPx > 0) {
        "${estimate.targetWidthPx}×${estimate.targetHeightPx}"
    } else {
        "720p"
    }
    val targetFps = com.example.util.MediaAssets.formatFrameRate(estimate.targetFps)
    val estimatedSize = com.example.util.MediaAssets.formatFileSize(estimate.estimatedOutputBytes)
    val durationLabel = if (durationMs > 0L) com.example.util.MediaAssets.formatDuration(durationMs) else null

    val summaryHeadline = buildString {
        if (durationLabel != null) {
            append("Video ")
            append(durationLabel)
            append(" · ")
        }
        append(targetRes)
        append(" · ")
        append(targetFps)
        append(" · Est. ")
        append(estimatedSize)
    }
    val summarySubline = if (estimate.willTranscode) {
        "Auto-optimized from $currentRes for fast upload & smooth sync"
    } else {
        "Ready for crisp direct upload (max 80:00)"
    }

    val tooltipBody = buildString {
        append("Source: ")
        append(currentRes)
        append(" · ")
        append(currentFps)
        if (estimate.sourceSizeBytes > 0L) {
            append(" · ")
            append(currentSize)
        }
        append("\n")
        if (estimate.willTranscode) {
            append("Optimized output: ")
            append(targetRes)
            append(" · ")
            append(targetFps)
            append(" · ~")
            append(estimatedSize)
            append("\n\nAdaptive compression keeps playback crisp and prevents upload size limits.")
        } else {
            append("Estimated upload: ~")
            append(estimatedSize)
            append(" (meets optimal H.264 playback specs).")
        }
    }

    TooltipBox(
        positionProvider = TooltipDefaults.rememberRichTooltipPositionProvider(),
        tooltip = {
            RichTooltip(
                title = {
                    Text(
                        text = titleLabel,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                },
                action = {
                    TextButton(onClick = { scope.launch { tooltipState.dismiss() } }) {
                        Text(dismissLabel)
                    }
                }
            ) {
                Text(
                    text = tooltipBody,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        },
        state = tooltipState,
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                .clickable {
                    scope.launch {
                        if (tooltipState.isVisible) tooltipState.dismiss() else tooltipState.show()
                    }
                }
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .testTag(testTag)
        ) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = contentDesc,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            androidx.compose.foundation.layout.Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = summaryHeadline,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Text(
                    text = summarySubline,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}


