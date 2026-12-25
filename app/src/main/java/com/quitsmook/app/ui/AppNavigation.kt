package com.quitsmook.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.quitsmook.app.data.QuitRepository
import com.quitsmook.app.ui.screens.AchievementsScreen
import com.quitsmook.app.ui.screens.CravingHistoryScreen
import com.quitsmook.app.ui.screens.PlanScreen
import com.quitsmook.app.ui.screens.ReminderScreen
import com.quitsmook.app.ui.screens.SettingsScreen
import com.quitsmook.app.ui.theme.LocalQuitPalette
import com.quitsmook.app.ui.theme.QuitSmokeTheme
import com.quitsmook.app.ui.v3.ChangeV3Screen
import com.quitsmook.app.ui.v3.BackupV3Screen
import com.quitsmook.app.ui.v3.CravingStatsV3Screen
import com.quitsmook.app.ui.v3.CravingV3Screen
import com.quitsmook.app.ui.v3.DisplayV3Screen
import com.quitsmook.app.ui.v3.FootprintsV3Screen
import com.quitsmook.app.ui.v3.HealthMapV3Screen
import com.quitsmook.app.ui.v3.MeV3Screen
import com.quitsmook.app.ui.v3.TodayV3Screen
import com.quitsmook.app.ui.v3.V3OnboardingScreen
import com.quitsmook.app.ui.v3.WidgetGalleryV3Screen
import com.quitsmook.app.ui.v3.WishlistV3Screen
import com.quitsmook.app.widget.WidgetUpdater
import kotlinx.coroutines.delay

private data class TabDestination(val route: String, val label: String, val icon: ImageVector)

private val TABS = listOf(
    TabDestination("today", "今天", Icons.Rounded.Home),
    TabDestination("footprints", "足迹", Icons.Rounded.CalendarMonth),
    TabDestination("change", "改变", Icons.Rounded.Insights),
    TabDestination("me", "我的", Icons.Rounded.Person),
)
private val TAB_ROUTES = TABS.map { it.route }.toSet()
private val IMMERSIVE_ROUTES = setOf("craving", "display")

/** Widgets / old links may still send the 2.0 route names. */
fun normalizeQuitRoute(route: String): String = when (route) {
    "home" -> "today"
    "journal" -> "footprints"
    "growth" -> "change"
    "rescue" -> "craving"
    "craving/0" -> "craving"
    else -> route
}

@Composable
fun QuitSmokeRoot(vm: AppViewModel) {
    val themeMode = vm.snapshot.themeMode
    QuitSmokeTheme(themeMode = themeMode) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground,
        ) {
            LaunchedEffect(Unit) {
                while (true) {
                    delay(1000)
                    vm.tick()
                }
            }
            if (!vm.snapshot.ready) {
                V3OnboardingScreen(vm)
            } else {
                AppNavHost(vm)
            }
        }
    }
}

@Composable
private fun AppNavHost(vm: AppViewModel) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = normalizeQuitRoute(backStack?.destination?.route ?: "today")

    fun open(route: String) {
        val next = normalizeQuitRoute(route)
        if (next == currentRoute) return
        if (next in TAB_ROUTES) {
            navController.navigate(next) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        } else {
            navController.navigate(next) { launchSingleTop = true }
        }
    }

    LaunchedEffect(vm.pendingRoute) {
        val route = vm.pendingRoute
        if (route != null && vm.snapshot.ready) {
            open(route)
            vm.pendingRoute = null
        }
    }

    // On top-level tabs, system back returns to Today before leaving the app.
    BackHandler(enabled = currentRoute in TAB_ROUTES && currentRoute != "today") {
        open("today")
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 600.dp
        val showDock = currentRoute !in IMMERSIVE_ROUTES
        Box(
            modifier = Modifier.fillMaxSize().padding(
                start = if (wide && showDock) 88.dp else 0.dp,
                bottom = if (!wide && showDock) 88.dp else 0.dp,
            ),
        ) {
            NavHost(
                navController = navController,
                startDestination = "today",
                modifier = Modifier.fillMaxSize(),
                enterTransition = { fadeIn(tween(150)) + slideInHorizontally(tween(190)) { it / 14 } },
                exitTransition = { fadeOut(tween(100)) },
                popEnterTransition = { fadeIn(tween(150)) },
                popExitTransition = { fadeOut(tween(120)) + slideOutHorizontally(tween(170)) { it / 16 } },
            ) {
                composable("today") { TodayV3Screen(vm, ::open) }
                composable("footprints") {
                    FootprintsV3Screen(
                        vm = vm,
                        onOpenCraving = { navController.navigate("craving") { launchSingleTop = true } },
                        onOpenStats = { navController.navigate("stats") { launchSingleTop = true } },
                    )
                }
                composable("change") { ChangeV3Screen(vm, ::open) }
                composable("me") { MeV3Screen(vm, ::open) }
                composable("craving") {
                    CravingV3Screen(vm, onClose = { navController.popBackStack() })
                }
                composable("stats") { CravingStatsV3Screen(vm, onBack = { navController.popBackStack() }) }
                composable("health_map") { HealthMapV3Screen(vm, onBack = { navController.popBackStack() }) }
                composable("display") { DisplayV3Screen(vm, onBack = { navController.popBackStack() }) }
                composable("goals") { WishlistV3Screen(vm, onBack = { navController.popBackStack() }) }
                composable("widgets") { WidgetGalleryV3Screen(vm, onBack = { navController.popBackStack() }) }
                composable("plan") { PlanScreen(vm, onBack = { navController.popBackStack() }) }
                composable("reminder") { ReminderScreen(vm, onBack = { navController.popBackStack() }) }
                composable("backup") { BackupV3Screen(vm, onBack = { navController.popBackStack() }) }
                composable("settings") {
                    SettingsScreen(vm, onBack = { navController.popBackStack() }, onNavigate = ::open)
                }
                composable("craving_history") { CravingHistoryScreen(vm, onBack = { navController.popBackStack() }) }
                composable("achievements") { AchievementsScreen(vm, onBack = { navController.popBackStack() }) }
            }
        }
        if (showDock) {
            if (wide) {
                SideRail(
                    currentRoute = currentRoute,
                    onSelect = ::open,
                    onCraving = { navController.navigate("craving") { launchSingleTop = true } },
                    modifier = Modifier.align(Alignment.CenterStart).width(88.dp).fillMaxHeight(),
                )
            } else {
                BottomDock(
                    currentRoute = currentRoute,
                    onSelect = ::open,
                    onCraving = { navController.navigate("craving") { launchSingleTop = true } },
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(horizontal = 14.dp).padding(bottom = 7.dp),
                )
            }
        }
    }
}

@Composable
private fun BottomDock(currentRoute: String, onSelect: (String) -> Unit, onCraving: () -> Unit, modifier: Modifier = Modifier) {
    val palette = LocalQuitPalette.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, palette.outlineSoft.copy(alpha = 0.75f)),
        shadowElevation = 9.dp,
        tonalElevation = 0.dp,
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 5.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            TabItem(TABS[0], currentRoute, onSelect, Modifier.weight(1f))
            TabItem(TABS[1], currentRoute, onSelect, Modifier.weight(1f))
            // Global action is not a tab: it opens a full-screen local flow.
            Box(
                modifier = Modifier.weight(1.25f).height(56.dp).padding(horizontal = 3.dp).clip(RoundedCornerShape(22.dp)).background(palette.accent).clickable(role = Role.Button, onClick = onCraving),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.Waves, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Text("烟瘾来了", color = Color.White, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 12.sp), maxLines = 1)
                }
            }
            TabItem(TABS[2], currentRoute, onSelect, Modifier.weight(1f))
            TabItem(TABS[3], currentRoute, onSelect, Modifier.weight(1f))
        }
    }
}

@Composable
private fun TabItem(tab: TabDestination, currentRoute: String, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    val selected = currentRoute == tab.route
    val palette = LocalQuitPalette.current
    Column(
        modifier = modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(20.dp))
            .background(if (selected) palette.sage else Color.Transparent)
            .clickable(role = Role.Tab) { onSelect(tab.route) },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(tab.icon, contentDescription = null, tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(21.dp))
        Spacer(Modifier.height(1.dp))
        Text(tab.label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp), color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@Composable
private fun SideRail(currentRoute: String, onSelect: (String) -> Unit, onCraving: () -> Unit, modifier: Modifier = Modifier) {
    val palette = LocalQuitPalette.current
    Column(
        modifier = modifier.statusBarsPadding().navigationBarsPadding().background(MaterialTheme.colorScheme.surface).padding(horizontal = 9.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(shape = RoundedCornerShape(16.dp), color = palette.heroTop, contentColor = palette.heroText) {
            Text("清", modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
        }
        Spacer(Modifier.height(18.dp))
        TABS.forEach { tab ->
            val selected = currentRoute == tab.route
            Column(
                modifier = Modifier.fillMaxWidth().height(66.dp).clip(RoundedCornerShape(20.dp)).background(if (selected) palette.sage else Color.Transparent).clickable(role = Role.Tab) { onSelect(tab.route) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(tab.icon, null, tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
                Spacer(Modifier.height(2.dp))
                Text(tab.label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp), color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
            }
            Spacer(Modifier.height(4.dp))
        }
        Spacer(Modifier.weight(1f))
        Surface(
            modifier = Modifier.fillMaxWidth().height(74.dp).clip(RoundedCornerShape(24.dp)).clickable(role = Role.Button, onClick = onCraving),
            shape = RoundedCornerShape(24.dp),
            color = palette.accent,
            contentColor = Color.White,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Icon(Icons.Rounded.Waves, null, tint = Color.White, modifier = Modifier.size(22.dp))
                Spacer(Modifier.height(2.dp))
                Text("烟瘾来了", color = Color.White, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp), textAlign = TextAlign.Center, maxLines = 1)
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

/** Old Settings links may target routes from 2.0; keep them as an alias to the local gallery. */
@Composable
fun LegacyRouteAlias(route: String, onNavigate: (String) -> Unit) {
    LaunchedEffect(route) { onNavigate(normalizeQuitRoute(route)) }
}
