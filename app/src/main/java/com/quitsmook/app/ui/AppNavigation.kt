package com.quitsmook.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.SelfImprovement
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.quitsmook.app.data.BadgeStatus
import com.quitsmook.app.ui.components.BadgeMedallion
import com.quitsmook.app.ui.screens.AchievementsScreen
import com.quitsmook.app.ui.screens.BackupScreen
import com.quitsmook.app.ui.screens.CravingHistoryScreen
import com.quitsmook.app.ui.screens.GoalsScreen
import com.quitsmook.app.ui.screens.GrowthScreen
import com.quitsmook.app.ui.screens.HealthJournalScreen
import com.quitsmook.app.ui.screens.HealthScreen
import com.quitsmook.app.ui.screens.HomeScreen
import com.quitsmook.app.ui.screens.InsightsScreen
import com.quitsmook.app.ui.screens.JournalScreen
import com.quitsmook.app.ui.screens.OnboardingScreen
import com.quitsmook.app.ui.screens.PlanScreen
import com.quitsmook.app.ui.screens.ReminderScreen
import com.quitsmook.app.ui.screens.ReportScreen
import com.quitsmook.app.ui.screens.RescueScreen
import com.quitsmook.app.ui.screens.SettingsScreen
import com.quitsmook.app.ui.screens.WidgetsScreen
import com.quitsmook.app.ui.theme.LocalQuitPalette
import com.quitsmook.app.ui.theme.QuitSmokeTheme
import kotlinx.coroutines.delay

private data class TabDestination(val route: String, val label: String, val icon: ImageVector)

private val TABS = listOf(
    TabDestination("home", "今日", Icons.Rounded.Home),
    TabDestination("rescue", "应对", Icons.Rounded.SelfImprovement),
    TabDestination("journal", "足迹", Icons.Rounded.CalendarMonth),
    TabDestination("growth", "成长", Icons.Rounded.Insights),
)
private val TAB_ROUTES = TABS.map { it.route }.toSet()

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
                OnboardingScreen(vm)
            } else {
                Box(Modifier.fillMaxSize()) {
                    AppNavHost(vm)
                    BadgeToastHost(vm, Modifier.align(Alignment.TopCenter))
                }
            }
        }
    }
}

@Composable
private fun AppNavHost(vm: AppViewModel) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: "home"

    fun open(route: String) {
        if (route == currentRoute) return
        if (route in TAB_ROUTES) {
            if (route == "home") {
                // popBackStack("home") works from both a detail page and another tab,
                // while the standard save/restore pattern below can no-op for the
                // graph's start destination when the stack has already been popped.
                if (!navController.popBackStack("home", inclusive = false)) {
                    navController.navigate("home") {
                        popUpTo(0) { inclusive = true }
                        launchSingleTop = true
                    }
                }
                return
            }
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        } else {
            navController.navigate(route) { launchSingleTop = true }
        }
    }

    LaunchedEffect(vm.pendingRoute) {
        val route = vm.pendingRoute
        if (route != null && vm.snapshot.ready) {
            open(route)
            vm.pendingRoute = null
        }
    }

    Box(Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = "home",
            modifier = Modifier.fillMaxSize(),
            enterTransition = { fadeIn(tween(190)) + slideInHorizontally(tween(240)) { it / 10 } },
            exitTransition = { fadeOut(tween(120)) },
            popEnterTransition = { fadeIn(tween(190)) },
            popExitTransition = { fadeOut(tween(150)) + slideOutHorizontally(tween(220)) { it / 12 } },
        ) {
            composable("home") { HomeScreen(vm, ::open) }
            composable("rescue") { RescueScreen(vm, ::open) }
            composable("journal") { JournalScreen(vm) }
            composable("growth") { GrowthScreen(vm, ::open) }
            composable("insights") {
                InsightsScreen(
                    vm = vm,
                    onBack = { navController.popBackStack() },
                    onOpenReports = { navController.navigate("reports") },
                )
            }
            composable("reports") { ReportScreen(vm, onBack = { navController.popBackStack() }) }
            composable("goals") { GoalsScreen(vm, onBack = { navController.popBackStack() }) }
            composable("health") {
                HealthScreen(
                    vm = vm,
                    onBack = { navController.popBackStack() },
                    onOpenHealthJournal = { navController.navigate("health_journal") },
                    onOpenAchievements = { navController.navigate("achievements") },
                )
            }
            composable("health_journal") { HealthJournalScreen(vm, onBack = { navController.popBackStack() }) }
            composable("achievements") { AchievementsScreen(vm, onBack = { navController.popBackStack() }) }
            composable("craving_history") { CravingHistoryScreen(vm, onBack = { navController.popBackStack() }) }
            composable("settings") {
                SettingsScreen(vm, onBack = { navController.popBackStack() }, onNavigate = ::open)
            }
            composable("plan") { PlanScreen(vm, onBack = { navController.popBackStack() }) }
            composable("reminder") { ReminderScreen(vm, onBack = { navController.popBackStack() }) }
            composable("backup") { BackupScreen(vm, onBack = { navController.popBackStack() }) }
            composable("widgets") { WidgetsScreen(vm, onBack = { navController.popBackStack() }) }
        }

        AnimatedVisibility(
            visible = currentRoute in TAB_ROUTES,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(tween(220)) { it / 2 } + fadeIn(tween(200)),
            exit = slideOutVertically(tween(170)) { it / 2 } + fadeOut(tween(130)),
        ) {
            QuitBottomBar(
                currentRoute = currentRoute,
                onSelect = ::open,
                modifier = Modifier.navigationBarsPadding().padding(horizontal = 18.dp).padding(bottom = 9.dp, top = 5.dp),
            )
        }
    }
}

@Composable
private fun QuitBottomBar(
    currentRoute: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalQuitPalette.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(30.dp),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, palette.outlineSoft.copy(alpha = 0.75f)),
        shadowElevation = 10.dp,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(7.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            TABS.forEach { tab ->
                val selected = currentRoute == tab.route
                val bg by androidx.compose.animation.animateColorAsState(
                    if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                    label = "bottomBarItem",
                )
                val fg by androidx.compose.animation.animateColorAsState(
                    if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    label = "bottomBarForeground",
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(23.dp))
                        .background(bg)
                        .clickable(role = Role.Tab) { onSelect(tab.route) }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(tab.icon, contentDescription = null, tint = fg, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.size(3.dp))
                    Text(
                        tab.label,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = fg,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun BadgeToastHost(vm: AppViewModel, modifier: Modifier = Modifier) {
    val palette = LocalQuitPalette.current
    val badge: BadgeStatus? = vm.badgeToast
    LaunchedEffect(badge?.def?.id) {
        if (badge != null) {
            delay(5000)
            if (vm.badgeToast?.def?.id == badge.def.id) vm.dismissBadgeToast()
        }
    }
    AnimatedVisibility(
        visible = badge != null,
        modifier = modifier.statusBarsPadding().padding(horizontal = 18.dp, vertical = 8.dp),
        enter = slideInVertically(tween(280)) { -it } + fadeIn(tween(220)),
        exit = slideOutVertically(tween(200)) { -it } + fadeOut(tween(160)),
    ) {
        if (badge != null) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(1.dp, palette.gold.copy(alpha = 0.4f)),
                shadowElevation = 8.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BadgeMedallion(badge.def.category, true, size = 46.dp)
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "点亮了一枚新徽章",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.gold,
                            letterSpacing = 0.6.sp,
                        )
                        Spacer(Modifier.size(2.dp))
                        Text(badge.def.title, style = MaterialTheme.typography.titleMedium)
                        Text(badge.def.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "关闭徽章提示",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { vm.dismissBadgeToast() }
                            .padding(4.dp),
                    )
                }
            }
        }
    }
}
