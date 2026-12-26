package com.example.ui.components

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.view.Display
import android.view.Window
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import com.example.ui.theme.TechMonoFontFamily

/**
 * Applies the device's highest native refresh rate (e.g. 120Hz / 144Hz) directly to ModalBottomSheet
 * or Dialog windows. Without this, Android often drops Compose modal dialogs back to 60Hz even when
 * the host Activity window requests 120Hz.
 */
@Composable
fun HighRefreshRateModalEffect(enabled: Boolean = true) {
    val view = LocalView.current
    val context = LocalContext.current
    LaunchedEffect(view, enabled) {
        val window = (view.parent as? DialogWindowProvider)?.window ?: return@LaunchedEffect
        applyHighRefreshRateToWindow(context, window, enabled)
    }
}

fun applyHighRefreshRateToWindow(context: Context, window: Window, highRefresh: Boolean) {
    runCatching {
        val dm = context.getSystemService(DisplayManager::class.java)
        val display = dm?.getDisplay(Display.DEFAULT_DISPLAY) ?: return
        val currentMode = display.mode
        val lp = window.attributes
        if (highRefresh) {
            val bestMode = display.supportedModes
                .filter { it.physicalWidth == currentMode.physicalWidth && it.physicalHeight == currentMode.physicalHeight }
                .maxByOrNull { it.refreshRate }
            if (bestMode != null) {
                lp.preferredDisplayModeId = bestMode.modeId
                lp.preferredRefreshRate = bestMode.refreshRate
            } else {
                lp.preferredRefreshRate = 120f
            }
            if (Build.VERSION.SDK_INT >= 35) {
                window.frameRateBoostOnTouchEnabled = true
            }
        } else {
            lp.preferredDisplayModeId = 0
            lp.preferredRefreshRate = 0f
        }
        window.attributes = lp
    }
}

/**
 * Zero-jank, GPU-accelerated 120Hz slider.
 *
 * Key optimizations over stock Material Slider inside heavy screens/sheets:
 * 1. Zero touch-slop delay: responds immediately on the first touch-down frame at native 120Hz VSync.
 * 2. Isolated drag state: keeps drag value strictly local inside the Canvas draw pass so dragging
 *    never triggers expensive DataStore disk writes, MaterialTheme rebuilds, or full-screen recompositions.
 * 3. Commits final value cleanly on release via [onValueChangeFinished], while allowing ultra-lightweight
 *    real-time preview labels via [onValueChangePreview].
 * 4. Preserves a full 48.dp accessible touch target height.
 */
@Composable
fun Smooth120HzSlider(
    value: Float,
    onValueChangeFinished: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    modifier: Modifier = Modifier,
    onValueChangePreview: ((Float) -> Unit)? = null,
    activeTrackColor: Color = MaterialTheme.colorScheme.primary,
    inactiveTrackColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f),
    thumbColor: Color = MaterialTheme.colorScheme.primary,
    thumbInnerDotColor: Color = Color.White,
    trackHeight: Dp = 6.dp,
    thumbRadius: Dp = 10.dp
) {
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    var isDragging by remember { mutableStateOf(false) }
    var internalValue by remember { mutableFloatStateOf(value.coerceIn(valueRange.start, valueRange.endInclusive)) }

    val latestPreview by rememberUpdatedState(onValueChangePreview)
    val latestFinish by rememberUpdatedState(onValueChangeFinished)
    val latestRange by rememberUpdatedState(valueRange)

    LaunchedEffect(value, isDragging) {
        if (!isDragging) {
            internalValue = value.coerceIn(valueRange.start, valueRange.endInclusive)
        }
    }

    val pressScale by animateFloatAsState(
        targetValue = if (isDragging) 1.24f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "slider_thumb_scale"
    )
    val haloAlpha by animateFloatAsState(
        targetValue = if (isDragging) 0.28f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "slider_halo_alpha"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .semantics {
                setProgress { target ->
                    val clamped = target.coerceIn(latestRange.start, latestRange.endInclusive)
                    internalValue = clamped
                    latestPreview?.invoke(clamped)
                    latestFinish(clamped)
                    true
                }
            }
            .pointerInput(valueRange.start, valueRange.endInclusive) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val padPx = thumbRadius.toPx() * 1.4f
                    val usableWidth = (size.width - padPx * 2f).coerceAtLeast(1f)

                    fun updateFromX(x: Float) {
                        val frac = ((x - padPx) / usableWidth).coerceIn(0f, 1f)
                        val mapped = latestRange.start + frac * (latestRange.endInclusive - latestRange.start)
                        internalValue = mapped
                        latestPreview?.invoke(mapped)
                    }

                    isDragging = true
                    down.consume()
                    updateFromX(down.position.x)

                    var pointerId = down.id
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == pointerId } ?: event.changes.firstOrNull()
                        if (change == null || !change.pressed) {
                            break
                        }
                        if (change.position != change.previousPosition) {
                            change.consume()
                            updateFromX(change.position.x)
                        }
                        pointerId = change.id
                    }

                    isDragging = false
                    latestFinish(internalValue)
                }
            }
    ) {
        val padPx = thumbRadius.toPx() * 1.4f
        val usableWidth = (size.width - padPx * 2f).coerceAtLeast(1f)
        val centerY = size.height / 2f
        val fraction = ((internalValue - valueRange.start) / span).coerceIn(0f, 1f)
        val thumbX = padPx + usableWidth * fraction
        val trackH = trackHeight.toPx()
        val cornerR = CornerRadius(trackH / 2f, trackH / 2f)

        // Inactive track background
        drawRoundRect(
            color = inactiveTrackColor,
            topLeft = Offset(padPx, centerY - trackH / 2f),
            size = Size(usableWidth, trackH),
            cornerRadius = cornerR
        )

        // Active filled track
        if (thumbX > padPx) {
            drawLine(
                color = activeTrackColor,
                start = Offset(padPx, centerY),
                end = Offset(thumbX, centerY),
                strokeWidth = trackH,
                cap = StrokeCap.Round
            )
        }

        // Touch halo glow (120Hz spring)
        val r = thumbRadius.toPx() * pressScale
        if (haloAlpha > 0.01f) {
            drawCircle(
                color = thumbColor.copy(alpha = haloAlpha),
                radius = r * 1.85f,
                center = Offset(thumbX, centerY)
            )
        }

        // Outer thumb ring
        drawCircle(
            color = thumbColor,
            radius = r,
            center = Offset(thumbX, centerY)
        )

        // Crisp center dot for tactile precision
        drawCircle(
            color = thumbInnerDotColor,
            radius = r * 0.42f,
            center = Offset(thumbX, centerY)
        )
    }
}

/**
 * Self-contained labeled 120Hz settings slider.
 * Updates only the small numeric readout at 120fps while dragging, and persists via [onCommit]
 * once the user releases the thumb — eliminating full-screen theme/DataStore stutter.
 */
@Composable
fun Smooth120HzLabeledSlider(
    title: String,
    subtitle: String? = null,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    valueFormatter: (Float) -> String,
    onCommit: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var previewValue by remember(value) { mutableFloatStateOf(value.coerceIn(valueRange.start, valueRange.endInclusive)) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                text = valueFormatter(previewValue),
                fontFamily = TechMonoFontFamily,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Smooth120HzSlider(
            value = value,
            valueRange = valueRange,
            onValueChangePreview = { previewValue = it },
            onValueChangeFinished = { finalVal ->
                previewValue = finalVal
                onCommit(finalVal)
            }
        )
    }
}
