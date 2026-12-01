package com.ven.app.ui.components.layout

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.ven.app.ui.navigation.BottomNavTab
import com.ven.app.ui.theme.ThemeMode
import com.ven.app.ui.theme.VexTheme

@Composable
fun AppScaffold(
    currentTab: BottomNavTab,
    onTabSelected: (BottomNavTab) -> Unit,
    modifier: Modifier = Modifier,
    onTabReselected: ((BottomNavTab) -> Unit)? = null,
    topBar: @Composable () -> Unit = {},
    showBottomNav: Boolean = true,
    hideBarsOnScroll: Boolean = false,
    profilePainter: Painter? = null,
    profileInitials: String = "V",
    content: @Composable (PaddingValues) -> Unit,
) {
    val colors = VexTheme.colors
    var barsVisible by remember { mutableStateOf(true) }

    LaunchedEffect(currentTab, hideBarsOnScroll) {
        barsVisible = true
    }

    val nestedScrollConnection = remember(hideBarsOnScroll) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (hideBarsOnScroll && source == NestedScrollSource.UserInput) {
                    if (available.y < -14f && barsVisible) {
                        barsVisible = false
                    } else if (available.y > 10f && !barsVisible) {
                        barsVisible = true
                    }
                }
                return Offset.Zero
            }
        }
    }

    val showTopBar = !hideBarsOnScroll || barsVisible
    val showBottom = showBottomNav && (!hideBarsOnScroll || barsVisible)

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .then(if (hideBarsOnScroll) Modifier.nestedScroll(nestedScrollConnection) else Modifier),
        containerColor = colors.bg,
        topBar = {
            if (hideBarsOnScroll) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    // Selalu jaga latar belakang status bar agar jam & ikon sistem tidak tertabrak konten saat scroll
                    Spacer(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsTopHeight(WindowInsets.statusBars)
                            .background(colors.bg),
                    )
                    AnimatedVisibility(
                        visible = showTopBar,
                        enter = expandVertically(
                            expandFrom = Alignment.Top,
                            animationSpec = tween(220),
                        ) + fadeIn(animationSpec = tween(180)),
                        exit = shrinkVertically(
                            shrinkTowards = Alignment.Top,
                            animationSpec = tween(220),
                        ) + fadeOut(animationSpec = tween(150)),
                    ) {
                        topBar()
                    }
                }
            } else {
                topBar()
            }
        },
        bottomBar = {
            if (hideBarsOnScroll) {
                AnimatedVisibility(
                    visible = showBottom,
                    enter = slideInVertically(
                        initialOffsetY = { it },
                        animationSpec = tween(220),
                    ) + expandVertically(
                        expandFrom = Alignment.Bottom,
                        animationSpec = tween(220),
                    ) + fadeIn(animationSpec = tween(180)),
                    exit = slideOutVertically(
                        targetOffsetY = { it },
                        animationSpec = tween(220),
                    ) + shrinkVertically(
                        shrinkTowards = Alignment.Bottom,
                        animationSpec = tween(220),
                    ) + fadeOut(animationSpec = tween(150)),
                ) {
                    BottomNav(
                        selectedTab = currentTab,
                        onTabSelected = onTabSelected,
                        onTabReselected = onTabReselected,
                        profilePainter = profilePainter,
                        profileInitials = profileInitials,
                    )
                }
            } else if (showBottomNav) {
                BottomNav(
                    selectedTab = currentTab,
                    onTabSelected = onTabSelected,
                    onTabReselected = onTabReselected,
                    profilePainter = profilePainter,
                    profileInitials = profileInitials,
                )
            }
        },
    ) { innerPadding ->
        content(innerPadding)
    }
}

// ---------------------------------------------------------
// Previews untuk 2 Mode
// ---------------------------------------------------------

@Preview(name = "AppScaffold - Dark Mode", showBackground = true, backgroundColor = 0xFF1F1F1F)
@Composable
private fun AppScaffoldDarkPreview() {
    var selectedTab by remember { mutableStateOf(BottomNavTab.Home) }

    VexTheme(mode = ThemeMode.Dark) {
        AppScaffold(
            currentTab = selectedTab,
            onTabSelected = { selectedTab = it },
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Current Screen: ${stringResource(selectedTab.titleRes)}",
                    color = VexTheme.colors.text,
                )
            }
        }
    }
}

@Preview(name = "AppScaffold - Light Mode", showBackground = true, backgroundColor = 0xFFFFFFFF)
@Composable
private fun AppScaffoldLightPreview() {
    var selectedTab by remember { mutableStateOf(BottomNavTab.Home) }

    VexTheme(mode = ThemeMode.Light) {
        AppScaffold(
            currentTab = selectedTab,
            onTabSelected = { selectedTab = it },
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Current Screen: ${stringResource(selectedTab.titleRes)}",
                    color = VexTheme.colors.text,
                )
            }
        }
    }
}
