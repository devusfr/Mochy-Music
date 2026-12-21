package com.mochyy.mochymusic.ui.component

import android.view.Surface
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.mochyy.mochymusic.LocalGlassState
import com.mochyy.mochymusic.LocalPlayerConnection
import com.mochyy.mochymusic.R
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.media3.common.Player
import com.mochyy.mochymusic.ui.screens.Screens
import com.mochyy.mochymusic.ui.theme.CircleShape
import com.mochyy.mochymusic.ui.utils.stableSystemBars

// where the mini player's pill sits across the screen, and whether the wide bar's one glass already lies under it
@Immutable
class MiniPillFrame(
    val start: Dp,
    val end: Dp,
    // the wide bar draws the glass, the outline and the shadow under the mini player and the tabs alike
    val merged: Boolean,
    // the wide mini player has room for a previous button beside play and next
    val withPrevious: Boolean,
    // how tall the pill is: the phone's 64dp, or the wide bar's, which shrinks on a short screen
    val height: Dp = NavBarHeight,
)

// the phone's mini player: the full width less 24dp each side, in its own glass
val PhoneMiniPill = MiniPillFrame(start = 24.dp, end = 24.dp, merged = false, withPrevious = false)

val LocalMiniPillFrame = staticCompositionLocalOf { PhoneMiniPill }

// each tab of the wide bar, as wide as the bar is tall, like the concept
private val WideTabWidth = 64.dp

// shuffle and repeat at the pill's right end, a little narrower than a tab so they read as the player's
private val WideExtraWidth = 46.dp
private const val WideExtraCount = 2

// the mini player's share of the wide bottom pill (roomier now that nav tabs live in the vertical side rail)
private val WideMiniWidth = 400.dp
private val WideMiniMinWidth = 260.dp

// vertical navigation rail pill dimensions
private val RailWidth = 56.dp
private val RailItemSize = 44.dp
private val RailEdgeGap = 12.dp
private val RailPaddingV = 6.dp
private val RailItemGap = 2.dp
private val RailContentGap = 10.dp

// the least room left beside the pill on either side
private val WideBarMargin = 24.dp

// the pill sits this far under the top of the bar's row, as on the phone, and the collapsed player lines up with it
val WideBarPillGap = 8.dp

// a screen shorter than this on its side gets a smaller bar, down to WideBarMinScale of it, so the pages keep their room
private val WideBarFullHeightFrom = 480.dp
private const val WideBarMinScale = 0.85f

// wide/landscape chrome: a vertical glass nav rail pill on the camera-free edge + a centered bottom mini-player pill with shuffle & repeat
@Immutable
class WideBar(
    val pillStart: Dp,
    val miniWidth: Dp,
    val tabsWidth: Dp,
    // shuffle and repeat after the mini player, there only while something plays
    val extrasWidth: Dp,
    val screenWidth: Dp,
    // where the pill centers when idle (kept for smooth transition compatibility)
    val tabsAloneStart: Dp,
    // the pill's height and its gap to the top of the row, both shrunk together on a short screen
    val height: Dp,
    val pillGap: Dp,
    // vertical side rail placement (automatically flips opposite the camera cutout)
    val railOnLeft: Boolean = true,
    val railWidth: Dp = RailWidth,
    val railEdgePadding: Dp = RailEdgeGap,
    val contentLeftPadding: Dp = 0.dp,
    val contentRightPadding: Dp = 0.dp,
) {
    // the whole row the bar takes along the bottom: the gap, the pill, and the same gap under it
    val rowHeight: Dp get() = height + pillGap * 2

    val tabsStart: Dp get() = pillStart + miniWidth
    val extrasStart: Dp get() = pillStart + miniWidth
    val pillWidth: Dp get() = miniWidth + extrasWidth

    val miniFrame = MiniPillFrame(
        start = pillStart.coerceAtLeast(0.dp),
        end = (screenWidth - pillStart - miniWidth).coerceAtLeast(0.dp),
        merged = true,
        withPrevious = true,
        height = height,
    )
}

// calculates the vertical side rail (opposite the camera cutout) and centered bottom mini-player pill
@Composable
fun rememberWideBar(screenWidth: Dp, screenHeight: Dp, tabCount: Int): WideBar {
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val view = LocalView.current
    val sides = WindowInsets.stableSystemBars.union(WindowInsets.displayCutout)
    val cutout = WindowInsets.displayCutout
    val safeStart = with(density) { sides.getLeft(density, direction).toDp() }
    val safeEnd = with(density) { sides.getRight(density, direction).toDp() }
    val cutoutLeft = with(density) { cutout.getLeft(density, direction).toDp() }
    val cutoutRight = with(density) { cutout.getRight(density, direction).toDp() }
    val rotation = view.display?.rotation ?: Surface.ROTATION_0
    return remember(screenWidth, screenHeight, tabCount, safeStart, safeEnd, cutoutLeft, cutoutRight, rotation) {
        val scale = (screenHeight / WideBarFullHeightFrom).coerceIn(WideBarMinScale, 1f)
        // put the vertical rail on the clean edge opposite the camera cutout; if symmetric or none, follow display rotation
        val railOnLeft = when {
            cutoutLeft > cutoutRight -> false
            cutoutRight > cutoutLeft -> true
            rotation == Surface.ROTATION_90 -> false
            else -> true
        }
        val railEdgePadding = (if (railOnLeft) safeStart else safeEnd) + RailEdgeGap
        val railSpace = railEdgePadding + RailWidth + RailContentGap
        val contentLeftPadding = if (railOnLeft) railSpace - safeStart else 0.dp
        val contentRightPadding = if (!railOnLeft) railSpace - safeEnd else 0.dp

        val availLeft = if (railOnLeft) railSpace else safeStart
        val availRight = if (!railOnLeft) railSpace else safeEnd
        val room = (screenWidth - availLeft - availRight).coerceAtLeast(0.dp)

        val extrasWidth = WideExtraWidth * scale * WideExtraCount + NavRowPadding
        val maxFitMini = (room - extrasWidth).coerceAtLeast(0.dp)
        val miniWidth = WideMiniWidth
            .coerceAtMost((room - WideBarMargin * 2 - extrasWidth).coerceAtLeast(0.dp))
            .coerceAtLeast(minOf(WideMiniMinWidth, maxFitMini))
        val pillStart = (availLeft + (room - miniWidth - extrasWidth) / 2).coerceAtLeast(0.dp)
        val tabsAloneStart = pillStart + miniWidth / 2
        WideBar(
            pillStart = pillStart,
            miniWidth = miniWidth,
            tabsWidth = 0.dp,
            extrasWidth = extrasWidth,
            screenWidth = screenWidth,
            tabsAloneStart = tabsAloneStart,
            height = NavBarHeight * scale,
            pillGap = WideBarPillGap * scale,
            railOnLeft = railOnLeft,
            railWidth = RailWidth,
            railEdgePadding = railEdgePadding,
            contentLeftPadding = contentLeftPadding.coerceAtLeast(0.dp),
            contentRightPadding = contentRightPadding.coerceAtLeast(0.dp),
        )
    }
}

// the wide bar's bottom pill of glass under the mini player and shuffle/repeat; hidden while nothing is playing
@Composable
fun WideBarBackground(
    bar: WideBar,
    withPlayer: () -> Float,
    pureBlack: Boolean,
    modifier: Modifier = Modifier,
    obscured: () -> Boolean = { false },
) {
    val glassState = LocalGlassState.current ?: remember { GlassState() }
    val accentWash = rememberChromeAccentWash()
    // a look's glass that draws its own edge leaves mochy's hairline and shadow out
    val moduleGlass = rememberChromeModuleGlass()
    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .offset { IntOffset(bar.pillStart.roundToPx(), bar.pillGap.roundToPx()) }
                .graphicsLayer { alpha = withPlayer().coerceIn(0f, 1f) }
                // the width is read while laying out, so animating in never recomposes the bar
                .layout { measurable, _ ->
                    val p = withPlayer().coerceIn(0f, 1f)
                    val width = (bar.pillWidth * p).roundToPx().coerceAtLeast(0)
                    val height = bar.height.roundToPx().coerceAtLeast(0)
                    val placeable = measurable.measure(Constraints.fixed(width, height))
                    layout(width, height) {
                        if (p > 0.01f) placeable.place(0, 0)
                    }
                }
                .then(if (moduleGlass?.shadow == false) Modifier else Modifier.dropShadow(NavBarShape, ChromeShadow))
                .clip(NavBarShape)
                .drawWithContent {
                    drawContent()
                    if (moduleGlass?.outline != false) drawChromeOutline(Offset.Zero, size, cornerRadius = size.height / 2f)
                },
        ) {
            FrostedChromeGlass(
                state = glassState,
                pureBlack = pureBlack,
                accentWash = accentWash,
                modifier = Modifier.fillMaxSize(),
                surface = ChromeSurface.WideBar,
                obscured = obscured,
            )
        }
    }
}

// vertical frosted-glass navigation rail pill floating on the camera-free edge in landscape / tablet mode
@Composable
fun WideNavRail(
    bar: WideBar,
    navigationItems: List<Screens>,
    selectedTabRoute: String,
    onItemClick: (Screens, Boolean) -> Unit,
    pureBlack: Boolean,
    modifier: Modifier = Modifier,
    pillModifier: Modifier = Modifier,
    onSearchDoubleTap: (() -> Unit)? = null,
    obscured: () -> Boolean = { false },
) {
    val glassState = LocalGlassState.current ?: remember { GlassState() }
    val accentWash = rememberChromeAccentWash()
    val moduleGlass = rememberChromeModuleGlass()
    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .align(if (bar.railOnLeft) Alignment.CenterStart else Alignment.CenterEnd)
                .padding(
                    start = if (bar.railOnLeft) bar.railEdgePadding else 0.dp,
                    end = if (!bar.railOnLeft) bar.railEdgePadding else 0.dp,
                )
                .width(bar.railWidth)
                .then(pillModifier)
                .then(if (moduleGlass?.shadow == false) Modifier else Modifier.dropShadow(NavBarShape, ChromeShadow))
                .clip(NavBarShape)
                .drawWithContent {
                    drawContent()
                    if (moduleGlass?.outline != false) drawChromeOutline(Offset.Zero, size, cornerRadius = size.width / 2f)
                },
        ) {
            FrostedChromeGlass(
                state = glassState,
                pureBlack = pureBlack,
                accentWash = accentWash,
                modifier = Modifier.matchParentSize(),
                surface = ChromeSurface.WideBar,
                obscured = obscured,
            )
            Column(
                modifier = Modifier.padding(vertical = RailPaddingV, horizontal = (bar.railWidth - RailItemSize) / 2),
                verticalArrangement = Arrangement.spacedBy(RailItemGap),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                navigationItems.forEach { screen ->
                    RailTab(
                        screen = screen,
                        isSelected = screen.route == selectedTabRoute,
                        onItemClick = onItemClick,
                        onDoubleTap = onSearchDoubleTap.takeIf { screen == Screens.Search },
                    )
                }
            }
        }
    }
}

@Composable
private fun RailTab(
    screen: Screens,
    isSelected: Boolean,
    onItemClick: (Screens, Boolean) -> Unit,
    onDoubleTap: (() -> Unit)?,
) {
    val viewConfiguration = LocalViewConfiguration.current
    val haptics = LocalMochyHaptics.current
    val interactionSource = remember { MutableInteractionSource() }
    val lastTap = remember { longArrayOf(0L) }
    val lit = animateFloatAsState(
        targetValue = if (isSelected) 1f else 0f,
        animationSpec = tween(200),
        label = "rail_tab_lit",
    )
    val unlitIcon = coil3.compose.rememberAsyncImagePainter(model = screen.iconIdInactive)
    val litIcon = coil3.compose.rememberAsyncImagePainter(model = screen.iconIdActive)
    val iconSize = if (screen == Screens.Home || screen == Screens.Search) 22.dp else 24.dp

    Box(
        modifier = Modifier
            .size(RailItemSize)
            .pressBounce(interactionSource, pressedScale = 0.85f)
            .clip(CircleShape)
            .background(ChromeHighlightColor.copy(alpha = ChromeHighlightColor.alpha * lit.value))
            .clickable(
                interactionSource = interactionSource,
                indication = RemoteFocus,
                onClick = {
                    tabTapped(lastTap, viewConfiguration.doubleTapTimeoutMillis, onDoubleTap, haptics) {
                        onItemClick(screen, isSelected)
                    }
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (screen == Screens.Library) {
            LibraryDownloadIcon { TabIcons(screen, unlitIcon, litIcon, iconSize) { lit.value } }
        } else {
            TabIcons(screen, unlitIcon, litIcon, iconSize) { lit.value }
        }
    }
}

// shuffle and repeat at the pill's right end; they fade in with the player
@Composable
fun WideBarExtras(
    bar: WideBar,
    withPlayer: () -> Float,
    // with the player away the toggles aren't there at all
    shown: Boolean,
    modifier: Modifier = Modifier,
    // applied only to the toggles' own row so it never intercepts touches meant for the mini player beside it
    rowModifier: Modifier = Modifier,
) {
    if (!shown) return
    val connection = LocalPlayerConnection.current ?: return
    // the two flows themselves, not the transport state, so a play or pause leaves the toggles alone
    val shuffle by connection.shuffleModeEnabled.collectAsState()
    val repeatMode by connection.repeatMode.collectAsState()
    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .offset { IntOffset(bar.extrasStart.roundToPx(), bar.pillGap.roundToPx()) }
                .width(bar.extrasWidth)
                .height(bar.height)
                .then(rowModifier)
                .padding(end = NavRowPadding)
                .graphicsLayer { alpha = ((withPlayer() - 0.4f) / 0.6f).coerceIn(0f, 1f) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WideBarToggle(
                icon = R.drawable.shuffle,
                on = shuffle,
                label = stringResource(R.string.shuffle),
                onClick = connection::toggleShuffle,
            )
            WideBarToggle(
                icon = if (repeatMode == Player.REPEAT_MODE_ONE) R.drawable.repeat_one else R.drawable.repeat,
                on = repeatMode != Player.REPEAT_MODE_OFF,
                label = stringResource(R.string.repeat),
                onClick = connection::toggleRepeat,
            )
        }
    }
}

// one of the pill's player toggles: bright with a dot under it while on, dim while off
@Composable
private fun RowScope.WideBarToggle(icon: Int, on: Boolean, label: String, onClick: () -> Unit) {
    val haptics = LocalMochyHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val lit by animateFloatAsState(if (on) 1f else 0f, tween(200), label = "wideBarToggle")
    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .pressBounce(interaction, pressedScale = 0.85f)
            .clickable(interactionSource = interaction, indication = RemoteFocus) {
                haptics.play(if (on) HapticCue.TOGGLE_OFF else HapticCue.TOGGLE_ON)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = label,
            tint = Color.White,
            modifier = Modifier
                .size(21.dp)
                .graphicsLayer { alpha = 0.5f + 0.5f * lit },
        )
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = 15.dp)
                .size(4.dp)
                .graphicsLayer {
                    alpha = lit
                    scaleX = lit
                    scaleY = lit
                }
                .background(Color.White, CircleShape),
        )
    }
}
