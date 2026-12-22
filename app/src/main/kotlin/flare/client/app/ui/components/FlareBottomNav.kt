package flare.client.app.ui.components

import android.view.animation.OvershootInterpolator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.derivedStateOf
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.hazeBlur
import flare.client.app.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt
import android.os.Build
import flare.client.app.ui.theme.FlareTheme


tailrec fun android.content.Context.findActivity(): android.app.Activity? = when (this) {
    is android.app.Activity -> this
    is android.content.ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun Modifier.bottomNavSoftShadow(
    isDark: Boolean,
    cornersRadius: androidx.compose.ui.unit.Dp = 26.dp
): Modifier {
    if (isDark) return this
    return this.drawBehind {
        drawIntoCanvas { canvas ->
            val nativeCanvas = canvas.nativeCanvas
            
            
            val paintAmbient = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.TRANSPARENT
                setShadowLayer(
                    14.dp.toPx(),
                    0f,
                    4.dp.toPx(),
                    android.graphics.Color.argb(32, 0, 0, 0)
                )
            }
            nativeCanvas.drawRoundRect(
                0f,
                0f,
                size.width,
                size.height,
                cornersRadius.toPx(),
                cornersRadius.toPx(),
                paintAmbient
            )
            
            
            val paintSpot = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.TRANSPARENT
                setShadowLayer(
                    8.dp.toPx(),
                    0f,
                    6.dp.toPx(),
                    android.graphics.Color.argb(22, 0, 0, 0)
                )
            }
            nativeCanvas.drawRoundRect(
                0f,
                0f,
                size.width,
                size.height,
                cornersRadius.toPx(),
                cornersRadius.toPx(),
                paintSpot
            )
        }
    }
}







internal val NavPanelHeight = 56.dp
internal val NavPanelGap = 2.dp
internal val NavPanelCorner = 28.dp
internal const val NAV_TAB_COUNT = 4
// Sub-pixel threshold for normalized 0..1 edge fractions (default 0.01f snaps ~8-10px at end)
internal const val PILL_VISIBILITY_THRESHOLD = 0.0005f

internal fun resolveLiquidPillTargetTab(
    dragStartEdgeFrac: Float,
    finalDeltaFrac: Float,
    velocityPxPerSec: Float,
    containerSizePx: Float,
    densityPx: Float,
    tabCount: Int = NAV_TAB_COUNT
): Int {
    val tabSize = 1f / tabCount
    val startTab = ((dragStartEdgeFrac + tabSize / 2f) * tabCount).toInt().coerceIn(0, tabCount - 1)
    val fingerCenterFrac = (dragStartEdgeFrac + finalDeltaFrac + tabSize / 2f).coerceIn(0f, 1f)
    val velocityFracPerSec = velocityPxPerSec / containerSizePx
    val momentumOffset = (velocityFracPerSec * 0.03f).coerceIn(-0.12f, 0.12f)
    val projectedCenterFrac = (fingerCenterFrac + momentumOffset).coerceIn(0f, 1f)
    val projectedTab = (projectedCenterFrac * tabCount).toInt().coerceIn(0, tabCount - 1)
    val flingThresholdPx = 220f * densityPx
    // Advancing one tab on a quick flick so short swipes switch without holding the pill
    if (projectedTab == startTab && abs(velocityPxPerSec) >= flingThresholdPx) {
        val direction = if (velocityPxPerSec > 0f) 1 else -1
        return (startTab + direction).coerceIn(0, tabCount - 1)
    }
    return projectedTab
}

private fun animateLiquidPillEdges(
    scope: CoroutineScope,
    startFrac: Animatable<Float, AnimationVector1D>,
    endFrac: Animatable<Float, AnimationVector1D>,
    targetIndex: Int
) {
    val tabSize = 1f / NAV_TAB_COUNT
    val newStart = targetIndex * tabSize
    val newEnd = (targetIndex + 1) * tabSize
    val movingForward = (newStart + newEnd) >= (startFrac.value + endFrac.value)
    // High-damping staggered springs create smooth liquid stretch without end bounce
    val leadSpec = spring<Float>(
        dampingRatio = 0.92f,
        stiffness = 500f,
        visibilityThreshold = PILL_VISIBILITY_THRESHOLD
    )
    val trailSpec = spring<Float>(
        dampingRatio = 0.88f,
        stiffness = 260f,
        visibilityThreshold = PILL_VISIBILITY_THRESHOLD
    )
    scope.launch {
        launch { startFrac.animateTo(newStart, if (movingForward) trailSpec else leadSpec) }
        launch { endFrac.animateTo(newEnd, if (movingForward) leadSpec else trailSpec) }
    }
}

internal fun Modifier.navPanelRim(isDark: Boolean, shape: Shape): Modifier = drawWithCache {
    val strokeWidth = 0.75.dp.toPx()
    val innerSize = Size(
        width = (size.width - strokeWidth).coerceAtLeast(0f),
        height = (size.height - strokeWidth).coerceAtLeast(0f)
    )
    val outline = shape.createOutline(innerSize, layoutDirection, this)
    val stroke = Stroke(strokeWidth)
    val brush = glassRimBrush(isDark)

    onDrawWithContent {
        drawContent()
        withTransform({ translate(strokeWidth / 2f, strokeWidth / 2f) }) {
            drawOutline(outline, brush = brush, style = stroke)
        }
    }
}

internal fun Modifier.navPanelSurface(
    isDark: Boolean,
    isBlurEnabled: Boolean,
    hazeState: dev.chrisbanes.haze.HazeState?,
    panelShape: Shape,
    fallbackBgItem: Color,
    fallbackBgNavBar: Color
): Modifier = this
    .navPanelRim(isDark, panelShape)
    .flareGlass(
        isDark = isDark,
        radius = NavPanelCorner.value,
        intensity = 1.6f,
        index = 1.5f,
        glassHeight = 0.5f,
        thickness = 5f,
        hasOutline = false,
        rimIntensity = 0.2f
    )
    .then(
        if (isBlurEnabled && hazeState != null) {
            Modifier
                .background(Color.Transparent)
                .hazeBlur(
                    input = HazeInput.Sources(hazeState),
                    style = HazeBlurStyle { blurRadius(3.dp) }
                )
        } else {
            Modifier.background(
                color = if (hazeState != null) {
                    fallbackBgItem.copy(alpha = 0.95f)
                } else {
                    fallbackBgNavBar
                },
                shape = panelShape
            )
        }
    )

@Composable
internal fun NavPanelShrunkAction(
    isShrunk: Boolean,
    isShrunkToHome: Boolean,
    selectedIndex: Int,
    arrowAlpha: Float,
    arrowScale: Float,
    onArrowClick: () -> Unit,
    onDoubleTapPill: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(NavPanelHeight)
            .graphicsLayer {
                alpha = arrowAlpha
                scaleX = arrowScale
                scaleY = arrowScale
            }
            .pointerInput(isShrunk, isShrunkToHome) {
                if (!isShrunk) return@pointerInput
                detectTapGestures(
                    onTap = {
                        if (!isShrunkToHome) {
                            onArrowClick()
                        }
                    },
                    onDoubleTap = {
                        if (isShrunkToHome) {
                            onDoubleTapPill()
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(
                id = if (isShrunkToHome || selectedIndex == 0) R.drawable.ic_nav_fox else R.drawable.ic_arrow_right
            ),
            contentDescription = null,
            tint = FlareTheme.colors.navIconTint,
            modifier = Modifier
                .size(NavPanelHeight)
                .padding(15.dp)
        )
    }
}


@Composable
fun FlareBottomNav(
    selectedIndex: Int,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    isVisible: Boolean = true,
    isShrunk: Boolean = false,
    isShrunkToHome: Boolean = false,
    swipePosition: Float? = null,
    onArrowClick: () -> Unit = {},
    onDoubleTapPill: () -> Unit = {},
    accentColorStart: Color = Color(0xFF50C8FF),
    accentColorEnd: Color = Color(0xFF0064FF),
    hazeState: dev.chrisbanes.haze.HazeState? = null
) {
    val density = LocalDensity.current
    val context = LocalContext.current
    val isDarkTheme = FlareTheme.colors.isDark
    val isBlurEnabled = FlareTheme.effects.isBlurEnabled
    val haze = hazeState
    val panelShape = remember { RoundedCornerShape(NavPanelCorner) }
    
    
    var isReady by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        
        kotlinx.coroutines.delay(150)
        isReady = true
    }

    
    val visibilityProgress by animateFloatAsState(
        targetValue = if (isVisible && isReady) 1f else 0f,
        animationSpec = if (isVisible) spring(
            dampingRatio = 0.75f,
            stiffness = 500f
        ) else spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ), label = "visProgress"
    )

    
    val containerWidthFraction by animateFloatAsState(
        targetValue = if (isShrunk) 0f else 1f,
        animationSpec = spring(
            dampingRatio = 0.75f, 
            stiffness = 500f
        ), label = "widthFrac"
    )

    val tabsAlpha = ((containerWidthFraction - 0.2f) / 0.6f).coerceIn(0f, 1f)

    
    val arrowAlpha by animateFloatAsState(
        targetValue = if (isShrunk) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (isShrunk) 250 else 150,
            delayMillis = if (isShrunk) 100 else 0
        ), label = "arrowAlpha"
    )
    val arrowScale by animateFloatAsState(
        targetValue = if (isShrunk) 1f else 0.5f,
        animationSpec = if (isShrunk) spring(
            dampingRatio = 0.75f,
            stiffness = 500f
        ) else spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ), label = "arrowScale"
    )

    val expandScale by animateFloatAsState(
        targetValue = if (isShrunk) 0.95f else 1f,
        animationSpec = spring(
            dampingRatio = 0.75f,
            stiffness = 500f
        ), label = "expandScale"
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(96.dp)
            .graphicsLayer {
                val visScale = 0.3f + 0.7f * visibilityProgress
                val totalScale = visScale * expandScale
                this.alpha = visibilityProgress.coerceIn(0f, 1f)
                this.scaleX = totalScale
                this.scaleY = totalScale
                this.transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
            },
        contentAlignment = Alignment.BottomCenter
    ) {
        val dpValue = density.density
        val minWpx = 56f * dpValue
        
        
        val fullWidthDp = maxWidth - 28.dp
        val fullWpx = fullWidthDp.value * dpValue
        
        val currentWpx = minWpx + (fullWpx - minWpx) * containerWidthFraction
        val currentWidthDp = with(density) { currentWpx.toDp() }

        val stretchScaleY = when {
            containerWidthFraction > 1f -> 1f - (containerWidthFraction - 1f) * 0.6f
            containerWidthFraction < 0f -> 1f + (-containerWidthFraction) * 0.6f
            else -> 1f
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = NavPanelGap)
                .width(currentWidthDp)
                .height(NavPanelHeight)
                .graphicsLayer {
                    scaleY = stretchScaleY
                }
                .bottomNavSoftShadow(isDarkTheme, cornersRadius = NavPanelCorner),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .navPanelSurface(
                        isDark = isDarkTheme,
                        isBlurEnabled = isBlurEnabled,
                        hazeState = haze,
                        panelShape = panelShape,
                        fallbackBgItem = FlareTheme.colors.bgItem,
                        fallbackBgNavBar = FlareTheme.colors.bgNavBar
                    )
            )

            
            
            
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer { alpha = tabsAlpha },
                contentAlignment = Alignment.BottomCenter
            ) {
                LiquidPillCanvas(
                    selectedIndex = selectedIndex,
                    onTabSelected = onTabSelected,
                    onDoubleTapPill = onDoubleTapPill,
                    accentStart = accentColorStart,
                    accentEnd = accentColorEnd,
                    isNightMode = isDarkTheme,
                    isShrunk = isShrunk,
                    swipePosition = swipePosition
                )
            }
        }

        
        if (isShrunk || arrowAlpha > 0.01f) {
            NavPanelShrunkAction(
                isShrunk = isShrunk,
                isShrunkToHome = isShrunkToHome,
                selectedIndex = selectedIndex,
                arrowAlpha = arrowAlpha,
                arrowScale = arrowScale,
                onArrowClick = onArrowClick,
                onDoubleTapPill = onDoubleTapPill,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = NavPanelGap)
            )
        }
    }
}




@Composable
private fun LiquidPillCanvas(
    selectedIndex: Int,
    onTabSelected: (Int) -> Unit,
    onDoubleTapPill: () -> Unit,
    accentStart: Color,
    accentEnd: Color,
    isNightMode: Boolean,
    isShrunk: Boolean,
    swipePosition: Float?
) {
    val density = LocalDensity.current
    val dp = density.density

    var containerWidthPx  by remember { mutableStateOf(0f) }
    var containerHeightPx by remember { mutableStateOf(0f) }

    val pillHeight by remember(dp) {
        derivedStateOf {
            if (containerHeightPx > 0f) containerHeightPx - 7f * dp
            else 49f * dp
        }
    }

    val leftFrac  = remember { Animatable(selectedIndex / NAV_TAB_COUNT.toFloat()) }
    val rightFrac = remember { Animatable((selectedIndex + 1) / NAV_TAB_COUNT.toFloat()) }
    val scope = rememberCoroutineScope()
    val pillSpringScale = remember { Animatable(1f) }

    val latestSwipePosition = rememberUpdatedState(swipePosition)
    var isDraggingPill by remember { mutableStateOf(false) }

    LaunchedEffect(swipePosition) {
        val pos = swipePosition ?: return@LaunchedEffect
        if (isDraggingPill) return@LaunchedEffect
        val tabSize = 1f / NAV_TAB_COUNT
        val frac = pos - floor(pos)
        val halfStretch = sin(PI.toFloat() * frac) * (0.12f * tabSize) * 0.5f
        leftFrac.snapTo((pos * tabSize - halfStretch).coerceIn(0f, 1f))
        rightFrac.snapTo(((pos + 1f) * tabSize + halfStretch).coerceIn(0f, 1f))
    }

    var lastIndex by remember { mutableStateOf(-1) }
    LaunchedEffect(selectedIndex) {
        if (latestSwipePosition.value != null) {
            lastIndex = selectedIndex
            return@LaunchedEffect
        }
        // Returning early prevents snapping an in-flight drag-release spring
        if (lastIndex == selectedIndex) {
            return@LaunchedEffect
        }
        val newL = selectedIndex / NAV_TAB_COUNT.toFloat()
        val newR = (selectedIndex + 1) / NAV_TAB_COUNT.toFloat()
        if (lastIndex >= 0) {
            animateLiquidPillEdges(this, leftFrac, rightFrac, selectedIndex)
        } else {
            leftFrac.snapTo(newL)
            rightFrac.snapTo(newR)
        }
        lastIndex = selectedIndex
    }

    val pressProgress = remember { Animatable(0f) }

    val latestOnTabSelected  = rememberUpdatedState(onTabSelected)
    val latestOnDoubleTap    = rememberUpdatedState(onDoubleTapPill)
    val latestSelectedIndex  = rememberUpdatedState(selectedIndex)
    val latestIsShrunk       = rememberUpdatedState(isShrunk)
    val velocityTracker      = remember { VelocityTracker() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned {
                containerWidthPx  = it.size.width.toFloat()
                containerHeightPx = it.size.height.toFloat()
            }
            .pointerInput(isShrunk) {
                if (isShrunk) return@pointerInput
                var lastTapMs = 0L
                awaitEachGesture {
                    val down   = awaitFirstDown(requireUnconsumed = false)
                    val cw = containerWidthPx
                    if (cw <= 0f) return@awaitEachGesture

                    val startX = down.position.x
                    val tabSize = 1f / NAV_TAB_COUNT
                    val touchedTab = (startX / cw * NAV_TAB_COUNT).toInt().coerceIn(0, NAV_TAB_COUNT - 1)

                    val curLeft  = leftFrac.value  * cw
                    val curRight = rightFrac.value * cw
                    val onPill   = startX >= curLeft && startX <= curRight

                    val dragStartLeftFrac  = leftFrac.value
                    val dragThreshold      = 6f * dp
                    var dragIntercepted    = false
                    var lastDelta          = 0f
                    velocityTracker.resetTracking()
                    velocityTracker.addPosition(down.uptimeMillis, down.position)

                    if (onPill) {
                        scope.launch {
                            pressProgress.animateTo(
                                targetValue = 1f,
                                animationSpec = spring(dampingRatio = 0.72f, stiffness = 480f)
                            )
                        }
                    }

                    val dragLeadSpec = spring<Float>(
                        dampingRatio = 0.92f,
                        stiffness = 1400f,
                        visibilityThreshold = PILL_VISIBILITY_THRESHOLD
                    )
                    val dragTrailSpec = spring<Float>(
                        dampingRatio = 0.88f,
                        stiffness = 480f,
                        visibilityThreshold = PILL_VISIBILITY_THRESHOLD
                    )

                    do {
                        val event  = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                        val delta = change.position.x - startX
                        lastDelta = delta
                        if (!change.pressed) break

                        if (!dragIntercepted && abs(delta) > dragThreshold && onPill) {
                            dragIntercepted = true
                            isDraggingPill = true
                        }

                        if (dragIntercepted) {
                            val deltaFrac = delta / cw
                            val maxLeft = 1f - tabSize
                            val rawLeft = dragStartLeftFrac + deltaFrac
                            // Rubber-banding past the capsule ends so the pill compresses smoothly against the wall
                            val targetLeft = when {
                                rawLeft < 0f -> rawLeft * 0.18f
                                rawLeft > maxLeft -> maxLeft + (rawLeft - maxLeft) * 0.18f
                                else -> rawLeft
                            }
                            val targetRight = targetLeft + tabSize
                            val movingForward = (targetLeft + targetRight) >= (leftFrac.value + rightFrac.value)
                            // Spring-driven edge tracking creates continuous liquid lag while dragging
                            scope.launch {
                                leftFrac.animateTo(targetLeft, if (movingForward) dragTrailSpec else dragLeadSpec)
                            }
                            scope.launch {
                                rightFrac.animateTo(targetRight, if (movingForward) dragLeadSpec else dragTrailSpec)
                            }
                            change.consume()
                        }
                    } while (true)

                    val releaseVelocityX = velocityTracker.calculateVelocity().x
                    if (!dragIntercepted && onPill && abs(lastDelta) > dragThreshold && abs(releaseVelocityX) >= 220f * dp) {
                        dragIntercepted = true
                    }

                    scope.launch {
                        pressProgress.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(dampingRatio = 0.78f, stiffness = 380f)
                        )
                    }

                    if (dragIntercepted) {
                        val newTab = resolveLiquidPillTargetTab(
                            dragStartEdgeFrac = dragStartLeftFrac,
                            finalDeltaFrac = lastDelta / cw,
                            velocityPxPerSec = releaseVelocityX,
                            containerSizePx = cw,
                            densityPx = dp,
                            tabCount = NAV_TAB_COUNT
                        )
                        isDraggingPill = false
                        animateLiquidPillEdges(scope, leftFrac, rightFrac, newTab)
                        lastIndex = newTab
                        latestOnTabSelected.value(newTab)
                    } else {
                        isDraggingPill = false
                        val now = System.currentTimeMillis()
                        if (touchedTab == 0 && latestSelectedIndex.value == 0 && now - lastTapMs < 350L) {
                            lastTapMs = 0L
                            latestOnDoubleTap.value()
                        } else {
                            lastTapMs = now
                            latestOnTabSelected.value(touchedTab)
                        }
                    }
                }
            }
    ) {
        val pillColors = remember(accentStart, accentEnd, isNightMode) {
            // Stronger fill alpha in light mode compensates for losing SCREEN blending
            val fillAlpha = (if (isNightMode) 38f else 56f) / 255f
            listOf(
                accentStart.copy(alpha = fillAlpha),
                accentEnd.copy(alpha = fillAlpha)
            )
        }
        val pillBlendMode = if (isNightMode) BlendMode.Screen else BlendMode.SrcOver

        Canvas(modifier = Modifier.fillMaxSize()) {
            if (size.width <= 0f || pillHeight <= 0f) return@Canvas

            val cy = size.height / 2f
            val cw = size.width
            val pad = 3.5f * dp
            val press = pressProgress.value.coerceIn(0f, 1f)
            val pressScale = 1f - 0.06f * press

            val lFrac = leftFrac.value
            val rFrac = rightFrac.value
            // Clamping to bar bounds so edge drag squishes gently against the capsule wall
            val curLeft = (lFrac * cw + pad).coerceAtLeast(pad)
            val curRight = (rFrac * cw - pad).coerceAtMost(cw - pad)
            val centerX = (curLeft + curRight) / 2f
            val rawWidth = (curRight - curLeft).coerceAtLeast(1f)
            val restRawWidth = (cw / NAV_TAB_COUNT - pad * 2f).coerceAtLeast(1f)
            val totalScale = pillSpringScale.value * pressScale
            val halfW = (rawWidth / 2f).coerceAtLeast(pillHeight * 0.35f) * totalScale
            val stretchRatio = (rawWidth / restRawWidth).coerceIn(0.6f, 2.0f)
            val liquidHeightScale = (1f + (1f / sqrt(stretchRatio) - 1f) * 0.28f).coerceIn(0.92f, 1.05f)
            val halfH = (pillHeight / 2f) * totalScale * liquidHeightScale
            val rectTop = cy - halfH
            val rectBottom = cy + halfH

            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = pillColors,
                    startY = rectTop,
                    endY = rectBottom
                ),
                topLeft = Offset(centerX - halfW, rectTop),
                size = Size(halfW * 2f, halfH * 2f),
                cornerRadius = CornerRadius(halfH, halfH),
                blendMode = pillBlendMode
            )
        }

        val tabSize = 1f / NAV_TAB_COUNT
        val tabInfluence: (Int) -> Float = remember {
            { index ->
                val centerFrac = (leftFrac.value + rightFrac.value) / 2f
                (1f - abs(centerFrac - (index + 0.5f) * tabSize) / tabSize).coerceIn(0f, 1f)
            }
        }
        val inactiveIconTint = FlareTheme.colors.navIconTint

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(NavPanelHeight)
        ) {
            NavTabIcon(
                outlineRes = R.drawable.ic_nav_fox,
                filledRes = R.drawable.ic_nav_fox_filled,
                influenceProvider = { tabInfluence(0) },
                inactiveTint = inactiveIconTint,
                accentColor = accentStart,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            NavTabIcon(
                outlineRes = R.drawable.ic_nav_servers,
                filledRes = R.drawable.ic_nav_servers_filled,
                influenceProvider = { tabInfluence(1) },
                inactiveTint = inactiveIconTint,
                accentColor = accentStart,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            NavTabIcon(
                outlineRes = R.drawable.ic_nav_settings,
                filledRes = R.drawable.ic_nav_settings_filled,
                influenceProvider = { tabInfluence(2) },
                inactiveTint = inactiveIconTint,
                accentColor = accentStart,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            NavTabIcon(
                outlineRes = R.drawable.ic_nav_dashboard,
                filledRes = R.drawable.ic_nav_dashboard_filled,
                influenceProvider = { tabInfluence(3) },
                inactiveTint = inactiveIconTint,
                accentColor = accentStart,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
        }
    }
}



@Composable
internal fun NavTabIcon(
    outlineRes: Int,
    filledRes: Int,
    influenceProvider: () -> Float,
    inactiveTint: Color,
    accentColor: Color,
    modifier: Modifier
) {
    val outlinePainter = painterResource(id = outlineRes)
    val filledPainter = painterResource(id = filledRes)

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        // Drawing icons in Canvas avoids per-frame recomposition and node churn during pill slides
        Canvas(
            modifier = Modifier
                .size(NavPanelHeight)
                .padding(16.dp)
        ) {
            val influence = influenceProvider()
            val scale = 0.88f + 0.12f * influence
            val filledAlpha = influence
            val outlineAlpha = 0.45f * (1f - influence)
            val colorFilter = ColorFilter.tint(
                androidx.compose.ui.graphics.lerp(
                    start = inactiveTint,
                    stop = accentColor,
                    fraction = influence
                )
            )

            withTransform({ scale(scale, scale) }) {
                if (outlineAlpha > 0.001f) {
                    with(outlinePainter) {
                        draw(size = size, alpha = outlineAlpha, colorFilter = colorFilter)
                    }
                }
                if (filledAlpha > 0.001f) {
                    with(filledPainter) {
                        draw(size = size, alpha = filledAlpha, colorFilter = colorFilter)
                    }
                }
            }
        }
    }
}
