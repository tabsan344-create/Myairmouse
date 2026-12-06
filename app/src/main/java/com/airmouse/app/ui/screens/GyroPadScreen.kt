package com.airmouse.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.rounded.Adjust
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.airmouse.app.hid.HidConnectionState
import com.airmouse.app.ui.AirMouseUiState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

private enum class GyroPadGestureMode {
    CURSOR,
    SWIPE
}

@Composable
fun GyroPadScreen(
    uiState: AirMouseUiState,
    onOpenBluetooth: () -> Unit,
    onReconnect: () -> Unit,
    onTogglePause: (Boolean) -> Unit,
    onRecenter: () -> Unit,
    onLeftClick: () -> Unit,
    onRightPressChanged: (Boolean) -> Unit,
    onTouchCursorDelta: (Int, Int) -> Unit,
    onScrollWheel: (Int) -> Unit,
    onHorizontalScrollWheel: (Int) -> Unit,
    onZoomWheel: (Int) -> Unit,
    onToggleLaser: () -> Unit,
    onGyroTouchEngaged: (Boolean) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val bt = uiState.bluetooth
    val pointer = uiState.pointer
    val isConnected = uiState.isConnected
    val coroutineScope = rememberCoroutineScope()

    var gestureMode by remember { mutableStateOf(GyroPadGestureMode.CURSOR) }
    var touchOrbPos by remember { mutableStateOf<Offset?>(null) }
    var pinchPointA by remember { mutableStateOf<Offset?>(null) }
    var pinchPointB by remember { mutableStateOf<Offset?>(null) }
    var ripplePos by remember { mutableStateOf<Offset?>(null) }
    var swipeLineStart by remember { mutableStateOf<Offset?>(null) }
    var swipeLineEnd by remember { mutableStateOf<Offset?>(null) }
    var statusFeedback by remember { mutableStateOf<String?>(null) }
    var feedbackSeq by remember { mutableLongStateOf(0L) }
    var laserHighlight by remember { mutableStateOf(false) }

    var lastTapTime by remember { mutableLongStateOf(0L) }
    var lastTapPos by remember { mutableStateOf(Offset.Zero) }
    var engageGyroJob by remember { mutableStateOf<Job?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            engageGyroJob?.cancel()
            onGyroTouchEngaged(false)
        }
    }

    LaunchedEffect(feedbackSeq) {
        if (feedbackSeq > 0L) {
            delay(650L)
            ripplePos = null
            swipeLineStart = null
            swipeLineEnd = null
            statusFeedback = null
        }
    }

    val cursorSens = ((uiState.settings.horizontalSensitivity + uiState.settings.verticalSensitivity) / 2f)
        .coerceIn(0.25f, 3.5f)
    val scrollSens = uiState.settings.scrollSensitivity.coerceIn(0.25f, 3.0f)
    val density = LocalDensity.current
    val swipeSlopPx = with(density) { 8.dp.toPx() }
    val cursorCancelSlopPx = with(density) { 8.dp.toPx() }
    val cursorSwipeLockPx = with(density) { 12.dp.toPx() }
    val scrollNotchPx = with(density) { 22.dp.toPx() } / scrollSens
    val tapSlopPx = with(density) { 12.dp.toPx() }
    val doubleTapRadiusPx = with(density) { 42.dp.toPx() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Compact Top Status Bar
        Surface(
            color = colors.surface,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, colors.outline)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (isConnected) {
                            Icons.Rounded.BluetoothConnected
                        } else {
                            Icons.Rounded.Bluetooth
                        },
                        contentDescription = null,
                        tint = if (isConnected) colors.secondary else colors.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = when (bt.connectionState) {
                                HidConnectionState.CONNECTED -> bt.connectedDeviceName ?: "Connected"
                                HidConnectionState.CONNECTING -> "Connecting..."
                                HidConnectionState.DISCONNECTING -> "Disconnecting..."
                                HidConnectionState.DISCONNECTED -> "Not Connected"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isConnected) colors.secondary else colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (pointer.isPaused) "Gyro Paused" else "Gyro + Touch Pad",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!isConnected) {
                        Button(
                            onClick = {
                                if (bt.pairedDevices.isNotEmpty() && bt.isBluetoothEnabled) {
                                    onReconnect()
                                } else {
                                    onOpenBluetooth()
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("Connect", fontSize = 12.sp)
                        }
                    }

                    FilledTonalButton(
                        onClick = {
                            laserHighlight = !laserHighlight
                            onToggleLaser()
                        },
                        enabled = isConnected,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = if (laserHighlight) Color(0xFFDC2626) else colors.surfaceVariant,
                            contentColor = if (laserHighlight) Color.White else colors.onSurface
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Adjust,
                            contentDescription = "PowerPoint Laser",
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Laser", fontSize = 11.sp)
                    }

                    FilledTonalButton(
                        onClick = { onTogglePause(!pointer.isPaused) },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = if (pointer.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            contentDescription = "Pause",
                            modifier = Modifier.size(15.dp)
                        )
                    }

                    Button(
                        onClick = onRecenter,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primaryContainer,
                            contentColor = colors.onPrimaryContainer
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CenterFocusStrong,
                            contentDescription = "Recenter",
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }

        // Almost Full-Screen Virtual Wrist Gyroscope & Multi-Touch Surface
        Surface(
            color = Color(0xFF070D19),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(
                width = if (ripplePos != null || pointer.isActivelySteering) 2.dp else 1.dp,
                color = when {
                    ripplePos != null -> Color(0xFFEF4444)
                    pointer.isActivelySteering -> Color(0xFF38BDF8)
                    else -> colors.outline
                }
            ),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(20.dp))
                .pointerInput(gestureMode, cursorSens, scrollSens) {
                    awaitEachGesture {
                        val firstDown = awaitFirstDown(requireUnconsumed = false)
                        val downTime = System.currentTimeMillis()
                        val downPos = firstDown.position
                        var lastPos = downPos
                        var maxDist = 0f
                        var hadMultiTouch = false
                        var steeringStarted = false
                        var swipeDetectedInCursorMode = false
                        var cursorSwipeStepsSent = 0
                        var lockedScrollAxis: Char? = null
                        var prevPinchDist = -1f
                        var pinchAccum = 0f
                        var touchAccumX = 0f
                        var touchAccumY = 0f
                        var scrollAccumX = 0f
                        var scrollAccumY = 0f

                        engageGyroJob?.cancel()
                        if (gestureMode == GyroPadGestureMode.CURSOR) {
                            engageGyroJob = coroutineScope.launch {
                                delay(165L)
                                if (!swipeDetectedInCursorMode && maxDist < cursorCancelSlopPx) {
                                    steeringStarted = true
                                    onGyroTouchEngaged(true)
                                }
                            }
                        } else {
                            onGyroTouchEngaged(false)
                        }

                        do {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }

                            if (pressed.size >= 2) {
                                hadMultiTouch = true
                                engageGyroJob?.cancel()
                                onGyroTouchEngaged(false)
                                touchOrbPos = null
                                val p1 = pressed[0].position
                                val p2 = pressed[1].position
                                pinchPointA = p1
                                pinchPointB = p2
                                val dist = hypot(p2.x - p1.x, p2.y - p1.y)

                                if (prevPinchDist > 12f) {
                                    val ratio = dist / prevPinchDist
                                    pinchAccum += (ratio - 1f) * 8f
                                    val steps = pinchAccum.toInt()
                                    if (steps != 0) {
                                        pinchAccum -= steps
                                        onZoomWheel(steps.coerceIn(-4, 4))
                                        statusFeedback = if (steps > 0) "ZOOM IN (Ctrl+Wheel)" else "ZOOM OUT (Ctrl+Wheel)"
                                        feedbackSeq++
                                    }
                                }
                                prevPinchDist = dist
                                pressed.forEach { it.consume() }
                            } else if (pressed.size == 1 && !hadMultiTouch) {
                                prevPinchDist = -1f
                                pinchPointA = null
                                pinchPointB = null

                                val change = pressed[0]
                                val curPos = change.position
                                val totalDx = curPos.x - downPos.x
                                val totalDy = curPos.y - downPos.y
                                val distFromDown = hypot(totalDx, totalDy)
                                if (distFromDown > maxDist) maxDist = distFromDown

                                val stepDx = curPos.x - lastPos.x
                                val stepDy = curPos.y - lastPos.y
                                lastPos = curPos
                                val elapsed = System.currentTimeMillis() - downTime

                                if (gestureMode == GyroPadGestureMode.SWIPE) {
                                    if (lockedScrollAxis == null && distFromDown >= swipeSlopPx) {
                                        lockedScrollAxis = if (abs(totalDx) >= abs(totalDy)) 'H' else 'V'
                                    }
                                    when (lockedScrollAxis) {
                                        'H' -> {
                                            scrollAccumX += stepDx / scrollNotchPx
                                            val hSteps = scrollAccumX.toInt()
                                            if (hSteps != 0) {
                                                scrollAccumX -= hSteps
                                                onHorizontalScrollWheel(hSteps.coerceIn(-8, 8))
                                            }
                                        }
                                        'V' -> {
                                            scrollAccumY += stepDy / scrollNotchPx
                                            val vSteps = scrollAccumY.toInt()
                                            if (vSteps != 0) {
                                                scrollAccumY -= vSteps
                                                onScrollWheel(-vSteps.coerceIn(-8, 8))
                                            }
                                        }
                                    }
                                    touchOrbPos = curPos
                                } else {
                                    if (!steeringStarted && !swipeDetectedInCursorMode && distFromDown >= cursorCancelSlopPx && elapsed < 190L) {
                                        engageGyroJob?.cancel()
                                        onGyroTouchEngaged(false)
                                    }

                                    // Crisp initial stroke (< 190ms, >= 12dp) locks into smooth axis-locked scroll
                                    if (!steeringStarted && !swipeDetectedInCursorMode && elapsed < 190L && distFromDown >= cursorSwipeLockPx) {
                                        swipeDetectedInCursorMode = true
                                        engageGyroJob?.cancel()
                                        onGyroTouchEngaged(false)
                                        lockedScrollAxis = if (abs(totalDx) >= abs(totalDy)) 'H' else 'V'
                                        if (lockedScrollAxis == 'H') {
                                            scrollAccumX += (totalDx - stepDx) / scrollNotchPx
                                        } else {
                                            scrollAccumY += (totalDy - stepDy) / scrollNotchPx
                                        }
                                    }

                                    if (swipeDetectedInCursorMode) {
                                        when (lockedScrollAxis) {
                                            'H' -> {
                                                scrollAccumX += stepDx / scrollNotchPx
                                                val hSteps = scrollAccumX.toInt()
                                                if (hSteps != 0) {
                                                    scrollAccumX -= hSteps
                                                    onHorizontalScrollWheel(hSteps.coerceIn(-8, 8))
                                                    cursorSwipeStepsSent += abs(hSteps)
                                                }
                                            }
                                            'V' -> {
                                                scrollAccumY += stepDy / scrollNotchPx
                                                val vSteps = scrollAccumY.toInt()
                                                if (vSteps != 0) {
                                                    scrollAccumY -= vSteps
                                                    onScrollWheel(-vSteps.coerceIn(-8, 8))
                                                    cursorSwipeStepsSent += abs(vSteps)
                                                }
                                            }
                                        }
                                        touchOrbPos = curPos
                                    } else if (steeringStarted || elapsed >= 190L) {
                                        if (!steeringStarted) {
                                            steeringStarted = true
                                            onGyroTouchEngaged(true)
                                        }
                                        touchAccumX += stepDx * cursorSens * 0.72f
                                        touchAccumY += stepDy * cursorSens * 0.72f
                                        val sendDx = touchAccumX.toInt()
                                        val sendDy = touchAccumY.toInt()
                                        if (sendDx != 0 || sendDy != 0) {
                                            touchAccumX -= sendDx
                                            touchAccumY -= sendDy
                                            onTouchCursorDelta(sendDx, sendDy)
                                        }
                                        touchOrbPos = curPos
                                    }
                                }
                                change.consume()
                            }
                        } while (pressed.isNotEmpty())

                        engageGyroJob?.cancel()
                        onGyroTouchEngaged(false)
                        touchOrbPos = null
                        pinchPointA = null
                        pinchPointB = null

                        if (!hadMultiTouch) {
                            val now = System.currentTimeMillis()
                            val elapsed = now - downTime
                            val dx = lastPos.x - downPos.x
                            val dy = lastPos.y - downPos.y

                            // Double click anywhere -> Left Click (single click does NOT trigger Left Click)
                            if (maxDist < tapSlopPx && elapsed < 340L) {
                                val withinTime = lastTapTime > 0L && (now - lastTapTime) <= 380L
                                val withinRadius = hypot(
                                    lastPos.x - lastTapPos.x,
                                    lastPos.y - lastTapPos.y
                                ) < doubleTapRadiusPx

                                if (withinTime && withinRadius) {
                                    lastTapTime = 0L
                                    onLeftClick()
                                    ripplePos = lastPos
                                    statusFeedback = "LEFT CLICK (2× TAP)"
                                    feedbackSeq++
                                } else {
                                    lastTapTime = now
                                    lastTapPos = lastPos
                                }
                            } else {
                                lastTapTime = 0L
                                if (swipeDetectedInCursorMode) {
                                    swipeLineStart = downPos
                                    swipeLineEnd = lastPos
                                    if (lockedScrollAxis == 'H') {
                                        if (cursorSwipeStepsSent == 0 && abs(dx) >= cursorSwipeLockPx) {
                                            val hSteps = (abs(dx) / scrollNotchPx).roundToInt().coerceIn(1, 4)
                                            onHorizontalScrollWheel(if (dx > 0f) hSteps else -hSteps)
                                        }
                                        statusFeedback = if (dx >= 0f) "SCROLL RIGHT" else "SCROLL LEFT"
                                    } else {
                                        if (cursorSwipeStepsSent == 0 && abs(dy) >= cursorSwipeLockPx) {
                                            val vSteps = (abs(dy) / scrollNotchPx).roundToInt().coerceIn(1, 4)
                                            onScrollWheel(if (dy < 0f) vSteps else -vSteps)
                                        }
                                        statusFeedback = if (dy < 0f) "SCROLL UP" else "SCROLL DOWN"
                                    }
                                    feedbackSeq++
                                }
                            }
                        }
                    }
                }
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val gridColor = Color(0xFF1E293B)

                    drawLine(
                        color = gridColor,
                        start = Offset(0f, cy),
                        end = Offset(size.width, cy),
                        strokeWidth = 2f
                    )
                    drawLine(
                        color = gridColor,
                        start = Offset(cx, 0f),
                        end = Offset(cx, size.height),
                        strokeWidth = 2f
                    )

                    val minDim = minOf(size.width, size.height)
                    drawCircle(
                        color = gridColor,
                        radius = minDim * 0.22f,
                        center = Offset(cx, cy),
                        style = Stroke(width = 2f)
                    )
                    drawCircle(
                        color = gridColor,
                        radius = minDim * 0.40f,
                        center = Offset(cx, cy),
                        style = Stroke(
                            width = 2f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f))
                        )
                    )

                    // Thick Red Laser Dot Reticle at center or touch-steer spot
                    val laserCenter = touchOrbPos ?: Offset(cx, cy)
                    drawCircle(
                        color = Color(0x55EF4444),
                        radius = 34f,
                        center = laserCenter
                    )
                    drawCircle(
                        color = Color(0xFFFF1E1E),
                        radius = 18f,
                        center = laserCenter
                    )
                    drawCircle(
                        color = Color(0xFFFCA5A5),
                        radius = 6f,
                        center = laserCenter
                    )

                    // Double-click Left Click ripple
                    ripplePos?.let { pos ->
                        drawCircle(
                            color = Color(0xFFEF4444),
                            radius = 58f,
                            center = pos,
                            style = Stroke(width = 5f)
                        )
                        drawCircle(
                            color = Color(0x33EF4444),
                            radius = 58f,
                            center = pos
                        )
                    }

                    // Swipe trail
                    val s1 = swipeLineStart
                    val s2 = swipeLineEnd
                    if (s1 != null && s2 != null) {
                        drawLine(
                            color = Color(0xFF38BDF8),
                            start = s1,
                            end = s2,
                            strokeWidth = 7f,
                            cap = StrokeCap.Round
                        )
                    }

                    // Two-finger zoom pinch visualizer
                    val pA = pinchPointA
                    val pB = pinchPointB
                    if (pA != null && pB != null) {
                        drawLine(
                            color = Color(0xFF38BDF8),
                            start = pA,
                            end = pB,
                            strokeWidth = 5f
                        )
                        drawCircle(
                            color = Color(0xFF38BDF8),
                            radius = 36f,
                            center = pA,
                            style = Stroke(width = 4f)
                        )
                        drawCircle(
                            color = Color(0xFF38BDF8),
                            radius = 36f,
                            center = pB,
                            style = Stroke(width = 4f)
                        )
                    }
                }

                // Top-left live status badge
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(
                                color = if (isConnected) Color(0xFF34D399) else Color(0xFFF59E0B),
                                shape = CircleShape
                            )
                    )
                    Text(
                        text = statusFeedback ?: when {
                            gestureMode == GyroPadGestureMode.SWIPE -> "Touch Swipe Mode · Drag to Scroll"
                            pointer.isPaused -> "Gyro Paused"
                            pointer.isActivelySteering -> "Gyro Aiming Active · Tilt or Drag"
                            else -> "Hold finger on pad to move pointer (Walk-Safe)"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = when {
                            statusFeedback != null -> Color(0xFF38BDF8)
                            pointer.isActivelySteering -> Color(0xFF34D399)
                            else -> Color(0xFF94A3B8)
                        }
                    )
                }

                // Bottom gesture guide
                Surface(
                    color = Color(0xCC0F172A),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, Color(0xFF1E293B)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(10.dp)
                ) {
                    Text(
                        text = "Hold + Tilt/Drag: Move Cursor · Double-Tap: Left Click · Swipe: Scroll/Slide · 2-Finger Pinch: Zoom",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFCBD5E1),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }

        // Dedicated Zero-Lag Horizontal Scroll Strip
        HorizontalScrollStrip(
            scrollSensitivity = scrollSens,
            onHorizontalScrollWheel = onHorizontalScrollWheel
        )

        // Slim Bottom Quick Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = {
                    gestureMode = if (gestureMode == GyroPadGestureMode.CURSOR) {
                        GyroPadGestureMode.SWIPE
                    } else {
                        GyroPadGestureMode.CURSOR
                    }
                },
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.weight(1.1f)
            ) {
                Text(
                    text = if (gestureMode == GyroPadGestureMode.CURSOR) "Mode: Cursor" else "Mode: Swipe",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }

            OutlinedButton(
                onClick = { onZoomWheel(-2) },
                enabled = isConnected,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Rounded.ZoomOut, contentDescription = "Zoom Out", modifier = Modifier.size(16.dp))
            }

            OutlinedButton(
                onClick = { onZoomWheel(2) },
                enabled = isConnected,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Rounded.ZoomIn, contentDescription = "Zoom In", modifier = Modifier.size(16.dp))
            }

            Surface(
                color = colors.surface,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, colors.outline),
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            onRightPressChanged(true)
                            do {
                                val event = awaitPointerEvent()
                                val anyPressed = event.changes.any { it.pressed }
                            } while (anyPressed)
                            onRightPressChanged(false)
                        }
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "Right Click",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun HorizontalScrollStrip(
    scrollSensitivity: Float,
    onHorizontalScrollWheel: (Int) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val pxPerNotch = with(density) { 22.dp.toPx() } / scrollSensitivity.coerceIn(0.25f, 3.0f)
    var scrollAccum by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var lastDirection by remember { mutableIntStateOf(0) }

    Surface(
        color = if (isDragging) colors.surfaceVariant else colors.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = if (isDragging) 1.5.dp else 1.dp,
            color = if (isDragging) colors.primary else colors.outline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .pointerInput(pxPerNotch) {
                detectHorizontalDragGestures(
                    onDragStart = {
                        isDragging = true
                        scrollAccum = 0f
                    },
                    onDragEnd = {
                        isDragging = false
                        lastDirection = 0
                        scrollAccum = 0f
                    },
                    onDragCancel = {
                        isDragging = false
                        lastDirection = 0
                        scrollAccum = 0f
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        scrollAccum += dragAmount / pxPerNotch
                        val hSteps = scrollAccum.toInt()
                        if (hSteps != 0) {
                            scrollAccum -= hSteps
                            lastDirection = if (hSteps > 0) 1 else -1
                            onHorizontalScrollWheel(hSteps.coerceIn(-8, 8))
                        }
                    }
                )
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "◄",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (isDragging && lastDirection < 0) colors.primary else colors.onSurfaceVariant
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.SwapHoriz,
                    contentDescription = "Horizontal scroll",
                    tint = if (isDragging) colors.primary else colors.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "HORIZONTAL SCROLL",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isDragging) colors.primary else colors.onSurfaceVariant
                )
            }
            Text(
                text = "►",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (isDragging && lastDirection > 0) colors.primary else colors.onSurfaceVariant
            )
        }
    }
}
