package flare.client.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import flare.client.app.R
import flare.client.app.data.model.DisplayItem
import flare.client.app.ui.theme.FlareTheme
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun SwipeToReveal(
    modifier: Modifier = Modifier,
    cornerType: DisplayItem.CornerType = DisplayItem.CornerType.NONE,
    isChained: Boolean = false,
    isCustomColorEnabled: Boolean = false,
    onDeleteClick: () -> Unit,
    onChainClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val dragOffset = remember { Animatable(0f) }
    val haptic = LocalHapticFeedback.current

    val shape = when (cornerType) {
        DisplayItem.CornerType.ALL -> RoundedCornerShape(12.dp)
        DisplayItem.CornerType.TOP -> RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
        DisplayItem.CornerType.BOTTOM -> RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp)
        DisplayItem.CornerType.NONE -> androidx.compose.ui.graphics.RectangleShape
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
    ) {
        val density = LocalDensity.current
        val revealWidthDp = 80.dp
        val revealWidthPx = with(density) { revealWidthDp.toPx() }
        val thresholdPx = revealWidthPx * 0.85f

        val minOffset = -revealWidthPx
        val maxOffset = if (onChainClick != null) revealWidthPx * 1.25f else 0f

        var isDragging by remember { mutableStateOf(false) }
        var isActionTriggered by remember { mutableStateOf(false) }
        val isPastThreshold by remember { derivedStateOf { dragOffset.value >= thresholdPx } }

        var lastHapticTriggeredForGesture by remember { mutableStateOf(false) }

        LaunchedEffect(isPastThreshold, isDragging) {
            if (isDragging && isPastThreshold != lastHapticTriggeredForGesture) {
                lastHapticTriggeredForGesture = isPastThreshold
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
            if (!isDragging) {
                lastHapticTriggeredForGesture = false
            }
        }

        val draggableState = rememberDraggableState { delta ->
            coroutineScope.launch {
                val newOffset = (dragOffset.value + delta).coerceIn(minOffset, maxOffset)
                dragOffset.snapTo(newOffset)
            }
        }

        fun snapToOffset(targetOffset: Float) {
            coroutineScope.launch {
                dragOffset.animateTo(
                    targetOffset,
                    spring(stiffness = Spring.StiffnessMedium)
                )
                if (targetOffset == 0f) {
                    isActionTriggered = false
                }
            }
        }

        val isDeleteRevealed by remember { derivedStateOf { dragOffset.value <= -revealWidthPx * 0.8f } }

        
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(Color.Transparent)
        ) {
            
            if (dragOffset.value < 0f) {
                val redColor = if (isCustomColorEnabled) FlareTheme.colors.accent else FlareTheme.colors.disconnectedRed
                val deleteWidthDp = with(density) { (-dragOffset.value).toDp() }
                val deleteProgress = (kotlin.math.abs(dragOffset.value) / revealWidthPx).coerceIn(0f, 1f)

                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .align(Alignment.CenterEnd)
                        .width(deleteWidthDp)
                        .clipToBounds()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    redColor.copy(alpha = 0.9f),
                                    redColor
                                )
                            )
                        )
                        .clickable {
                            onDeleteClick()
                            snapToOffset(0f)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_close),
                        contentDescription = "Delete",
                        tint = Color.White,
                        modifier = Modifier
                            .size(24.dp)
                            .graphicsLayer {
                                scaleX = 0.6f + 0.4f * deleteProgress
                                scaleY = 0.6f + 0.4f * deleteProgress
                                alpha = deleteProgress
                            }
                    )
                }
            }

            
            if (onChainClick != null && dragOffset.value > 0f) {
                val chainColor = if (isCustomColorEnabled) {
                    FlareTheme.colors.accent
                } else {
                    if (isChained) FlareTheme.colors.disconnectedRed else FlareTheme.colors.connectedGreen
                }
                val chainWidthDp = with(density) { dragOffset.value.toDp() }
                val chainProgress = (dragOffset.value / thresholdPx).coerceIn(0f, 1f)

                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .align(Alignment.CenterStart)
                        .width(chainWidthDp)
                        .clipToBounds()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    chainColor,
                                    chainColor.copy(alpha = 0.9f)
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    val targetIconRes = if (isPastThreshold || isActionTriggered) {
                        if (isChained) R.drawable.ic_close_circle_outline else R.drawable.ic_check_circle_outline
                    } else {
                        R.drawable.ic_chain
                    }

                    AnimatedContent(
                        targetState = targetIconRes,
                        transitionSpec = {
                            (fadeIn(animationSpec = tween(180)) + scaleIn(initialScale = 0.7f, animationSpec = tween(180)))
                                .togetherWith(fadeOut(animationSpec = tween(140)) + scaleOut(targetScale = 0.7f, animationSpec = tween(140)))
                        },
                        label = "chainIconTransition"
                    ) { iconRes ->
                        Icon(
                            painter = painterResource(id = iconRes),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier
                                .size(24.dp)
                                .graphicsLayer {
                                    scaleX = 0.6f + 0.4f * chainProgress
                                    scaleY = 0.6f + 0.4f * chainProgress
                                    alpha = chainProgress
                                }
                        )
                    }
                }
            }
        }

        
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(dragOffset.value.roundToInt(), 0) }
                .draggable(
                    state = draggableState,
                    orientation = Orientation.Horizontal,
                    onDragStarted = {
                        isDragging = true
                    },
                    onDragStopped = { velocity ->
                        isDragging = false
                        if (dragOffset.value > 0f) {
                            val triggered = dragOffset.value >= thresholdPx || (velocity > 500f && dragOffset.value > thresholdPx * 0.7f)
                            if (triggered && onChainClick != null) {
                                isActionTriggered = true
                                onChainClick()
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                            snapToOffset(0f)
                        } else if (dragOffset.value < 0f) {
                            val targetOffset = if (velocity < -500f) {
                                -revealWidthPx
                            } else if (velocity > 500f) {
                                0f
                            } else if (dragOffset.value < -revealWidthPx * 0.5f) {
                                -revealWidthPx
                            } else {
                                0f
                            }
                            snapToOffset(targetOffset)
                        }
                    }
                )
        ) {
            content()

            if (isDeleteRevealed) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onTap = { snapToOffset(0f) }
                            )
                        }
                )
            }
        }
    }
}
