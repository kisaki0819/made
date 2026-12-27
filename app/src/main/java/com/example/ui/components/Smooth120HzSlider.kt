package com.example.ui.components

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.view.Display
import android.view.View
import android.view.Window
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import com.example.ui.theme.TechMonoFontFamily
import kotlin.math.roundToInt

/**
 * Global composition local carrying the user's 120Hz high-refresh-rate preference
 * so every ModalBottomSheet, AlertDialog, and overlay automatically applies 120Hz.
 */
val LocalHighRefreshRateEnabled = compositionLocalOf { true }

/**
 * Applies the screen's maximum supported refresh rate (e.g., 120Hz / 144Hz) to any Android Window
 * — including main Activity windows, ModalBottomSheet popup windows, and AlertDialog windows!
 */
fun applyHighRefreshRateToWindow(context: Context, window: Window?, enabled: Boolean = true) {
    if (window == null) return
    runCatching {
        val dm = context.getSystemService(DisplayManager::class.java)
        val display = dm?.getDisplay(Display.DEFAULT_DISPLAY) ?: return
        val currentMode = display.mode
        val lp = window.attributes
        if (enabled) {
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
        // Request maximum frame rate hint on the decor view surface as well (Android 15+)
        if (enabled && Build.VERSION.SDK_INT >= 35) {
            runCatching {
                window.decorView.requestedFrameRate = View.REQUESTED_FRAME_RATE_CATEGORY_HIGH
            }
        }
    }
}

/**
 * Call inside ANY ModalBottomSheet or AlertDialog content so that the popup dialog window itself
 * runs at native 120Hz instead of dropping back to 60Hz on Android!
 */
@Composable
fun HighRefreshRateModalEffect(enabled: Boolean = LocalHighRefreshRateEnabled.current) {
    val context = LocalContext.current
    val view = LocalView.current
    LaunchedEffect(view, enabled) {
        val dialogWindow = (view.parent as? DialogWindowProvider)?.window
        applyHighRefreshRateToWindow(context, dialogWindow, enabled)
    }
}

/**
 * Zero-jank, native 120Hz GPU-drawn slider designed specifically for high-refresh-rate screens.
 *
 * Unlike Material 3's default Slider (which triggers full parent recompositions + DataStore writes
 * on every single touch event and causes stutter on 120Hz displays):
 * - Captures raw pointer events directly in `awaitEachGesture` at full 120Hz/240Hz touch sampling rate
 * - Draws track, glowing fill, and reactive thumb purely inside `Canvas` (Draw phase only — 0 layout passes!)
 * - Supports instant smooth visual preview while dragging and commits final value on release
 * - Safely resets drag state in `finally` even if a parent scroll container cancels the gesture
 */
@Composable
fun Smooth120HzSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    onValueChangePreview: (Float) -> Unit = {},
    onValueChangeFinished: (Float) -> Unit,
    modifier: Modifier = Modifier,
    steps: Int = 0,
    activeTrackColor: Color = MaterialTheme.colorScheme.primary,
    inactiveTrackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    thumbColor: Color = Color.White,
    thumbInnerDotColor: Color = activeTrackColor,
    trackHeight: Dp = 6.dp
) {
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val externalFraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)

    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(externalFraction) }

    val latestRange by rememberUpdatedState(valueRange)
    val latestSteps by rememberUpdatedState(steps)
    val latestPreview by rememberUpdatedState(onValueChangePreview)
    val latestFinish by rememberUpdatedState(onValueChangeFinished)

    fun quantize(rawFrac: Float): Float {
        val clamped = rawFrac.coerceIn(0f, 1f)
        val s = latestSteps
        return if (s > 0) {
            val intervals = s + 1
            (clamped * intervals).roundToInt().toFloat() / intervals.toFloat()
        } else {
            clamped
        }
    }

    fun fractionToValue(frac: Float): Float {
        return latestRange.start + frac * (latestRange.endInclusive - latestRange.start)
    }

    val displayFraction = if (isDragging) dragFraction else externalFraction

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp) // Guaranteed >= 48dp accessible touch target
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val horizontalPadPx = 12.dp.toPx()
                    val usableWidth = (size.width - horizontalPadPx * 2f).coerceAtLeast(1f)

                    fun calcFraction(x: Float): Float {
                        return quantize((x - horizontalPadPx) / usableWidth)
                    }

                    isDragging = true
                    try {
                        var currentFrac = calcFraction(down.position.x)
                        dragFraction = currentFrac
                        latestPreview(fractionToValue(currentFrac))
                        down.consume()

                        var tracking = true
                        while (tracking) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                            if (change == null || !change.pressed) {
                                tracking = false
                            } else {
                                val nextFrac = calcFraction(change.position.x)
                                if (nextFrac != currentFrac) {
                                    currentFrac = nextFrac
                                    dragFraction = currentFrac
                                    latestPreview(fractionToValue(currentFrac))
                                }
                                change.consume()
                            }
                        }

                        latestFinish(fractionToValue(currentFrac))
                    } finally {
                        isDragging = false
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp)
        ) {
            val padPx = 12.dp.toPx()
            val trackH = trackHeight.toPx()
            val centerY = size.height / 2f
            val trackStart = padPx
            val trackEnd = (size.width - padPx).coerceAtLeast(trackStart + 1f)
            val trackWidth = trackEnd - trackStart
            val thumbX = trackStart + trackWidth * displayFraction

            // Inactive background rail
            drawRoundRect(
                color = inactiveTrackColor,
                topLeft = Offset(trackStart, centerY - trackH / 2f),
                size = Size(trackWidth, trackH),
                cornerRadius = CornerRadius(trackH / 2f, trackH / 2f)
            )

            // Active glowing gradient rail
            val activeW = (thumbX - trackStart).coerceAtLeast(0f)
            if (activeW > 0.5f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            activeTrackColor.copy(alpha = 0.85f),
                            activeTrackColor
                        ),
                        startX = trackStart,
                        endX = thumbX
                    ),
                    topLeft = Offset(trackStart, centerY - trackH / 2f),
                    size = Size(activeW, trackH),
                    cornerRadius = CornerRadius(trackH / 2f, trackH / 2f)
                )
            }

            // Soft 120Hz halo when actively dragging
            val thumbRadius = if (isDragging) 11.dp.toPx() else 9.dp.toPx()
            if (isDragging) {
                drawCircle(
                    color = activeTrackColor.copy(alpha = 0.28f),
                    radius = 19.dp.toPx(),
                    center = Offset(thumbX, centerY)
                )
            }

            // Crisp outer thumb + accent inner core
            drawCircle(
                color = thumbColor,
                radius = thumbRadius,
                center = Offset(thumbX, centerY)
            )
            drawCircle(
                color = thumbInnerDotColor,
                radius = thumbRadius * 0.42f,
                center = Offset(thumbX, centerY)
            )
        }
    }
}

/**
 * Convenience wrapper for settings sheets: updates the displayed numeric badge smoothly at 120Hz
 * in local state while dragging, and only writes to DataStore once the finger lifts (zero stutter!).
 */
@Composable
fun Smooth120HzLabeledSlider(
    title: String,
    subtitle: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    valueFormatter: (Float) -> String,
    onCommit: (Float) -> Unit,
    modifier: Modifier = Modifier,
    steps: Int = 0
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
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = valueFormatter(previewValue),
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = TechMonoFontFamily),
                color = MaterialTheme.colorScheme.primary
            )
        }
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Smooth120HzSlider(
            value = previewValue,
            valueRange = valueRange,
            steps = steps,
            onValueChangePreview = { previewValue = it },
            onValueChangeFinished = { finalVal ->
                previewValue = finalVal
                onCommit(finalVal)
            }
        )
    }
}
