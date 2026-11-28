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
    var startRadiusXPx: Float = 0f
    var startRadiusYPx: Float = 0f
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
    alignment: Alignment = Alignment.TopStart,
    expandFromAnchor: Boolean = false
) {
    var shouldRenderPopup by remember { mutableStateOf(false) }
    var anchorWidthPx by remember { mutableStateOf(0) }
    var anchorHeightPx by remember { mutableStateOf(0) }
    val animProgress = remember { Animatable(0f) }

    val isBottomAligned = alignment == Alignment.BottomStart ||
        alignment == Alignment.BottomCenter ||
        alignment == Alignment.BottomEnd
    val expansionRequested = expandFromAnchor && !isBottomAligned
    val useAnchorExpansion = expansionRequested && anchorHeightPx > 0

    androidx.compose.runtime.LaunchedEffect(expanded, expansionRequested, anchorHeightPx) {
        if (expanded) {
            shouldRenderPopup = true
            if (expansionRequested && anchorHeightPx <= 0) return@LaunchedEffect
            animProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = 240,
                    easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
                )
            )
        } else {
            if (shouldRenderPopup) {
                animProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(
                        durationMillis = 170,
                        easing = CubicBezierEasing(0.4f, 0f, 1f, 1f)
                    )
                )
                shouldRenderPopup = false
            }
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
                    val b = parent.boundsInWindow()
                    val rect = IntRect(
                        left = b.left.roundToInt(),
                        top = b.top.roundToInt(),
                        right = b.right.roundToInt(),
                        bottom = b.bottom.roundToInt()
                    )
                    if (anchorBoundsInWindow != rect) {
                        anchorBoundsInWindow = rect
                    }
                    if (expansionRequested) {
                        if (anchorWidthPx != rect.width) anchorWidthPx = rect.width
                        if (anchorHeightPx != rect.height) anchorHeightPx = rect.height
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
                    val isReady = anchorWindow != null && popupContentSize != IntSize.Zero && overlaySize != IntSize.Zero
                    val computedOffset = if (anchorWindow != null && popupContentSize != IntSize.Zero && overlaySize != IntSize.Zero) {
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
                            expansionRequested = expansionRequested,
                            originHolder = originHolder
                        )
                    } else {
                        IntOffset.Zero
                    }

                    FlareGlassMenuSurface(
                        items = items,
                        hazeState = hazeState,
                        modifier = modifier,
                        animProgress = animProgress.value,
                        useAnchorExpansion = useAnchorExpansion,
                        expansionRequested = expansionRequested,
                        anchorHeightPx = anchorHeightPx,
                        originHolder = originHolder,
                        isVisibleReady = isReady,
                        onDismissRequest = onDismissRequest,
                        outerModifier = Modifier
                            .offset { computedOffset }
                            .onSizeChanged { popupContentSize = it }
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {}
                            )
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

        val positionProvider = remember(touchOffset, offset, alignment, density, expansionRequested) {
            object : androidx.compose.ui.window.PopupPositionProvider {
                override fun calculatePosition(
                    anchorBounds: androidx.compose.ui.unit.IntRect,
                    windowSize: androidx.compose.ui.unit.IntSize,
                    layoutDirection: androidx.compose.ui.unit.LayoutDirection,
                    popupContentSize: androidx.compose.ui.unit.IntSize
                ): androidx.compose.ui.unit.IntOffset {
                    if (expansionRequested) {
                        if (anchorWidthPx != anchorBounds.width) anchorWidthPx = anchorBounds.width
                        if (anchorHeightPx != anchorBounds.height) anchorHeightPx = anchorBounds.height
                    }
                    return computeGlassMenuOffset(
                        anchorBounds = anchorBounds,
                        windowSize = windowSize,
                        popupContentSize = popupContentSize,
                        touchOffset = touchOffset,
                        offset = offset,
                        alignment = alignment,
                        margin = with(density) { 16.dp.roundToPx() },
                        expansionRequested = expansionRequested,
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
                animProgress = animProgress.value,
                useAnchorExpansion = useAnchorExpansion,
                expansionRequested = expansionRequested,
                anchorHeightPx = anchorHeightPx,
                originHolder = originHolder,
                isVisibleReady = true,
                onDismissRequest = onDismissRequest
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
    expansionRequested: Boolean,
    originHolder: TransformOriginHolder
): IntOffset {
    val isLeftShifted: Boolean
    val isUpShifted: Boolean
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

        x = if (isLeftShifted) {
            anchorBounds.right - popupContentSize.width
        } else {
            anchorBounds.left
        }

        y = if (isUpShifted) {
            anchorBounds.top - popupContentSize.height
        } else if (expansionRequested) {
            anchorBounds.top
        } else {
            anchorBounds.bottom
        }

        x += offset.x
        y += offset.y
    }

    x = x.coerceIn(margin, (windowSize.width - popupContentSize.width - margin).coerceAtLeast(margin))
    y = y.coerceIn(margin, (windowSize.height - popupContentSize.height - margin).coerceAtLeast(margin))

    originHolder.pivotX = if (isLeftShifted) 1f else 0f
    originHolder.pivotY = if (isUpShifted) 1f else 0f

    if (expansionRequested) {
        val menuWidth = popupContentSize.width.coerceAtLeast(1)
        val menuHeight = popupContentSize.height.coerceAtLeast(1)
        val startScaleX = (anchorBounds.width.toFloat() / menuWidth).coerceIn(0.05f, 1f)
        val startScaleY = (anchorBounds.height.toFloat() / menuHeight).coerceIn(0.05f, 1f)

        originHolder.startScaleX = startScaleX
        originHolder.startScaleY = startScaleY
        originHolder.startRadiusXPx = (anchorBounds.width / 2f)
        originHolder.startRadiusYPx = (anchorBounds.height / 2f)

        originHolder.startTranslationX = anchorBounds.left - x.toFloat()
        originHolder.startTranslationY = anchorBounds.top - y.toFloat()
    }

    return IntOffset(x, y)
}

@Composable
private fun FlareGlassMenuSurface(
    items: List<GlassUtils.MenuItem>,
    hazeState: HazeState?,
    modifier: Modifier,
    animProgress: Float,
    useAnchorExpansion: Boolean,
    expansionRequested: Boolean,
    anchorHeightPx: Int,
    originHolder: TransformOriginHolder,
    isVisibleReady: Boolean,
    onDismissRequest: () -> Unit,
    outerModifier: Modifier = Modifier
) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val isDark = FlareTheme.colors.isDark
    val progress = animProgress.coerceIn(0f, 1f)
    val alpha = when {
        !isVisibleReady -> 0f
        expansionRequested && anchorHeightPx <= 0 -> 0f
        useAnchorExpansion -> 1f
        else -> progress
    }
    val contentAlpha = if (useAnchorExpansion) {
        ((progress - 0.25f) / 0.75f).coerceIn(0f, 1f)
    } else {
        1f
    }

    val endRadiusPx = with(density) { 16.dp.toPx() }
    val clipShape = remember(progress, useAnchorExpansion, originHolder.pivotX, originHolder.pivotY, originHolder.startScaleX, originHolder.startScaleY, originHolder.startTranslationX, originHolder.startTranslationY, originHolder.startRadiusXPx, originHolder.startRadiusYPx, endRadiusPx) {
        GenericShape { size, _ ->
            val w = size.width
            val h = size.height
            val left: Float
            val top: Float
            val right: Float
            val bottom: Float
            val rx: Float
            val ry: Float
            if (useAnchorExpansion) {
                val startW = w * originHolder.startScaleX
                val startH = h * originHolder.startScaleY
                val curW = lerp(startW, w, progress)
                val curH = lerp(startH, h, progress)
                left = lerp(originHolder.startTranslationX, 0f, progress).coerceIn(0f, w)
                top = lerp(originHolder.startTranslationY, 0f, progress).coerceIn(0f, h)
                right = (left + curW).coerceIn(left, w)
                bottom = (top + curH).coerceIn(top, h)
                rx = lerp(originHolder.startRadiusXPx, endRadiusPx, progress)
                ry = lerp(originHolder.startRadiusYPx, endRadiusPx, progress)
            } else {
                val scale = 0.3f + 0.7f * progress
                val curW = w * scale
                val curH = h * scale
                val pivotX = w * originHolder.pivotX
                val pivotY = h * originHolder.pivotY
                left = (pivotX - curW * originHolder.pivotX).coerceIn(0f, w)
                top = (pivotY - curH * originHolder.pivotY).coerceIn(0f, h)
                right = (left + curW).coerceIn(left, w)
                bottom = (top + curH).coerceIn(top, h)
                rx = endRadiusPx
                ry = endRadiusPx
            }
            addRoundRect(
                RoundRect(
                    left = left,
                    top = top,
                    right = right,
                    bottom = bottom,
                    cornerRadius = CornerRadius(rx, ry)
                )
            )
        }
    }

    Box(
        modifier = outerModifier
            .width(160.dp)
            .then(modifier)
            .graphicsLayer {
                this.alpha = alpha
                this.clip = true
                this.shape = clipShape
            }
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .flareGlass(
                    isDark = isDark,
                    radius = 16f,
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

        FlareGlassMenuContent(
            items = items,
            onItemClick = {
                it.onClick()
                onDismissRequest()
            },
            modifier = Modifier.graphicsLayer { this.alpha = contentAlpha }
        )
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
