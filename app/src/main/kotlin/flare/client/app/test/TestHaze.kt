package flare.client.app.test

import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.hazeBlur
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

fun Modifier.testHaze(state: HazeState) = this.hazeBlur(
    input = HazeInput.Sources(state),
    style = HazeBlurStyle {
        blurRadius(15.dp)
        mask(
            Brush.verticalGradient(
                colors = listOf(Color.Black, Color.Black, Color.Transparent)
            )
        )
        progressive(HazeProgressive.verticalGradient(startY = 0f, endY = 100f))
    }
)
