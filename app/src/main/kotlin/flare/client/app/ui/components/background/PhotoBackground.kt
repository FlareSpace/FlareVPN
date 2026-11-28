package flare.client.app.ui.components.background

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import flare.client.app.ui.theme.FlareTheme
import java.io.File

@Composable
fun PhotoBackground(
    photoSeed: String = "default",
    blurEnabled: Boolean = false,
    blurIntensity: Int = 50,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isDark = FlareTheme.colors.isDark

    val overlayColor = if (isDark) {
        Color.Black.copy(alpha = 0.3f)
    } else {
        Color.White.copy(alpha = 0.1f)
    }

    val fileToLoad = File(context.filesDir, "background_photo.jpg")
    val fileExists = fileToLoad.exists()
    val blurRadius = if (blurEnabled) (blurIntensity.coerceIn(1, 100) / 100f * 25f).dp else 0.dp

    Box(modifier = modifier.fillMaxSize()) {
        if (fileExists) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(fileToLoad)
                    .crossfade(300)
                    .memoryCacheKey("background_photo_$photoSeed")
                    .diskCacheKey("background_photo_$photoSeed")
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (blurEnabled) Modifier.blur(blurRadius) else Modifier)
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(overlayColor)
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(FlareTheme.colors.gradientBase)
            )
        }
    }
}
