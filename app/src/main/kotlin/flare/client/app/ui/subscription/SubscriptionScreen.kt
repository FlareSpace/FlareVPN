package flare.client.app.ui.subscription

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Text
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import flare.client.app.ui.components.dialogs.ProfileQRDialog

import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import flare.client.app.R
import flare.client.app.data.api.Device
import flare.client.app.data.api.KeyInfo
import flare.client.app.data.auth.AuthManager
import flare.client.app.data.model.DisplayItem
import flare.client.app.ui.components.FlareButton
import flare.client.app.ui.components.FlareCard
import flare.client.app.ui.components.FlareGlassMenu
import flare.client.app.ui.components.FlareSubScreenTopBar
import flare.client.app.ui.components.GeologicaMedium
import flare.client.app.ui.components.GeologicaRegular
import flare.client.app.ui.i18n.I18n
import flare.client.app.ui.notification.AppNotificationManager
import flare.client.app.ui.notification.NotificationType
import flare.client.app.ui.theme.FlareTheme
import flare.client.app.util.GlassUtils
import flare.client.app.util.QrUtils
import flare.client.app.ui.components.dialogs.GlassDialog
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionScreen(
    authManager: AuthManager,
    hazeState: HazeState,
    viewModel: SubscriptionViewModel,
    onImportSubscription: (String) -> Unit,
    onBackClick: (() -> Unit)? = null
) {
    val coroutineScope = rememberCoroutineScope()
    var isLoggedIn by remember { mutableStateOf(authManager.isLoggedIn()) }
    var isPolling by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }
    
    
    val state by viewModel.state.collectAsState()
    val isActionLoading by viewModel.isActionLoading.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    val actionError by viewModel.actionError.collectAsState()
    val context = LocalContext.current
    val clipboardManager = remember(context) {
        context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
    }
    
    var showAddKeyDialog by remember { mutableStateOf(false) }
    var showTopUpDialog by remember { mutableStateOf(false) }
    var showTopUpMenu by remember { mutableStateOf(false) }
    var selectedKeyIdForDevices by remember { mutableStateOf<Int?>(null) }
    var qrKeyLink by remember { mutableStateOf<Pair<String, String>?>(null) }
    var expiredKeysExpanded by remember { mutableStateOf(false) }

    val paymentState by viewModel.paymentState.collectAsState()
    
    LaunchedEffect(actionError) {
        if (actionError != null) {
            AppNotificationManager.showNotification(
                type = NotificationType.ERROR,
                text = actionError!!,
                durationSec = 4
            )
            viewModel.clearActionError()
        }
    }

    LaunchedEffect(isLoggedIn) {
        if (isLoggedIn) {
            viewModel.refresh()
        }
    }

    val scrollState = rememberScrollState()
    @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
    val pullRefreshState = androidx.compose.material3.pulltorefresh.rememberPullToRefreshState()

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .let { if (flare.client.app.ui.theme.FlareTheme.effects.isBlurEnabled) it.hazeSource(state = hazeState) else it }
        ) {
            @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
            androidx.compose.material3.pulltorefresh.PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = { viewModel.refresh(force = true) },
                modifier = Modifier.fillMaxSize(),
                state = pullRefreshState,
                indicator = {
                    androidx.compose.material3.pulltorefresh.PullToRefreshDefaults.Indicator(
                        modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 56.dp),
                        isRefreshing = isRefreshing,
                        state = pullRefreshState,
                        color = FlareTheme.colors.accent,
                        containerColor = FlareTheme.colors.bgSurface
                    )
                }
            ) {
                if (isLoggedIn && state is SubscriptionState.Loading) {
                    SubscriptionSkeleton()
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Transparent)
                            .verticalScroll(scrollState)
                            .statusBarsPadding()
                            .padding(top = 56.dp, bottom = 160.dp)
                            .padding(horizontal = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                    AnimatedContent(
                        targetState = isLoggedIn,
                        transitionSpec = {
                            if (targetState) {
                                (slideInHorizontally { width -> width } + fadeIn(animationSpec = tween(300)))
                                    .togetherWith(slideOutHorizontally { width -> -width } + fadeOut(animationSpec = tween(300)))
                            } else {
                                (slideInHorizontally { width -> -width } + fadeIn(animationSpec = tween(300)))
                                    .togetherWith(slideOutHorizontally { width -> width } + fadeOut(animationSpec = tween(300)))
                            }
                        },
                        label = "loginTransition"
                    ) { loggedIn ->
                        if (!loggedIn) {
                            AuthFlowSection(
                                authManager = authManager,
                                onAuthSuccess = { isLoggedIn = true }
                            )
                        } else {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                when (val currentState = state) {
                            is SubscriptionState.Loading -> {
                                
                            }
                            is SubscriptionState.Error -> {
                                Text(
                                    text = currentState.message,
                                    color = Color(0xFFFF3B30),
                                    fontFamily = GeologicaMedium,
                                    fontSize = 16.sp,
                                    modifier = Modifier.padding(top = 32.dp)
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                KeyActionChip(
                                    icon = R.drawable.ic_refresh,
                                    label = I18n.strings.sub_refresh_btn,
                                    accentColor = FlareTheme.colors.accent,
                                    onClick = { viewModel.refresh() },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                LogoutButton(authManager) { isLoggedIn = false }
                            }
                            is SubscriptionState.NotLoggedIn -> {
                                if (!authManager.isLoggedIn()) {
                                    isLoggedIn = false
                                } else {
                                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(color = FlareTheme.colors.accent)
                                    }
                                }
                            }
                            is SubscriptionState.Success -> {
                                val info = currentState.info
                                val keys = info.keys ?: emptyList()
                                val activeKeys = keys.filter { it.status == "active" }
                                val expiredKeys = keys.filter { it.status != "active" }
                                val activeKeysCount = activeKeys.size
                                val expiredKeysCount = expiredKeys.size
                                val premiumDays = activeKeys.sumOf { keyDaysRemaining(it.expires_at) }
                                val totalUsedTraffic = keys.sumOf { it.used_traffic ?: 0L }
                                val trafficGb = String.format(Locale.US, "%.1f GB", totalUsedTraffic / (1024.0 * 1024.0 * 1024.0))

                                // Adapting hero text ink to accent luminance for light and dark presets
                                val accentColor = FlareTheme.colors.accent
                                val accentEndColor = FlareTheme.colors.accentEnd
                                val useDarkHeroText = accentColor.luminance() > 0.62f
                                val heroFg = if (useDarkHeroText) Color(0xFF0B0D12) else Color.White
                                val heroFgMuted = if (useDarkHeroText) Color.Black.copy(alpha = 0.62f) else Color.White.copy(alpha = 0.74f)
                                val heroFgSoft = if (useDarkHeroText) Color.Black.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.34f)
                                val heroChipBg = if (useDarkHeroText) Color.White.copy(alpha = 0.26f) else Color.White.copy(alpha = 0.16f)
                                val heroCtaBg = if (useDarkHeroText) Color(0xFF0B0D12) else Color.White
                                val heroCtaFg = if (useDarkHeroText) Color.White else Color(0xFF0E1118)
                                val heroBarSolid = if (useDarkHeroText) Color(0xFF0B0D12) else Color.White.copy(alpha = 0.95f)
                                val heroBarOutline = if (useDarkHeroText) Color(0xFF0B0D12) else Color.White.copy(alpha = 0.9f)
                                val heroBarAccent = if (useDarkHeroText) Color.White else Color.White.copy(alpha = 0.40f)

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(Brush.verticalGradient(
                                            colors = listOf(accentEndColor, accentColor)
                                        ))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(160.dp)
                                            .align(Alignment.TopEnd)
                                            .offset(x = 48.dp, y = (-48).dp)
                                            .background(
                                                Brush.radialGradient(
                                                    colors = listOf(Color.White.copy(alpha = 0.22f), Color.Transparent)
                                                ),
                                                shape = CircleShape
                                            )
                                    )
                                    Column(modifier = Modifier.fillMaxWidth().padding(20.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Column {
                                                Text(
                                                    text = I18n.strings.sub_keys_header,
                                                    color = heroFgMuted,
                                                    fontFamily = GeologicaMedium,
                                                    fontSize = 12.sp
                                                )
                                                Spacer(modifier = Modifier.height(8.dp))
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(heroFg))
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(I18n.strings.sub_active_count.format(activeKeysCount), fontSize = 12.sp, color = heroFgMuted)
                                                }
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(heroFgSoft))
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(I18n.strings.sub_expired_count.format(expiredKeysCount), fontSize = 12.sp, color = heroFgMuted)
                                                }
                                            }
                                            Text(
                                                text = "Flare VPN",
                                                color = heroFgMuted,
                                                fontFamily = GeologicaMedium,
                                                fontSize = 12.sp
                                            )
                                        }

                                        Spacer(modifier = Modifier.height(22.dp))

                                        Text(
                                            text = I18n.strings.sub_plan_premium,
                                            color = heroFgMuted,
                                            fontFamily = GeologicaRegular,
                                            fontSize = 14.sp
                                        )
                                        Text(
                                            text = I18n.strings.sub_days_left.format(premiumDays),
                                            color = heroFg,
                                            fontFamily = GeologicaMedium,
                                            fontSize = 34.sp
                                        )

                                        Spacer(modifier = Modifier.height(22.dp))

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.Bottom
                                        ) {
                                            Column {
                                                Text(
                                                    text = I18n.strings.sub_traffic_label,
                                                    color = heroFgMuted,
                                                    fontFamily = GeologicaRegular,
                                                    fontSize = 12.sp
                                                )
                                                Text(
                                                    text = trafficGb,
                                                    color = heroFg,
                                                    fontFamily = GeologicaMedium,
                                                    fontSize = 27.sp
                                                )
                                            }
                                            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Box(modifier = Modifier.width(14.dp).height(24.dp).clip(RoundedCornerShape(3.dp)).background(heroBarSolid))
                                                Box(modifier = Modifier.width(14.dp).height(36.dp).clip(RoundedCornerShape(3.dp)).border(1.5.dp, heroBarOutline, RoundedCornerShape(3.dp)))
                                                Box(modifier = Modifier.width(18.dp).height(48.dp).clip(RoundedCornerShape(3.dp)).background(heroBarAccent))
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(22.dp))

                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(heroChipBg)
                                                .padding(horizontal = 16.dp, vertical = 11.dp)
                                        ) {
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text(I18n.strings.sub_sparks_label, color = heroFgMuted, fontSize = 14.sp)
                                                Text("${info.balance}", color = heroFg, fontSize = 14.sp, fontFamily = GeologicaMedium)
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(heroChipBg)
                                                .padding(horizontal = 16.dp, vertical = 11.dp)
                                        ) {
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text(I18n.strings.sub_total_keys_label, color = heroFgMuted, fontSize = 14.sp)
                                                Text("${keys.size}", color = heroFg, fontSize = 14.sp, fontFamily = GeologicaMedium)
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(22.dp))

                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            val interactionSource = remember { MutableInteractionSource() }
                                            val isPressed by interactionSource.collectIsPressedAsState()
                                            val scale by animateFloatAsState(targetValue = if (isPressed) 0.97f else 1f, label = "btnScale")

                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(52.dp)
                                                    .graphicsLayer { scaleX = scale; scaleY = scale }
                                                    .clip(RoundedCornerShape(26.dp))
                                                    .background(heroCtaBg)
                                                    .clickable(interactionSource = interactionSource, indication = null) {
                                                        if (authManager.isAnonymousSession()) {
                                                            showTopUpDialog = true
                                                        } else {
                                                            showTopUpMenu = true
                                                        }
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(I18n.strings.sub_connect_btn_text, color = heroCtaFg, fontFamily = GeologicaMedium, fontSize = 14.sp)

                                                FlareGlassMenu(
                                                    expanded = showTopUpMenu,
                                                    onDismissRequest = { showTopUpMenu = false },
                                                    items = listOf(
                                                        GlassUtils.MenuItem(0, I18n.strings.sub_topup_telegram) {
                                                            val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("tg://resolve?domain=${flare.client.app.data.api.FlareBackendApi.BOT_USERNAME}&start=renew"))
                                                            intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                                            context.startActivity(intent)
                                                        },
                                                        GlassUtils.MenuItem(1, I18n.strings.sub_topup_app) {
                                                            showTopUpDialog = true
                                                        }
                                                    ),
                                                    hazeState = hazeState,
                                                    alignment = Alignment.TopCenter,
                                                    offset = androidx.compose.ui.unit.IntOffset(0, 0)
                                                )
                                            }
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(24.dp))

                                KeysSectionHeader(
                                    title = I18n.strings.sub_keys_section,
                                    count = keys.size,
                                    onAddClick = { showAddKeyDialog = true }
                                )

                                if (keys.isEmpty()) {
                                    EmptyKeysCard(onCreateClick = { showAddKeyDialog = true })
                                } else {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        activeKeys.forEach { keyInfo ->
                                            val index = keys.indexOf(keyInfo)
                                            KeyCard(
                                                index = index,
                                                keyInfo = keyInfo,
                                                hazeState = hazeState,
                                                onImportLink = { link ->
                                                    onImportSubscription(link)
                                                    AppNotificationManager.showNotification(
                                                        type = NotificationType.SUCCESS,
                                                        text = I18n.strings.sub_key_imported,
                                                        durationSec = 3
                                                    )
                                                },
                                                onCopyLink = { link ->
                                                    clipboardManager.setPrimaryClip(android.content.ClipData.newPlainText("Link", link))
                                                    AppNotificationManager.showNotification(
                                                        type = NotificationType.SUCCESS,
                                                        text = I18n.strings.sub_link_copied,
                                                        durationSec = 3
                                                    )
                                                },
                                                onShowQr = { title, link ->
                                                    qrKeyLink = title to link
                                                },
                                                onRevokeKey = { viewModel.revokeKey(keyInfo.id) },
                                                onDeleteKey = { viewModel.deleteKey(keyInfo.id) },
                                                onRenameKey = { newName -> viewModel.renameKey(keyInfo.id, newName) },
                                                onOpenDevices = { selectedKeyIdForDevices = keyInfo.id }
                                            )
                                        }
                                    }

                                    if (expiredKeys.isNotEmpty()) {
                                        val isGroupOpen = activeKeys.isEmpty() || expiredKeysExpanded
                                        Spacer(modifier = Modifier.height(14.dp))
                                        if (activeKeys.isNotEmpty()) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable { expiredKeysExpanded = !expiredKeysExpanded }
                                                    .padding(horizontal = 4.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = I18n.strings.sub_expired_group.format(expiredKeys.size),
                                                    color = FlareTheme.colors.textSecondary,
                                                    fontFamily = GeologicaMedium,
                                                    fontSize = 12.sp
                                                )
                                                val chevronRotation by animateFloatAsState(
                                                    targetValue = if (isGroupOpen) 180f else 0f,
                                                    animationSpec = tween(200),
                                                    label = "expiredChevron"
                                                )
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_arrow_down),
                                                    contentDescription = null,
                                                    tint = FlareTheme.colors.textSecondary,
                                                    modifier = Modifier
                                                        .size(14.dp)
                                                        .graphicsLayer { rotationZ = chevronRotation }
                                                )
                                            }
                                        }
                                        AnimatedVisibility(
                                            visible = isGroupOpen,
                                            enter = expandVertically() + fadeIn(),
                                            exit = shrinkVertically() + fadeOut()
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(top = 6.dp),
                                                verticalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                expiredKeys.forEach { keyInfo ->
                                                    val index = keys.indexOf(keyInfo)
                                                    KeyCard(
                                                        index = index,
                                                        keyInfo = keyInfo,
                                                        hazeState = hazeState,
                                                        onImportLink = { link ->
                                                            onImportSubscription(link)
                                                            AppNotificationManager.showNotification(
                                                                type = NotificationType.SUCCESS,
                                                                text = I18n.strings.sub_key_imported,
                                                                durationSec = 3
                                                            )
                                                        },
                                                        onCopyLink = { link ->
                                                            clipboardManager.setPrimaryClip(android.content.ClipData.newPlainText("Link", link))
                                                            AppNotificationManager.showNotification(
                                                                type = NotificationType.SUCCESS,
                                                                text = I18n.strings.sub_link_copied,
                                                                durationSec = 3
                                                            )
                                                        },
                                                        onShowQr = { title, link ->
                                                            qrKeyLink = title to link
                                                        },
                                                        onRevokeKey = { viewModel.revokeKey(keyInfo.id) },
                                                        onDeleteKey = { viewModel.deleteKey(keyInfo.id) },
                                                        onRenameKey = { newName -> viewModel.renameKey(keyInfo.id, newName) },
                                                        onOpenDevices = { selectedKeyIdForDevices = keyInfo.id }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(24.dp))

                                if (isActionLoading || isPolling) {
                                    CircularProgressIndicator(color = FlareTheme.colors.accent, modifier = Modifier.padding(16.dp))
                                } else {
                                    AccountActionsCard(
                                        isAnonymous = authManager.isAnonymousSession(),
                                        onBindTelegram = {
                                            isPolling = true
                                            coroutineScope.launch {
                                                val uuid = authManager.startAuthFlow()
                                                if (uuid != null) {
                                                    val res = authManager.pollForToken(uuid, isBind = true)
                                                    if (res == 0) {
                                                        viewModel.refresh()
                                                    } else if (res == 2) {
                                                        AppNotificationManager.showNotification(
                                                            type = NotificationType.ERROR,
                                                            text = I18n.strings.sub_bind_err_already_linked,
                                                            durationSec = 4
                                                        )
                                                    }
                                                }
                                                isPolling = false
                                            }
                                        },
                                        onLogout = {
                                            authManager.logout()
                                            isLoggedIn = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                } 
            } 
        }
        }
        }
        }
        
        FlareSubScreenTopBar(
            title = I18n.strings.sub_manage_title,
            hazeState = hazeState,
            scrollState = scrollState,
            onBack = onBackClick,
            titleOffsetY = 4.dp,
            topPadding = 2.dp,
            bottomPadding = 6.dp,
            collapsedHeight = 36.dp,
            expandedHeight = 44.dp
        )
        
        if (showAddKeyDialog) {
            val currentBalance = (state as? SubscriptionState.Success)?.info?.balance ?: 0
            flare.client.app.ui.components.dialogs.GlassDialog(
                onDismissRequest = { showAddKeyDialog = false },
                hazeState = hazeState,
                darkTintAlpha = 0.55f,
                lightTintAlpha = 0.55f
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 20.dp, start = 20.dp, end = 20.dp)
                ) {
                    Text(
                        text = I18n.strings.sub_add_key_dialog_title,
                        color = FlareTheme.colors.textPrimary,
                        fontFamily = GeologicaMedium,
                        fontSize = 18.sp,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                    Text(
                        text = I18n.strings.sub_add_key_dialog_desc.format(currentBalance),
                        color = FlareTheme.colors.textPrimary.copy(alpha = 0.80f),
                        fontFamily = GeologicaRegular,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(bottom = 20.dp)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(FlareTheme.colors.dividerColor)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = androidx.compose.material3.ripple(bounded = true, color = FlareTheme.colors.textPrimary),
                                    onClick = { showAddKeyDialog = false }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = I18n.strings.btn_cancel,
                                color = FlareTheme.colors.textPrimary.copy(alpha = 0.78f),
                                fontFamily = GeologicaMedium,
                                fontSize = 15.sp
                            )
                        }
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(48.dp)
                                .background(FlareTheme.colors.dividerColor)
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = androidx.compose.material3.ripple(bounded = true, color = FlareTheme.colors.accent),
                                    onClick = {
                                        showAddKeyDialog = false
                                        if (currentBalance < 100) {
                                            AppNotificationManager.showNotification(
                                                type = NotificationType.ERROR,
                                                text = I18n.strings.sub_err_insufficient_sparks.format(currentBalance),
                                                durationSec = 4
                                            )
                                        } else {
                                            viewModel.createKey {
                                                
                                            }
                                        }
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = I18n.strings.btn_add,
                                color = if (currentBalance >= 100) FlareTheme.colors.accent else FlareTheme.colors.textSecondary,
                                fontFamily = GeologicaMedium,
                                fontSize = 15.sp
                            )
                        }
                    }
                }
            }
        }

        if (showTopUpDialog) {
            TopUpDialog(
                viewModel = viewModel,
                onDismiss = {
                    showTopUpDialog = false
                    viewModel.resetPaymentState()
                },
                hazeState = hazeState
            )
        }

        val activeQr = qrKeyLink
        if (activeQr != null) {
            val qrBitmap = remember(activeQr.second) { QrUtils.generateQrCodeBitmap(activeQr.second) }
            ProfileQRDialog(
                onDismissRequest = { qrKeyLink = null },
                qrBitmap = qrBitmap,
                onClose = { qrKeyLink = null },
                title = activeQr.first,
                hazeState = hazeState
            )
        }

        val activeDevicesKey = (state as? SubscriptionState.Success)?.info?.keys?.firstOrNull { it.id == selectedKeyIdForDevices }
        if (activeDevicesKey != null) {
            val keyIndex = (state as? SubscriptionState.Success)?.info?.keys?.indexOf(activeDevicesKey) ?: 0
            KeyDevicesBottomSheet(
                keyInfo = activeDevicesKey,
                keyIndex = keyIndex,
                onDismissRequest = { selectedKeyIdForDevices = null },
                onRemoveDevice = { hwid -> viewModel.removeDevice(hwid) }
            )
        }
    }
}

@Composable
fun SectionHeader(title: String, action: @Composable (() -> Unit)? = null) {
    Row(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = title,
            fontSize = 20.sp,
            fontFamily = GeologicaMedium,
            color = FlareTheme.colors.textPrimary
        )
        if (action != null) {
            action()
        }
    }
}

@Composable
fun KeysSectionHeader(title: String, count: Int, onAddClick: () -> Unit) {
    val accent = FlareTheme.colors.accent
    val isDark = FlareTheme.colors.isDark
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp, start = 2.dp, end = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                fontSize = 20.sp,
                fontFamily = GeologicaMedium,
                color = FlareTheme.colors.textPrimary
            )
            Text(
                text = "$count",
                fontSize = 13.sp,
                fontFamily = GeologicaMedium,
                color = FlareTheme.colors.textSecondary,
                modifier = Modifier.padding(bottom = 2.dp)
            )
        }
        Row(
            modifier = Modifier
                .height(34.dp)
                .clip(RoundedCornerShape(50))
                .background(accent.copy(alpha = if (isDark) 0.18f else 0.12f))
                .border(1.dp, accent.copy(alpha = 0.25f), RoundedCornerShape(50))
                .clickable(onClick = onAddClick)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_plus),
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = I18n.strings.sub_key_new_btn,
                color = accent,
                fontFamily = GeologicaMedium,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun EmptyKeysCard(onCreateClick: () -> Unit) {
    val isDark = FlareTheme.colors.isDark
    val accent = FlareTheme.colors.accent
    val cardBg = FlareTheme.colors.bgItem.copy(alpha = if (isDark) 0.78f else 0.88f)
    val ctaTextColor = if (accent.luminance() > 0.62f) Color(0xFF0B0D12) else Color.White

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(cardBg)
            .border(1.dp, FlareTheme.colors.glassStroke, RoundedCornerShape(22.dp))
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_vpn_key),
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = I18n.strings.sub_empty_keys_title,
            color = FlareTheme.colors.textPrimary,
            fontFamily = GeologicaMedium,
            fontSize = 16.sp
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = I18n.strings.sub_empty_keys_desc,
            color = FlareTheme.colors.textSecondary,
            fontFamily = GeologicaRegular,
            fontSize = 13.sp,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(16.dp))
        Box(
            modifier = Modifier
                .height(40.dp)
                .clip(RoundedCornerShape(50))
                .background(accent)
                .clickable(onClick = onCreateClick)
                .padding(horizontal = 22.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = I18n.strings.sub_create_key_btn,
                color = ctaTextColor,
                fontFamily = GeologicaMedium,
                fontSize = 13.sp
            )
        }
    }
}

@Composable
private fun AccountActionsCard(
    isAnonymous: Boolean,
    onBindTelegram: () -> Unit,
    onLogout: () -> Unit
) {
    val isDark = FlareTheme.colors.isDark
    val accent = FlareTheme.colors.accent
    val destructiveRed = if (isDark) Color(0xFFFF453A) else Color(0xFFE53935)
    val cardBg = FlareTheme.colors.bgItem.copy(alpha = if (isDark) 0.78f else 0.88f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(cardBg)
            .border(1.dp, FlareTheme.colors.glassStroke, RoundedCornerShape(20.dp))
    ) {
        if (isAnonymous) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onBindTelegram)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accent.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_telegram),
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = I18n.strings.sub_bind_telegram_btn,
                        color = FlareTheme.colors.textPrimary,
                        fontFamily = GeologicaMedium,
                        fontSize = 14.sp
                    )
                }
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_right),
                    contentDescription = null,
                    tint = FlareTheme.colors.textSecondary.copy(alpha = 0.6f),
                    modifier = Modifier.size(16.dp)
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(1.dp)
                    .background(FlareTheme.colors.dividerColor)
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onLogout)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(destructiveRed.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_logout),
                        contentDescription = null,
                        tint = destructiveRed,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = I18n.strings.sub_logout_account_btn,
                    color = destructiveRed,
                    fontFamily = GeologicaMedium,
                    fontSize = 14.sp
                )
            }
            Icon(
                painter = painterResource(R.drawable.ic_arrow_right),
                contentDescription = null,
                tint = FlareTheme.colors.textSecondary.copy(alpha = 0.6f),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun ConfirmActionDialog(
    title: String,
    description: String,
    confirmText: String,
    confirmColor: Color,
    hazeState: HazeState?,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    GlassDialog(
        onDismissRequest = onDismiss,
        hazeState = hazeState,
        darkTintAlpha = 0.55f,
        lightTintAlpha = 0.55f
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 20.dp, start = 20.dp, end = 20.dp)
        ) {
            Text(
                text = title,
                color = FlareTheme.colors.textPrimary,
                fontFamily = GeologicaMedium,
                fontSize = 18.sp,
                modifier = Modifier.padding(bottom = 10.dp)
            )
            Text(
                text = description,
                color = FlareTheme.colors.textPrimary.copy(alpha = 0.80f),
                fontFamily = GeologicaRegular,
                fontSize = 14.sp,
                modifier = Modifier.padding(bottom = 20.dp)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(FlareTheme.colors.dividerColor)
            )
            Row(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = androidx.compose.material3.ripple(bounded = true, color = FlareTheme.colors.textPrimary),
                            onClick = onDismiss
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = I18n.strings.btn_cancel,
                        color = FlareTheme.colors.textPrimary.copy(alpha = 0.78f),
                        fontFamily = GeologicaMedium,
                        fontSize = 15.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(48.dp)
                        .background(FlareTheme.colors.dividerColor)
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = androidx.compose.material3.ripple(bounded = true, color = confirmColor),
                            onClick = onConfirm
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = confirmText,
                        color = confirmColor,
                        fontFamily = GeologicaMedium,
                        fontSize = 15.sp
                    )
                }
            }
        }
    }
}

@Composable
fun KeyCard(
    index: Int,
    keyInfo: KeyInfo,
    hazeState: HazeState?,
    onImportLink: (String) -> Unit,
    onCopyLink: (String) -> Unit,
    onShowQr: (String, String) -> Unit,
    onRevokeKey: () -> Unit,
    onDeleteKey: () -> Unit,
    onRenameKey: (String) -> Unit,
    onOpenDevices: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showReissueDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    val isActive = keyInfo.status == "active"
    val isDark = FlareTheme.colors.isDark
    val accent = FlareTheme.colors.accent
    val statusColor = if (isActive) FlareTheme.colors.connectedGreen else FlareTheme.colors.disconnectedRed
    val warningColor = Color(0xFFFF9F0A)
    val cardBg = FlareTheme.colors.bgItem.copy(alpha = if (isDark) 0.78f else 0.88f)
    val metricsBg = if (isDark) Color.White.copy(alpha = 0.05f) else Color.Black.copy(alpha = 0.035f)
    val pillBg = if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.06f)
    val trackBg = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.10f)
    val keyTitle = keyInfo.name?.takeIf { it.isNotBlank() } ?: I18n.strings.sub_key_title.format(index + 1)
    val planLabel = formatKeyPlan(keyInfo.plan)
    val daysLeft = keyDaysRemaining(keyInfo.expires_at)
    val formattedDate = formatIsoDate(keyInfo.expires_at)
    val expiryText = if (isActive) {
        val datePart = I18n.strings.sub_key_expires_short.format(formattedDate)
        if (daysLeft > 0) "$datePart · ${I18n.strings.sub_days_short.format(daysLeft)}" else datePart
    } else {
        I18n.strings.sub_key_expired_short.format(formattedDate)
    }

    val addedCount = keyInfo.devices?.size ?: 0
    val limit = (keyInfo.ip_limit ?: 5).coerceAtLeast(1)
    val devicesRatio = (addedCount.toFloat() / limit.toFloat()).coerceIn(0f, 1f)
    val devicesColor = when {
        devicesRatio >= 1f -> FlareTheme.colors.disconnectedRed
        devicesRatio >= 0.65f -> warningColor
        else -> accent
    }

    val usedTraffic = (keyInfo.used_traffic ?: 0L).coerceAtLeast(0L)
    val dataLimit = keyInfo.data_limit?.takeIf { it > 0L }
    val trafficText = if (dataLimit != null) {
        "${formatKeyBytes(usedTraffic)} / ${formatKeyBytes(dataLimit)}"
    } else {
        "${formatKeyBytes(usedTraffic)} / ∞"
    }
    val trafficRatio = if (dataLimit != null) {
        (usedTraffic.toDouble() / dataLimit.toDouble()).toFloat().coerceIn(0f, 1f)
    } else 0f
    val trafficBarColor = when {
        trafficRatio >= 0.85f -> FlareTheme.colors.disconnectedRed
        trafficRatio >= 0.65f -> warningColor
        else -> accent
    }

    val importTextColor = if (isActive) {
        if (accent.luminance() > 0.62f) Color(0xFF0B0D12) else Color.White
    } else {
        FlareTheme.colors.textSecondary
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = if (isActive) 1f else 0.78f }
            .clip(RoundedCornerShape(22.dp))
            .background(cardBg)
            .border(1.dp, FlareTheme.colors.glassStroke, RoundedCornerShape(22.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(statusColor, CircleShape)
                        )
                        Text(
                            text = keyTitle,
                            color = FlareTheme.colors.textPrimary,
                            fontSize = 15.sp,
                            fontFamily = GeologicaMedium,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (planLabel.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(pillBg)
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = planLabel,
                                    color = FlareTheme.colors.textSecondary,
                                    fontFamily = GeologicaMedium,
                                    fontSize = 11.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.padding(start = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_calendar),
                            contentDescription = null,
                            tint = FlareTheme.colors.textSecondary.copy(alpha = 0.75f),
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = expiryText,
                            color = FlareTheme.colors.textSecondary,
                            fontFamily = GeologicaRegular,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    }
                }

                Box {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(if (showMenu) pillBg else Color.Transparent)
                            .clickable { showMenu = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_more_vert),
                            contentDescription = null,
                            tint = FlareTheme.colors.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    FlareGlassMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                        items = listOf(
                            GlassUtils.MenuItem(0, I18n.strings.sub_key_rename_action) {
                                showMenu = false
                                showRenameDialog = true
                            },
                            GlassUtils.MenuItem(1, I18n.strings.sub_key_reissue) {
                                showMenu = false
                                showReissueDialog = true
                            },
                            GlassUtils.MenuItem(2, I18n.strings.sub_key_delete) {
                                showMenu = false
                                showDeleteDialog = true
                            }
                        ),
                        hazeState = hazeState,
                        alignment = Alignment.TopEnd,
                        offset = androidx.compose.ui.unit.IntOffset(0, 0)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(15.dp))
                    .background(metricsBg)
                    .border(1.dp, FlareTheme.colors.dividerColor, RoundedCornerShape(15.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = I18n.strings.sub_traffic_label,
                        color = FlareTheme.colors.textSecondary,
                        fontFamily = GeologicaRegular,
                        fontSize = 12.sp
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (dataLimit != null) {
                            Box(
                                modifier = Modifier
                                    .width(64.dp)
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(trackBg)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(trafficRatio)
                                        .clip(RoundedCornerShape(50))
                                        .background(trafficBarColor)
                                )
                            }
                        }
                        Text(
                            text = trafficText,
                            color = FlareTheme.colors.textPrimary,
                            fontFamily = GeologicaMedium,
                            fontSize = 12.sp
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .height(1.dp)
                        .background(FlareTheme.colors.dividerColor)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenDevices)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = I18n.strings.sub_devices_section,
                            color = FlareTheme.colors.textSecondary,
                            fontFamily = GeologicaRegular,
                            fontSize = 12.sp
                        )
                        if (limit <= 6) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                repeat(limit) { slot ->
                                    Box(
                                        modifier = Modifier
                                            .width(10.dp)
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(if (slot < addedCount) devicesColor else trackBg)
                                    )
                                }
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .width(64.dp)
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(trackBg)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(devicesRatio)
                                        .clip(RoundedCornerShape(50))
                                        .background(devicesColor)
                                )
                            }
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "$addedCount / $limit",
                            color = FlareTheme.colors.textPrimary,
                            fontFamily = GeologicaMedium,
                            fontSize = 12.sp
                        )
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_right),
                            contentDescription = null,
                            tint = FlareTheme.colors.textSecondary.copy(alpha = 0.6f),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            if (keyInfo.sub_link != null) {
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val importSource = remember { MutableInteractionSource() }
                    val importPressed by importSource.collectIsPressedAsState()
                    val importScale by animateFloatAsState(
                        targetValue = if (importPressed) 0.97f else 1f,
                        animationSpec = tween(100),
                        label = "importScale"
                    )
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .graphicsLayer { scaleX = importScale; scaleY = importScale }
                            .clip(RoundedCornerShape(13.dp))
                            .background(if (isActive) accent else pillBg)
                            .clickable(
                                interactionSource = importSource,
                                indication = null,
                                onClick = { onImportLink(keyInfo.sub_link) }
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_plus),
                            contentDescription = null,
                            tint = importTextColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = I18n.strings.sub_key_import,
                            color = importTextColor,
                            fontFamily = GeologicaMedium,
                            fontSize = 13.sp,
                            maxLines = 1
                        )
                    }

                    val copySource = remember { MutableInteractionSource() }
                    val copyPressed by copySource.collectIsPressedAsState()
                    val copyScale by animateFloatAsState(
                        targetValue = if (copyPressed) 0.95f else 1f,
                        animationSpec = tween(100),
                        label = "copyScale"
                    )
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .graphicsLayer { scaleX = copyScale; scaleY = copyScale }
                            .clip(RoundedCornerShape(13.dp))
                            .background(pillBg)
                            .border(1.dp, FlareTheme.colors.glassStroke, RoundedCornerShape(13.dp))
                            .clickable(
                                interactionSource = copySource,
                                indication = null,
                                onClick = { onCopyLink(keyInfo.sub_link) }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_copy),
                            contentDescription = I18n.strings.sub_key_copy,
                            tint = FlareTheme.colors.textPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    val qrSource = remember { MutableInteractionSource() }
                    val qrPressed by qrSource.collectIsPressedAsState()
                    val qrScale by animateFloatAsState(
                        targetValue = if (qrPressed) 0.95f else 1f,
                        animationSpec = tween(100),
                        label = "qrScale"
                    )
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .graphicsLayer { scaleX = qrScale; scaleY = qrScale }
                            .clip(RoundedCornerShape(13.dp))
                            .background(pillBg)
                            .border(1.dp, FlareTheme.colors.glassStroke, RoundedCornerShape(13.dp))
                            .clickable(
                                interactionSource = qrSource,
                                indication = null,
                                onClick = { onShowQr(keyTitle, keyInfo.sub_link) }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_qr),
                            contentDescription = I18n.strings.menu_qr_code,
                            tint = FlareTheme.colors.textPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }

    if (showRenameDialog) {
        val currentKeyName = keyInfo.name ?: I18n.strings.sub_key_title.format(index + 1)
        var newName by remember(showRenameDialog) { mutableStateOf(keyInfo.name ?: "") }
        GlassDialog(
            onDismissRequest = { showRenameDialog = false },
            hazeState = hazeState,
            darkTintAlpha = 0.55f,
            lightTintAlpha = 0.55f
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 20.dp, start = 20.dp, end = 20.dp)
            ) {
                Text(
                    text = I18n.strings.sub_rename_dialog_title,
                    color = FlareTheme.colors.textPrimary,
                    fontFamily = GeologicaMedium,
                    fontSize = 18.sp,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (FlareTheme.colors.isDark) Color.White.copy(alpha = 0.05f) else Color.Black.copy(alpha = 0.05f))
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    androidx.compose.foundation.text.BasicTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        textStyle = androidx.compose.ui.text.TextStyle(
                            color = FlareTheme.colors.textPrimary,
                            fontSize = 16.sp,
                            fontFamily = GeologicaRegular
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(FlareTheme.colors.accent),
                        decorationBox = { innerTextField ->
                            if (newName.isEmpty()) {
                                Text(
                                    text = currentKeyName,
                                    color = FlareTheme.colors.textSecondary,
                                    fontSize = 16.sp,
                                    fontFamily = GeologicaRegular
                                )
                            }
                            innerTextField()
                        }
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(FlareTheme.colors.dividerColor)
                )
                Row(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = androidx.compose.material3.ripple(bounded = true, color = FlareTheme.colors.textSecondary),
                                onClick = { showRenameDialog = false }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = I18n.strings.btn_cancel,
                            color = FlareTheme.colors.textPrimary.copy(alpha = 0.78f),
                            fontFamily = GeologicaMedium,
                            fontSize = 15.sp
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(48.dp)
                            .background(FlareTheme.colors.dividerColor)
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = androidx.compose.material3.ripple(bounded = true, color = FlareTheme.colors.accent),
                                onClick = {
                                    showRenameDialog = false
                                    if (newName.isNotBlank()) onRenameKey(newName)
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = I18n.strings.sub_btn_save,
                            color = FlareTheme.colors.accent,
                            fontFamily = GeologicaMedium,
                            fontSize = 15.sp
                        )
                    }
                }
            }
        }
    }

    if (showReissueDialog) {
        ConfirmActionDialog(
            title = I18n.strings.sub_reissue_dialog_title,
            description = I18n.strings.sub_reissue_dialog_desc.format(keyTitle),
            confirmText = I18n.strings.sub_key_reissue,
            confirmColor = warningColor,
            hazeState = hazeState,
            onDismiss = { showReissueDialog = false },
            onConfirm = {
                showReissueDialog = false
                onRevokeKey()
            }
        )
    }

    if (showDeleteDialog) {
        ConfirmActionDialog(
            title = I18n.strings.sub_delete_dialog_title,
            description = I18n.strings.sub_delete_dialog_desc.format(keyTitle),
            confirmText = I18n.strings.sub_key_delete,
            confirmColor = FlareTheme.colors.disconnectedRed,
            hazeState = hazeState,
            onDismiss = { showDeleteDialog = false },
            onConfirm = {
                showDeleteDialog = false
                onDeleteKey()
            }
        )
    }
}

@Composable
fun KeyActionChip(
    icon: Int,
    label: String,
    accentColor: Color,
    contentColor: Color = Color.White,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = tween(100),
        label = "chipScale"
    )
    Row(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(16.dp))
            .background(accentColor)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 12.dp, horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            color = contentColor,
            fontFamily = GeologicaMedium,
            fontSize = 14.sp
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KeyDevicesBottomSheet(
    keyInfo: KeyInfo,
    keyIndex: Int,
    onDismissRequest: () -> Unit,
    onRemoveDevice: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = false
    )
    val coroutineScope = rememberCoroutineScope()
    val isDark = FlareTheme.colors.isDark
    val configuration = LocalConfiguration.current
    val minSheetHeight = (configuration.screenHeightDp * 0.48f).dp
    val devices = keyInfo.devices ?: emptyList()
    val addedCount = devices.size
    val limit = (keyInfo.ip_limit ?: 5).coerceAtLeast(1)
    val keyTitle = keyInfo.name ?: I18n.strings.sub_key_title.format(keyIndex + 1)

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = FlareTheme.colors.bgSurface,
        contentColor = FlareTheme.colors.textPrimary,
        scrimColor = Color.Black.copy(alpha = 0.6f),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 38.dp, height = 4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(FlareTheme.colors.textSecondary.copy(alpha = 0.35f))
                )
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = minSheetHeight)
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
        ) {
            
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = I18n.strings.sub_devices_section,
                            color = FlareTheme.colors.textPrimary,
                            fontFamily = GeologicaMedium,
                            fontSize = 20.sp
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(FlareTheme.colors.accent.copy(alpha = 0.15f))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "$addedCount / $limit",
                                color = FlareTheme.colors.accent,
                                fontFamily = GeologicaMedium,
                                fontSize = 12.sp
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = keyTitle,
                        color = FlareTheme.colors.textSecondary,
                        fontFamily = GeologicaRegular,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }

                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f))
                        .clickable {
                            coroutineScope.launch {
                                sheetState.hide()
                            }.invokeOnCompletion {
                                onDismissRequest()
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = I18n.strings.btn_cancel,
                        tint = FlareTheme.colors.textSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(FlareTheme.colors.dividerColor)
            )

            Spacer(modifier = Modifier.height(14.dp))

            if (devices.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .padding(vertical = 48.dp, horizontal = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(if (isDark) Color.White.copy(alpha = 0.05f) else Color.Black.copy(alpha = 0.04f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_android),
                                contentDescription = null,
                                tint = FlareTheme.colors.textSecondary.copy(alpha = 0.5f),
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = I18n.strings.sub_no_devices,
                            color = FlareTheme.colors.textSecondary,
                            fontFamily = GeologicaMedium,
                            fontSize = 15.sp
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    devices.forEach { device ->
                        DeviceCard(
                            device = device,
                            keyIndex = keyIndex,
                            onRemove = { onRemoveDevice(device.hwid) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DeviceCard(device: Device, keyIndex: Int, onRemove: () -> Unit) {
    val osSearchString = listOfNotNull(
        device.os_version,
        device.name,
        device.user_agent,
        device.hwid
    ).joinToString(" ").lowercase()

    val isAndroid = osSearchString.contains("android")
    val isIos = osSearchString.contains("ios") || osSearchString.contains("iphone") ||
            osSearchString.contains("ipad") || osSearchString.contains("mac")
    val isWindows = osSearchString.contains("windows")

    val iconRes = when {
        isAndroid -> R.drawable.ic_android
        isIos -> R.drawable.ic_apple
        isWindows -> R.drawable.ic_windows
        else -> R.drawable.ic_info_i
    }

    val iconBgColor = when {
        isAndroid -> Color(0xFF34C759)
        isIos -> Color(0xFF636366)
        isWindows -> Color(0xFF0078D4)
        else -> Color(0xFFFF9500)
    }

    val isDark = FlareTheme.colors.isDark

    
    val shortHwid = if (device.hwid.length > 8) "…" + device.hwid.takeLast(8) else device.hwid

    
    val cardBrush = Brush.linearGradient(
        colors = if (isDark) listOf(
            Color.White.copy(alpha = 0.05f),
            Color.White.copy(alpha = 0.02f)
        ) else listOf(
            Color.Black.copy(alpha = 0.03f),
            Color.Black.copy(alpha = 0.01f)
        )
    )
    val cardBorder = if (isDark) Color.White.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.06f)

    
    val removeSource = remember { MutableInteractionSource() }
    val removePressed by removeSource.collectIsPressedAsState()
    val removeScale by animateFloatAsState(
        targetValue = if (removePressed) 0.90f else 1f,
        animationSpec = tween(80), label = "removeScale"
    )
    val destructiveRed = Color(0xFFFF3B30)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(cardBrush)
            .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        
        Box(
            modifier = Modifier
                .size(38.dp)
                .drawBehind {
                    
                    val glowRadius = size.width * 0.72f
                    drawCircle(
                        color = iconBgColor.copy(alpha = 0.22f),
                        radius = glowRadius,
                        center = center
                    )
                }
                .clip(RoundedCornerShape(12.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            iconBgColor,
                            iconBgColor.copy(alpha = 0.75f)
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            val iconTint = Color.White
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = iconTint
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = device.name,
                color = FlareTheme.colors.textPrimary,
                fontFamily = GeologicaMedium,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = device.os_version ?: I18n.strings.label_unknown,
                color = FlareTheme.colors.textSecondary,
                fontFamily = GeologicaRegular,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.04f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "HWID: $shortHwid",
                    color = FlareTheme.colors.textSecondary.copy(alpha = 0.5f),
                    fontFamily = GeologicaRegular,
                    fontSize = 10.sp,
                    maxLines = 1
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        
        Box(
            modifier = Modifier
                .graphicsLayer { scaleX = removeScale; scaleY = removeScale }
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(destructiveRed.copy(alpha = if (removePressed) 0.20f else 0.10f))
                .border(1.dp, destructiveRed.copy(alpha = 0.20f), RoundedCornerShape(10.dp))
                .clickable(
                    interactionSource = removeSource,
                    indication = null,
                    onClick = onRemove
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_delete),
                contentDescription = I18n.strings.sub_device_delete_btn,
                tint = destructiveRed,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

@Composable
fun LogoutButton(authManager: AuthManager, onLoggedOut: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.Center
    ) {
        Text(
            text = I18n.strings.sub_logout_btn,
            color = Color(0xFFFF3B30).copy(alpha = 0.75f),
            fontFamily = GeologicaMedium,
            fontSize = 14.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable {
                    authManager.logout()
                    onLoggedOut()
                }
                .padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }
}

@Composable
fun BindTelegramButton(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable { onClick() }
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_telegram),
                contentDescription = null,
                tint = FlareTheme.colors.accent,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = I18n.strings.sub_bind_telegram_btn,
                color = FlareTheme.colors.accent,
                fontFamily = GeologicaMedium,
                fontSize = 14.sp
            )
        }
    }
}

private fun keyDaysRemaining(isoString: String): Int {
    return try {
        val formatIn = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.ENGLISH).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val date = formatIn.parse(isoString) ?: return 0
        val diff = date.time - System.currentTimeMillis()
        val days = diff / (1000L * 60L * 60L * 24L)
        if (days > 0) days.toInt() else 0
    } catch (_: Exception) {
        0
    }
}

private fun formatKeyPlan(raw: String): String {
    if (raw.isBlank()) return ""
    return raw.replace("_", " ").replaceFirstChar {
        if (it.isLowerCase()) it.titlecase(Locale.ENGLISH) else it.toString()
    }
}

private fun formatKeyBytes(bytes: Long): String {
    val gb = bytes / (1024.0 * 1024.0 * 1024.0)
    val mb = bytes / (1024.0 * 1024.0)
    return when {
        gb >= 1.0 -> String.format(Locale.US, "%.1f GB", gb)
        mb >= 1.0 -> String.format(Locale.US, "%.0f MB", mb)
        else -> "0 MB"
    }
}

fun formatIsoDate(isoString: String): String {
    return try {
        val locale = if (I18n.strings == flare.client.app.ui.i18n.RuFlareStrings) Locale.forLanguageTag("ru") else Locale.ENGLISH
        val formatIn = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", locale)
        formatIn.timeZone = TimeZone.getTimeZone("UTC")
        val date = formatIn.parse(isoString)
        val formatOut = SimpleDateFormat("dd MMMM yyyy", locale)
        date?.let { formatOut.format(it) } ?: isoString
    } catch (e: Exception) {
        isoString
    }
}

@Composable
fun RenewButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    small: Boolean = false
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 500f),
        label = "renewButtonScale"
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(16.dp))
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF34C759),
                        Color(0xFF248A3D)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset.Infinite
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.25f),
                        Color.White.copy(alpha = 0.05f)
                    )
                ),
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(vertical = if (small) 10.dp else 14.dp, horizontal = if (small) 16.dp else 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_telegram),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(if (small) 16.dp else 18.dp)
            )
            Spacer(modifier = Modifier.width(if (small) 8.dp else 10.dp))
            Text(
                text = I18n.strings.sub_renew_btn,
                color = Color.White,
                fontFamily = GeologicaMedium,
                fontSize = if (small) 14.sp else 15.sp
            )
        }
    }
}

@Composable
fun SubscriptionSkeleton() {
    val infiniteTransition = androidx.compose.animation.core.rememberInfiniteTransition(label = "skeleton")
    val alpha by infiniteTransition.animateFloat(
        initialValue = 0.05f,
        targetValue = 0.15f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            animation = androidx.compose.animation.core.tween(1000, easing = androidx.compose.animation.core.LinearEasing),
            repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
        ),
        label = "skeletonAlpha"
    )
    val color = if (FlareTheme.colors.isDark) Color.White else Color.Black
    val skeletonBrush = androidx.compose.ui.graphics.SolidColor(color.copy(alpha = alpha))

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(top = 56.dp, bottom = 160.dp)
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        
        
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(380.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(skeletonBrush)
        )
        Spacer(modifier = Modifier.height(24.dp))
        
        
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(104.dp)
                    .height(24.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(skeletonBrush)
            )
            Box(
                modifier = Modifier
                    .width(84.dp)
                    .height(34.dp)
                    .clip(RoundedCornerShape(50))
                    .background(skeletonBrush)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(skeletonBrush)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(skeletonBrush)
        )
    }
}

@Composable
fun TopUpDialog(
    viewModel: SubscriptionViewModel,
    onDismiss: () -> Unit,
    hazeState: HazeState?
) {
    val paymentState by viewModel.paymentState.collectAsState()
    var step by remember { mutableStateOf(1) } 
    var selectedCoin by remember { mutableStateOf<String?>(null) }
    var selectedQty by remember { mutableStateOf<Int?>(null) }

    val clipboardManager = androidx.compose.ui.platform.LocalClipboardManager.current
    
    
    LaunchedEffect(paymentState) {
        if (paymentState is PaymentState.Loading || paymentState is PaymentState.Ready || paymentState is PaymentState.Completed) {
            step = 3
        } else if (paymentState is PaymentState.Error) {
            step = 1
        }
    }

    GlassDialog(
        onDismissRequest = onDismiss,
        hazeState = hazeState,
        maxWidthDp = 340,
        darkTintAlpha = 0.55f,
        lightTintAlpha = 0.55f
    ) {
        AnimatedContent(
            targetState = if (step < 3) 1 else 2,
            transitionSpec = {
                fadeIn(animationSpec = tween(300)).togetherWith(fadeOut(animationSpec = tween(300)))
            },
            label = "topup_outer_transition"
        ) { outerStep ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (outerStep == 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = I18n.strings.sub_topup_title,
                            color = FlareTheme.colors.textPrimary,
                            fontFamily = GeologicaMedium,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = androidx.compose.material3.ripple(bounded = true),
                                    onClick = onDismiss
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_close),
                                contentDescription = null,
                                tint = FlareTheme.colors.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Text(
                        text = I18n.strings.sub_topup_desc,
                        color = FlareTheme.colors.textPrimary.copy(alpha = 0.80f),
                        fontSize = 14.sp,
                        fontFamily = GeologicaRegular,
                        modifier = Modifier.padding(bottom = 20.dp)
                    )

                    AnimatedContent(
                        targetState = step,
                        transitionSpec = {
                            if (targetState > initialState) {
                                (slideInHorizontally { width -> width } + fadeIn(animationSpec = tween(300))).togetherWith(
                                    slideOutHorizontally { width -> -width } + fadeOut(animationSpec = tween(300))
                                )
                            } else {
                                (slideInHorizontally { width -> -width } + fadeIn(animationSpec = tween(300))).togetherWith(
                                    slideOutHorizontally { width -> width } + fadeOut(animationSpec = tween(300))
                                )
                            }
                        },
                        label = "topup_inner_transition"
                    ) { innerStep ->
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (innerStep == 1) {
                                Text(
                                    text = I18n.strings.sub_topup_select_coin,
                                    color = FlareTheme.colors.textPrimary,
                                    fontFamily = GeologicaMedium,
                                    fontSize = 15.sp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 12.dp)
                                )
                                CoinCard(
                                    name = "USDT (TRC20)",
                                    description = I18n.strings.sub_coin_usdt_desc,
                                    iconRes = R.drawable.ic_chain,
                                    selected = selectedCoin == "usdt_trc20"
                                ) {
                                    selectedCoin = "usdt_trc20"
                                    selectedQty = null
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                CoinCard(
                                    name = "Litecoin",
                                    description = I18n.strings.sub_coin_ltc_desc,
                                    iconRes = R.drawable.ic_chain,
                                    selected = selectedCoin == "ltc"
                                ) {
                                    selectedCoin = "ltc"
                                    selectedQty = null
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                CoinCard(
                                    name = "Bitcoin",
                                    description = I18n.strings.sub_coin_btc_desc,
                                    iconRes = R.drawable.ic_chain,
                                    selected = selectedCoin == "btc"
                                ) {
                                    selectedCoin = "btc"
                                    selectedQty = null
                                }
                                
                                Spacer(modifier = Modifier.height(20.dp))
                                DialogPrimaryButton(
                                    onClick = { if (selectedCoin != null) step = 2 },
                                    text = I18n.strings.sub_btn_next,
                                    enabled = selectedCoin != null
                                )
                            } else {
                                Text(
                                    text = I18n.strings.sub_topup_select_sparks,
                                    color = FlareTheme.colors.textPrimary,
                                    fontFamily = GeologicaMedium,
                                    fontSize = 15.sp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 12.dp)
                                )
                                
                                val packages = when (selectedCoin) {
                                    "usdt_trc20" -> listOf(
                                        Triple(300, "300 Sparks", I18n.strings.sub_sparks_lite_desc),
                                        Triple(600, "600 Sparks", I18n.strings.sub_sparks_medium_desc),
                                        Triple(900, "900 Sparks", I18n.strings.sub_sparks_max_desc)
                                    )
                                    "btc" -> listOf(
                                        Triple(200, "200 Sparks", I18n.strings.sub_sparks_lite_desc),
                                        Triple(400, "400 Sparks", I18n.strings.sub_sparks_medium_desc),
                                        Triple(850, "850 Sparks", I18n.strings.sub_sparks_max_desc)
                                    )
                                    else -> listOf(
                                        Triple(100, "100 Sparks", I18n.strings.sub_sparks_lite_desc),
                                        Triple(500, "500 Sparks", I18n.strings.sub_sparks_medium_desc),
                                        Triple(1000, "1000 Sparks", I18n.strings.sub_sparks_max_desc)
                                    )
                                }

                                packages.forEachIndexed { index, pkg ->
                                    val (sparksCount, title, desc) = pkg
                                    SparksCard(
                                        name = title,
                                        description = desc,
                                        qty = sparksCount,
                                        selected = selectedQty == sparksCount
                                    ) {
                                        selectedQty = sparksCount
                                    }
                                    if (index < packages.size - 1) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                    }
                                }
                                
                                Spacer(modifier = Modifier.height(20.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    DialogSecondaryButton(
                                        onClick = { step = 1 },
                                        text = I18n.strings.sub_btn_back,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    DialogPrimaryButton(
                                        onClick = { 
                                            if (selectedCoin != null && selectedQty != null) {
                                                viewModel.createTopupPayment(selectedCoin!!, selectedQty!!)
                                            }
                                        },
                                        text = I18n.strings.sub_btn_pay,
                                        enabled = selectedQty != null,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    when (val state = paymentState) {
                        is PaymentState.Loading -> {
                            CircularProgressIndicator(color = FlareTheme.colors.accent)
                        }
                        is PaymentState.Ready -> {
                            Text(
                                text = I18n.strings.sub_payment_title,
                                color = FlareTheme.colors.textPrimary,
                                fontFamily = GeologicaMedium,
                                fontSize = 18.sp,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                            Text(
                                text = I18n.strings.sub_payment_desc,
                                color = FlareTheme.colors.textPrimary.copy(alpha = 0.80f),
                                fontSize = 14.sp,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                modifier = Modifier.padding(bottom = 16.dp)
                            )
                            
                            val qrBitmap = remember(state.addressIn) { QrUtils.generateQrCodeBitmap(state.addressIn) }
                            if (qrBitmap != null) {
                                androidx.compose.foundation.Image(
                                    bitmap = qrBitmap.asImageBitmap(),
                                    contentDescription = "QR Code",
                                    modifier = Modifier
                                        .size(160.dp)
                                        .clip(RoundedCornerShape(16.dp)),
                                    contentScale = androidx.compose.ui.layout.ContentScale.Fit
                                )
                            }
                            
                            Spacer(modifier = Modifier.height(16.dp))
                            
                            Text(
                                text = I18n.strings.sub_payment_amount.format(state.coinAmount, selectedCoin?.uppercase() ?: ""),
                                color = FlareTheme.colors.textPrimary,
                                fontFamily = GeologicaMedium,
                                fontSize = 16.sp,
                                modifier = Modifier.padding(bottom = 12.dp)
                            )
                            
                            Text(
                                text = state.addressIn,
                                color = FlareTheme.colors.textPrimary,
                                fontSize = 13.sp,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                fontFamily = GeologicaRegular,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        clipboardManager.setText(androidx.compose.ui.text.AnnotatedString(state.addressIn))
                                        AppNotificationManager.showNotification(NotificationType.SUCCESS, I18n.strings.sub_payment_address_copied, durationSec = 3)
                                    }
                                    .padding(vertical = 8.dp, horizontal = 16.dp)
                            )
                            
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = I18n.strings.sub_payment_waiting,
                                color = FlareTheme.colors.textPrimary.copy(alpha = 0.72f),
                                fontSize = 12.sp
                            )
                        }
                        is PaymentState.Completed -> {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF22C55E).copy(alpha = 0.15f))
                                    .border(1.5.dp, Color(0xFF22C55E).copy(alpha = 0.4f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_check),
                                    contentDescription = null,
                                    tint = Color(0xFF22C55E),
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = I18n.strings.sub_payment_completed,
                                color = Color(0xFF22C55E),
                                fontFamily = GeologicaMedium,
                                fontSize = 16.sp,
                                modifier = Modifier.padding(bottom = 20.dp)
                            )
                            DialogPrimaryButton(
                                onClick = onDismiss,
                                text = I18n.strings.btn_finish
                            )
                        }
                        is PaymentState.Error -> {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFEF4444).copy(alpha = 0.15f))
                                    .border(1.5.dp, Color(0xFFEF4444).copy(alpha = 0.4f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_error),
                                    contentDescription = null,
                                    tint = Color(0xFFEF4444),
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = I18n.strings.sub_payment_error.format(state.message),
                                color = Color(0xFFEF4444),
                                fontFamily = GeologicaMedium,
                                fontSize = 14.sp,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                modifier = Modifier.padding(bottom = 20.dp)
                            )
                            DialogPrimaryButton(
                                onClick = { step = 1 },
                                text = I18n.strings.sub_btn_retry
                            )
                        }
                        else -> {}
                    }
                }
            }
        }
    }
}

@Composable
fun CoinCard(
    name: String,
    description: String,
    iconRes: Int,
    selected: Boolean,
    onClick: () -> Unit
) {
    val accentColor = FlareTheme.colors.accent
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (selected) accentColor.copy(alpha = 0.08f)
                else FlareTheme.colors.bgItem.copy(alpha = 0.5f)
            )
            .border(
                width = 1.5.dp,
                color = if (selected) accentColor else FlareTheme.colors.glassStroke.copy(alpha = 0.2f),
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = androidx.compose.material3.ripple(bounded = true),
                onClick = onClick
            )
            .padding(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 16.dp)
            ) {
                Text(
                    text = name,
                    color = FlareTheme.colors.textPrimary,
                    fontFamily = GeologicaMedium,
                    fontSize = 16.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = description,
                    color = FlareTheme.colors.textPrimary.copy(alpha = 0.72f),
                    fontFamily = GeologicaRegular,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
            }
            
            if (selected) {
                Spacer(modifier = Modifier.width(12.dp))
                Icon(
                    painter = painterResource(R.drawable.ic_check),
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun SparksCard(
    name: String,
    description: String,
    qty: Int,
    selected: Boolean,
    onClick: () -> Unit
) {
    val accentColor = FlareTheme.colors.accent
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (selected) accentColor.copy(alpha = 0.08f)
                else FlareTheme.colors.bgItem.copy(alpha = 0.5f)
            )
            .border(
                width = 1.5.dp,
                color = if (selected) accentColor else FlareTheme.colors.glassStroke.copy(alpha = 0.2f),
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = androidx.compose.material3.ripple(bounded = true),
                onClick = onClick
            )
            .padding(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_nav_spark_filled),
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 16.dp)
            ) {
                Text(
                    text = name,
                    color = FlareTheme.colors.textPrimary,
                    fontFamily = GeologicaMedium,
                    fontSize = 16.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = description,
                    color = FlareTheme.colors.textPrimary.copy(alpha = 0.72f),
                    fontFamily = GeologicaRegular,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
            }
            
            if (selected) {
                Spacer(modifier = Modifier.width(12.dp))
                Icon(
                    painter = painterResource(R.drawable.ic_check),
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun DialogPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val accentColor = FlareTheme.colors.accent
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
            .background(
                color = if (enabled) accentColor else FlareTheme.colors.textSecondary.copy(alpha = 0.2f),
                shape = RoundedCornerShape(12.dp)
            )
            .clip(RoundedCornerShape(12.dp))
            .then(
                if (enabled) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = androidx.compose.material3.ripple(bounded = true),
                        onClick = onClick
                    )
                } else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (enabled) Color.White else FlareTheme.colors.textSecondary.copy(alpha = 0.6f),
            fontSize = 15.sp,
            fontFamily = GeologicaMedium
        )
    }
}

@Composable
fun DialogSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
            .background(
                color = FlareTheme.colors.bgItem.copy(alpha = 0.5f),
                shape = RoundedCornerShape(12.dp)
            )
            .border(
                width = 1.dp,
                color = FlareTheme.colors.glassStroke.copy(alpha = 0.2f),
                shape = RoundedCornerShape(12.dp)
            )
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = androidx.compose.material3.ripple(bounded = true),
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = FlareTheme.colors.textPrimary,
            fontSize = 15.sp,
            fontFamily = GeologicaMedium
        )
    }
}
