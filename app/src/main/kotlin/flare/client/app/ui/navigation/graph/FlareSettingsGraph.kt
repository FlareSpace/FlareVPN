package flare.client.app.ui.navigation.graph

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import flare.client.app.data.SettingsManager
import flare.client.app.ui.AdvancedSettingsScreen
import flare.client.app.ui.BasicSettingsScreen
import flare.client.app.ui.LanguageSettingsScreen
import flare.client.app.ui.PingSettingsScreen
import flare.client.app.ui.RoutingScreen
import flare.client.app.ui.SettingsViewModel
import flare.client.app.ui.SubscriptionsScreen
import flare.client.app.ui.ThemeSettingsScreen
import flare.client.app.ui.components.JournalScreen
import flare.client.app.ui.navigation.Destination
import flare.client.app.ui.navigation.SettingsDetailContainer
import flare.client.app.ui.navigation.SettingsMorphRequest
import flare.client.app.ui.navigation.SettingsBackgroundContent
import flare.client.app.ui.navigation.HomeBackgroundContent
import flare.client.app.ui.navigation.BasicSettingsBackgroundContent
import flare.client.app.ui.notification.AppNotificationManager
import flare.client.app.ui.notification.NotificationType
import flare.client.app.ui.i18n.I18n
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

internal fun NavGraphBuilder.flareSettingsGraph(
    navController: NavHostController,
    coroutineScope: CoroutineScope,
    rootPagerState: androidx.compose.foundation.pager.PagerState,
    currentRoute: () -> String?,
    pendingSettingsMorph: () -> SettingsMorphRequest?,
    onMorphFinished: () -> Unit,
    settingsViewModel: SettingsViewModel,
    routingViewModel: flare.client.app.ui.viewmodel.RoutingViewModel,
    profilesViewModel: flare.client.app.ui.viewmodel.ProfilesViewModel,
    vpnViewModel: flare.client.app.ui.viewmodel.VpnViewModel,
    homeListState: androidx.compose.foundation.lazy.LazyListState,
    settings: SettingsManager,
    onRestartRequired: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onChangeAppsClick: () -> Unit,
    onLogLevelClick: (String) -> Unit,
    onBestProfileOnlyConnectedClick: (Boolean) -> Unit,
    onUpdateFrequencyClick: (String) -> Unit,
    onPacketTypeClick: (String) -> Unit,
    onMuxProtocolClick: (String) -> Unit,
    onMuxPaddingClick: (Boolean) -> Unit,
    onTunStackClick: (String) -> Unit,
    onPingStyleClick: (String) -> Unit,
    onRoutingModeClick: (String, String) -> Unit,
    onUserAgentClick: (String) -> Unit,
    onThemeClick: (Int) -> Unit,
    onLanguageSelected: (String) -> Unit,
    onFontSelect: (String) -> Unit,
    onAppIconSelect: (String) -> Unit,
    accentColor: () -> Int,
    isClipboardLoading: () -> Boolean,
    isAnySubscriptionExpanded: () -> Boolean,
    appHazeState: dev.chrisbanes.haze.HazeState,
    sharedBasicSettingsScrollState: ScrollState,
    sharedSettingsScrollState: ScrollState,
    onDataManagementClick: () -> Unit
) {
    val navigateHome = {
        navController.popBackStack(Destination.Home.route, inclusive = false)
        coroutineScope.launch { rootPagerState.scrollToPage(1) }
    }

    composable(Destination.BasicSettings.route) {
        SettingsDetailContainer(
            route = Destination.BasicSettings.route,
            currentRoute = currentRoute(),
            morphRequest = pendingSettingsMorph(),
            onMorphFinished = onMorphFinished,
            settingsViewModel = settingsViewModel,
            onBack = { navController.popBackStack() },
            backgroundContentRight = { SettingsBackgroundContent(settingsViewModel, sharedSettingsScrollState, appHazeState) },
            onDismissLeft = { navigateHome() },
            backgroundContentLeft = { HomeBackgroundContent(vpnViewModel, profilesViewModel, settingsViewModel, homeListState, isClipboardLoading, isAnySubscriptionExpanded, accentColor, appHazeState) },
            appHazeState = appHazeState
        ) { localHazeState ->
            BasicSettingsScreen(
                isSplitTunnelingEnabled = settingsViewModel.composeIsSplitTunnelingEnabled,
                onSplitTunnelingChange = {
                    settings.isSplitTunnelingEnabled = it
                    settingsViewModel.composeIsSplitTunnelingEnabled = it
                    onRestartRequired()
                },
                splitTunnelingDesc = settingsViewModel.composeSplitTunnelingDesc,
                onChangeAppsClick = onChangeAppsClick,
                isChangeAppsLoading = settingsViewModel.composeIsChangeAppsLoading,
                isAutostartEnabled = settingsViewModel.composeIsAutostartEnabled,
                onAutostartChange = {
                    settings.isAutostartEnabled = it
                    settingsViewModel.composeIsAutostartEnabled = it
                },
                isStatusNotificationEnabled = settingsViewModel.composeIsStatusNotificationEnabled,
                onStatusNotificationChange = {
                    if (it) {
                        onRequestNotificationPermission()
                    } else {
                        settings.isStatusNotificationEnabled = false
                        settingsViewModel.composeIsStatusNotificationEnabled = false
                    }
                },
                isNotificationSpeedEnabled = settingsViewModel.composeIsNotificationSpeedEnabled,
                onNotificationSpeedChange = {
                    settings.isNotificationSpeedEnabled = it
                    settingsViewModel.composeIsNotificationSpeedEnabled = it
                },
                isBestProfileNotifEnabled = settingsViewModel.composeIsBestProfileNotifEnabled,
                onBestProfileNotifChange = {
                    settings.isBestProfileNotificationEnabled = it
                    settingsViewModel.composeIsBestProfileNotifEnabled = it
                },
                isCoreLogEnabled = settingsViewModel.composeIsCoreLogEnabled,
                onCoreLogChange = {
                    settings.isCoreLogEnabled = it
                    settingsViewModel.composeIsCoreLogEnabled = it
                    onRestartRequired()
                },
                coreLogLevel = settingsViewModel.composeCoreLogLevel,
                onLogLevelClick = onLogLevelClick,
                onViewJournalClick = {
                    if (navController.currentDestination?.route == Destination.BasicSettings.route) {
                        navController.navigate(Destination.Journal.route)
                    }
                },
                isBestProfileEnabled = settingsViewModel.composeIsBestProfileEnabled,
                onBestProfileChange = {
                    settings.isBestProfileEnabled = it
                    settingsViewModel.composeIsBestProfileEnabled = it
                },
                bestProfileInterval = settingsViewModel.composeBestProfileInterval,
                onBestProfileIntervalChange = {
                    settings.bestProfileInterval = it
                    settingsViewModel.composeBestProfileInterval = it
                    
                    
                    settings.lastBestProfileRunTime = 0L
                },
                isBestProfileOnlyConnected = settingsViewModel.composeIsBestProfileOnlyConnected,
                onBestProfileOnlyConnectedClick = onBestProfileOnlyConnectedClick,
                isAdaptiveTunnelEnabled = settingsViewModel.composeIsAdaptiveTunnelEnabled,
                onAdaptiveTunnelChange = {
                    settings.isAdaptiveTunnelEnabled = it
                    settingsViewModel.composeIsAdaptiveTunnelEnabled = it
                },
                isUpdateCheckEnabled = settingsViewModel.composeIsUpdateCheckEnabled,
                onUpdateCheckChange = {
                    settings.isUpdateCheckEnabled = it
                    settingsViewModel.composeIsUpdateCheckEnabled = it
                },
                updateFrequency = settingsViewModel.composeUpdateFrequency,
                onUpdateFrequencyClick = onUpdateFrequencyClick,
                onDataManagementClick = onDataManagementClick,
                scrollState = sharedBasicSettingsScrollState,
                accentColor = Color(accentColor()),
                onBack = { navController.popBackStack() },
                hazeState = localHazeState
            )
        }
    }

    composable(Destination.AdvancedSettings.route) {
        SettingsDetailContainer(
            route = Destination.AdvancedSettings.route,
            currentRoute = currentRoute(),
            morphRequest = pendingSettingsMorph(),
            onMorphFinished = onMorphFinished,
            settingsViewModel = settingsViewModel,
            onBack = { navController.popBackStack() },
            backgroundContentRight = { SettingsBackgroundContent(settingsViewModel, sharedSettingsScrollState, appHazeState) },
            onDismissLeft = { navigateHome() },
            backgroundContentLeft = { HomeBackgroundContent(vpnViewModel, profilesViewModel, settingsViewModel, homeListState, isClipboardLoading, isAnySubscriptionExpanded, accentColor, appHazeState) },
            appHazeState = appHazeState
        ) { localHazeState ->
            AdvancedSettingsScreen(
                isFragmentationEnabled = settingsViewModel.composeIsFragmentationEnabled,
                onFragmentationChange = {
                    settings.isFragmentationEnabled = it
                    settingsViewModel.composeIsFragmentationEnabled = it
                    onRestartRequired()
                },
                packetType = settingsViewModel.composePacketType,
                onPacketTypeClick = onPacketTypeClick,
                fragmentInterval = settingsViewModel.composeFragmentInterval,
                onFragmentIntervalChange = {
                    settings.fragmentInterval = it
                    settingsViewModel.composeFragmentInterval = it
                    onRestartRequired()
                },
                isMuxEnabled = settingsViewModel.composeIsMuxEnabled,
                onMuxChange = {
                    settings.isMuxEnabled = it
                    settingsViewModel.composeIsMuxEnabled = it
                    onRestartRequired()
                },
                muxProtocol = settingsViewModel.composeMuxProtocol,
                onMuxProtocolClick = onMuxProtocolClick,
                muxMaxStreams = settingsViewModel.composeMuxMaxStreams,
                onMuxMaxStreamsChange = {
                    settings.muxMaxStreams = it
                    settingsViewModel.composeMuxMaxStreams = it
                    onRestartRequired()
                },
                muxPadding = settingsViewModel.composeMuxPadding,
                onMuxPaddingClick = onMuxPaddingClick,
                remoteDnsMode = settingsViewModel.composeRemoteDnsMode,
                onRemoteDnsModeClick = { mode ->
                    settings.remoteDnsMode = mode
                    settingsViewModel.composeRemoteDnsMode = mode
                    val supported = flare.client.app.data.SettingsManager.getSupportedDnsTypes(mode)
                    if (settingsViewModel.composeRemoteDnsType !in supported) {
                        val fallbackType = supported.firstOrNull() ?: "doh"
                        settings.remoteDnsType = fallbackType
                        settingsViewModel.composeRemoteDnsType = fallbackType
                        settings.isRemoteDnsDohEnabled = (fallbackType == "doh")
                        settingsViewModel.composeIsRemoteDnsDohEnabled = (fallbackType == "doh")
                    }
                    onRestartRequired()
                },
                remoteDnsType = settingsViewModel.composeRemoteDnsType,
                onRemoteDnsTypeClick = { type ->
                    settings.remoteDnsType = type
                    settingsViewModel.composeRemoteDnsType = type
                    settings.isRemoteDnsDohEnabled = (type == "doh")
                    settingsViewModel.composeIsRemoteDnsDohEnabled = (type == "doh")
                    onRestartRequired()
                },
                remoteDnsUrl = settingsViewModel.composeRemoteDnsUrl,
                onRemoteDnsUrlChange = {
                    settings.remoteDnsUrl = it
                    settingsViewModel.composeRemoteDnsUrl = it
                    onRestartRequired()
                },
                isRemoteDnsDohEnabled = settingsViewModel.composeIsRemoteDnsDohEnabled,
                onRemoteDnsDohChange = {
                    settings.isRemoteDnsDohEnabled = it
                    settingsViewModel.composeIsRemoteDnsDohEnabled = it
                    onRestartRequired()
                },
                isRemoteDnsStrictlyTun = settingsViewModel.composeIsRemoteDnsStrictlyTun,
                onRemoteDnsStrictlyTunChange = {
                    settings.isRemoteDnsStrictlyTun = it
                    settingsViewModel.composeIsRemoteDnsStrictlyTun = it
                    onRestartRequired()
                },
                isParallelDnsEnabled = settingsViewModel.composeIsParallelDnsEnabled,
                onParallelDnsChange = {
                    settings.isParallelDnsEnabled = it
                    settingsViewModel.composeIsParallelDnsEnabled = it
                    onRestartRequired()
                },
                secondaryRemoteDnsMode = settingsViewModel.composeSecondaryRemoteDnsMode,
                onSecondaryRemoteDnsModeClick = { mode ->
                    settings.secondaryRemoteDnsMode = mode
                    settingsViewModel.composeSecondaryRemoteDnsMode = mode
                    val supported = flare.client.app.data.SettingsManager.getSupportedDnsTypes(mode)
                    if (settingsViewModel.composeSecondaryRemoteDnsType !in supported) {
                        val fallbackType = supported.firstOrNull() ?: "doh"
                        settings.secondaryRemoteDnsType = fallbackType
                        settingsViewModel.composeSecondaryRemoteDnsType = fallbackType
                    }
                    onRestartRequired()
                },
                secondaryRemoteDnsType = settingsViewModel.composeSecondaryRemoteDnsType,
                onSecondaryRemoteDnsTypeClick = { type ->
                    settings.secondaryRemoteDnsType = type
                    settingsViewModel.composeSecondaryRemoteDnsType = type
                    onRestartRequired()
                },
                secondaryRemoteDnsUrl = settingsViewModel.composeSecondaryRemoteDnsUrl,
                onSecondaryRemoteDnsUrlChange = {
                    settings.secondaryRemoteDnsUrl = it
                    settingsViewModel.composeSecondaryRemoteDnsUrl = it
                    onRestartRequired()
                },
                isFakeIpEnabled = settingsViewModel.composeIsFakeIpEnabled,
                onFakeIpChange = {
                    settings.isFakeIpEnabled = it
                    settingsViewModel.composeIsFakeIpEnabled = it
                    onRestartRequired()
                },
                mtu = settingsViewModel.composeMtu,
                onMtuChange = {
                    settings.mtu = it
                    settingsViewModel.composeMtu = it
                    onRestartRequired()
                },
                tunStack = settingsViewModel.composeTunStack,
                onTunStackClick = onTunStackClick,
                isResetChainOnDisconnect = settingsViewModel.composeIsResetChainOnDisconnect,
                onResetChainOnDisconnectChange = {
                    settings.isResetChainOnDisconnect = it
                    settingsViewModel.composeIsResetChainOnDisconnect = it
                },
                isTlsSpoofEnabled = settingsViewModel.composeIsTlsSpoofEnabled,
                onTlsSpoofChange = {
                    settings.isTlsSpoofEnabled = it
                    settingsViewModel.composeIsTlsSpoofEnabled = it
                    onRestartRequired()
                },
                tlsSpoofDomain = settingsViewModel.composeTlsSpoofDomain,
                onTlsSpoofDomainChange = {
                    settings.tlsSpoofDomain = it
                    settingsViewModel.composeTlsSpoofDomain = it
                    onRestartRequired()
                },
                tlsSpoofMethod = settingsViewModel.composeTlsSpoofMethod,
                onTlsSpoofMethodClick = {
                    settings.tlsSpoofMethod = it
                    settingsViewModel.composeTlsSpoofMethod = it
                    onRestartRequired()
                },
                fingerprint = settingsViewModel.composeFingerprint,
                onFingerprintClick = {
                    settings.fingerprint = it
                    settingsViewModel.composeFingerprint = it
                    onRestartRequired()
                },
                isChromeParrotEnabled = settingsViewModel.composeIsChromeParrotEnabled,
                onChromeParrotChange = {
                    settings.isChromeParrotEnabled = it
                    settingsViewModel.composeIsChromeParrotEnabled = it
                    onRestartRequired()
                },
                accentColor = settingsViewModel.composeAccentColor,
                onBack = { navController.popBackStack() },
                hazeState = localHazeState
            )
        }
    }

    composable(Destination.PingSettings.route) {
        SettingsDetailContainer(
            route = Destination.PingSettings.route,
            currentRoute = currentRoute(),
            morphRequest = pendingSettingsMorph(),
            onMorphFinished = onMorphFinished,
            settingsViewModel = settingsViewModel,
            onBack = { navController.popBackStack() },
            backgroundContentRight = { SettingsBackgroundContent(settingsViewModel, sharedSettingsScrollState, appHazeState) },
            onDismissLeft = { navigateHome() },
            backgroundContentLeft = { HomeBackgroundContent(vpnViewModel, profilesViewModel, settingsViewModel, homeListState, isClipboardLoading, isAnySubscriptionExpanded, accentColor, appHazeState) },
            appHazeState = appHazeState
        ) { localHazeState ->
            PingSettingsScreen(
                pingType = settingsViewModel.composePingType,
                onPingTypeChange = { type ->
                    settings.pingType = type
                    settingsViewModel.composePingType = type
                },
                pingTestUrl = settingsViewModel.composePingTestUrl,
                onPingTestUrlChange = { url ->
                    settings.pingTestUrl = url
                    settingsViewModel.composePingTestUrl = url
                },
                pingStyleValue = settingsViewModel.composePingStyle,
                onPingStyleClick = onPingStyleClick,
                pingTimeout = settingsViewModel.composePingTimeout,
                onPingTimeoutChange = { timeout ->
                    settings.pingTimeout = timeout
                    settingsViewModel.composePingTimeout = timeout
                },
                onBack = { navController.popBackStack() },
                accentColor = settingsViewModel.composeAccentColor,
                hazeState = localHazeState
            )
        }
    }

    composable(Destination.RoutingSettings.route) {
        SettingsDetailContainer(
            route = Destination.RoutingSettings.route,
            currentRoute = currentRoute(),
            morphRequest = pendingSettingsMorph(),
            onMorphFinished = onMorphFinished,
            settingsViewModel = settingsViewModel,
            onBack = { navController.popBackStack() },
            backgroundContentRight = { SettingsBackgroundContent(settingsViewModel, sharedSettingsScrollState, appHazeState) },
            onDismissLeft = { navigateHome() },
            backgroundContentLeft = { HomeBackgroundContent(vpnViewModel, profilesViewModel, settingsViewModel, homeListState, isClipboardLoading, isAnySubscriptionExpanded, accentColor, appHazeState) },
            appHazeState = appHazeState
        ) { localHazeState ->
            val routingRules by routingViewModel.routingRules.collectAsState()
            val routingMode by routingViewModel.routingMode.collectAsState()
            val isLanBypassEnabled by routingViewModel.isLanBypassEnabled.collectAsState()
            val customRouting by routingViewModel.customRouting.collectAsState()
            val downloadingRuleSets by routingViewModel.downloadingRuleSets.collectAsState()
            RoutingScreen(
                routingRules = routingRules,
                routingMode = routingMode,
                isLanBypassEnabled = isLanBypassEnabled,
                customRouting = customRouting,
                downloadingRuleSetIds = downloadingRuleSets,
                onBack = { navController.popBackStack() },
                onToggleRule = { id, enabled ->
                    routingViewModel.toggleRoutingRule(id, enabled)
                },
                onModeClick = onRoutingModeClick,
                onDownloadClick = { id -> routingViewModel.downloadRoutingRule(id) },
                onRoutingModeChange = { mode -> routingViewModel.setRoutingMode(mode) },
                onLanBypassChange = { enabled -> routingViewModel.setLanBypassEnabled(enabled) },
                onPresetClick = { preset -> routingViewModel.applyPreset(preset) },
                onUpdateAllClick = { routingViewModel.downloadAllRules() },
                onSaveCustomGroup = { outbound, domains, ips ->
                    routingViewModel.saveCustomRuleGroup(outbound, domains, ips)
                },
                onAddCustomRuleSet = { name, url, outbound, uri, fileName ->
                    routingViewModel.addCustomRuleSet(name, url, outbound, uri, fileName)
                },
                onToggleCustomRuleSet = { id, enabled ->
                    routingViewModel.toggleCustomRuleSet(id, enabled)
                },
                onDeleteCustomRuleSet = { id -> routingViewModel.removeCustomRuleSet(id) },
                onUpdateCustomRuleSet = { id -> routingViewModel.updateCustomRuleSet(id) },
                onCustomRuleSetOutboundChange = { id, outbound ->
                    routingViewModel.setCustomRuleSetOutbound(id, outbound)
                },
                accentColor = Color(accentColor()),
                hazeState = localHazeState
            )
        }
    }

    composable(Destination.SubscriptionsSettings.route) {
        SettingsDetailContainer(
            route = Destination.SubscriptionsSettings.route,
            currentRoute = currentRoute(),
            morphRequest = pendingSettingsMorph(),
            onMorphFinished = onMorphFinished,
            settingsViewModel = settingsViewModel,
            onBack = { navController.popBackStack() },
            backgroundContentRight = { SettingsBackgroundContent(settingsViewModel, sharedSettingsScrollState, appHazeState) },
            onDismissLeft = { navigateHome() },
            backgroundContentLeft = { HomeBackgroundContent(vpnViewModel, profilesViewModel, settingsViewModel, homeListState, isClipboardLoading, isAnySubscriptionExpanded, accentColor, appHazeState) },
            appHazeState = appHazeState
        ) { localHazeState ->
            SubscriptionsScreen(
                isSubIntervalEnabled = settingsViewModel.composeIsSubIntervalEnabled,
                onSubIntervalChange = { checked ->
                    settings.isSubIntervalEnabled = checked
                    settingsViewModel.composeIsSubIntervalEnabled = checked
                    if (checked) {
                        settings.isSubAutoUpdateEnabled = false
                        settingsViewModel.composeIsSubAutoUpdateEnabled = false
                    }
                    profilesViewModel.startAutoUpdateJob()
                },
                isAutoUpdateEnabled = settingsViewModel.composeIsSubAutoUpdateEnabled,
                onAutoUpdateChange = { checked ->
                    settings.isSubAutoUpdateEnabled = checked
                    settingsViewModel.composeIsSubAutoUpdateEnabled = checked
                    if (checked) {
                        settings.isSubIntervalEnabled = false
                        settingsViewModel.composeIsSubIntervalEnabled = false
                    }
                    profilesViewModel.startAutoUpdateJob()
                },
                updateInterval = settingsViewModel.composeSubAutoUpdateInterval,
                onUpdateIntervalChange = {
                    settings.subAutoUpdateInterval = it
                    settingsViewModel.composeSubAutoUpdateInterval = it
                    profilesViewModel.startAutoUpdateJob()
                },
                subUpdateTimeout = settingsViewModel.composeSubUpdateTimeout,
                onSubUpdateTimeoutChange = {
                    settings.subUpdateTimeout = it
                    settingsViewModel.composeSubUpdateTimeout = it
                },
                userAgent = settingsViewModel.composeSubUserAgent,
                onUserAgentClick = onUserAgentClick,
                isHwidEnabled = settingsViewModel.composeIsHwidEnabled,
                onHwidChange = {
                    settings.isHwidEnabled = it
                    settingsViewModel.composeIsHwidEnabled = it
                },
                isOsSendEnabled = settingsViewModel.composeIsOsSendEnabled,
                onOsSendChange = {
                    settings.isOsSendEnabled = it
                    settingsViewModel.composeIsOsSendEnabled = it
                },
                isModelSendEnabled = settingsViewModel.composeIsModelSendEnabled,
                onModelSendChange = {
                    settings.isModelSendEnabled = it
                    settingsViewModel.composeIsModelSendEnabled = it
                },
                onBack = { navController.popBackStack() },
                accentColor = Color(accentColor()),
                hazeState = localHazeState
            )
        }
    }

    composable(Destination.VpnSubscription.route) {
        val context = androidx.compose.ui.platform.LocalContext.current
        val authManager = androidx.compose.runtime.remember { flare.client.app.data.auth.AuthManager(context, settings) }
        val application = context.applicationContext as android.app.Application
        val viewModel = androidx.lifecycle.viewmodel.compose.viewModel<flare.client.app.ui.subscription.SubscriptionViewModel>(
            factory = object : androidx.lifecycle.ViewModelProvider.Factory {
                override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
                    @Suppress("UNCHECKED_CAST")
                    return flare.client.app.ui.subscription.SubscriptionViewModel(application, authManager, settings) as T
                }
            }
        )
        
        SettingsDetailContainer(
            route = Destination.VpnSubscription.route,
            currentRoute = currentRoute(),
            morphRequest = pendingSettingsMorph(),
            onMorphFinished = onMorphFinished,
            settingsViewModel = settingsViewModel,
            onBack = { navController.popBackStack() },
            backgroundContentRight = { SettingsBackgroundContent(settingsViewModel, sharedSettingsScrollState, appHazeState) },
            onDismissLeft = { navigateHome() },
            backgroundContentLeft = { HomeBackgroundContent(vpnViewModel, profilesViewModel, settingsViewModel, homeListState, isClipboardLoading, isAnySubscriptionExpanded, accentColor, appHazeState) },
            appHazeState = appHazeState
        ) { localHazeState ->
            flare.client.app.ui.subscription.SubscriptionScreen(
                authManager = authManager,
                hazeState = localHazeState,
                viewModel = viewModel,
                onImportSubscription = { link ->
                    profilesViewModel.importFromClipboard(link)
                    navController.popBackStack()
                },
                onBackClick = { navController.popBackStack() }
            )
        }
    }

    composable(Destination.ThemeSettings.route) {
        val photoPickerLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia()
        ) { uri ->
            if (uri != null) {
                coroutineScope.launch {
                    val context = navController.context
                    val saved = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        try {
                            val outFile = java.io.File(context.filesDir, "background_photo.jpg")
                            context.contentResolver.openInputStream(uri)?.use { input ->
                                outFile.outputStream().use { out ->
                                    input.copyTo(out)
                                }
                            } ?: return@withContext false

                            context.filesDir.listFiles()?.forEach { file ->
                                if (file.name.startsWith("bg_") && file.name.endsWith(".jpg")) {
                                    file.delete()
                                }
                            }
                            true
                        } catch (e: Exception) {
                            android.util.Log.e("FlareVPN", "Error saving selected photo", e)
                            false
                        }
                    }

                    if (saved) {
                        val newSeed = System.currentTimeMillis().toString()
                        settings.photoSeed = newSeed
                        settingsViewModel.composePhotoSeed = newSeed
                        AppNotificationManager.showNotification(
                            NotificationType.SUCCESS,
                            "Фон успешно обновлен",
                            3
                        )
                    } else {
                        AppNotificationManager.showNotification(
                            NotificationType.ERROR,
                            "Не удалось загрузить фото",
                            3
                        )
                    }
                }
            }
        }

        SettingsDetailContainer(
            route = Destination.ThemeSettings.route,
            currentRoute = currentRoute(),
            morphRequest = pendingSettingsMorph(),
            onMorphFinished = onMorphFinished,
            settingsViewModel = settingsViewModel,
            onBack = { navController.popBackStack() },
            backgroundContentRight = { SettingsBackgroundContent(settingsViewModel, sharedSettingsScrollState, appHazeState) },
            onDismissLeft = { navigateHome() },
            backgroundContentLeft = { HomeBackgroundContent(vpnViewModel, profilesViewModel, settingsViewModel, homeListState, isClipboardLoading, isAnySubscriptionExpanded, accentColor, appHazeState) },
            appHazeState = appHazeState
        ) { localHazeState ->
            ThemeSettingsScreen(
                themeMode = settingsViewModel.composeThemeMode,
                backgroundStyle = settingsViewModel.composeBackgroundStyle,
                appearanceType = settingsViewModel.composeAppearanceType,
                backgroundType = settingsViewModel.composeBackgroundType,
                isAnimationEnabled = settingsViewModel.composeIsAnimationEnabled,
                gradientSpeed = settingsViewModel.composeGradientSpeed,
                isCustomColorEnabled = settingsViewModel.composeIsCustomColorEnabled,
                accentColorKey = settingsViewModel.composeAccentColorKey,
                accentColor = settingsViewModel.composeAccentColor,
                customAccentColor = Color(settingsViewModel.composeCustomAccentColor),
                isChangeLaunchButtonColorEnabled = settingsViewModel.composeIsChangeLaunchButtonColorEnabled,
                onBack = { navController.popBackStack() },
                onThemeClick = onThemeClick,
                onBackgroundStyleClick = {
                    settings.backgroundStyle = it
                    settingsViewModel.composeBackgroundStyle = it
                },
                onAppearanceTypeClick = {
                    settings.appearanceType = it
                    settingsViewModel.composeAppearanceType = it
                },
                onBackgroundTypeClick = {
                    settings.backgroundType = it
                    settingsViewModel.composeBackgroundType = it

                    val isGradient = it == 1
                    settings.isBackgroundGradientEnabled = isGradient
                    settingsViewModel.composeIsGradientEnabled = isGradient
                },
                onAnimationToggle = {
                    settings.isGradientAnimationEnabled = it
                    settingsViewModel.composeIsAnimationEnabled = it
                },
                onSpeedChange = {
                    settings.gradientAnimationSpeed = it
                    settingsViewModel.composeGradientSpeed = it
                },
                isBlurEnabled = settingsViewModel.composeIsBlurEnabled,
                onBlurToggle = {
                    settings.isBlurEnabled = it
                    settingsViewModel.composeIsBlurEnabled = it
                },
                isLiquidGlassEnabled = settingsViewModel.composeIsLiquidGlassEnabled,
                onLiquidGlassToggle = {
                    settings.isLiquidGlassEnabled = it
                    settingsViewModel.composeIsLiquidGlassEnabled = it
                },
                onCustomColorToggle = {
                    settings.isCustomColorEnabled = it
                    settingsViewModel.composeIsCustomColorEnabled = it
                },
                onColorKeySelect = {
                    settings.accentColorKey = it
                    settingsViewModel.composeAccentColorKey = it
                },
                onCustomColorChange = { color ->
                    val argb = color.toArgb()
                    settings.customAccentColor = argb
                    settingsViewModel.composeCustomAccentColor = argb
                    if (settings.accentColorKey != flare.client.app.ui.manager.ThemeManager.KEY_CUSTOM) {
                        settings.accentColorKey = flare.client.app.ui.manager.ThemeManager.KEY_CUSTOM
                        settingsViewModel.composeAccentColorKey = flare.client.app.ui.manager.ThemeManager.KEY_CUSTOM
                    }
                },
                onChangeLaunchButtonColorToggle = {
                    settings.isChangeLaunchButtonColorEnabled = it
                    settingsViewModel.composeIsChangeLaunchButtonColorEnabled = it
                },
                onSelectPhoto = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                photoBlurEnabled = settingsViewModel.composePhotoBlurEnabled,
                onPhotoBlurToggle = {
                    settings.photoBlurEnabled = it
                    settingsViewModel.composePhotoBlurEnabled = it
                },
                photoBlurIntensity = settingsViewModel.composePhotoBlurIntensity,
                onPhotoBlurIntensityChange = {
                    val clamped = it.coerceIn(1, 100)
                    settings.photoBlurIntensity = clamped
                    settingsViewModel.composePhotoBlurIntensity = clamped
                },
                fontFamily = settingsViewModel.composeFontFamily,
                onFontSelect = onFontSelect,
                appIcon = settingsViewModel.composeAppIcon,
                onAppIconSelect = onAppIconSelect,
                hazeState = localHazeState
            )
        }
    }

    composable(Destination.LanguageSettings.route) {
        SettingsDetailContainer(
            route = Destination.LanguageSettings.route,
            currentRoute = currentRoute(),
            morphRequest = pendingSettingsMorph(),
            onMorphFinished = onMorphFinished,
            settingsViewModel = settingsViewModel,
            onBack = { navController.popBackStack() },
            backgroundContentRight = { SettingsBackgroundContent(settingsViewModel, sharedSettingsScrollState, appHazeState) },
            onDismissLeft = { navigateHome() },
            backgroundContentLeft = { HomeBackgroundContent(vpnViewModel, profilesViewModel, settingsViewModel, homeListState, isClipboardLoading, isAnySubscriptionExpanded, accentColor, appHazeState) },
            appHazeState = appHazeState
        ) { localHazeState ->
            LanguageSettingsScreen(
                currentLanguage = settingsViewModel.composeAppLanguage,
                accentColor = Color(accentColor()),
                onBack = { navController.popBackStack() },
                onLanguageSelected = onLanguageSelected,
                hazeState = localHazeState
            )
        }
    }

    composable(Destination.Journal.route) {
        SettingsDetailContainer(
            route = Destination.Journal.route,
            currentRoute = currentRoute(),
            morphRequest = null,
            onMorphFinished = {},
            settingsViewModel = settingsViewModel,
            onBack = { navController.popBackStack() },
            backgroundContentRight = { BasicSettingsBackgroundContent(settingsViewModel, sharedBasicSettingsScrollState, accentColor, appHazeState) },
            onDismissLeft = { navigateHome() },
            backgroundContentLeft = { HomeBackgroundContent(vpnViewModel, profilesViewModel, settingsViewModel, homeListState, isClipboardLoading, isAnySubscriptionExpanded, accentColor, appHazeState) },
            appHazeState = appHazeState
        ) { localHazeState ->
            JournalScreen(
                logFile = java.io.File(navController.context.filesDir, "sing-box.log"),
                accentColor = Color(accentColor()),
                onBack = { navController.popBackStack() },
                hazeState = localHazeState
            )
        }
    }
}
