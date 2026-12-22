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
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.painterResource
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
    var anchorBoundsInWindow by remember { mutableStateOf<IntRect?>(null) }
    val widthProgress = remember { Animatable(0f) }
    val heightProgress = remember { Animatable(0f) }

    // Menus attached to a control morph out of that control, a long-press menu unfolds from the touch point
    val anchorMorph = touchOffset == null
    // Attached menus need both measurements, a long-press menu only its own content
    val morphReady = if (anchorMorph) anchorHeightPx > 0 && menuMeasured else menuMeasured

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
            // The next open measures again instead of reusing the closed layout
            menuMeasured = false
            anchorHeightPx = 0
            anchorBoundsInWindow = null
        }
    }

    val overlayState = LocalGlassMenuOverlay.current
    val menuKey = remember { Any() }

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
                            blobPx = with(density) { 32.dp.roundToPx() },
                            anchorGap = with(density) { 8.dp.roundToPx() },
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
                        anchorReady = isReady,
                        isClosing = isClosing,
                        originHolder = originHolder,
                        onDismissRequest = onDismissRequest,
                        fullBleed = true,
                        menuOffset = computedOffset,
                        onMenuSizeChanged = {
                            popupContentSize = it
                            menuMeasured = true
                        }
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
                        blobPx = with(density) { 32.dp.roundToPx() },
                        anchorGap = with(density) { 8.dp.roundToPx() },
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
    blobPx: Int,
    anchorGap: Int,
    originHolder: TransformOriginHolder
): IntOffset {
    val isCentered = alignment == Alignment.TopCenter || alignment == Alignment.BottomCenter
    // Wide anchors (rows, fields, full-width buttons) keep the menu outside of themselves,
    // so it reads as a layer above the screen instead of content inside the card
    val isWideAnchor = anchorMorph && anchorBounds.width > maxStartWidth
    var isLeftShifted: Boolean
    var placedAbove: Boolean
    var touchX = 0
    var touchY = 0
    var x: Int
    var y: Int

    if (touchOffset != null) {
        touchX = anchorBounds.left + touchOffset.x.toInt()
        touchY = anchorBounds.top + touchOffset.y.toInt()

        isLeftShifted = touchX + popupContentSize.width > windowSize.width - margin
        placedAbove = touchY + popupContentSize.height > windowSize.height - margin

        x = if (isLeftShifted) touchX - popupContentSize.width else touchX
        y = if (placedAbove) touchY - popupContentSize.height else touchY
    } else {
        isLeftShifted = alignment == Alignment.TopEnd || alignment == Alignment.CenterEnd || alignment == Alignment.BottomEnd
        val alignmentBottom = alignment == Alignment.BottomStart || alignment == Alignment.BottomCenter || alignment == Alignment.BottomEnd

        x = when {
            isCentered -> anchorBounds.center.x - popupContentSize.width / 2
            isLeftShifted -> anchorBounds.right - popupContentSize.width
            else -> anchorBounds.left
        }

        if (isWideAnchor) {
            val belowY = anchorBounds.bottom + anchorGap
            val aboveY = anchorBounds.top - popupContentSize.height - anchorGap
            val fitsBelow = belowY + popupContentSize.height <= windowSize.height - margin
            val fitsAbove = aboveY >= margin
            placedAbove = when {
                fitsBelow -> false
                fitsAbove -> true
                // Neither side has room: grow towards the half with more space
                else -> anchorBounds.center.y > windowSize.height / 2
            }
            y = if (placedAbove) aboveY else belowY
        } else {
            // Narrow controls (icon buttons) grow the menu out of the control itself
            placedAbove = alignmentBottom
            y = if (placedAbove) anchorBounds.top - popupContentSize.height else anchorBounds.top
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
    originHolder.pivotY = if (placedAbove) 1f else 0f

    val menuWidth = popupContentSize.width.coerceAtLeast(1)
    val menuHeight = popupContentSize.height.coerceAtLeast(1)

    if (touchOffset != null) {
        // The long-press blob starts centred on the touch point, inside the surface's own coordinates
        val startWidth = min(menuWidth, blobPx)
        val startHeight = min(menuHeight, blobPx)
        originHolder.startScaleX = (startWidth.toFloat() / menuWidth).coerceIn(0.05f, 1f)
        originHolder.startScaleY = (startHeight.toFloat() / menuHeight).coerceIn(0.05f, 1f)
        originHolder.startTranslationX = (touchX - x).toFloat() - startWidth / 2f
        originHolder.startTranslationY = (touchY - y).toFloat() - startHeight / 2f
    } else if (anchorMorph) {
        val startWidth = anchorBounds.width.coerceAtMost(maxStartWidth).coerceAtLeast(1)
        val startHeight = anchorBounds.height.coerceAtMost(maxStartHeight).coerceAtLeast(1)
        val startLeft = when {
            isCentered -> anchorBounds.center.x - startWidth / 2
            isLeftShifted -> anchorBounds.right - startWidth
            else -> anchorBounds.left
        }
        val startTop = when {
            // Wide anchors morph from the control-sized corner at their vertical center
            isWideAnchor -> anchorBounds.center.y - startHeight / 2
            placedAbove -> anchorBounds.bottom - startHeight
            else -> anchorBounds.top
        }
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
    val lightRimTint = FlareTheme.colors.textSecondary
    val rimBrush = remember(isDark, lightRimTint) {
        if (isDark) {
            glassRimBrush(isDark = true, alpha = 0.65f)
        } else {
            Brush.verticalGradient(
                colorStops = arrayOf(
                    0f to lightRimTint.copy(alpha = 0.16f),
                    0.5f to lightRimTint.copy(alpha = 0.20f),
                    1f to lightRimTint.copy(alpha = 0.26f)
                )
            )
        }
    }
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

    val shapeLeft = lerp(startLeft, endLeft, pw)
    val shapeTop = lerp(startTop, endTop, ph)
    val shapeRight = lerp(startRight, endRight, pw)
    val shapeBottom = lerp(startBottom, endBottom, ph)
    val shapeW = shapeRight - shapeLeft
    val shapeH = shapeBottom - shapeTop

    // The rows ride the growing shape from the side it is attached to, as in Telegram's button-to-menu morph
    val contentScale = if (menuW > 0f) (shapeW / menuW).coerceAtLeast(0.3f) else 1f
    val contentTranslationX = when {
        originHolder.pivotX == 0.5f -> (shapeLeft + shapeRight) / 2f - (endLeft + endRight) / 2f
        originHolder.pivotX > 0.5f -> shapeRight - endRight
        else -> shapeLeft - endLeft
    }
    val contentTranslationY = shapeTop - endTop
    val contentAlpha = when {
        !anchorReady -> 0f
        isClosing -> smoothstep(0.5f, 0.95f, reveal)
        else -> smoothstep(0.25f, 0.75f, reveal)
    }

    val radius = lerp(startH / 2f, endRadiusPx, ph.coerceIn(0f, 1f))
        .coerceAtMost(min(shapeW, shapeH).coerceAtLeast(0f) / 2f)
    val glassRadiusDp = radius / density.density
    // The menu's glass fades in over the control during the first part of the morph
    val glassAlpha = (reveal / 0.25f).coerceIn(0f, 1f)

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
            ) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .flareGlass(
                            isDark = isDark,
                            radius = glassRadiusDp,
                            intensity = 1.6f,
                            index = 1.5f,
                            glassHeight = 0.1f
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

                // Rim is drawn outside the glass render effect, which would otherwise refract it away
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .border(
                            width = if (isDark) 1.dp / density.density else 0.75.dp,
                            brush = rimBrush,
                            shape = RoundedCornerShape(radius)
                        )
                )
            }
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
                    translationX = contentTranslationX
                    translationY = contentTranslationY
                    scaleX = contentScale
                    scaleY = contentScale
                    transformOrigin = TransformOrigin(
                        originHolder.pivotX,
                        0f
                    )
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
    val accentColor = FlareTheme.colors.accent

    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 260.dp)
            .padding(vertical = 4.dp)
            .verticalScroll(rememberScrollState())
    ) {
        items.forEachIndexed { index, item ->
            Row(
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
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.title.toString(),
                    color = if (item.selected) accentColor else FlareTheme.colors.menuTextColor,
                    fontSize = 14.sp,
                    fontFamily = GeologicaMedium,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )

                if (item.selected) {
                    Icon(
                        painter = painterResource(R.drawable.ic_check),
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier
                            .padding(start = 8.dp)
                            .size(16.dp)
                    )
                }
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
