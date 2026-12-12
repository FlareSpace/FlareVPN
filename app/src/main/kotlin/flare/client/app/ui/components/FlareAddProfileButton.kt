package flare.client.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import flare.client.app.R
import flare.client.app.ui.i18n.I18n
import flare.client.app.util.GlassUtils

private val TouchTargetSize = 44.dp
private val IconSize = 22.dp

@Composable
fun FlareAddProfileButton(
    isLoading: Boolean,
    onClipboardClick: () -> Unit,
    onManualInputClick: () -> Unit,
    onQrScanClick: () -> Unit,
    onImportFileClick: () -> Unit,
    accentColor: Color,
    hazeState: HazeState? = null,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Box {
        Box(
            modifier = modifier
                .size(TouchTargetSize)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { menuExpanded = true },
            contentAlignment = Alignment.Center
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(IconSize),
                    color = accentColor,
                    strokeWidth = 2.dp
                )
            } else {
                Icon(
                    painter = painterResource(R.drawable.ic_plus),
                    contentDescription = I18n.strings.label_add_profiles,
                    tint = accentColor,
                    modifier = Modifier.size(IconSize)
                )
            }
        }

        FlareGlassMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
            items = listOf(
                GlassUtils.MenuItem(1, I18n.strings.btn_clipboard) {
                    menuExpanded = false
                    onClipboardClick()
                },
                GlassUtils.MenuItem(2, I18n.strings.menu_manual_input) {
                    menuExpanded = false
                    onManualInputClick()
                },
                GlassUtils.MenuItem(3, I18n.strings.menu_qr_code) {
                    menuExpanded = false
                    onQrScanClick()
                },
                GlassUtils.MenuItem(4, I18n.strings.menu_file) {
                    menuExpanded = false
                    onImportFileClick()
                }
            ),
            hazeState = hazeState,
            alignment = Alignment.TopEnd
        )
    }
}
