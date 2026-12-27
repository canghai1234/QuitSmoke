package com.quitsmook.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import com.quitsmook.app.ui.coast.*
import androidx.compose.material.icons.rounded.MenuBook
import com.quitsmook.app.ui.v4.V4PlanScreen
import kotlinx.coroutines.delay

private data class TabDestination(val route: String, val label: String, val icon: ImageVector)

private val TABS = listOf(
    TabDestination("today", "今天", Icons.Rounded.Home),
    TabDestination("journey", "经历", Icons.Rounded.Insights),
    TabDestination("library", "陪伴", Icons.Rounded.MenuBook),
    TabDestination("me", "我的", Icons.Rounded.Person),
)
private val TAB_ROUTES = TABS.map { it.route }.toSet()

/** Keep existing widget and notification shortcuts working. */
fun normalizeQuitRoute(route: String): String = when (route) {
    "home", "edit_day" -> "today"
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
        if (next == currentRoute || next !in TAB_ROUTES && next !in setOf("craving","plan","badges","reactions","reminder","backup","footprints","stats","feelings","health_map","goals","widgets","display","change_legacy")) return
        if (next == "goals" && !vm.snapshot.estimatesEnabled) {
            navController.navigate("plan") {launchSingleTop=true}
            return
        }
        if (next in TAB_ROUTES) {
            // Only restore tab content, never a detail opened through a widget.
            while (navController.currentDestination?.route !in TAB_ROUTES &&
                navController.previousBackStackEntry != null) {
                if (!navController.popBackStack()) break
            }
            if (next == navController.currentDestination?.route) return
            navController.navigate(next) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = next != "today"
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
            if (route == "edit_day") vm.requestDayEditor = true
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
                bottom = if (!wide && showDock) 68.dp + navBar else 0.dp,
            ),
        ) {
            // On tablets/foldables keep a readable measure instead of letting
            // paragraphs run from edge to edge. Phone widths are unaffected.
            NavHost(
                navController = navController,
                startDestination = "today",
                modifier = Modifier.align(Alignment.TopCenter).fillMaxHeight().widthIn(max = 760.dp).fillMaxWidth(),
            ) {
                composable("today") { Today(vm, ::open) }
                composable("journey") { Journey(vm, ::open) }
                composable("me") { Me(vm, ::open) }
                composable("craving") { Calm(vm) { navController.popBackStack() } }
                composable("badges") { Badges(vm, {navController.popBackStack()}, ::open) }
                composable("library") { CompanionPage(vm, ::open) }
                composable("reactions") { CompanionPage(vm, ::open, 1) { navController.popBackStack() } }
                composable("plan") { V4PlanScreen(vm, onBack = { navController.popBackStack() }) }
                composable("reminder") { ReminderScreen(vm, onBack = { navController.popBackStack() }) }
                composable("backup") { BackupV3Screen(vm, onBack = { navController.popBackStack() }) }


                composable("footprints") {
                    FootprintsV3Screen(
                        vm = vm,
                        onBack = {navController.popBackStack()},
                        onOpenCraving = ::craving,
                        onOpenStats = { open("stats") },
                    )
                }
                composable("stats") { CravingStatsV3Screen(vm, onBack = { navController.popBackStack() }) }
                composable("feelings") { Health(vm, {navController.popBackStack()}, ::open, initialTab = 2) }
                composable("health_map") { Health(vm, {navController.popBackStack()}, ::open) }
                composable("goals") { WishlistV3Screen(vm, onBack = { navController.popBackStack() }) }
                composable("widgets") { Widgets(vm, back = { navController.popBackStack() }) }
                composable("display") { DisplayV3Screen(vm, onBack = { navController.popBackStack() }) }
                composable("change_legacy") { ChangeV3Screen(vm, ::open) }
            }
        }
        Feedback(vm, Modifier.align(Alignment.TopCenter).statusBarsPadding()
            .padding(top = if (currentRoute == "today") 0.dp else 52.dp),
            hideSaved = currentRoute == "craving")
        if (showDock) {
            if (wide) {
                CoastRail(currentRoute, ::open, ::craving, Modifier.align(Alignment.CenterStart).width(88.dp).fillMaxHeight())
            } else {
                CoastDock(
                    currentRoute = currentRoute,
                    onSelect = ::open,
                    modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding(),
                )
            }
        }
    }
}

@Composable
private fun CoastDock(currentRoute: String, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    Surface(modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface, shadowElevation = 4.dp) {
        Row(Modifier.fillMaxWidth().height(68.dp).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            TABS.forEach { TabItem(it, currentRoute, onSelect, Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun TabItem(tab: TabDestination, currentRoute: String, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    val selected = currentRoute == tab.route
    val palette = LocalQuitPalette.current
    Column(
        modifier = modifier.height(56.dp).clip(RoundedCornerShape(18.dp))

            .clickable(role = Role.Tab) { onSelect(tab.route) },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(tab.icon, contentDescription = null, tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(56.dp).height(32.dp).background(if(selected) palette.sage else Color.Transparent,RoundedCornerShape(22.dp)).padding(vertical=4.dp))
        Spacer(Modifier.height(1.dp))
        Text(tab.label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp), color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@Composable
private fun CoastRail(currentRoute: String, onSelect: (String) -> Unit, onCraving: () -> Unit, modifier: Modifier = Modifier) {
    val palette = LocalQuitPalette.current
    Column(
        modifier = modifier.statusBarsPadding().navigationBarsPadding().background(MaterialTheme.colorScheme.surface).verticalScroll(rememberScrollState()).padding(horizontal = 9.dp, vertical = 14.dp),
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
