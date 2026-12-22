package flare.client.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import flare.client.app.R
import flare.client.app.ui.theme.FlareTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

private val SideNavStartPadding = 16.dp
private val SideNavExpandedHeight = 280.dp

@Composable
fun FlareSideNav(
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
    hazeState: HazeState? = null
) {
    val density = LocalDensity.current
    val isDarkTheme = FlareTheme.colors.isDark
    val isBlurEnabled = FlareTheme.effects.isBlurEnabled
    val panelShape = remember { RoundedCornerShape(NavPanelCorner) }

    var isReady by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(150)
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
        ),
        label = "sideVisProgress"
    )

    val containerHeightFraction by animateFloatAsState(
        targetValue = if (isShrunk) 0f else 1f,
        animationSpec = spring(
            dampingRatio = 0.75f,
            stiffness = 500f
        ),
        label = "sideHeightFrac"
    )

    val tabsAlpha = ((containerHeightFraction - 0.2f) / 0.6f).coerceIn(0f, 1f)

    val arrowAlpha by animateFloatAsState(
        targetValue = if (isShrunk) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (isShrunk) 250 else 150,
            delayMillis = if (isShrunk) 100 else 0
        ),
        label = "sideArrowAlpha"
    )
    val arrowScale by animateFloatAsState(
        targetValue = if (isShrunk) 1f else 0.5f,
        animationSpec = if (isShrunk) spring(
            dampingRatio = 0.75f,
            stiffness = 500f
        ) else spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "sideArrowScale"
    )

    val expandScale by animateFloatAsState(
        targetValue = if (isShrunk) 0.95f else 1f,
        animationSpec = spring(
            dampingRatio = 0.75f,
            stiffness = 500f
        ),
        label = "sideExpandScale"
    )

    Box(
        modifier = modifier
            .width(96.dp)
            .fillMaxHeight()
            .graphicsLayer {
                val visScale = 0.3f + 0.7f * visibilityProgress
                val totalScale = visScale * expandScale
                alpha = visibilityProgress.coerceIn(0f, 1f)
                scaleX = totalScale
                scaleY = totalScale
                transformOrigin = TransformOrigin(0f, 0.5f)
            },
        contentAlignment = Alignment.CenterStart
    ) {
        val minHpx = with(density) { NavPanelHeight.toPx() }
        val fullHpx = with(density) { SideNavExpandedHeight.toPx() }
        val currentHpx = minHpx + (fullHpx - minHpx) * containerHeightFraction
        val currentHeightDp = with(density) { currentHpx.toDp() }

        val stretchScaleX = when {
            containerHeightFraction > 1f -> 1f - (containerHeightFraction - 1f) * 0.6f
            containerHeightFraction < 0f -> 1f + (-containerHeightFraction) * 0.6f
            else -> 1f
        }

        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = SideNavStartPadding)
                .width(NavPanelHeight)
                .height(currentHeightDp)
                .graphicsLayer {
                    scaleX = stretchScaleX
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
                        hazeState = hazeState,
                        panelShape = panelShape,
                        fallbackBgItem = FlareTheme.colors.bgItem,
                        fallbackBgNavBar = FlareTheme.colors.bgNavBar
                    )
            )

            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer { alpha = tabsAlpha },
                contentAlignment = Alignment.Center
            ) {
                VerticalLiquidPillCanvas(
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
                    .align(Alignment.CenterStart)
                    .padding(start = SideNavStartPadding)
            )
        }
    }
}

private fun animateVerticalLiquidPill(
    scope: CoroutineScope,
    topFrac: Animatable<Float, AnimationVector1D>,
    bottomFrac: Animatable<Float, AnimationVector1D>,
    targetIndex: Int
) {
    val tabSize = 1f / NAV_TAB_COUNT
    val newT = targetIndex * tabSize
    val newB = (targetIndex + 1) * tabSize
    val movingForward = (newT + newB) >= (topFrac.value + bottomFrac.value)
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
        launch { topFrac.animateTo(newT, if (movingForward) trailSpec else leadSpec) }
        launch { bottomFrac.animateTo(newB, if (movingForward) leadSpec else trailSpec) }
    }
}

@Composable
private fun VerticalLiquidPillCanvas(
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

    var containerWidthPx by remember { mutableStateOf(0f) }
    var containerHeightPx by remember { mutableStateOf(0f) }

    val pillWidth by remember(dp) {
        derivedStateOf {
            if (containerWidthPx > 0f) containerWidthPx - 7f * dp
            else 49f * dp
        }
    }

    val topFrac = remember { Animatable(selectedIndex / NAV_TAB_COUNT.toFloat()) }
    val bottomFrac = remember { Animatable((selectedIndex + 1) / NAV_TAB_COUNT.toFloat()) }
    val scope = rememberCoroutineScope()

    val latestSwipePosition = rememberUpdatedState(swipePosition)
    var isDraggingPill by remember { mutableStateOf(false) }

    LaunchedEffect(swipePosition) {
        val pos = swipePosition ?: return@LaunchedEffect
        if (isDraggingPill) return@LaunchedEffect
        val tabSize = 1f / NAV_TAB_COUNT
        val frac = pos - floor(pos)
        val halfStretch = sin(PI.toFloat() * frac) * (0.12f * tabSize) * 0.5f
        topFrac.snapTo((pos * tabSize - halfStretch).coerceIn(0f, 1f))
        bottomFrac.snapTo(((pos + 1f) * tabSize + halfStretch).coerceIn(0f, 1f))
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
        val newT = selectedIndex / NAV_TAB_COUNT.toFloat()
        val newB = (selectedIndex + 1) / NAV_TAB_COUNT.toFloat()
        if (lastIndex >= 0) {
            animateVerticalLiquidPill(this, topFrac, bottomFrac, selectedIndex)
        } else {
            topFrac.snapTo(newT)
            bottomFrac.snapTo(newB)
        }
        lastIndex = selectedIndex
    }

    val pressProgress = remember { Animatable(0f) }

    val latestOnTabSelected = rememberUpdatedState(onTabSelected)
    val latestOnDoubleTap = rememberUpdatedState(onDoubleTapPill)
    val latestSelectedIndex = rememberUpdatedState(selectedIndex)
    val velocityTracker = remember { VelocityTracker() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned {
                containerWidthPx = it.size.width.toFloat()
                containerHeightPx = it.size.height.toFloat()
            }
            .pointerInput(isShrunk) {
                if (isShrunk) return@pointerInput
                var lastTapMs = 0L
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val ch = containerHeightPx
                    if (ch <= 0f) return@awaitEachGesture

                    val startY = down.position.y
                    val tabSize = 1f / NAV_TAB_COUNT
                    val touchedTab = (startY / ch * NAV_TAB_COUNT).toInt().coerceIn(0, NAV_TAB_COUNT - 1)

                    val curTop = topFrac.value * ch
                    val curBottom = bottomFrac.value * ch
                    val onPill = startY >= curTop && startY <= curBottom

                    val dragStartTopFrac = topFrac.value
                    val dragThreshold = 6f * dp
                    var dragIntercepted = false
                    var lastDelta = 0f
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
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                        val delta = change.position.y - startY
                        lastDelta = delta
                        if (!change.pressed) break

                        if (!dragIntercepted && abs(delta) > dragThreshold && onPill) {
                            dragIntercepted = true
                            isDraggingPill = true
                        }

                        if (dragIntercepted) {
                            val deltaFrac = delta / ch
                            val maxTop = 1f - tabSize
                            val rawTop = dragStartTopFrac + deltaFrac
                            // Rubber-banding past the capsule ends so the pill compresses smoothly against the wall
                            val targetTop = when {
                                rawTop < 0f -> rawTop * 0.18f
                                rawTop > maxTop -> maxTop + (rawTop - maxTop) * 0.18f
                                else -> rawTop
                            }
                            val targetBottom = targetTop + tabSize
                            val movingForward = (targetTop + targetBottom) >= (topFrac.value + bottomFrac.value)
                            // Spring-driven edge tracking creates continuous liquid lag while dragging
                            scope.launch {
                                topFrac.animateTo(targetTop, if (movingForward) dragTrailSpec else dragLeadSpec)
                            }
                            scope.launch {
                                bottomFrac.animateTo(targetBottom, if (movingForward) dragLeadSpec else dragTrailSpec)
                            }
                            change.consume()
                        }
                    } while (true)

                    val releaseVelocityY = velocityTracker.calculateVelocity().y
                    if (!dragIntercepted && onPill && abs(lastDelta) > dragThreshold && abs(releaseVelocityY) >= 220f * dp) {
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
                            dragStartEdgeFrac = dragStartTopFrac,
                            finalDeltaFrac = lastDelta / ch,
                            velocityPxPerSec = releaseVelocityY,
                            containerSizePx = ch,
                            densityPx = dp,
                            tabCount = NAV_TAB_COUNT
                        )
                        isDraggingPill = false
                        animateVerticalLiquidPill(scope, topFrac, bottomFrac, newTab)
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
            if (size.height <= 0f || pillWidth <= 0f) return@Canvas

            val pad = 3.5f * dp
            val ch = size.height
            val press = pressProgress.value.coerceIn(0f, 1f)
            val pressScale = 1f - 0.06f * press
            // Clamping to bar bounds so edge drag squishes gently against the capsule wall
            val curTop = (topFrac.value * ch + pad).coerceAtLeast(pad)
            val curBottom = (bottomFrac.value * ch - pad).coerceAtMost(ch - pad)
            val centerY = (curTop + curBottom) / 2f
            val rawHeight = (curBottom - curTop).coerceAtLeast(1f)
            val restRawHeight = (ch / NAV_TAB_COUNT - pad * 2f).coerceAtLeast(1f)
            val halfH = (rawHeight / 2f).coerceAtLeast(pillWidth * 0.35f) * pressScale
            val stretchRatio = (rawHeight / restRawHeight).coerceIn(0.6f, 2.0f)
            val liquidWidthScale = (1f + (1f / sqrt(stretchRatio) - 1f) * 0.28f).coerceIn(0.92f, 1.05f)
            val cx = size.width / 2f
            val halfW = (pillWidth / 2f) * pressScale * liquidWidthScale
            val rectTop = centerY - halfH
            val rectBottom = centerY + halfH
            val corner = minOf(halfW, halfH)

            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = pillColors,
                    startY = rectTop,
                    endY = rectBottom
                ),
                topLeft = Offset(cx - halfW, rectTop),
                size = Size(halfW * 2f, halfH * 2f),
                cornerRadius = CornerRadius(corner, corner),
                blendMode = pillBlendMode
            )
        }

        val tabSize = 1f / NAV_TAB_COUNT
        val tabInfluence: (Int) -> Float = remember {
            { index ->
                val centerFrac = (topFrac.value + bottomFrac.value) / 2f
                (1f - abs(centerFrac - (index + 0.5f) * tabSize) / tabSize).coerceIn(0f, 1f)
            }
        }
        val inactiveIconTint = FlareTheme.colors.navIconTint

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxSize()
        ) {
            NavTabIcon(
                outlineRes = R.drawable.ic_nav_fox,
                filledRes = R.drawable.ic_nav_fox_filled,
                influenceProvider = { tabInfluence(0) },
                inactiveTint = inactiveIconTint,
                accentColor = accentStart,
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
            NavTabIcon(
                outlineRes = R.drawable.ic_nav_servers,
                filledRes = R.drawable.ic_nav_servers_filled,
                influenceProvider = { tabInfluence(1) },
                inactiveTint = inactiveIconTint,
                accentColor = accentStart,
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
            NavTabIcon(
                outlineRes = R.drawable.ic_nav_settings,
                filledRes = R.drawable.ic_nav_settings_filled,
                influenceProvider = { tabInfluence(2) },
                inactiveTint = inactiveIconTint,
                accentColor = accentStart,
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
            NavTabIcon(
                outlineRes = R.drawable.ic_nav_dashboard,
                filledRes = R.drawable.ic_nav_dashboard_filled,
                influenceProvider = { tabInfluence(3) },
                inactiveTint = inactiveIconTint,
                accentColor = accentStart,
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
        }
    }
}
