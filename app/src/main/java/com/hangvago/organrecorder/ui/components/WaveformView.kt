package com.hangvago.organrecorder.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hangvago.organrecorder.ui.state.SegmentStatus
import com.hangvago.organrecorder.ui.state.WaveformSegment
import com.hangvago.organrecorder.ui.state.WaveformState
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min

/**
 * Composable that displays an interactive audio waveform visualization.
 *
 * Features:
 * - Visual representation of audio amplitude over time
 * - Color-coded segments (green for keep, red for delete)
 * - Interactive tap gesture to toggle segment status
 * - Playback position indicator
 * - Zoom and pan gestures for long recordings
 * - Smooth animations when segments change state
 *
 * @param state Current waveform state containing samples and segments
 * @param onSegmentTap Callback when a segment is tapped with the sample index
 * @param modifier Modifier for the composable
 * @param height Height of the waveform view
 * @param keepColor Color for segments marked as "keep" (default: green)
 * @param deleteColor Color for segments marked as "delete" (default: red)
 * @param playbackIndicatorColor Color for the playback position indicator (default: blue)
 * @param backgroundColor Background color (default: transparent)
 * @param animationSpec Animation specification for segment transitions
 */
@Composable
fun WaveformView(
    state: WaveformState,
    onSegmentTap: (Int) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 120.dp,
    keepColor: Color = Color(0xFF4CAF50),
    deleteColor: Color = Color(0xFFF44336),
    playbackIndicatorColor: Color = Color(0xFF2196F3),
    backgroundColor: Color = Color.Transparent,
    animationSpec: AnimationSpec<Float> = spring(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessLow
    )
) {
    when {
        state.isLoading -> {
            WaveformLoadingView(modifier.height(height))
        }
        state.error != null -> {
            WaveformErrorView(state.error, modifier.height(height))
        }
        state.samples.isEmpty() -> {
            WaveformEmptyView(modifier.height(height))
        }
        else -> {
            WaveformCanvas(
                state = state,
                onSegmentTap = onSegmentTap,
                modifier = modifier.height(height),
                keepColor = keepColor,
                deleteColor = deleteColor,
                playbackIndicatorColor = playbackIndicatorColor,
                backgroundColor = backgroundColor,
                animationSpec = animationSpec
            )
        }
    }
}

/**
 * Internal composable that renders the actual waveform canvas.
 */
@Composable
private fun WaveformCanvas(
    state: WaveformState,
    onSegmentTap: (Int) -> Unit,
    modifier: Modifier = Modifier,
    keepColor: Color,
    deleteColor: Color,
    playbackIndicatorColor: Color,
    backgroundColor: Color,
    animationSpec: AnimationSpec<Float>
) {
    val scope = rememberCoroutineScope()

    // Zoom and pan state
    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }

    // Animation state for segment transitions
    val animatedSegmentStates = remember(state.segments) {
        state.segments.associate { segment ->
            segment to Animatable(if (segment.status == SegmentStatus.KEEP) 1f else 0f)
        }
    }

    // Animate segment transitions
    LaunchedEffect(state.segments) {
        animatedSegmentStates.forEach { (segment, animatable) ->
            val targetValue = if (segment.status == SegmentStatus.KEEP) 1f else 0f
            launch {
                animatable.animateTo(targetValue, animationSpec)
            }
        }
    }

    // Transformable state for zoom and pan
    val transformableState = rememberTransformableState { zoomChange, panChange, _ ->
        scale = (scale * zoomChange).coerceIn(0.5f, 10f)
        offsetX = (offsetX + panChange.x)
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .transformable(state = transformableState)
            .pointerInput(state.samples.size, scale, offsetX) {
                detectTapGestures { tapOffset ->
                    // Convert tap position to sample index
                    val canvasWidth = size.width.toFloat()
                    val visibleWidth = canvasWidth / scale
                    val visibleStartX = -offsetX / scale
                    val tapXNormalized = (tapOffset.x / scale - offsetX / scale) / canvasWidth
                    val sampleIndex = (tapXNormalized * state.samples.size).toInt()
                        .coerceIn(0, state.samples.lastIndex)

                    onSegmentTap(sampleIndex)
                }
            }
    ) {
        val canvasWidth = size.width
        val canvasHeight = size.height

        // Draw background
        if (backgroundColor != Color.Transparent) {
            drawRect(
                color = backgroundColor,
                size = size
            )
        }

        // Calculate visible range based on zoom and pan
        val visibleWidth = canvasWidth / scale
        val visibleStartX = max(0f, -offsetX / scale)
        val visibleEndX = min(canvasWidth, visibleStartX + visibleWidth)

        // Draw waveform segments
        state.segments.forEach { segment ->
            val animatedValue = animatedSegmentStates[segment]?.value ?: 1f
            drawWaveformSegment(
                samples = state.samples,
                segment = segment,
                canvasWidth = canvasWidth,
                canvasHeight = canvasHeight,
                scale = scale,
                offsetX = offsetX,
                keepColor = keepColor,
                deleteColor = deleteColor,
                animationProgress = animatedValue
            )
        }

        // Draw playback position indicator
        if (state.playbackPosition > 0f) {
            drawPlaybackIndicator(
                position = state.playbackPosition,
                canvasWidth = canvasWidth,
                canvasHeight = canvasHeight,
                scale = scale,
                offsetX = offsetX,
                color = playbackIndicatorColor
            )
        }
    }
}

/**
 * Draws a single waveform segment with animated color transition.
 */
private fun DrawScope.drawWaveformSegment(
    samples: List<Float>,
    segment: WaveformSegment,
    canvasWidth: Float,
    canvasHeight: Float,
    scale: Float,
    offsetX: Float,
    keepColor: Color,
    deleteColor: Color,
    animationProgress: Float
) {
    val samplesPerPixel = max(1f, samples.size / (canvasWidth * scale))
    val centerY = canvasHeight / 2

    // Interpolate color based on animation progress
    val color = if (animationProgress > 0.5f) {
        // Transitioning to KEEP (green)
        val t = (animationProgress - 0.5f) * 2
        Color(
            red = deleteColor.red + (keepColor.red - deleteColor.red) * t,
            green = deleteColor.green + (keepColor.green - deleteColor.green) * t,
            blue = deleteColor.blue + (keepColor.blue - deleteColor.blue) * t,
            alpha = 1f
        )
    } else {
        // Transitioning to DELETE (red)
        val t = animationProgress * 2
        Color(
            red = deleteColor.red + (keepColor.red - deleteColor.red) * t,
            green = deleteColor.green + (keepColor.green - deleteColor.green) * t,
            blue = deleteColor.blue + (keepColor.blue - deleteColor.blue) * t,
            alpha = 1f
        )
    }

    // Apply gradient for visual depth
    val brush = Brush.verticalGradient(
        colors = listOf(
            color.copy(alpha = 0.8f),
            color,
            color.copy(alpha = 0.8f)
        ),
        startY = 0f,
        endY = canvasHeight
    )

    // Draw waveform bars for this segment
    for (i in segment.startIndex until segment.endIndex) {
        val x = (i.toFloat() / samples.size * canvasWidth * scale) + offsetX

        // Only draw bars that are visible
        if (x < -10 || x > canvasWidth + 10) continue

        val amplitude = samples[i]
        val barHeight = amplitude * canvasHeight * 0.8f
        val barWidth = max(1f, canvasWidth * scale / samples.size)

        // Draw the amplitude bar
        drawRect(
            brush = brush,
            topLeft = Offset(x, centerY - barHeight / 2),
            size = Size(barWidth, barHeight)
        )
    }
}

/**
 * Draws the playback position indicator line.
 */
private fun DrawScope.drawPlaybackIndicator(
    position: Float,
    canvasWidth: Float,
    canvasHeight: Float,
    scale: Float,
    offsetX: Float,
    color: Color
) {
    val x = (position * canvasWidth * scale) + offsetX

    // Only draw if visible
    if (x >= 0 && x <= canvasWidth) {
        // Draw the indicator line
        drawLine(
            color = color,
            start = Offset(x, 0f),
            end = Offset(x, canvasHeight),
            strokeWidth = 3.dp.toPx()
        )

        // Draw a circle at the top for better visibility
        drawCircle(
            color = color,
            radius = 6.dp.toPx(),
            center = Offset(x, 6.dp.toPx())
        )
    }
}

/**
 * Loading state view.
 */
@Composable
private fun WaveformLoadingView(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator()
    }
}

/**
 * Error state view.
 */
@Composable
private fun WaveformErrorView(error: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "Error loading waveform: $error",
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Empty state view.
 */
@Composable
private fun WaveformEmptyView(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "No waveform data",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Preview for WaveformView with sample data.
 */
@Preview(showBackground = true)
@Composable
private fun WaveformViewPreview() {
    // Generate sample waveform data
    val sampleData = List(200) { index ->
        val normalized = index / 200f
        (kotlin.math.sin(normalized * 10 * kotlin.math.PI) * 0.5f + 0.5f).toFloat()
    }

    val segments = listOf(
        WaveformSegment(0, 50, SegmentStatus.KEEP),
        WaveformSegment(50, 100, SegmentStatus.DELETE),
        WaveformSegment(100, 150, SegmentStatus.KEEP),
        WaveformSegment(150, 200, SegmentStatus.DELETE)
    )

    val state = WaveformState(
        samples = sampleData,
        segments = segments,
        playbackPosition = 0.3f,
        durationMs = 10000L
    )

    MaterialTheme {
        Box(modifier = Modifier.padding(16.dp)) {
            WaveformView(
                state = state,
                onSegmentTap = { }
            )
        }
    }
}

/**
 * Preview for loading state.
 */
@Preview(showBackground = true)
@Composable
private fun WaveformViewLoadingPreview() {
    MaterialTheme {
        Box(modifier = Modifier.padding(16.dp)) {
            WaveformView(
                state = WaveformState.loading(),
                onSegmentTap = { }
            )
        }
    }
}

/**
 * Preview for error state.
 */
@Preview(showBackground = true)
@Composable
private fun WaveformViewErrorPreview() {
    MaterialTheme {
        Box(modifier = Modifier.padding(16.dp)) {
            WaveformView(
                state = WaveformState.error("Failed to load audio file"),
                onSegmentTap = { }
            )
        }
    }
}
