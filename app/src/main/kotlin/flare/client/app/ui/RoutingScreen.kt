package flare.client.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.net.Uri
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import flare.client.app.R
import flare.client.app.data.model.DisplayItem
import flare.client.app.data.routing.CustomRuleGroup
import flare.client.app.data.routing.CustomRoutingConfig
import flare.client.app.data.routing.OUTBOUND_BLOCK
import flare.client.app.data.routing.OUTBOUND_DIRECT
import flare.client.app.data.routing.OUTBOUND_PROXY
import flare.client.app.singbox.GeoFileManager
import flare.client.app.ui.components.FlareAnimatedPercentText
import flare.client.app.ui.components.FlareCard
import flare.client.app.ui.components.FlareGlassSwitch
import flare.client.app.ui.components.FlareSectionHeader
import flare.client.app.ui.components.FlareSettingsToggleItem
import flare.client.app.ui.components.FlareSubScreenTopBar
import flare.client.app.ui.components.GeologicaMedium
import flare.client.app.ui.components.GeologicaRegular
import flare.client.app.ui.components.GlassIconContainer
import flare.client.app.ui.i18n.I18n
import flare.client.app.ui.theme.FlareTheme
import flare.client.app.ui.viewmodel.ROUTING_MODE_DIRECT
import flare.client.app.ui.viewmodel.ROUTING_MODE_GLOBAL
import flare.client.app.ui.viewmodel.ROUTING_MODE_RULES
import flare.client.app.ui.viewmodel.RoutingRuleState
import java.text.SimpleDateFormat
import java.util.Date

private data class RouteModeOption(
    val id: String,
    val label: String,
    val description: String
)

internal data class RuleVisual(
    val icon: Int,
    val color: Color
)

private val ruleVisuals = mapOf(
    "main" to RuleVisual(R.drawable.ic_language, Color(0xFF5B8CFF)),
    "cn" to RuleVisual(R.drawable.ic_website, Color(0xFFFF3B30)),
    "global" to RuleVisual(R.drawable.ic_nav_spark, Color(0xFF9B51E0)),
    "media" to RuleVisual(R.drawable.ic_play_arrow, Color(0xFFFF2D55)),
    "social" to RuleVisual(R.drawable.ic_telegram, Color(0xFF2AABEE)),
    "ads" to RuleVisual(R.drawable.ic_security, Color(0xFFFF9500))
)

@Composable
fun RoutingScreen(
    routingRules: List<RoutingRuleState>,
    routingMode: String,
    isLanBypassEnabled: Boolean,
    customRouting: CustomRoutingConfig,
    downloadingRuleSetIds: Set<String>,
    onBack: () -> Unit,
    onToggleRule: (String, Boolean) -> Unit,
    onModeClick: (String, String) -> Unit,
    onDownloadClick: (String) -> Unit,
    onRoutingModeChange: (String) -> Unit,
    onLanBypassChange: (Boolean) -> Unit,
    onPresetClick: (String) -> Unit,
    onUpdateAllClick: () -> Unit,
    onSaveCustomGroup: (String, String, String) -> Unit,
    onAddCustomRuleSet: (String, String, String, Uri?, String?) -> Unit,
    onToggleCustomRuleSet: (String, Boolean) -> Unit,
    onDeleteCustomRuleSet: (String) -> Unit,
    onUpdateCustomRuleSet: (String) -> Unit,
    onCustomRuleSetOutboundChange: (String, String) -> Unit,
    accentColor: Color = FlareTheme.colors.accent,
    hazeState: HazeState
) {
    val strings = I18n.strings
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    val rulesActive = routingMode == ROUTING_MODE_RULES
    val activeRulesCount = routingRules.count { it.isEnabled }
    val isAnyDownloading = routingRules.any { it.isDownloading }

    var editingGroup by remember { mutableStateOf<CustomRuleGroup?>(null) }
    var showAddRuleSetDialog by remember { mutableStateOf(false) }
    var pendingFileUri by remember { mutableStateOf<Uri?>(null) }
    var pendingFileName by remember { mutableStateOf<String?>(null) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            pendingFileUri = uri
            pendingFileName = resolveDisplayName(context, uri)
            showAddRuleSetDialog = true
        }
    }

    val modeOptions = listOf(
        RouteModeOption(ROUTING_MODE_RULES, strings.routing_mode_rules, strings.routing_mode_rules_desc),
        RouteModeOption(ROUTING_MODE_GLOBAL, strings.routing_mode_global, strings.routing_mode_global_desc),
        RouteModeOption(ROUTING_MODE_DIRECT, strings.routing_mode_direct_all, strings.routing_mode_direct_all_desc)
    )
    val selectedMode = modeOptions.firstOrNull { it.id == routingMode } ?: modeOptions.first()

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .let { if (FlareTheme.effects.isBlurEnabled) it.hazeSource(state = hazeState) else it }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Transparent)
                    .verticalScroll(scrollState)
                    .statusBarsPadding()
                    .padding(top = 80.dp, bottom = 160.dp)
                    .padding(horizontal = 20.dp)
            ) {
                FlareSectionHeader(strings.routing_mode_section)
                RoutingModeCard(
                    options = modeOptions,
                    selectedId = routingMode,
                    accentColor = accentColor,
                    onSelect = onRoutingModeChange
                )
                Text(
                    text = selectedMode.description,
                    fontFamily = GeologicaRegular,
                    fontSize = 12.sp,
                    color = FlareTheme.colors.textSecondary,
                    modifier = Modifier.padding(start = 4.dp, top = 8.dp)
                )

                Spacer(modifier = Modifier.height(24.dp))

                FlareSectionHeader(strings.routing_preset_section)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PresetChip(
                        text = strings.routing_preset_smart,
                        icon = R.drawable.ic_lightning,
                        accentColor = accentColor,
                        isPrimary = true,
                        modifier = Modifier.weight(1f),
                        onClick = { onPresetClick("smart") }
                    )
                    PresetChip(
                        text = strings.routing_preset_reset,
                        icon = R.drawable.ic_refresh,
                        accentColor = accentColor,
                        isPrimary = false,
                        modifier = Modifier.weight(1f),
                        onClick = { onPresetClick("reset") }
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                RoutingSectionHeader(
                    text = strings.routing_rules_section,
                    trailing = strings.routing_rules_active_count.format(activeRulesCount, routingRules.size)
                )

                if (rulesActive) {
                    routingRules.forEach { rule ->
                        RoutingRuleCard(
                            rule = rule,
                            accentColor = accentColor,
                            onToggle = { enabled -> onToggleRule(rule.id, enabled) },
                            onModeClick = { mode -> onModeClick(rule.id, mode) },
                            onDownloadClick = { onDownloadClick(rule.id) }
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                } else {
                    RoutingHintCard(text = strings.routing_rules_hidden_hint)
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (rulesActive) {
                    FlareSectionHeader(strings.routing_custom_section)
                    Text(
                        text = strings.routing_custom_groups_desc,
                        fontFamily = GeologicaRegular,
                        fontSize = 12.sp,
                        color = FlareTheme.colors.textSecondary,
                        modifier = Modifier.padding(start = 4.dp, bottom = 10.dp)
                    )
                    FlareCard(
                        cornerType = DisplayItem.CornerType.ALL,
                        cornerRadius = 20.dp,
                        paddingHorizontal = 0.dp,
                        paddingVertical = 0.dp
                    ) {
                        val order = listOf(OUTBOUND_PROXY, OUTBOUND_DIRECT, OUTBOUND_BLOCK)
                        order.forEachIndexed { index, outbound ->
                            CustomGroupRow(
                                outbound = outbound,
                                group = customRouting.group(outbound),
                                showDivider = index < order.lastIndex,
                                onClick = { editingGroup = customRouting.group(outbound) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    RoutingSectionHeader(
                        text = strings.routing_custom_sets_section,
                        trailing = customRouting.ruleSets.size.toString()
                    )
                    Text(
                        text = strings.routing_custom_sets_desc,
                        fontFamily = GeologicaRegular,
                        fontSize = 12.sp,
                        color = FlareTheme.colors.textSecondary,
                        modifier = Modifier.padding(start = 4.dp, bottom = 10.dp)
                    )

                    if (customRouting.ruleSets.isEmpty()) {
                        RoutingHintCard(text = strings.routing_custom_empty)
                    } else {
                        customRouting.ruleSets.forEach { ruleSet ->
                            CustomRuleSetCard(
                                ruleSet = ruleSet,
                                isDownloading = ruleSet.id in downloadingRuleSetIds,
                                accentColor = accentColor,
                                onToggle = { enabled -> onToggleCustomRuleSet(ruleSet.id, enabled) },
                                onOutboundChange = { outbound -> onCustomRuleSetOutboundChange(ruleSet.id, outbound) },
                                onUpdate = { onUpdateCustomRuleSet(ruleSet.id) },
                                onDelete = { onDeleteCustomRuleSet(ruleSet.id) }
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))
                    AddRuleSetButton(
                        text = strings.routing_custom_add_set,
                        accentColor = accentColor,
                        onClick = {
                            pendingFileUri = null
                            pendingFileName = null
                            showAddRuleSetDialog = true
                        }
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                FlareSectionHeader(strings.routing_additional_section)
                FlareSettingsToggleItem(
                    title = strings.routing_lan_bypass,
                    checked = isLanBypassEnabled,
                    onCheckedChange = onLanBypassChange,
                    description = strings.routing_lan_bypass_desc,
                    cornerType = DisplayItem.CornerType.ALL,
                    accentColor = accentColor,
                    hazeState = hazeState
                )

                Spacer(modifier = Modifier.height(24.dp))

                FlareSectionHeader(strings.routing_databases_section)
                UpdateAllButton(
                    text = strings.routing_update_all,
                    enabled = activeRulesCount > 0 && !isAnyDownloading,
                    isLoading = isAnyDownloading,
                    accentColor = accentColor,
                    onClick = onUpdateAllClick
                )
            }
        }

        FlareSubScreenTopBar(
            title = strings.settings_routing_title,
            hazeState = hazeState,
            scrollState = scrollState,
            onBack = onBack
        )
    }

    editingGroup?.let { group ->
        RuleGroupEditorDialog(
            group = group,
            accentColor = accentColor,
            hazeState = hazeState,
            onDismiss = { editingGroup = null },
            onSave = { domains, ips ->
                onSaveCustomGroup(group.outbound, domains, ips)
                editingGroup = null
            }
        )
    }

    if (showAddRuleSetDialog) {
        AddRuleSetDialog(
            selectedFileUri = pendingFileUri,
            selectedFileName = pendingFileName,
            accentColor = accentColor,
            hazeState = hazeState,
            onPickFile = { filePicker.launch(arrayOf("*/*")) },
            onDismiss = {
                showAddRuleSetDialog = false
                pendingFileUri = null
                pendingFileName = null
            },
            onAdd = { name, url, outbound ->
                onAddCustomRuleSet(name, url, outbound, pendingFileUri, pendingFileName)
                showAddRuleSetDialog = false
                pendingFileUri = null
                pendingFileName = null
            }
        )
    }
}

@Composable
private fun RoutingSectionHeader(text: String, trailing: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FlareSectionHeader(text)
        Spacer(modifier = Modifier.weight(1f))
        Text(
            text = trailing,
            fontFamily = GeologicaRegular,
            fontSize = 12.sp,
            color = FlareTheme.colors.textSecondary,
            modifier = Modifier.padding(end = 4.dp, bottom = 8.dp)
        )
    }
}

@Composable
private fun RoutingModeCard(
    options: List<RouteModeOption>,
    selectedId: String,
    accentColor: Color,
    onSelect: (String) -> Unit
) {
    FlareCard(
        cornerType = DisplayItem.CornerType.ALL,
        cornerRadius = 20.dp,
        paddingHorizontal = 6.dp,
        paddingVertical = 6.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            options.forEach { option ->
                val selected = option.id == selectedId
                val background by animateColorAsState(
                    targetValue = if (selected) accentColor else Color.Transparent,
                    animationSpec = tween(180),
                    label = "routingModeBackground"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(15.dp))
                        .background(background)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelect(option.id) }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = option.label,
                        fontFamily = GeologicaMedium,
                        fontSize = 13.sp,
                        color = if (selected) Color.White else FlareTheme.colors.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun PresetChip(
    text: String,
    icon: Int,
    accentColor: Color,
    isPrimary: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(shape)
            .background(
                accentColor.copy(alpha = if (isPrimary) 0.16f else 0.07f)
            )
            .border(
                width = 1.dp,
                color = accentColor.copy(alpha = if (isPrimary) 0.32f else 0.14f),
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            fontFamily = GeologicaMedium,
            fontSize = 13.sp,
            color = if (isPrimary) accentColor else FlareTheme.colors.textPrimary
        )
    }
}

@Composable
private fun RoutingRuleCard(
    rule: RoutingRuleState,
    accentColor: Color,
    onToggle: (Boolean) -> Unit,
    onModeClick: (String) -> Unit,
    onDownloadClick: () -> Unit
) {
    val strings = I18n.strings
    val visual = ruleVisuals[rule.id] ?: RuleVisual(R.drawable.ic_routing_filled, accentColor)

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
                    text = rule.title(),
                    fontFamily = GeologicaMedium,
                    fontSize = 16.sp,
                    color = FlareTheme.colors.textPrimary
                )
                val description = rule.description?.invoke().orEmpty()
                if (description.isNotEmpty()) {
                    Text(
                        text = description,
                        fontFamily = GeologicaRegular,
                        fontSize = 12.sp,
                        color = FlareTheme.colors.textSecondary,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            FlareGlassSwitch(
                checked = rule.isEnabled,
                onCheckedChange = onToggle,
                accentColor = accentColor
            )
        }

        AnimatedVisibility(visible = rule.isEnabled) {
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
                    mode = rule.mode,
                    accentColor = accentColor,
                    onModeClick = onModeClick
                )
                RuleUpdateRow(
                    rule = rule,
                    accentColor = accentColor,
                    onDownloadClick = onDownloadClick
                )
            }
        }
    }
}

@Composable
internal fun RuleModeSelector(
    mode: String,
    accentColor: Color,
    onModeClick: (String) -> Unit
) {
    val strings = I18n.strings
    val modes = listOf(
        "proxy" to strings.routing_mode_proxy,
        "direct" to strings.routing_mode_direct,
        "block" to strings.routing_mode_block
    )
    val shape = RoundedCornerShape(12.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(FlareTheme.colors.textPrimary.copy(alpha = 0.05f))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        modes.forEach { (id, label) ->
            val selected = id == mode
            val background by animateColorAsState(
                targetValue = if (selected) accentColor.copy(alpha = 0.18f) else Color.Transparent,
                animationSpec = tween(160),
                label = "ruleModeBackground"
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(background)
                    .then(
                        if (selected) {
                            Modifier.border(
                                width = 1.dp,
                                color = accentColor.copy(alpha = 0.35f),
                                shape = RoundedCornerShape(9.dp)
                            )
                        } else Modifier
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { onModeClick(id) }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    fontFamily = GeologicaMedium,
                    fontSize = 12.sp,
                    color = if (selected) accentColor else FlareTheme.colors.textSecondary
                )
            }
        }
    }
}

@Composable
private fun RuleUpdateRow(
    rule: RoutingRuleState,
    accentColor: Color,
    onDownloadClick: () -> Unit
) {
    val strings = I18n.strings
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val isDownloaded = remember(rule.id, rule.lastUpdate, rule.isDownloading) {
        GeoFileManager.isFileDownloaded(context, rule.fileNames.first())
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (rule.isDownloading) {
            CircularProgressIndicator(
                progress = { rule.progress / 100f },
                modifier = Modifier.size(16.dp),
                color = accentColor,
                strokeWidth = 2.dp,
                trackColor = FlareTheme.colors.textPrimary.copy(alpha = 0.10f)
            )
            FlareAnimatedPercentText(
                progress = rule.progress,
                modifier = Modifier.padding(start = 8.dp)
            )
            Spacer(modifier = Modifier.weight(1f))
        } else {
            Text(
                text = updateStatusText(rule, isDownloaded, locale),
                fontFamily = GeologicaRegular,
                fontSize = 12.sp,
                color = FlareTheme.colors.textSecondary,
                modifier = Modifier.weight(1f)
            )
            val actionText = if (isDownloaded) strings.routing_update_all_short else strings.routing_action_download_bases
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(accentColor.copy(alpha = 0.12f))
                    .clickable(onClick = onDownloadClick)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(if (isDownloaded) R.drawable.ic_refresh else R.drawable.ic_download),
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = actionText,
                    fontFamily = GeologicaMedium,
                    fontSize = 12.sp,
                    color = accentColor
                )
            }
        }
    }
}

private fun updateStatusText(
    rule: RoutingRuleState,
    isDownloaded: Boolean,
    locale: java.util.Locale
): String {
    val strings = I18n.strings
    if (!isDownloaded) return strings.routing_not_downloaded
    if (rule.lastUpdate > 0L) {
        val formatted = SimpleDateFormat("dd.MM.yyyy", locale).format(Date(rule.lastUpdate))
        return strings.routing_update_status.format(formatted)
    }
    return if (rule.isBuiltin) strings.routing_badge_builtin else strings.routing_update_never
}

@Composable
private fun RoutingHintCard(text: String) {
    FlareCard(
        cornerType = DisplayItem.CornerType.ALL,
        cornerRadius = 20.dp,
        paddingHorizontal = 16.dp,
        paddingVertical = 16.dp
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painter = painterResource(R.drawable.ic_info_i),
                contentDescription = null,
                tint = FlareTheme.colors.textSecondary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = text,
                fontFamily = GeologicaRegular,
                fontSize = 13.sp,
                color = FlareTheme.colors.textSecondary
            )
        }
    }
}

@Composable
private fun UpdateAllButton(
    text: String,
    enabled: Boolean,
    isLoading: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(shape)
            .background(accentColor.copy(alpha = if (enabled || isLoading) 0.14f else 0.06f))
            .border(
                width = 1.dp,
                color = accentColor.copy(alpha = if (enabled || isLoading) 0.28f else 0.08f),
                shape = shape
            )
            .clickable(enabled = enabled, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                color = accentColor,
                strokeWidth = 2.dp,
                trackColor = Color.Transparent
            )
        } else {
            Icon(
                painter = painterResource(R.drawable.ic_refresh),
                contentDescription = null,
                tint = if (enabled) accentColor else FlareTheme.colors.textSecondary,
                modifier = Modifier.size(17.dp)
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            fontFamily = GeologicaMedium,
            fontSize = 14.sp,
            color = if (enabled || isLoading) accentColor else FlareTheme.colors.textSecondary
        )
    }
}

