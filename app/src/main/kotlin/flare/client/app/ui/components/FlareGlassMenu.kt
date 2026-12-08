package flare.client.app.ui.components

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ripple
import androidx.compose.material3.Text
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.util.lerp
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.hazeBlur
import flare.client.app.R
import flare.client.app.util.GlassUtils
import flare.client.app.ui.theme.FlareTheme



class TransformOriginHolder {
    var pivotX: Float = 0.5f
    var pivotY: Float = 0.5f
    var startScaleX: Float = 1f
    var startScaleY: Float = 1f
    var startTranslationX: Float = 0f
    var startTranslationY: Float = 0f
}

class GlassMenuOverlayState {
    val entries = mutableStateMapOf<Any, @Composable (overlayOrigin: IntOffset, overlaySize: IntSize) -> Unit>()
}

val LocalGlassMenuOverlay = staticCompositionLocalOf<GlassMenuOverlayState?> { null }

@Composable
fun GlassMenuOverlayHost(
    state: GlassMenuOverlayState,
    modifier: Modifier = Modifier
) {
    var overlayOrigin by remember { mutableStateOf(IntOffset.Zero) }
    var overlaySize by remember { mutableStateOf(IntSize.Zero) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                val bounds = coords.boundsInWindow()
                overlayOrigin = IntOffset(bounds.left.roundToInt(), bounds.top.roundToInt())
                overlaySize = coords.size
            }
    ) {
        state.entries.values.forEach { content ->
            content(overlayOrigin, overlaySize)
        }
    }
}

@Composable
fun FlareGlassMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    items: List<GlassUtils.MenuItem>,
    hazeState: HazeState? = null,
    modifier: Modifier = Modifier,
    touchOffset: androidx.compose.ui.geometry.Offset? = null,
    offset: IntOffset = IntOffset(0, 0),
    alignment: Alignment = Alignment.TopStart
) {
    var shouldRenderPopup by remember { mutableStateOf(false) }
    var isClosing by remember { mutableStateOf(false) }
    var anchorHeightPx by remember { mutableStateOf(0) }
    var menuMeasured by remember { mutableStateOf(false) }
    val widthProgress = remember { Animatable(0f) }
    val heightProgress = remember { Animatable(0f) }

    // A long-press menu grows out of the touch point, menus attached to a control morph out of that control
    val anchorMorph = touchOffset == null
    val morphReady = !anchorMorph || (anchorHeightPx > 0 && menuMeasured)

    androidx.compose.runtime.LaunchedEffect(expanded, anchorMorph, anchorHeightPx, menuMeasured) {
        if (expanded) {
            shouldRenderPopup = true
            isClosing = false
            if (!morphReady) return@LaunchedEffect
            // The width leads, the height follows with its own spring, as the menu control stretches into the menu
            coroutineScope {
                launch {
                    widthProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(dampingRatio = 0.78f, stiffness = 438f)
                    )
                }
                launch {
                    delay(20)
                    heightProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(dampingRatio = 0.80f, stiffness = 341f)
                    )
                }
            }
        } else if (shouldRenderPopup) {
            isClosing = true
            coroutineScope {
                launch {
                    widthProgress.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(170, easing = CubicBezierEasing(0.4f, 0f, 0.6f, 1f))
                    )
                }
                launch {
                    heightProgress.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(200, easing = CubicBezierEasing(0.4f, 0f, 0.6f, 1f))
                    )
                }
            }
            shouldRenderPopup = false
            isClosing = false
            widthProgress.snapTo(0f)
            heightProgress.snapTo(0f)
        }
    }

    val overlayState = LocalGlassMenuOverlay.current
    val menuKey = remember { Any() }
    var anchorBoundsInWindow by remember { mutableStateOf<IntRect?>(null) }

    if (shouldRenderPopup && overlayState != null) {
        Box(
            modifier = Modifier
                .size(0.dp)
                .onGloballyPositioned { coords ->
                    val parent = coords.parentLayoutCoordinates ?: return@onGloballyPositioned
                    val bounds = parent.boundsInWindow()
                    val rect = IntRect(
                        left = bounds.left.roundToInt(),
                        top = bounds.top.roundToInt(),
                        right = bounds.right.roundToInt(),
                        bottom = bounds.bottom.roundToInt()
                    )
                    if (anchorBoundsInWindow != rect) {
                        anchorBoundsInWindow = rect
                    }
                    if (anchorMorph && anchorHeightPx != rect.height) {
                        anchorHeightPx = rect.height
                    }
                }
        )
    }

    DisposableEffect(shouldRenderPopup, overlayState, menuKey) {
        if (shouldRenderPopup && overlayState != null) {
            overlayState.entries[menuKey] = { overlayOrigin, overlaySize ->
                val density = androidx.compose.ui.platform.LocalDensity.current
                val originHolder = remember { TransformOriginHolder() }
                var popupContentSize by remember { mutableStateOf(IntSize.Zero) }

                BackHandler(enabled = expanded) {
                    onDismissRequest()
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onDismissRequest
                        )
                ) {
                    val anchorWindow = anchorBoundsInWindow
                    val isReady = anchorWindow != null &&
                        popupContentSize != IntSize.Zero &&
                        overlaySize != IntSize.Zero
                    val computedOffset = if (isReady) {
                        val localAnchor = IntRect(
                            left = anchorWindow.left - overlayOrigin.x,
                            top = anchorWindow.top - overlayOrigin.y,
                            right = anchorWindow.right - overlayOrigin.x,
                            bottom = anchorWindow.bottom - overlayOrigin.y
                        )
                        computeGlassMenuOffset(
                            anchorBounds = localAnchor,
                            windowSize = overlaySize,
                            popupContentSize = popupContentSize,
                            touchOffset = touchOffset,
                            offset = offset,
                            alignment = alignment,
                            margin = with(density) { 16.dp.roundToPx() },
                            anchorMorph = anchorMorph,
                            maxStartWidth = with(density) { 64.dp.roundToPx() },
                            maxStartHeight = with(density) { 56.dp.roundToPx() },
                            originHolder = originHolder
                        )
                    } else {
                        IntOffset.Zero
                    }

                    FlareGlassMenuSurface(
                        items = items,
                        hazeState = hazeState,
                        modifier = modifier,
                        widthProgress = widthProgress.value,
                        heightProgress = heightProgress.value,
                        anchorMorph = anchorMorph,
                        anchorReady = isReady,
                        isClosing = isClosing,
                        originHolder = originHolder,
                        onDismissRequest = onDismissRequest,
                        fullBleed = anchorMorph,
                        menuOffset = if (anchorMorph) computedOffset else IntOffset.Zero,
                        onMenuSizeChanged = {
                            popupContentSize = it
                            menuMeasured = true
                        },
                        outerModifier = if (anchorMorph) Modifier else Modifier.offset { computedOffset }
                    )
                }
            }
        } else {
            overlayState?.entries?.remove(menuKey)
        }
        onDispose {
            overlayState?.entries?.remove(menuKey)
        }
    }

    if (shouldRenderPopup && overlayState == null) {
        val density = androidx.compose.ui.platform.LocalDensity.current
        val originHolder = remember { TransformOriginHolder() }

        val positionProvider = remember(touchOffset, offset, alignment, density, anchorMorph) {
            object : androidx.compose.ui.window.PopupPositionProvider {
                override fun calculatePosition(
                    anchorBounds: androidx.compose.ui.unit.IntRect,
                    windowSize: androidx.compose.ui.unit.IntSize,
                    layoutDirection: androidx.compose.ui.unit.LayoutDirection,
                    popupContentSize: androidx.compose.ui.unit.IntSize
                ): androidx.compose.ui.unit.IntOffset {
                    if (anchorMorph && anchorHeightPx != anchorBounds.height) {
                        anchorHeightPx = anchorBounds.height
                    }
                    return computeGlassMenuOffset(
                        anchorBounds = anchorBounds,
                        windowSize = windowSize,
                        popupContentSize = popupContentSize,
                        touchOffset = touchOffset,
                        offset = offset,
                        alignment = alignment,
                        margin = with(density) { 16.dp.roundToPx() },
                        anchorMorph = anchorMorph,
                        maxStartWidth = with(density) { 64.dp.roundToPx() },
                        maxStartHeight = with(density) { 56.dp.roundToPx() },
                        originHolder = originHolder
                    )
                }
            }
        }

        Popup(
            onDismissRequest = onDismissRequest,
            popupPositionProvider = positionProvider,
            properties = PopupProperties(
                focusable = true,
                clippingEnabled = false
            )
        ) {
            FlareGlassMenuSurface(
                items = items,
                hazeState = hazeState,
                modifier = modifier,
                widthProgress = widthProgress.value,
                heightProgress = heightProgress.value,
                anchorMorph = anchorMorph,
                anchorReady = morphReady,
                isClosing = isClosing,
                originHolder = originHolder,
                onDismissRequest = onDismissRequest,
                fullBleed = false,
                menuOffset = IntOffset.Zero,
                onMenuSizeChanged = { menuMeasured = true }
            )
        }
    }
}

private fun computeGlassMenuOffset(
    anchorBounds: IntRect,
    windowSize: IntSize,
    popupContentSize: IntSize,
    touchOffset: androidx.compose.ui.geometry.Offset?,
    offset: IntOffset,
    alignment: Alignment,
    margin: Int,
    anchorMorph: Boolean,
    maxStartWidth: Int,
    maxStartHeight: Int,
    originHolder: TransformOriginHolder
): IntOffset {
    val isLeftShifted: Boolean
    val isUpShifted: Boolean
    val isCentered = alignment == Alignment.TopCenter || alignment == Alignment.BottomCenter
    var x: Int
    var y: Int

    if (touchOffset != null) {
        val clickX = anchorBounds.left + touchOffset.x.toInt()
        val clickY = anchorBounds.top + touchOffset.y.toInt()

        isLeftShifted = clickX + popupContentSize.width > windowSize.width - margin
        isUpShifted = clickY + popupContentSize.height > windowSize.height - margin

        x = if (isLeftShifted) clickX - popupContentSize.width else clickX
        y = if (isUpShifted) clickY - popupContentSize.height else clickY
    } else {
        isLeftShifted = alignment == Alignment.TopEnd || alignment == Alignment.CenterEnd || alignment == Alignment.BottomEnd
        isUpShifted = alignment == Alignment.BottomStart || alignment == Alignment.BottomCenter || alignment == Alignment.BottomEnd

        x = when {
            isCentered -> anchorBounds.center.x - popupContentSize.width / 2
            isLeftShifted -> anchorBounds.right - popupContentSize.width
            else -> anchorBounds.left
        }

        y = if (isUpShifted) {
            anchorBounds.top - popupContentSize.height
        } else {
            // The menu grows out of the control: its top edge stays on the control's top
            anchorBounds.top
        }

        x += offset.x
        y += offset.y
    }

    x = x.coerceIn(margin, (windowSize.width - popupContentSize.width - margin).coerceAtLeast(margin))
    y = y.coerceIn(margin, (windowSize.height - popupContentSize.height - margin).coerceAtLeast(margin))

    originHolder.pivotX = when {
        isCentered -> 0.5f
        isLeftShifted -> 1f
        else -> 0f
    }
    originHolder.pivotY = if (isUpShifted) 1f else 0f

    if (anchorMorph) {
        val menuWidth = popupContentSize.width.coerceAtLeast(1)
        val menuHeight = popupContentSize.height.coerceAtLeast(1)
        // Wide anchors (rows, fields) morph from the control-sized corner instead of the whole row
        val startWidth = anchorBounds.width.coerceAtMost(maxStartWidth).coerceAtLeast(1)
        val startHeight = anchorBounds.height.coerceAtMost(maxStartHeight).coerceAtLeast(1)
        val startLeft = when {
            isCentered -> anchorBounds.center.x - startWidth / 2
            isLeftShifted -> anchorBounds.right - startWidth
            else -> anchorBounds.left
        }
        val startTop = if (isUpShifted) anchorBounds.bottom - startHeight else anchorBounds.top
        originHolder.startScaleX = (startWidth.toFloat() / menuWidth).coerceIn(0.05f, 1f)
        originHolder.startScaleY = (startHeight.toFloat() / menuHeight).coerceIn(0.05f, 1f)
        originHolder.startTranslationX = startLeft - x.toFloat()
        originHolder.startTranslationY = startTop - y.toFloat()
    }

    return IntOffset(x, y)
}

private fun smoothstep(from: Float, to: Float, value: Float): Float {
    val t = ((value - from) / (to - from)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

@Composable
private fun FlareGlassMenuSurface(
    items: List<GlassUtils.MenuItem>,
    hazeState: HazeState?,
    modifier: Modifier,
    widthProgress: Float,
    heightProgress: Float,
    anchorMorph: Boolean,
    anchorReady: Boolean,
    isClosing: Boolean,
    originHolder: TransformOriginHolder,
    onDismissRequest: () -> Unit,
    fullBleed: Boolean,
    menuOffset: IntOffset,
    onMenuSizeChanged: (IntSize) -> Unit,
    outerModifier: Modifier = Modifier
) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val isDark = FlareTheme.colors.isDark
    val pw = widthProgress.coerceAtLeast(0f)
    val ph = heightProgress.coerceAtLeast(0f)
    val reveal = max(pw, ph).coerceIn(0f, 1f)
    val endRadiusPx = with(density) { 16.dp.toPx() }

    var menuSize by remember { mutableStateOf(IntSize.Zero) }
    val menuW = menuSize.width.toFloat()
    val menuH = menuSize.height.toFloat()
    val endLeft = menuOffset.x.toFloat()
    val endTop = menuOffset.y.toFloat()
    val endRight = endLeft + menuW
    val endBottom = endTop + menuH

    val startW = menuW * originHolder.startScaleX
    val startH = menuH * originHolder.startScaleY
    val startLeft = endLeft + originHolder.startTranslationX
    val startTop = endTop + originHolder.startTranslationY
    val startRight = startLeft + startW
    val startBottom = startTop + startH

    val uniformScale = 0.3f + 0.7f * pw.coerceIn(0f, 1f)
    val shapeLeft: Float
    val shapeTop: Float
    val shapeRight: Float
    val shapeBottom: Float
    if (anchorMorph) {
        shapeLeft = lerp(startLeft, endLeft, pw)
        shapeTop = lerp(startTop, endTop, ph)
        shapeRight = lerp(startRight, endRight, pw)
        shapeBottom = lerp(startBottom, endBottom, ph)
    } else {
        val scaledW = menuW * uniformScale
        val scaledH = menuH * uniformScale
        shapeLeft = endLeft + (menuW - scaledW) * originHolder.pivotX
        shapeTop = endTop + (menuH - scaledH) * originHolder.pivotY
        shapeRight = shapeLeft + scaledW
        shapeBottom = shapeTop + scaledH
    }
    val shapeW = shapeRight - shapeLeft
    val shapeH = shapeBottom - shapeTop

    // The rows ride the growing shape from the side it is attached to, as in Telegram's button-to-menu morph
    val contentScale = if (anchorMorph && menuW > 0f) (shapeW / menuW).coerceAtLeast(0.3f) else 1f
    val contentTranslationX = when {
        !anchorMorph -> 0f
        originHolder.pivotX == 0.5f -> (shapeLeft + shapeRight) / 2f - (endLeft + endRight) / 2f
        originHolder.pivotX > 0.5f -> shapeRight - endRight
        else -> shapeLeft - endLeft
    }
    val contentTranslationY = if (anchorMorph) shapeTop - endTop else 0f
    val contentAlpha = when {
        !anchorReady -> 0f
        !anchorMorph -> pw.coerceIn(0f, 1f)
        isClosing -> smoothstep(0.5f, 0.95f, reveal)
        else -> smoothstep(0.25f, 0.75f, reveal)
    }

    val radius = if (anchorMorph) {
        lerp(startH / 2f, endRadiusPx, ph.coerceIn(0f, 1f))
            .coerceAtMost(min(shapeW, shapeH).coerceAtLeast(0f) / 2f)
    } else {
        endRadiusPx
    }
    val glassRadiusDp = radius / density.density
    // The menu's glass fades in over the control during the first part of the morph
    val glassAlpha = if (anchorMorph) (reveal / 0.25f).coerceIn(0f, 1f) else reveal

    val clipShape = remember(shapeLeft, shapeTop, shapeRight, shapeBottom, radius) {
        GenericShape { _, _ ->
            addRoundRect(
                RoundRect(
                    left = shapeLeft,
                    top = shapeTop,
                    right = shapeRight,
                    bottom = shapeBottom,
                    cornerRadius = CornerRadius(radius, radius)
                )
            )
        }
    }

    Box(
        modifier = (if (fullBleed) Modifier.fillMaxSize() else Modifier.width(160.dp).then(modifier))
            .then(outerModifier)
            .graphicsLayer {
                alpha = if (anchorReady) 1f else 0f
                clip = true
                shape = clipShape
            }
    ) {
        if (shapeW > 0f && shapeH > 0f) {
            Box(
                modifier = Modifier
                    .offset { IntOffset(shapeLeft.roundToInt(), shapeTop.roundToInt()) }
                    .size(with(density) { shapeW.toDp() }, with(density) { shapeH.toDp() })
                    .graphicsLayer { alpha = glassAlpha }
                    .flareGlass(
                        isDark = isDark,
                        radius = glassRadiusDp,
                        intensity = 1.6f,
                        index = 1.5f,
                        glassHeight = 0.1f,
                        hasOutline = true,
                        outlineThickness = 2.0f
                    )
                    .let {
                        if (hazeState != null) {
                            it.background(if (FlareTheme.effects.isBlurEnabled) Color.Transparent else FlareTheme.colors.bgItem.copy(alpha = 0.95f))
                                .let { m ->
                                    if (FlareTheme.effects.isBlurEnabled) {
                                        m.hazeBlur(
                                            input = HazeInput.Sources(hazeState),
                                            style = HazeBlurStyle { blurRadius(5.dp) }
                                        )
                                    } else m
                                }
                        } else {
                            it.background(
                                if (isDark) Color(0x661A1C1E) else Color(0x99FFFFFF)
                            )
                        }
                    }
            )
        }

        Box(
            modifier = Modifier
                .then(
                    if (fullBleed) {
                        Modifier
                            .offset { menuOffset }
                            .width(160.dp)
                            .then(modifier)
                    } else {
                        Modifier.fillMaxWidth()
                    }
                )
                .onSizeChanged {
                    if (menuSize != it) {
                        menuSize = it
                        onMenuSizeChanged(it)
                    }
                }
                .graphicsLayer {
                    alpha = contentAlpha
                    if (anchorMorph) {
                        translationX = contentTranslationX
                        translationY = contentTranslationY
                        scaleX = contentScale
                        scaleY = contentScale
                        transformOrigin = TransformOrigin(
                            originHolder.pivotX,
                            0f
                        )
                    }
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            FlareGlassMenuContent(
                items = items,
                onItemClick = {
                    if (!isClosing) {
                        it.onClick()
                        onDismissRequest()
                    }
                }
            )
        }
    }
}

@Composable
fun FlareGlassMenuContent(
    items: List<GlassUtils.MenuItem>,
    onItemClick: (GlassUtils.MenuItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = FlareTheme.colors.isDark

    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 260.dp)
            .padding(vertical = 4.dp)
            .verticalScroll(rememberScrollState())
    ) {
        items.forEachIndexed { index, item ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(
                            bounded = true,
                            color = if (isDark) Color.White.copy(alpha = 0.1f)
                                    else Color.Black.copy(alpha = 0.1f)
                        ),
                        onClick = { onItemClick(item) }
                    )
                    .padding(horizontal = 10.dp, vertical = 10.dp)
            ) {
                Text(
                    text = item.title.toString(),
                    color = FlareTheme.colors.menuTextColor,
                    fontSize = 14.sp,
                    fontFamily = GeologicaMedium,
                    maxLines = 1
                )
            }

            if (index < items.size - 1) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .padding(start = 16.dp, end = 16.dp)
                        .background(
                            if (isDark) Color(0x14FFFFFF) else Color(0x1E000000)
                        )
                )
            }
        }
    }
}


@Composable
fun FlareGlassTooltipContent(
    text: CharSequence,
    modifier: Modifier = Modifier
) {
    Text(
        text = text.toString(),
        modifier = modifier
            .widthIn(max = 280.dp)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        color = FlareTheme.colors.textPrimary,
        fontSize = 14.sp,
        fontFamily = GeologicaRegular,
        lineHeight = 17.sp
    )
}
