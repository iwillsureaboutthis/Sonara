package com.sonara.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.sonara.shared.generated.resources.Res
import com.sonara.shared.generated.resources.filter_library
import com.sonara.shared.generated.resources.home
import com.sonara.shared.generated.resources.listen_together
import com.sonara.shared.generated.resources.menu_history
import com.sonara.shared.generated.resources.mysterious_fourth_tab
import com.sonara.shared.generated.resources.recognize_nearby_music
import com.sonara.shared.generated.resources.search
import com.sonara.shared.generated.resources.settings
import com.sonara.shared.generated.resources.statistics
import com.sonara.shared.settings.Settings
import com.sonara.shared.ui.LocalIsTv
import com.sonara.shared.ui.haptics.HapticEvent
import com.sonara.shared.ui.haptics.rememberSonaraHaptics
import com.sonara.shared.ui.icons.SonaraIcons
import com.sonara.shared.ui.navigation.AdaptiveLayout
import com.sonara.shared.ui.navigation.AdaptiveNavigationItem
import com.sonara.shared.ui.navigation.AdaptiveNavigationScaffold
import com.sonara.shared.ui.navigation.LocalUseDesktopUi
import com.sonara.shared.ui.navigation.NavigationState
import com.sonara.shared.ui.navigation.Navigator
import com.sonara.shared.ui.navigation.Screen
import com.sonara.shared.ui.navigation.isNavigationBar
import com.sonara.shared.ui.navigation.visibleSidebarScreens
import com.sonara.shared.ui.tv.tvFocusHighlight
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.milliseconds

val Screen.labelRes: StringResource?
    get() =
        when (this) {
            Screen.Home -> Res.string.home
            Screen.Library -> Res.string.filter_library
            Screen.Search -> Res.string.search
            Screen.EasterEgg -> Res.string.mysterious_fourth_tab
            Screen.Settings -> Res.string.settings
            Screen.History -> Res.string.menu_history
            Screen.Statistics -> Res.string.statistics
            Screen.ListenTogether -> Res.string.listen_together
            else -> null
        }

val Screen.icon: ImageVector?
    get() =
        when (this) {
            Screen.Home -> SonaraIcons.Outlined.Home
            Screen.Library -> SonaraIcons.Outlined.LibraryMusic
            Screen.Search -> SonaraIcons.Outlined.Search
            Screen.Settings -> SonaraIcons.Outlined.Settings
            Screen.History -> SonaraIcons.Outlined.History
            Screen.Statistics -> SonaraIcons.Outlined.SsidChart
            Screen.ListenTogether -> SonaraIcons.Outlined.Group
            else -> null
        }

val Screen.iconFilled: ImageVector?
    get() =
        when (this) {
            Screen.Home -> SonaraIcons.Filled.Home
            Screen.Library -> SonaraIcons.Filled.LibraryMusic
            Screen.Search -> SonaraIcons.Filled.Search
            Screen.EasterEgg -> SonaraIcons.Filled.QuestionMark
            Screen.Settings -> SonaraIcons.Filled.Settings
            Screen.History -> SonaraIcons.Filled.History
            Screen.Statistics -> SonaraIcons.Filled.SsidChart
            Screen.ListenTogether -> SonaraIcons.Outlined.Group
            else -> null
        }

@Composable
fun SonaraNavigationScaffold(
    navigator: Navigator,
    navigationState: NavigationState,
    adaptiveLayout: AdaptiveLayout,
    navigationSuiteType: NavigationSuiteType,
    navigationVisible: Boolean,
    containerColor: Color,
    onSearchLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    floatingNavigation: Boolean = false,
    onFloatingNavigationOccupiedHeightChanged: (Dp) -> Unit = {},
    selectedItemFocusRequester: FocusRequester = FocusRequester.Default,
    bottomExitFocusRequester: FocusRequester = FocusRequester.Default,
    contentFocusRequester: FocusRequester = FocusRequester.Default,
    acceptsFocus: () -> Boolean = { true },
    onScrollToTop: (Screen) -> Unit = {},
    content: @Composable () -> Unit,
) {
    val useDesktopUi = LocalUseDesktopUi.current
    val isTv = LocalIsTv.current
    val useFloatingNavigation = floatingNavigation && !useDesktopUi && !isTv
    val screens =
        if (useDesktopUi) {
            (visibleSidebarScreens(Settings.shared.sidebarNavItems) + Screen.Search + Screen.Settings).distinct()
        } else if (useFloatingNavigation) {
            floatingNavigationItems()
        } else {
            visibleNavigationItems()
        }
    val layoutDirection = LocalLayoutDirection.current
    val selectedScreen =
        (navigationState.currentRoute.takeIf { it in screens } ?: navigationState.topLevelRoute)
            .takeIf { it in screens }
    val items =
        screens.mapNotNull { screen ->
            val label = screen.labelRes?.let { stringResource(it) } ?: return@mapNotNull null
            val icon = screen.icon ?: screen.iconFilled ?: return@mapNotNull null
            AdaptiveNavigationItem(
                key = screen,
                label = label,
                icon = icon,
                selectedIcon = screen.iconFilled ?: icon,
            )
        }
    val hapticManager = rememberSonaraHaptics()
    val scope = rememberCoroutineScope()
    var suppressSearchClick by remember { mutableStateOf(false) }
    val recognizeNearbyMusic = stringResource(Res.string.recognize_nearby_music)
    val usesNavigationRail = !navigationSuiteType.isNavigationBar
    val itemFocusRequesters = remember(screens) { screens.map { FocusRequester() } }

    @Composable
    fun searchLongPressModifier(screen: Screen): Modifier =
        if (screen == Screen.Search && Settings.shared.voiceSearchEnabled) {
            Modifier
                .semantics {
                    customActions =
                        listOf(
                            CustomAccessibilityAction(recognizeNearbyMusic) {
                                hapticManager.perform(HapticEvent.LONG_PRESS)
                                onSearchLongClick()
                                true
                            },
                        )
                }.navigationLongPress(
                    onLongPress = {
                        suppressSearchClick = true
                        hapticManager.perform(HapticEvent.LONG_PRESS)
                        onSearchLongClick()
                    },
                    onLongPressRelease = {
                        scope.launch {
                            delay(100.milliseconds)
                            suppressSearchClick = false
                        }
                    },
                )
        } else {
            Modifier
        }

    AdaptiveNavigationScaffold(
        layout = adaptiveLayout,
        items = items,
        selectedKey = selectedScreen,
        onSelect = { screen ->
            if (screen == Screen.Search && suppressSearchClick) {
                suppressSearchClick = false
            } else {
                hapticManager.perform(HapticEvent.PRESS)
                val shouldScrollToTop =
                    navigationState.topLevelRoute == screen &&
                        (screen == Screen.Home || screen == Screen.Library)
                navigator.navigate(screen)
                if (shouldScrollToTop) onScrollToTop(screen)
            }
        },
        modifier = modifier.background(containerColor),
        navigationVisible = navigationVisible,
        floatingNavigation = useFloatingNavigation,
        onFloatingNavigationOccupiedHeightChanged = onFloatingNavigationOccupiedHeightChanged,
        navigationSuiteType = navigationSuiteType,
        navigationSuiteColors =
            NavigationSuiteDefaults.colors(
                navigationBarContainerColor = Color.Transparent,
                navigationRailContainerColor = Color.Transparent,
            ),
        containerColor = Color.Transparent,
        navigationItemVerticalArrangement = Arrangement.Center,
        itemModifier = { screen ->
            val index = screens.indexOf(screen)
            searchLongPressModifier(screen)
                .focusProperties { canFocus = navigationVisible && acceptsFocus() }
                .tvFocusHighlight(
                    shape = RoundedCornerShape(16.dp),
                    scale = 1.04f,
                    bringIntoView = false,
                ).then(
                    if (usesNavigationRail && isTv) {
                        Modifier.focusRequester(itemFocusRequesters[index]).focusProperties {
                            up = itemFocusRequesters.getOrNull(index - 1) ?: FocusRequester.Cancel
                            down = itemFocusRequesters.getOrNull(index + 1) ?: bottomExitFocusRequester
                            left = if (layoutDirection == LayoutDirection.Ltr) FocusRequester.Cancel else contentFocusRequester
                            right = if (layoutDirection == LayoutDirection.Ltr) contentFocusRequester else FocusRequester.Cancel
                        }
                    } else if (usesNavigationRail && index == screens.lastIndex) {
                        Modifier.focusProperties { down = bottomExitFocusRequester }
                    } else {
                        Modifier
                    },
                ).then(
                    if (usesNavigationRail && selectedScreen == screen) {
                        Modifier.focusRequester(selectedItemFocusRequester)
                    } else {
                        Modifier
                    },
                )
        },
        content = { content() },
    )
}

private fun floatingNavigationItems(): List<Screen> =
    buildList {
        if (Settings.shared.showBottomNavHome) add(Screen.Home)
        if (Settings.shared.showBottomNavSearch) add(Screen.Search)
        if (Settings.shared.showBottomNavLibrary) add(Screen.Library)
        if (isEmpty()) add(Screen.EasterEgg)
    }

private fun visibleNavigationItems(): List<Screen> =
    buildList {
        if (Settings.shared.showBottomNavHome) add(Screen.Home)
        if (Settings.shared.showBottomNavSearch) add(Screen.Search)
        if (Settings.shared.showBottomNavLibrary) add(Screen.Library)
        if (isEmpty()) add(Screen.EasterEgg)
    }

@Composable
private fun Modifier.navigationLongPress(
    onLongPress: () -> Unit,
    onLongPressRelease: () -> Unit,
): Modifier {
    // Callbacks are recreated on recomposition; keying pointerInput on them would restart the
    // gesture mid-press (and skip the release callback), so read the latest through state.
    val latestOnLongPress by rememberUpdatedState(onLongPress)
    val latestOnLongPressRelease by rememberUpdatedState(onLongPressRelease)
    var keyLongPressHandled by remember { mutableStateOf(false) }
    return pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            val releasedBeforeLongPress =
                withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                    waitForUpOrCancellation()
                    true
                }
            if (releasedBeforeLongPress == null) {
                latestOnLongPress()
                waitForUpOrCancellation()
                latestOnLongPressRelease()
            }
        }
    }.onPreviewKeyEvent { event ->
        val isActivationKey = event.key == Key.DirectionCenter || event.key == Key.Enter
        if (!isActivationKey) return@onPreviewKeyEvent false
        if (event.type == KeyEventType.KeyUp && keyLongPressHandled) {
            keyLongPressHandled = false
            latestOnLongPressRelease()
            return@onPreviewKeyEvent true
        }
        if (
            event.type == KeyEventType.KeyDown &&
            event.nativeKeyEvent.repeatCount > 0 &&
            !keyLongPressHandled
        ) {
            keyLongPressHandled = true
            latestOnLongPress()
            true
        } else {
            false
        }
    }
}
