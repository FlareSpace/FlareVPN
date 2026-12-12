package flare.client.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.RadialGradientShader
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import flare.client.app.ui.viewmodel.VpnViewModel
import flare.client.app.ui.theme.FlareTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class RayProperty(
    val baseAngle: Float,
    val seed1: Float,
    val seed2: Float,
    val seed3: Float,
    val type: Int,
    val baseLengthFactor: Float,
    val targetThicknessDp: Float,
    val activeColor: Color,
    val hasSpark: Boolean,
    val offAlpha: Float
)

private object FireworkTimeKeeper {
    var accumulatedTime = 0f
    var lastFrameTime = 0L

    fun getUpdatedTime(frameTimeNanos: Long, timeSpeed: Float): Float {
        if (lastFrameTime == 0L || frameTimeNanos < lastFrameTime) {
            lastFrameTime = frameTimeNanos
            return accumulatedTime
        }
        var deltaNanos = frameTimeNanos - lastFrameTime
        if (deltaNanos > 0) {
            if (deltaNanos > 100_000_000L) { 
                deltaNanos = 16_666_666L
            }
            accumulatedTime += (deltaNanos / 1_000_000_000f) * timeSpeed
            lastFrameTime = frameTimeNanos
        }
        return accumulatedTime
    }
}

@Composable
fun FlareFireworkButton(
    connectionState: flare.client.app.ui.viewmodel.VpnViewModel.ConnectionState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    buttonSize: Dp = 300.dp,
    backgroundType: Int = 1,
    isCustomColorEnabled: Boolean = false,
    isChangeLaunchButtonColorEnabled: Boolean = false
) {
    val useCustomColors = isCustomColorEnabled && isChangeLaunchButtonColorEnabled
    val accent = FlareTheme.colors.accent
    val accentEnd = FlareTheme.colors.accentEnd
    var scale by remember { mutableStateOf(1f) }

    
    val totalActiveProgress by animateFloatAsState(
        targetValue = if (connectionState == flare.client.app.ui.viewmodel.VpnViewModel.ConnectionState.CONNECTING ||
                          connectionState == flare.client.app.ui.viewmodel.VpnViewModel.ConnectionState.RECONNECTING ||
                          connectionState == flare.client.app.ui.viewmodel.VpnViewModel.ConnectionState.CONNECTED) 1f else 0f,
        animationSpec = tween(durationMillis = 600, easing = LinearOutSlowInEasing),
        label = "totalActiveProgress"
    )

    
    val connectedProgress by animateFloatAsState(
        targetValue = if (connectionState == flare.client.app.ui.viewmodel.VpnViewModel.ConnectionState.CONNECTED) 1f else 0f,
        animationSpec = tween(durationMillis = 800, easing = LinearOutSlowInEasing),
        label = "connectedProgress"
    )

    val animatedScale by animateFloatAsState(
        targetValue = scale,
        animationSpec = tween(durationMillis = 100),
        label = "scale"
    )

    val isConnected = connectionState == flare.client.app.ui.viewmodel.VpnViewModel.ConnectionState.CONNECTED
    var isPlayingPhase by remember { mutableStateOf(true) }

    LaunchedEffect(isConnected) {
        if (isConnected) {
            while (true) {
                val cycle = (android.os.SystemClock.uptimeMillis() % 7000L)
                val delayTime = if (cycle < 4000L) {
                    isPlayingPhase = true
                    4000L - cycle
                } else {
                    isPlayingPhase = false
                    7000L - cycle
                }
                kotlinx.coroutines.delay(delayTime)
            }
        } else {
            isPlayingPhase = true
        }
    }

    val timeSpeed by animateFloatAsState(
        targetValue = if (isPlayingPhase) 1f else 0.05f,
        animationSpec = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
        label = "timeSpeed"
    )
    
    val breathAlpha by animateFloatAsState(
        targetValue = if (isPlayingPhase) 1f else 0.7f,
        animationSpec = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
        label = "breathAlpha"
    )
    
    val isAnimatingState = remember {
        derivedStateOf {
            totalActiveProgress > 0f || connectedProgress > 0f
        }
    }

    var time by remember { mutableFloatStateOf(FireworkTimeKeeper.accumulatedTime) }

    LaunchedEffect(isAnimatingState.value) {
        if (isAnimatingState.value) {
            var lastDrawTime = 0L
            val targetFrameNanos = 1_000_000_000L / 60L
            while (true) {
                withFrameNanos { frameTime ->
                    if (lastDrawTime == 0L || frameTime - lastDrawTime >= targetFrameNanos) {
                        time = FireworkTimeKeeper.getUpdatedTime(frameTime, timeSpeed)
                        lastDrawTime = frameTime
                    }
                }
            }
        }
    }

    val isDark = FlareTheme.colors.isDark
    val useDarkShadow = isDark && backgroundType == 0

    
    val offColor = if (isDark) Color(0xFF4A4A4A) else Color(0xFF8E9EB2)
    val offDotColor = if (isDark) Color(0xFF5A5A5A) else Color(0xFFA8B7CE)

    
    val totalRays = 42

    val rayProperties = remember(useCustomColors, accent, accentEnd) {
        List(totalRays) { i ->
            val baseAngle = (i.toFloat() / totalRays) * 2f * PI.toFloat()
            val seed1 = ((i * 97 + 31) % 100) / 100f
            val seed2 = ((i * 43 + 17) % 100) / 100f
            val seed3 = ((i * 71 + 53) % 100) / 100f
            
            val type = when {
                i % 6 == 0 -> 0 
                i % 3 == 0 -> 1 
                else -> 2       
            }
            
            val baseLengthFactor = when (type) {
                0 -> 0.75f + seed1 * 0.15f
                1 -> 0.45f + seed1 * 0.15f
                else -> 0.2f + seed1 * 0.15f
            }
            
            val targetThicknessDp = when (type) {
                0 -> 3.5f + seed2 * 1.0f
                1 -> 2.0f + seed2 * 1.0f
                else -> 1.2f + seed2 * 0.8f
            }
            
            val activeColor = if (useCustomColors) {
                when (type) {
                    0 -> if (seed3 > 0.4f) Color.White else accent
                    1 -> if (seed3 > 0.6f) accentEnd else if (seed3 > 0.3f) accent else Color.White
                    else -> if (seed3 > 0.5f) lerp(accent, Color.White, 0.3f) else lerp(accent, accentEnd, 0.5f)
                }
            } else {
                when (type) {
                    0 -> if (seed3 > 0.4f) Color.White else Color(0xFFFF1493) 
                    1 -> if (seed3 > 0.6f) Color(0xFFE040FB) else if (seed3 > 0.3f) Color(0xFFFF007F) else Color.White
                    else -> if (seed3 > 0.5f) Color(0xFFFF69B4) else Color(0xFFD500F9)
                }
            }
            
            val hasSpark = type == 0 || (type == 1 && seed1 > 0.4f)
            val offAlpha = 0.4f + seed2 * 0.3f

            RayProperty(
                baseAngle = baseAngle,
                seed1 = seed1,
                seed2 = seed2,
                seed3 = seed3,
                type = type,
                baseLengthFactor = baseLengthFactor,
                targetThicknessDp = targetThicknessDp,
                activeColor = activeColor,
                hasSpark = hasSpark,
                offAlpha = offAlpha
            )
        }
    }

    val distinctActiveColors = remember(rayProperties) { rayProperties.map { it.activeColor }.distinct() }

    val sharedMatrix = remember { android.graphics.Matrix() }

    val offPaints = remember(offColor) {
        android.graphics.Paint().apply {
            isAntiAlias = true
            style = android.graphics.Paint.Style.STROKE
            strokeCap = android.graphics.Paint.Cap.ROUND
            shader = android.graphics.LinearGradient(
                0f, 0f, 1f, 0f,
                intArrayOf(
                    offColor.toArgb(),
                    offColor.copy(alpha = 0.9f).toArgb(),
                    offColor.copy(alpha = 0.05f).toArgb()
                ),
                null,
                android.graphics.Shader.TileMode.CLAMP
            )
        }
    }

    val activePaints = remember(distinctActiveColors) {
        distinctActiveColors.associateWith { activeColor ->
            android.graphics.Paint().apply {
                isAntiAlias = true
                style = android.graphics.Paint.Style.STROKE
                strokeCap = android.graphics.Paint.Cap.ROUND
                shader = android.graphics.LinearGradient(
                    0f, 0f, 1f, 0f,
                    intArrayOf(
                        activeColor.toArgb(),
                        activeColor.copy(alpha = 0.9f).toArgb(),
                        activeColor.copy(alpha = 0.05f).toArgb()
                    ),
                    null,
                    android.graphics.Shader.TileMode.CLAMP
                )
            }
        }
    }

    val sparkPaints = remember(distinctActiveColors, useCustomColors, accent) {
        distinctActiveColors.associateWith { activeColor ->
            val glowColor = if (activeColor == Color.White) {
                if (useCustomColors) accent else Color(0xFFFF007F)
            } else {
                activeColor
            }
            android.graphics.Paint().apply {
                isAntiAlias = true
                style = android.graphics.Paint.Style.FILL
                shader = android.graphics.RadialGradient(
                    0f, 0f, 1f,
                    intArrayOf(
                        glowColor.copy(alpha = 0.65f).toArgb(),
                        Color.Transparent.toArgb()
                    ),
                    null,
                    android.graphics.Shader.TileMode.CLAMP
                )
            }
        }
    }

    val vignetteBrush = remember(useDarkShadow, useCustomColors, accent) {
        object : ShaderBrush() {
            override fun createShader(size: Size): Shader {
                val maxRadius = size.width / 2.3f
                val center = Offset(size.width / 2, size.height / 2)
                val colorStart = if (useCustomColors) accent.copy(alpha = 0.2f) else Color(0xFF1A0033).copy(alpha = 0.85f)
                val colorEnd = Color(0xFF0D001A).copy(alpha = 0.95f)
                return RadialGradientShader(
                    colors = listOf(
                        colorStart,
                        colorEnd,
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxRadius * 1.05f
                )
            }
        }
    }

    val ambientGlowBrush = remember(useDarkShadow, useCustomColors, accent, accentEnd) {
        object : ShaderBrush() {
            override fun createShader(size: Size): Shader {
                val maxRadius = size.width / 2.3f
                val center = Offset(size.width / 2, size.height / 2)
                val colorStart = if (useCustomColors) accent else Color(0xFFFF007F)
                val colorEnd = if (useCustomColors) accentEnd else Color(0xFF7B1FA2)
                return RadialGradientShader(
                    colors = listOf(
                        colorStart.copy(alpha = 0.4f),
                        colorEnd.copy(alpha = 0.15f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxRadius * (if (useDarkShadow) 0.85f else 0.75f)
                )
            }
        }
    }

    val hotPinkCoreBrush = remember(useCustomColors, accent, accentEnd) {
        object : ShaderBrush() {
            override fun createShader(size: Size): Shader {
                val maxRadius = size.width / 2.3f
                val center = Offset(size.width / 2, size.height / 2)
                val colorStart = if (useCustomColors) accent else Color(0xFFFF1493)
                val colorEnd = if (useCustomColors) accentEnd else Color(0xFFD500F9)
                return RadialGradientShader(
                    colors = listOf(
                        colorStart.copy(alpha = 0.9f),
                        colorEnd.copy(alpha = 0.4f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxRadius * 0.5f
                )
            }
        }
    }

    val blindingWhiteBrush = remember(useCustomColors, accent) {
        object : ShaderBrush() {
            override fun createShader(size: Size): Shader {
                val maxRadius = size.width / 2.3f
                val center = Offset(size.width / 2, size.height / 2)
                val glowColor = if (useCustomColors) accent else Color(0xFFFFB6C1)
                return RadialGradientShader(
                    colors = listOf(
                        Color.White,
                        Color.White.copy(alpha = 0.8f),
                        glowColor.copy(alpha = 0.2f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxRadius * 0.25f
                )
            }
        }
    }

    Box(
        modifier = modifier
            .requiredSize(buttonSize)
            .graphicsLayer {
                this.scaleX = animatedScale
                this.scaleY = animatedScale
            },
        contentAlignment = Alignment.Center
    ) {
        
        Box(
            modifier = Modifier
                .requiredSize(buttonSize * 0.5f)
                .clip(CircleShape)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            scale = 0.92f
                            tryAwaitRelease()
                            scale = 1f
                            onClick()
                        }
                    )
                }
        )
        Canvas(modifier = Modifier.fillMaxSize()) {
            val dpToPx = 1.dp.toPx()
            val center = Offset(size.width / 2, size.height / 2)
            val maxRadius = size.width / 2.3f

            
            if (useDarkShadow && totalActiveProgress > 0f) {
                val vignetteRadius = maxRadius * 1.05f
                drawCircle(
                    brush = vignetteBrush,
                    radius = vignetteRadius,
                    center = center,
                    alpha = totalActiveProgress
                )
            }

            
            if (totalActiveProgress > 0f) {
                
                val ambientGlowRadius = maxRadius * (if (useDarkShadow) 0.85f else 0.75f)
                drawCircle(
                    brush = ambientGlowBrush,
                    radius = ambientGlowRadius,
                    center = center,
                    alpha = totalActiveProgress
                )
                
                
                drawCircle(
                    brush = hotPinkCoreBrush,
                    radius = maxRadius * 0.5f,
                    center = center,
                    alpha = totalActiveProgress
                )
                
                
                drawCircle(
                    brush = blindingWhiteBrush,
                    radius = maxRadius * 0.25f,
                    center = center,
                    alpha = totalActiveProgress
                )
            }
            
            
            if (totalActiveProgress < 1f) {
                val iconAlpha = 1f - totalActiveProgress
                val iconColor = offColor.copy(alpha = iconAlpha)
                
                val iconRadius = maxRadius * 0.22f
                val strokeWidth = 3f * dpToPx
                
                
                drawArc(
                    color = iconColor,
                    startAngle = -60f,
                    sweepAngle = 300f,
                    useCenter = false,
                    topLeft = Offset(center.x - iconRadius, center.y - iconRadius),
                    size = Size(iconRadius * 2, iconRadius * 2),
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
                
                
                drawLine(
                    color = iconColor,
                    start = Offset(center.x, center.y - iconRadius * 0.2f),
                    end = Offset(center.x, center.y - iconRadius * 1.2f),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round
                )
            }

            
            
            for (i in 0 until totalRays) {
                val prop = rayProperties[i]

                val pulsePhase = sin(time * (2.5f + prop.seed1) + i.toFloat() * 0.5f)
                val targetLength = maxRadius * prop.baseLengthFactor * (0.95f + 0.05f * pulsePhase)
                
                
                val angleOffset = (prop.seed1 - 0.5f) * 0.12f 
                val rotation = time * 0.025f

                
                val ringRadius = maxRadius * 0.45f
                val staticInner = ringRadius
                val staticLength = ringRadius + (2.5f * dpToPx) 

                val currentAngle = lerp(prop.baseAngle, prop.baseAngle + angleOffset, connectedProgress) + rotation
                val currentLength = lerp(staticLength, targetLength, connectedProgress)
                
                
                val targetInner = maxRadius * (0.02f + 0.05f * prop.seed2)
                val currentInner = lerp(staticInner, targetInner, connectedProgress)
                
                val startX = center.x + cos(currentAngle) * currentInner
                val startY = center.y + sin(currentAngle) * currentInner
                val endX = center.x + cos(currentAngle) * currentLength
                val endY = center.y + sin(currentAngle) * currentLength

                val onAlpha = 0.85f + 0.15f * sin(time * 4f + i * 2f)
                val currentAlpha = lerp(prop.offAlpha, onAlpha, totalActiveProgress) * breathAlpha
                
                val thickness = lerp(1.5f * dpToPx, prop.targetThicknessDp * dpToPx, connectedProgress)

                
                val isHaloTarget = if (useCustomColors) {
                    (prop.activeColor == Color.White || prop.activeColor == accent) && totalActiveProgress > 0f
                } else {
                    (prop.activeColor == Color.White || prop.activeColor == Color(0xFFFF1493)) && totalActiveProgress > 0f
                }

                if (isHaloTarget) {
                    val haloColor = if (useCustomColors) {
                        if (prop.activeColor == Color.White) accent else accentEnd
                    } else {
                        if (prop.activeColor == Color.White) Color(0xFFFF007F) else Color(0xFF9C27B0)
                    }
                    drawLine(
                        color = haloColor.copy(alpha = currentAlpha * 0.5f * totalActiveProgress),
                        start = Offset(startX, startY),
                        end = Offset(endX, endY),
                        strokeWidth = thickness * 2.2f,
                        cap = StrokeCap.Round
                    )
                }

                
                val dx = endX - startX
                val dy = endY - startY
                val distance = currentLength - currentInner
                val angleDeg = Math.toDegrees(kotlin.math.atan2(dy.toDouble(), dx.toDouble())).toFloat()

                sharedMatrix.reset()
                sharedMatrix.postScale(distance, 1f)
                sharedMatrix.postRotate(angleDeg)
                sharedMatrix.postTranslate(startX, startY)

                val nativeCanvas = drawContext.canvas.nativeCanvas

                
                if (totalActiveProgress < 1f) {
                    val alphaOff = (currentAlpha * (1f - totalActiveProgress) * 255).toInt()
                    if (alphaOff > 0) {
                        offPaints.alpha = alphaOff
                        offPaints.strokeWidth = thickness
                        offPaints.shader.setLocalMatrix(sharedMatrix)
                        nativeCanvas.drawLine(startX, startY, endX, endY, offPaints)
                    }
                }
                
                if (totalActiveProgress > 0f) {
                    val alphaOn = (currentAlpha * totalActiveProgress * 255).toInt()
                    if (alphaOn > 0) {
                        val activePaint = activePaints[prop.activeColor]
                        if (activePaint != null) {
                            activePaint.alpha = alphaOn
                            activePaint.strokeWidth = thickness
                            activePaint.shader.setLocalMatrix(sharedMatrix)
                            nativeCanvas.drawLine(startX, startY, endX, endY, activePaint)
                        }
                    }
                }
                
                
                if (prop.hasSpark && connectedProgress > 0.1f) {
                    
                    val gap = (3f + prop.seed3 * 4f) * dpToPx * connectedProgress
                    val sparkDist = currentLength + gap
                    
                    val sparkX = center.x + cos(currentAngle) * sparkDist
                    val sparkY = center.y + sin(currentAngle) * sparkDist
                    
                    val sparkRadius = thickness * 0.7f * lerp(0.5f, 1f, totalActiveProgress)
                    val sparkAlpha = currentAlpha * (0.7f + 0.3f * sin(time * 5f + i)) * connectedProgress
                    
                    if (sparkAlpha > 0f) {
                        val sparkColor = lerp(offDotColor, prop.activeColor, totalActiveProgress)
                        
                        
                        if (totalActiveProgress > 0f) {
                            val alphaGlow = (sparkAlpha * 0.65f * totalActiveProgress * 255).toInt()
                            if (alphaGlow > 0) {
                                val sPaint = sparkPaints[prop.activeColor]
                                if (sPaint != null) {
                                    sPaint.alpha = alphaGlow
                                    val sparkGlowRadius = sparkRadius * 3.5f
                                    sharedMatrix.reset()
                                    sharedMatrix.postScale(sparkGlowRadius, sparkGlowRadius)
                                    sharedMatrix.postTranslate(sparkX, sparkY)
                                    sPaint.shader.setLocalMatrix(sharedMatrix)
                                    nativeCanvas.drawCircle(sparkX, sparkY, sparkGlowRadius, sPaint)
                                }
                            }
                        }
                        
                        
                        drawCircle(
                            color = sparkColor.copy(alpha = sparkAlpha),
                            radius = sparkRadius,
                            center = Offset(sparkX, sparkY)
                        )
                    }
                }
            }
        }
    }
}

