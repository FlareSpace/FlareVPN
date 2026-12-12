package flare.client.app.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ExifInterface
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import flare.client.app.ui.theme.FlareColors
import flare.client.app.ui.theme.FlareTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private const val PHOTO_FILE_NAME = "background_photo.jpg"
private const val PHOTO_SAMPLE_EDGE_PX = 128
private const val PHOTO_BOTTOM_BAND_START = 0.55f
private const val PHOTO_SIDE_BAND_END = 0.45f
private const val PHOTO_SIDE_BAND_START = 0.55f

private const val BG_EFFECT_GRADIENT = 1
private const val BG_EFFECT_AURORA = 2
private const val FADE_STEPS = 20

@Immutable
data class BottomBackdropTone(
    val color: Color,
    val brightness: Float,
    val saturation: Float
)

private fun Color.srgbBrightness(): Float =
    0.299f * red + 0.587f * green + 0.114f * blue

private fun Color.saturation(): Float {
    val maxChannel = maxOf(red, green, blue)
    val minChannel = minOf(red, green, blue)
    return if (maxChannel <= 0.0001f) 0f else (maxChannel - minChannel) / maxChannel
}

private fun toneOf(color: Color) = BottomBackdropTone(
    color = color,
    brightness = color.srgbBrightness(),
    saturation = color.saturation()
)

// Scaled glow so the approximated bottom band stays close to the rendered mesh.
private fun Color.withAlphaFactor(factor: Float) = copy(alpha = (alpha * factor).coerceIn(0f, 1f))

private fun gradientBottomColor(colors: FlareColors): Color {
    // Mirrors the mesh in FlareHomeBackground: all blobs are large enough to reach
    // the bottom band, and dark themes halve their opacity.
    val darkFactor = if (colors.isDark) 0.5f else 1f
    val whiteFactor = if (colors.isDark) 0.08f else 0.5f
    var result = colors.gradientBase
    result = colors.gradientBlueStart.withAlphaFactor(darkFactor).compositeOver(result)
    result = colors.gradientPurpleStart.withAlphaFactor(0.90f * darkFactor).compositeOver(result)
    result = colors.gradientMagentaStart.withAlphaFactor(0.70f * darkFactor).compositeOver(result)
    result = colors.gradientCyanStart.withAlphaFactor(1.50f * darkFactor).compositeOver(result)
    result = colors.gradientWhiteStart.withAlphaFactor(whiteFactor * 0.30f).compositeOver(result)
    return result
}

private fun auroraBottomColor(colors: FlareColors): Color {
    var result = colors.gradientBase
    result = colors.accent.copy(alpha = 0.45f).compositeOver(result)
    result = colors.accentEnd.copy(alpha = 0.35f).compositeOver(result)
    return result
}

@Composable
fun rememberBottomBackdropTone(
    backgroundType: Int,
    photoVisible: Boolean,
    photoSeed: String
): BottomBackdropTone {
    val context = LocalContext.current
    val colors = FlareTheme.colors
    var photoColor by remember(photoSeed) { mutableStateOf<Color?>(null) }

    LaunchedEffect(photoSeed, photoVisible, context) {
        if (photoVisible && photoColor == null) {
            photoColor = withContext(Dispatchers.IO) {
                samplePhotoBottomColor(File(context.filesDir, PHOTO_FILE_NAME))
            }
        }
    }

    return remember(backgroundType, photoVisible, photoColor, colors) {
        val sampled = photoColor
        when {
            photoVisible && sampled != null -> {
                val overlay = if (colors.isDark) {
                    Color.Black.copy(alpha = 0.30f)
                } else {
                    Color.White.copy(alpha = 0.10f)
                }
                toneOf(overlay.compositeOver(sampled))
            }
            backgroundType == BG_EFFECT_GRADIENT -> toneOf(gradientBottomColor(colors))
            backgroundType == BG_EFFECT_AURORA -> toneOf(auroraBottomColor(colors))
            else -> toneOf(colors.gradientBase)
        }
    }
}

/**
 * Bottom content fade. It covers exactly the area from the top edge of the nav panel to the
 * bottom of the screen, so nothing is dimmed above the panel. The overlay has no shape, no
 * side edges and no halo: it is a single continuous vertical gradient that dissolves into
 * the bottom edge, and its hue follows the backdrop instead of always being neutral black.
 */
@Composable
fun BottomNavScrim(
    visibility: Float,
    tone: BottomBackdropTone,
    panelHeight: Dp,
    bottomInset: Dp,
    modifier: Modifier = Modifier
) {
    if (visibility <= 0.01f) return

    val isDark = FlareTheme.colors.isDark
    val hsv = remember(tone.color) {
        val values = FloatArray(3)
        android.graphics.Color.colorToHSV(tone.color.toArgb(), values)
        values
    }
    val saturation = hsv[1]

    val veil: Color
    val peakAlpha: Float
    if (isDark) {
        val hueTint = Color.hsv(hsv[0], (saturation * 1.50f).coerceIn(0f, 1f), 0.50f)
        veil = lerp(Color.Black, hueTint, (0.24f + 0.55f * saturation).coerceIn(0.24f, 0.78f))
        peakAlpha = (0.76f - 0.08f * saturation - 0.10f * tone.brightness).coerceIn(0.52f, 0.76f)
    } else {
        val hueTint = Color.hsv(hsv[0], (saturation * 1.30f).coerceIn(0f, 1f), 0.97f)
        veil = lerp(Color.White, hueTint, 0.24f + 0.35f * saturation)
        peakAlpha = (0.46f + 0.10f * tone.brightness).coerceIn(0.42f, 0.56f)
    }

    val scrimColor by animateColorAsState(
        targetValue = veil.copy(alpha = peakAlpha),
        animationSpec = tween(durationMillis = 400),
        label = "bottomScrimColor"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(panelHeight + bottomInset)
            .graphicsLayer { alpha = visibility }
    ) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas

        // Smoothstep keeps the first pixel fully transparent and the last one at full
        // strength, so the fade never produces a visible seam at either end.
        val veilColors = List(FADE_STEPS) { index ->
            val progress = index / (FADE_STEPS - 1f)
            scrimColor.copy(alpha = scrimColor.alpha * smoothStep(progress))
        }

        drawRect(
            brush = Brush.verticalGradient(
                colors = veilColors,
                startY = 0f,
                endY = size.height
            )
        )
    }
}

private fun smoothStep(value: Float): Float = value * value * (3f - 2f * value)

private fun samplePhotoBottomColor(file: File): Color? {
    if (!file.isFile) return null

    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    var sampleSize = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sampleSize * 2) >= PHOTO_SAMPLE_EDGE_PX) {
        sampleSize *= 2
    }

    val bitmap = BitmapFactory.decodeFile(
        file.path,
        BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.RGB_565
        }
    ) ?: return null

    return try {
        sampleBottomBand(bitmap, readOrientation(file))
    } finally {
        bitmap.recycle()
    }
}

private fun readOrientation(file: File): Int = runCatching {
    ExifInterface(file.absolutePath).getAttributeInt(
        ExifInterface.TAG_ORIENTATION,
        ExifInterface.ORIENTATION_NORMAL
    )
}.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

private fun sampleBottomBand(bitmap: Bitmap, orientation: Int): Color? {
    val width = bitmap.width
    val height = bitmap.height
    if (width <= 0 || height <= 0) return null

    val left: Int
    val top: Int
    val right: Int
    val bottom: Int
    when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> {
            left = 0
            top = 0
            right = (width * PHOTO_SIDE_BAND_END).toInt()
            bottom = height
        }
        ExifInterface.ORIENTATION_ROTATE_180 -> {
            left = 0
            top = 0
            right = width
            bottom = (height * PHOTO_SIDE_BAND_END).toInt()
        }
        ExifInterface.ORIENTATION_ROTATE_270 -> {
            left = (width * PHOTO_SIDE_BAND_START).toInt()
            top = 0
            right = width
            bottom = height
        }
        else -> {
            left = 0
            top = (height * PHOTO_BOTTOM_BAND_START).toInt()
            right = width
            bottom = height
        }
    }

    val bandWidth = right - left
    val bandHeight = bottom - top
    if (bandWidth <= 0 || bandHeight <= 0) return null

    val pixels = IntArray(bandWidth * bandHeight)
    bitmap.getPixels(pixels, 0, bandWidth, left, top, bandWidth, bandHeight)

    var red = 0L
    var green = 0L
    var blue = 0L
    var count = 0
    var index = 0
    while (index < pixels.size) {
        val pixel = pixels[index]
        red += (pixel shr 16) and 0xFF
        green += (pixel shr 8) and 0xFF
        blue += pixel and 0xFF
        count++
        index += 2
    }
    if (count == 0) return null

    return Color(
        red = (red.toFloat() / count) / 255f,
        green = (green.toFloat() / count) / 255f,
        blue = (blue.toFloat() / count) / 255f
    )
}
