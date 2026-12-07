package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.AppTab
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.LocalAppStrings

/**
 * Shared floating navigation state across all tabs.
 *
 * Invariants:
 * - Tab switching, back navigation, data refreshes, and programmatic scrolls NEVER expand a collapsed nav.
 * - Only an explicit user swipe down toward the page top exceeding [EXPAND_THRESHOLD_DP] expands it.
 * - Hysteresis thresholds prevent finger micro-jitter from causing repeated morphing.
 */
@Stable
class FloatingNavController(
    initialCollapsed: Boolean = false
) {
    companion object {
        const val COLLAPSE_THRESHOLD_DP = 44f
        const val EXPAND_THRESHOLD_DP = 48f
        const val DIRECTION_RESET_DP = 12f
    }

    var isCollapsed by mutableStateOf(initialCollapsed)
        private set

    var isMenuOpen by mutableStateOf(false)
        private set

    private var accumulatedUpDp = 0f
    private var accumulatedDownDp = 0f
    private var transitionedThisTouch = false

    fun onTouchStart() {
        accumulatedUpDp = 0f
        accumulatedDownDp = 0f
        transitionedThisTouch = false
    }

    /**
     * Feed vertical finger delta in dp.
     * dyDp < 0: finger moving UP (user scrolling down to see more content) -> collapse.
     * dyDp > 0: finger moving DOWN (user swiping back toward page top) -> expand.
     */
    fun onDragDeltaDp(dyDp: Float) {
        if (transitionedThisTouch) return

        if (dyDp < 0f) {
            accumulatedUpDp += -dyDp
            if (-dyDp > DIRECTION_RESET_DP) {
                accumulatedDownDp = 0f
            }
            if (!isCollapsed && accumulatedUpDp >= COLLAPSE_THRESHOLD_DP) {
                isCollapsed = true
                isMenuOpen = false
                transitionedThisTouch = true
            }
        } else if (dyDp > 0f) {
            accumulatedDownDp += dyDp
            if (dyDp > DIRECTION_RESET_DP) {
                accumulatedUpDp = 0f
            }
            if (isCollapsed && accumulatedDownDp >= EXPAND_THRESHOLD_DP) {
                isCollapsed = false
                isMenuOpen = false
                transitionedThisTouch = true
            }
        }
    }

    fun onCollapsedButtonClick() {
        isMenuOpen = !isMenuOpen
    }

    fun onSelectTabFromMenu() {
        // Close popup menu and deliberately keep collapsed state intact
        isMenuOpen = false
    }

    fun onDismissMenu() {
        isMenuOpen = false
    }
}

private fun AppTab.localizedLabel(strings: AppStrings): String = when (this) {
    AppTab.HOME -> strings.tabHome
    AppTab.BILLS -> strings.tabBills
    AppTab.STATS -> strings.tabStats
    AppTab.SETTINGS -> strings.tabSettings
}

@Composable
fun FloatingLiquidNavOverlay(
    currentTab: AppTab,
    navController: FloatingNavController,
    transparencyPercent: Int,
    onSelectTab: (AppTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = rememberChromeGlassPalette(transparencyPercent = transparencyPercent)
    val strings = LocalAppStrings.current

    Box(modifier = modifier.fillMaxSize()) {
        // Scrim to dismiss popup menu when open
        if (navController.isCollapsed && navController.isMenuOpen) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { navController.onDismissMenu() }
                    )
            )
        }

        // Expanded centered Liquid Glass capsule
        AnimatedVisibility(
            visible = !navController.isCollapsed,
            enter = fadeIn(spring(stiffness = Spring.StiffnessMedium)) +
                scaleIn(
                    initialScale = 0.88f,
                    transformOrigin = TransformOrigin(0.85f, 0.5f),
                    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
                ),
            exit = fadeOut(spring(stiffness = Spring.StiffnessMedium)) +
                scaleOut(
                    targetScale = 0.82f,
                    transformOrigin = TransformOrigin(0.9f, 0.5f),
                    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
                ),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            LiquidGlassSurface(
                palette = palette,
                transparencyPercent = transparencyPercent,
                shape = RoundedCornerShape(32.dp),
                elevation = 10.dp,
                modifier = Modifier
                    .widthIn(max = 372.dp)
                    .fillMaxWidth()
                    .height(64.dp)
                    .testTag("floating_nav_capsule")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppTab.entries.forEach { tab ->
                        val selected = currentTab == tab
                        val pillBg = if (selected) palette.activePillColor else Color.Transparent
                        val tint = if (selected) palette.contentPrimary else palette.contentSecondary
                        val pillWidth by animateDpAsState(
                            targetValue = if (selected) 84.dp else 72.dp,
                            animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
                            label = "pillWidth"
                        )

                        Box(
                            modifier = Modifier
                                .width(pillWidth)
                                .height(48.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(pillBg)
                                .clickable { onSelectTab(tab) }
                                .testTag("nav_${tab.routeId}"),
                            contentAlignment = Alignment.Center
                        ) {
                            val tabLabel = tab.localizedLabel(strings)
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tabLabel,
                                    tint = tint,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = tabLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = tint,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // Popup menu above collapsed bottom-right circular button
        AnimatedVisibility(
            visible = navController.isCollapsed && navController.isMenuOpen,
            enter = fadeIn(spring(stiffness = Spring.StiffnessMedium)) +
                slideInVertically(initialOffsetY = { it / 3 }) +
                scaleIn(
                    initialScale = 0.85f,
                    transformOrigin = TransformOrigin(0.85f, 1f),
                    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
                ),
            exit = fadeOut(spring(stiffness = Spring.StiffnessMedium)) +
                slideOutVertically(targetOffsetY = { it / 4 }) +
                scaleOut(targetScale = 0.88f, transformOrigin = TransformOrigin(0.85f, 1f)),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 18.dp, bottom = 82.dp)
        ) {
            LiquidGlassSurface(
                palette = palette,
                transparencyPercent = transparencyPercent,
                shape = RoundedCornerShape(22.dp),
                elevation = 12.dp,
                modifier = Modifier
                    .width(168.dp)
                    .testTag("collapsed_nav_menu")
            ) {
                Column(
                    modifier = Modifier.padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AppTab.entries.forEach { tab ->
                        val selected = currentTab == tab
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) palette.activePillColor else Color.Transparent)
                                .clickable {
                                    onSelectTab(tab)
                                    navController.onSelectTabFromMenu()
                                }
                                .padding(horizontal = 12.dp)
                                .testTag("menu_nav_${tab.routeId}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val tabLabel = tab.localizedLabel(strings)
                            Icon(
                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = tabLabel,
                                tint = if (selected) palette.contentPrimary else palette.contentSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = tabLabel,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) palette.contentPrimary else palette.contentSecondary
                            )
                        }
                    }
                }
            }
        }

        // Collapsed bottom-right circular Liquid Glass button showing current tab icon
        AnimatedVisibility(
            visible = navController.isCollapsed,
            enter = fadeIn(spring(stiffness = Spring.StiffnessMedium)) +
                scaleIn(
                    initialScale = 0.7f,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
                ),
            exit = fadeOut(spring(stiffness = Spring.StiffnessMedium)) +
                scaleOut(targetScale = 0.7f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 18.dp, bottom = 16.dp)
        ) {
            LiquidGlassSurface(
                palette = palette,
                transparencyPercent = transparencyPercent,
                shape = CircleShape,
                elevation = 10.dp,
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .clickable { navController.onCollapsedButtonClick() }
                    .testTag("collapsed_nav_button")
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = currentTab.selectedIcon,
                        contentDescription = "${strings.collapsedNavDescPrefix}${currentTab.localizedLabel(strings)}",
                        tint = palette.contentPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}
