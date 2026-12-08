package flare.client.app.ui

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeState
import flare.client.app.R
import flare.client.app.data.model.DisplayItem
import flare.client.app.data.routing.CustomRuleGroup
import flare.client.app.data.routing.CustomRuleSet
import flare.client.app.data.routing.OUTBOUND_BLOCK
import flare.client.app.data.routing.OUTBOUND_DIRECT
import flare.client.app.data.routing.OUTBOUND_PROXY
import flare.client.app.ui.components.FlareCard
import flare.client.app.ui.components.FlareGlassButton
import flare.client.app.ui.components.FlareGlassSwitch
import flare.client.app.ui.components.FlareWizardInputField
import flare.client.app.ui.components.GeologicaMedium
import flare.client.app.ui.components.GeologicaRegular
import flare.client.app.ui.components.GlassIconContainer
import flare.client.app.ui.components.dialogs.GlassDialog
import flare.client.app.ui.i18n.I18n
import flare.client.app.ui.theme.FlareTheme
import java.text.SimpleDateFormat
import java.util.Date

private val customTargetVisuals = mapOf(
    OUTBOUND_PROXY to RuleVisual(R.drawable.ic_cloud, Color(0xFF5B8CFF)),
    OUTBOUND_DIRECT to RuleVisual(R.drawable.ic_check, Color(0xFF34C759)),
    OUTBOUND_BLOCK to RuleVisual(R.drawable.ic_close, Color(0xFFFF3B30))
)

@Composable
internal fun CustomGroupRow(
    outbound: String,
    group: CustomRuleGroup,
    showDivider: Boolean,
    onClick: () -> Unit
) {
    val strings = I18n.strings
    val visual = customTargetVisuals[outbound] ?: RuleVisual(R.drawable.ic_routing_filled, FlareTheme.colors.accent)
    val count = group.domains.size + group.ips.size

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassIconContainer(iconBgColor = visual.color) {
                Icon(
                    painter = painterResource(visual.icon),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(17.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = targetLabel(outbound),
                    fontFamily = GeologicaMedium,
                    fontSize = 15.sp,
                    color = FlareTheme.colors.textPrimary
                )
                Text(
                    text = if (count == 0) strings.routing_custom_group_empty
                    else strings.routing_custom_group_count.format(count),
                    fontFamily = GeologicaRegular,
                    fontSize = 12.sp,
                    color = FlareTheme.colors.textSecondary,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            Icon(
                painter = painterResource(R.drawable.ic_arrow_right),
                contentDescription = null,
                tint = FlareTheme.colors.textSecondary.copy(alpha = 0.6f),
                modifier = Modifier.size(14.dp)
            )
        }
        if (showDivider) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 60.dp)
                    .height(1.dp)
                    .background(FlareTheme.colors.dividerColor)
            )
        }
    }
}

@Composable
internal fun CustomRuleSetCard(
    ruleSet: CustomRuleSet,
    isDownloading: Boolean,
    accentColor: Color,
    onToggle: (Boolean) -> Unit,
    onOutboundChange: (String) -> Unit,
    onUpdate: () -> Unit,
    onDelete: () -> Unit
) {
    val strings = I18n.strings
    val locale = LocalConfiguration.current.locales[0]
    val isLocal = ruleSet.url.isBlank()

    FlareCard(
        cornerType = DisplayItem.CornerType.ALL,
        cornerRadius = 20.dp,
        paddingHorizontal = 16.dp,
        paddingVertical = 14.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassIconContainer(iconBgColor = if (isLocal) Color(0xFF8E8E93) else Color(0xFF5B8CFF)) {
                Icon(
                    painter = painterResource(if (isLocal) R.drawable.ic_download else R.drawable.ic_cloud),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(17.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = ruleSet.name,
                    fontFamily = GeologicaMedium,
                    fontSize = 15.sp,
                    color = FlareTheme.colors.textPrimary
                )
                Text(
                    text = if (isLocal) strings.routing_custom_local_file else ruleSet.url,
                    fontFamily = GeologicaRegular,
                    fontSize = 11.sp,
                    color = FlareTheme.colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            FlareGlassSwitch(
                checked = ruleSet.enabled,
                onCheckedChange = onToggle,
                accentColor = accentColor
            )
        }

        AnimatedVisibility(visible = ruleSet.enabled) {
            Column {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp)
                        .height(1.dp)
                        .background(FlareTheme.colors.dividerColor)
                )
                Text(
                    text = strings.routing_direction,
                    fontFamily = GeologicaRegular,
                    fontSize = 12.sp,
                    color = FlareTheme.colors.textSecondary,
                    modifier = Modifier.padding(top = 12.dp, bottom = 8.dp)
                )
                RuleModeSelector(
                    mode = ruleSet.outbound,
                    accentColor = accentColor,
                    onModeClick = onOutboundChange
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isDownloading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            color = accentColor,
                            strokeWidth = 2.dp,
                            trackColor = Color.Transparent
                        )
                        Text(
                            text = strings.routing_custom_downloading,
                            fontFamily = GeologicaRegular,
                            fontSize = 12.sp,
                            color = FlareTheme.colors.textSecondary,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    } else {
                        val status = if (ruleSet.lastUpdate > 0L) {
                            strings.routing_update_status.format(
                                SimpleDateFormat("dd.MM.yyyy", locale).format(Date(ruleSet.lastUpdate))
                            )
                        } else strings.routing_not_downloaded
                        Text(
                            text = status,
                            fontFamily = GeologicaRegular,
                            fontSize = 12.sp,
                            color = FlareTheme.colors.textSecondary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    if (!isLocal && !isDownloading) {
                        FlareGlassButton(
                            onClick = onUpdate,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_refresh),
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    FlareGlassButton(
                        onClick = onDelete,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_delete),
                            contentDescription = null,
                            tint = Color(0xFFFF453A),
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun AddRuleSetButton(
    text: String,
    accentColor: Color,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(shape)
            .background(accentColor.copy(alpha = 0.10f))
            .border(1.dp, accentColor.copy(alpha = 0.22f), shape)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_plus),
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            fontFamily = GeologicaMedium,
            fontSize = 13.sp,
            color = accentColor
        )
    }
}

@Composable
internal fun RuleGroupEditorDialog(
    group: CustomRuleGroup,
    accentColor: Color,
    hazeState: HazeState,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    val strings = I18n.strings
    var domains by remember { mutableStateOf(group.domains.joinToString("\n")) }
    var ips by remember { mutableStateOf(group.ips.joinToString("\n")) }

    GlassDialog(
        onDismissRequest = onDismiss,
        maxWidthDp = 380,
        hazeState = hazeState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Text(
                text = "${strings.routing_custom_section} · ${targetLabel(group.outbound)}",
                fontFamily = GeologicaMedium,
                fontSize = 18.sp,
                color = FlareTheme.colors.textPrimary
            )
            Text(
                text = strings.routing_custom_editor_hint,
                fontFamily = GeologicaRegular,
                fontSize = 12.sp,
                color = FlareTheme.colors.textSecondary,
                modifier = Modifier.padding(top = 6.dp, bottom = 16.dp)
            )
            MultilineField(
                label = strings.routing_custom_domains,
                value = domains,
                onValueChange = { domains = it },
                hint = strings.routing_custom_domains_hint,
                accentColor = accentColor
            )
            Spacer(modifier = Modifier.height(12.dp))
            MultilineField(
                label = strings.routing_custom_ips,
                value = ips,
                onValueChange = { ips = it },
                hint = strings.routing_custom_ips_hint,
                accentColor = accentColor
            )
            Spacer(modifier = Modifier.height(20.dp))
            DialogActions(
                accentColor = accentColor,
                confirmText = strings.btn_save,
                onDismiss = onDismiss,
                onConfirm = { onSave(domains, ips) }
            )
        }
    }
}

@Composable
internal fun AddRuleSetDialog(
    selectedFileUri: Uri?,
    selectedFileName: String?,
    accentColor: Color,
    hazeState: HazeState,
    onPickFile: () -> Unit,
    onDismiss: () -> Unit,
    onAdd: (String, String, String) -> Unit
) {
    val strings = I18n.strings
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var outbound by remember { mutableStateOf(OUTBOUND_PROXY) }
    val canAdd = url.isNotBlank() || selectedFileUri != null

    GlassDialog(
        onDismissRequest = onDismiss,
        maxWidthDp = 380,
        hazeState = hazeState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Text(
                text = strings.routing_custom_add_set,
                fontFamily = GeologicaMedium,
                fontSize = 18.sp,
                color = FlareTheme.colors.textPrimary,
                modifier = Modifier.padding(bottom = 16.dp)
            )
            FlareWizardInputField(
                title = strings.routing_custom_name,
                value = name,
                onValueChange = { name = it },
                hint = strings.routing_custom_name_hint,
                accentColor = accentColor
            )
            Spacer(modifier = Modifier.height(12.dp))
            FlareWizardInputField(
                title = strings.routing_custom_url,
                value = url,
                onValueChange = { url = it },
                hint = strings.routing_custom_url_hint,
                keyboardType = KeyboardType.Uri,
                isValid = url.isNotBlank(),
                accentColor = accentColor
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = strings.routing_custom_or_file,
                fontFamily = GeologicaRegular,
                fontSize = 12.sp,
                color = FlareTheme.colors.textSecondary,
                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accentColor.copy(alpha = 0.08f))
                    .border(1.dp, accentColor.copy(alpha = 0.18f), RoundedCornerShape(12.dp))
                    .clickable(onClick = onPickFile)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_download),
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = strings.routing_custom_pick_file,
                    fontFamily = GeologicaMedium,
                    fontSize = 13.sp,
                    color = accentColor
                )
            }
            if (selectedFileName != null) {
                Text(
                    text = strings.routing_custom_file_selected.format(selectedFileName),
                    fontFamily = GeologicaRegular,
                    fontSize = 11.sp,
                    color = FlareTheme.colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 8.dp, start = 4.dp)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = strings.routing_direction,
                fontFamily = GeologicaRegular,
                fontSize = 12.sp,
                color = FlareTheme.colors.textSecondary,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            RuleModeSelector(
                mode = outbound,
                accentColor = accentColor,
                onModeClick = { outbound = it }
            )
            Spacer(modifier = Modifier.height(20.dp))
            DialogActions(
                accentColor = accentColor,
                confirmText = strings.btn_add,
                confirmEnabled = canAdd,
                onDismiss = onDismiss,
                onConfirm = { onAdd(name, url, outbound) }
            )
        }
    }
}

@Composable
private fun MultilineField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    hint: String,
    accentColor: Color
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            fontFamily = GeologicaRegular,
            fontSize = 13.sp,
            color = FlareTheme.colors.textSecondary,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(FlareTheme.colors.bgItem.copy(alpha = 0.5f))
                .border(1.dp, FlareTheme.colors.glassStroke.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                .padding(12.dp)
        ) {
            if (value.isEmpty()) {
                Text(
                    text = hint,
                    fontFamily = GeologicaRegular,
                    fontSize = 13.sp,
                    color = FlareTheme.colors.textSecondary.copy(alpha = 0.5f)
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                textStyle = TextStyle(
                    fontFamily = GeologicaRegular,
                    fontSize = 13.sp,
                    color = FlareTheme.colors.textPrimary
                ),
                cursorBrush = SolidColor(accentColor),
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
            )
        }
    }
}

@Composable
private fun DialogActions(
    accentColor: Color,
    confirmText: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    confirmEnabled: Boolean = true
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = I18n.strings.btn_cancel,
                fontFamily = GeologicaMedium,
                fontSize = 14.sp,
                color = FlareTheme.colors.textSecondary
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(14.dp))
                .background(
                    if (confirmEnabled) accentColor.copy(alpha = 0.14f)
                    else FlareTheme.colors.textPrimary.copy(alpha = 0.05f)
                )
                .clickable(enabled = confirmEnabled, onClick = onConfirm),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = confirmText,
                fontFamily = GeologicaMedium,
                fontSize = 14.sp,
                color = if (confirmEnabled) accentColor else FlareTheme.colors.textSecondary
            )
        }
    }
}

private fun targetLabel(outbound: String): String = when (outbound) {
    OUTBOUND_PROXY -> I18n.strings.routing_mode_proxy
    OUTBOUND_BLOCK -> I18n.strings.routing_mode_block
    else -> I18n.strings.routing_mode_direct
}

internal fun resolveDisplayName(context: Context, uri: Uri): String {
    val name = context.contentResolver
        .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
    return name ?: uri.lastPathSegment ?: "rules.srs"
}
