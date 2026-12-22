package flare.client.app.ui.navigation

import android.view.animation.DecelerateInterpolator
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.pager.PagerState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.navigation.NavBackStackEntry

internal const val ROOT_TAB_EXIT_DURATION = 400
internal const val ROOT_TAB_ENTER_DURATION = 400
private const val ROOT_TAB_SCROLL_BASE_DURATION = 280
private const val ROOT_TAB_SCROLL_EXTRA_PAGE_DURATION = 50

internal fun rootTabScrollDuration(fromPage: Int, toPage: Int): Int {
    val pageDistance = kotlin.math.abs(toPage - fromPage).coerceAtLeast(1)
    return ROOT_TAB_SCROLL_BASE_DURATION + (pageDistance - 1) * ROOT_TAB_SCROLL_EXTRA_PAGE_DURATION
}

// Scrolling via scrollBy bypasses PagerState's snapToItem jump when distance >= 3
internal suspend fun PagerState.smoothScrollToPage(
    targetPage: Int,
    durationMillis: Int = rootTabScrollDuration(currentPage, targetPage)
) {
    val clampedTarget = targetPage.coerceIn(0, (pageCount - 1).coerceAtLeast(0))
    val pageSpan = layoutInfo.pageSize + layoutInfo.pageSpacing
    if (pageSpan <= 0) {
        scrollToPage(clampedTarget)
        return
    }
    val totalDistance = (clampedTarget - (currentPage + currentPageOffsetFraction)) * pageSpan
    if (kotlin.math.abs(totalDistance) < 0.5f) {
        scrollToPage(clampedTarget)
        return
    }
    scroll {
        var consumed = 0f
        animate(
            initialValue = 0f,
            targetValue = totalDistance,
            animationSpec = tween(durationMillis = durationMillis)
        ) { currentValue, _ ->
            consumed += scrollBy(currentValue - consumed)
        }
        val residual = totalDistance - consumed
        if (kotlin.math.abs(residual) > 0.001f) {
            scrollBy(residual)
        }
    }
    if (currentPage != clampedTarget || kotlin.math.abs(currentPageOffsetFraction) > 0.001f) {
        scrollToPage(clampedTarget)
    }
}
internal const val SETTINGS_EXIT_DURATION = 400
internal const val SETTINGS_ENTER_DURATION = 400
internal const val ROOT_TAB_BLUR = 0f
internal const val SETTINGS_BLUR = 25f
internal const val MORPH_DURATION = 450

internal fun rootTabIndexForRoute(route: String?): Int? = when {
    route == Destination.Home.route -> 0
    route == Destination.Servers.route -> 1
    route == Destination.Settings.route || route?.startsWith("settings/") == true -> 2
    else -> null
}

internal fun isSettingsDetailRoute(route: String?): Boolean = when (route) {
    Destination.AdvancedSettings.route,
    Destination.PingSettings.route,
    Destination.RoutingSettings.route,
    Destination.BasicSettings.route,
    Destination.SubscriptionsSettings.route,
    Destination.ThemeSettings.route,
    Destination.LanguageSettings.route,
    Destination.Journal.route -> true
    else -> false
}

internal fun isSettingsRoute(route: String?): Boolean =
    route == Destination.Settings.route || isSettingsDetailRoute(route)

internal fun isEditorRoute(route: String?): Boolean =
    route?.startsWith("editor/") == true

internal fun NavBackStackEntry.route(): String? = destination.route

internal fun rootTabEnterTransition(
    initial: NavBackStackEntry,
    target: NavBackStackEntry,
    isLandscape: Boolean
): EnterTransition {
    val fromIndex = rootTabIndexForRoute(initial.route()) ?: return EnterTransition.None
    val toIndex = rootTabIndexForRoute(target.route()) ?: return EnterTransition.None
    if (fromIndex == toIndex) return EnterTransition.None

    val direction = if (toIndex > fromIndex) 1 else -1
    return if (isLandscape) {
        slideInVertically(
            animationSpec = tween(
                durationMillis = ROOT_TAB_ENTER_DURATION,
                easing = { DecelerateInterpolator(2.0f).getInterpolation(it) }
            ),
            initialOffsetY = { fullHeight -> fullHeight * direction }
        ) + fadeIn(animationSpec = tween(durationMillis = ROOT_TAB_ENTER_DURATION))
    } else {
        slideInHorizontally(
            animationSpec = tween(
                durationMillis = ROOT_TAB_ENTER_DURATION,
                easing = { DecelerateInterpolator(2.0f).getInterpolation(it) }
            ),
            initialOffsetX = { fullWidth -> fullWidth * direction }
        ) + fadeIn(animationSpec = tween(durationMillis = ROOT_TAB_ENTER_DURATION))
    }
}

internal fun rootTabExitTransition(
    initial: NavBackStackEntry,
    target: NavBackStackEntry,
    isLandscape: Boolean
): ExitTransition {
    val fromIndex = rootTabIndexForRoute(initial.route()) ?: return ExitTransition.None
    val toIndex = rootTabIndexForRoute(target.route()) ?: return ExitTransition.None
    if (fromIndex == toIndex) return ExitTransition.None

    val direction = if (toIndex > fromIndex) -1 else 1
    return if (isLandscape) {
        slideOutVertically(
            animationSpec = tween(
                durationMillis = ROOT_TAB_EXIT_DURATION,
                easing = { DecelerateInterpolator(1.5f).getInterpolation(it) }
            ),
            targetOffsetY = { fullHeight -> fullHeight * direction }
        ) + fadeOut(animationSpec = tween(durationMillis = ROOT_TAB_EXIT_DURATION))
    } else {
        slideOutHorizontally(
            animationSpec = tween(
                durationMillis = ROOT_TAB_EXIT_DURATION,
                easing = { DecelerateInterpolator(1.5f).getInterpolation(it) }
            ),
            targetOffsetX = { fullWidth -> fullWidth * direction }
        ) + fadeOut(animationSpec = tween(durationMillis = ROOT_TAB_EXIT_DURATION))
    }
}

internal fun settingsForwardEnterTransition(): EnterTransition =
    slideInHorizontally(
        initialOffsetX = { fullWidth -> fullWidth },
        animationSpec = tween(
            durationMillis = SETTINGS_ENTER_DURATION,
            easing = androidx.compose.animation.core.FastOutSlowInEasing
        )
    )

internal fun settingsForwardExitTransition(): ExitTransition =
    slideOutHorizontally(
        targetOffsetX = { fullWidth -> -fullWidth / 5 },
        animationSpec = tween(
            durationMillis = SETTINGS_ENTER_DURATION,
            easing = androidx.compose.animation.core.FastOutSlowInEasing
        )
    )

internal fun settingsBackEnterTransition(): EnterTransition =
    slideInHorizontally(
        initialOffsetX = { fullWidth -> -fullWidth / 5 },
        animationSpec = tween(
            durationMillis = SETTINGS_EXIT_DURATION,
            easing = androidx.compose.animation.core.FastOutSlowInEasing
        )
    )

internal fun settingsBackExitTransition(): ExitTransition =
    slideOutHorizontally(
        targetOffsetX = { fullWidth -> fullWidth },
        animationSpec = tween(
            durationMillis = SETTINGS_EXIT_DURATION,
            easing = androidx.compose.animation.core.FastOutSlowInEasing
        )
    ) + scaleOut(
        targetScale = 0.85f,
        animationSpec = tween(
            durationMillis = SETTINGS_EXIT_DURATION,
            easing = androidx.compose.animation.core.FastOutSlowInEasing
        )
    ) + fadeOut(animationSpec = tween(durationMillis = SETTINGS_EXIT_DURATION))
