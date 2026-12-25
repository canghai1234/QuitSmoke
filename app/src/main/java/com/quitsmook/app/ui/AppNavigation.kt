package com.quitsmook.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.quitsmook.app.ui.screens.ReminderScreen
import com.quitsmook.app.ui.theme.LocalQuitPalette
import com.quitsmook.app.ui.theme.QuitSmokeTheme
import com.quitsmook.app.ui.v3.BackupV3Screen
import com.quitsmook.app.ui.v3.ChangeV3Screen
import com.quitsmook.app.ui.v3.CravingStatsV3Screen
import com.quitsmook.app.ui.v3.DisplayV3Screen
import com.quitsmook.app.ui.v3.FootprintsV3Screen
import com.quitsmook.app.ui.v3.HealthMapV3Screen
import com.quitsmook.app.ui.v3.V3OnboardingScreen
import com.quitsmook.app.ui.v3.WidgetGalleryV3Screen
import com.quitsmook.app.ui.v3.WishlistV3Screen
import com.quitsmook.app.ui.v4.V4CravingScreen
import com.quitsmook.app.ui.v4.V4HomeScreen
import com.quitsmook.app.ui.v4.V4JourneyScreen
import com.quitsmook.app.ui.v4.V4MeScreen
import com.quitsmook.app.ui.v4.V4PlanScreen
import kotlinx.coroutines.delay

private data class TabDestination(val route: String, val label: String, val icon: ImageVector)

private val TABS = listOf(
    TabDestination("today", "今天", Icons.Rounded.Home),
    TabDestination("journey", "经历", Icons.Rounded.Insights),
    TabDestination("me", "我的", Icons.Rounded.Person),
)
private val TAB_ROUTES = TABS.map { it.route }.toSet()

/** Old widget/link route names keep working; grown-up tools live behind "More". */
fun normalizeQuitRoute(route: String): String = when (route) {
    "home" -> "today"
    "change", "growth" -> "journey"
    "rescue" -> "craving"
    "journal" -> "footprints"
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
    val showDock = currentRoute in TAB_ROUTES

    fun open(route: String) {
        val next = normalizeQuitRoute(route)
        if (next == currentRoute) return
        if (next in TAB_ROUTES) {
            navController.navigate(next) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        } else {
            navController.navigate(next) { launchSingleTop = true }
        }
    }
    fun craving() {
        navController.navigate("craving") { launchSingleTop = true }
    }

    LaunchedEffect(vm.pendingRoute) {
        val route = vm.pendingRoute
        if (route != null && vm.snapshot.ready) {
            open(route)
            vm.pendingRoute = null
        }
    }

    BackHandler(enabled = currentRoute in TAB_ROUTES && currentRoute != "today") {
        open("today")
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 600.dp
        val navBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        Box(
            modifier = Modifier.fillMaxSize().padding(
                start = if (wide && showDock) 88.dp else 0.dp,
                bottom = if (!wide && showDock) 98.dp + navBar else 0.dp,
            ),
        ) {
            // On tablets/foldables keep a readable measure instead of letting
            // paragraphs run from edge to edge. Phone widths are unaffected.
            NavHost(
                navController = navController,
                startDestination = "today",
                modifier = Modifier.align(Alignment.TopCenter).fillMaxHeight().widthIn(max = 760.dp).fillMaxWidth(),
            ) {
                composable("today") { V4HomeScreen(vm, ::open) }
                composable("journey") { V4JourneyScreen(vm, ::open) }
                composable("me") { V4MeScreen(vm, ::open) }
                composable("craving") { V4CravingScreen(vm, onClose = { navController.popBackStack() }) }
                composable("plan") { V4PlanScreen(vm, onBack = { navController.popBackStack() }) }
                composable("reminder") { ReminderScreen(vm, onBack = { navController.popBackStack() }) }
                composable("backup") { BackupV3Screen(vm, onBack = { navController.popBackStack() }) }

                // Optional deep tools, reachable from "More tools", not from the daily path.
                composable("footprints") {
                    FootprintsV3Screen(
                        vm = vm,
                        onOpenCraving = ::craving,
                        onOpenStats = { open("stats") },
                    )
                }
                composable("stats") { CravingStatsV3Screen(vm, onBack = { navController.popBackStack() }) }
                composable("health_map") { HealthMapV3Screen(vm, onBack = { navController.popBackStack() }) }
                composable("goals") { WishlistV3Screen(vm, onBack = { navController.popBackStack() }) }
                composable("widgets") { WidgetGalleryV3Screen(vm, onBack = { navController.popBackStack() }) }
                composable("display") { DisplayV3Screen(vm, onBack = { navController.popBackStack() }) }
                composable("change_legacy") { ChangeV3Screen(vm, ::open) }
            }
        }
        if (showDock) {
            if (wide) {
                V4SideRail(currentRoute, ::open, ::craving, Modifier.align(Alignment.CenterStart).width(88.dp).fillMaxHeight())
            } else {
                V4BottomDock(
                    currentRoute = currentRoute,
                    onSelect = ::open,
                    onCraving = ::craving,
                    modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding(),
                )
            }
        }
    }
}

@Composable
private fun V4BottomDock(currentRoute: String, onSelect: (String) -> Unit, onCraving: () -> Unit, modifier: Modifier = Modifier) {
    val palette = LocalQuitPalette.current
    Box(modifier.fillMaxWidth().padding(horizontal = 14.dp).padding(bottom = 8.dp)) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(top = 22.dp).height(66.dp),
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)),
            shadowElevation = 4.dp,
            tonalElevation = 0.dp,
        ) {
            Row(Modifier.fillMaxSize().padding(horizontal = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                TabItem(TABS[0], currentRoute, onSelect, Modifier.weight(1f))
                TabItem(TABS[1], currentRoute, onSelect, Modifier.weight(1f))
                // A real hole for the floating action, so no tab is covered.
                Spacer(Modifier.width(128.dp))
                TabItem(TABS[2], currentRoute, onSelect, Modifier.weight(2f))
            }
        }
        Surface(
            modifier = Modifier.align(Alignment.TopCenter).width(120.dp).height(52.dp).clip(RoundedCornerShape(26.dp))
                .clickable(role = Role.Button, onClick = onCraving),
            shape = RoundedCornerShape(26.dp),
            color = palette.accent,
            contentColor = Color.White,
            shadowElevation = 5.dp,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                Icon(Icons.Rounded.Waves, null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(5.dp))
                Text("烟瘾来了", color = Color.White, style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold))
            }
        }
    }
}

@Composable
private fun TabItem(tab: TabDestination, currentRoute: String, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    val selected = currentRoute == tab.route
    val palette = LocalQuitPalette.current
    Column(
        modifier = modifier.height(56.dp).clip(RoundedCornerShape(18.dp))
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
private fun V4SideRail(currentRoute: String, onSelect: (String) -> Unit, onCraving: () -> Unit, modifier: Modifier = Modifier) {
    val palette = LocalQuitPalette.current
    Column(
        modifier = modifier.statusBarsPadding().navigationBarsPadding().background(MaterialTheme.colorScheme.surface).padding(horizontal = 9.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(shape = RoundedCornerShape(16.dp), color = palette.heroTop, contentColor = palette.heroText) {
            Text("Q", modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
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
            modifier = Modifier.width(68.dp).height(74.dp).clip(RoundedCornerShape(24.dp)).clickable(role = Role.Button, onClick = onCraving),
            shape = RoundedCornerShape(24.dp),
            color = palette.accent,
            contentColor = Color.White,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Icon(Icons.Rounded.Waves, null, tint = Color.White, modifier = Modifier.size(22.dp))
                Spacer(Modifier.height(2.dp))
                Text("烟瘾来了", color = Color.White, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 10.sp), textAlign = TextAlign.Center, maxLines = 1)
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}
