package com.zhixing.app.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import com.zhixing.app.ui.growth.GrowthScreen
import com.zhixing.app.ui.home.HomeScreen
import com.zhixing.app.ui.monitor.MonitorScreen
import com.zhixing.app.ui.plan.PlanScreen
import com.zhixing.app.ui.privacy.PolicyDocumentScreen
import com.zhixing.app.ui.privacy.PolicyKind
import com.zhixing.app.ui.rhythm.RhythmScreen
import com.zhixing.app.ui.settings.SettingsScreen
import com.zhixing.app.ui.statistics.StatisticsScreen
import com.zhixing.app.ui.theme.ZXTheme

sealed class Screen(val route: String, val label: String) {
    data object Home : Screen("home", "首页")
    data object Plan : Screen("plan", "计划")
    data object Rhythm : Screen("rhythm", "作息")
    data object Statistics : Screen("statistics", "统计")
    data object Growth : Screen("growth", "成长")
    data object Monitor : Screen("monitor", "守护")
    data object Settings : Screen("settings", "设置")
}

private data class TabItem(val screen: Screen, val icon: ImageVector)

/** 底部 5 个主入口；「行为守护」和「设置」作为二级页面从首页进入，避免 7 个标签挤成一团。 */
private val tabs = listOf(
    TabItem(Screen.Home, Icons.Rounded.Home),
    TabItem(Screen.Plan, Icons.Rounded.CalendarMonth),
    TabItem(Screen.Rhythm, Icons.Rounded.Bedtime),
    TabItem(Screen.Statistics, Icons.Rounded.BarChart),
    TabItem(Screen.Growth, Icons.Rounded.EmojiEvents)
)

@Composable
fun ZhiXingNavHost(
    requestedTab: String? = null,
    onRequestedTabHandled: () -> Unit = {}
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val isTabRoute = tabs.any { it.screen.route == currentRoute }

    fun goTab(screen: Screen) {
        navController.navigate(screen.route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    // 外部入口（干预提醒「去学习」）请求跳到指定主标签页
    LaunchedEffect(requestedTab) {
        val route = requestedTab ?: return@LaunchedEffect
        tabs.firstOrNull { it.screen.route == route }?.let { goTab(it.screen) }
        onRequestedTabHandled()
    }

    fun goRoute(route: String) {
        val tab = tabs.firstOrNull { it.screen.route == route }
        if (tab != null) goTab(tab.screen) else navController.navigate(route)
    }

    Scaffold(
        containerColor = ZXTheme.colors.background,
        bottomBar = {
            if (isTabRoute) {
                CuteBottomBar(currentRoute = currentRoute) { screen -> goTab(screen) }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Screen.Home.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Screen.Home.route) { HomeScreen(onNavigate = { goRoute(it) }) }
            composable(Screen.Plan.route) { PlanScreen() }
            composable(Screen.Rhythm.route) { RhythmScreen() }
            composable(Screen.Statistics.route) { StatisticsScreen() }
            composable(Screen.Growth.route) { GrowthScreen() }
            composable(Screen.Monitor.route) { MonitorScreen(onBack = { navController.popBackStack() }) }
            composable(Screen.Settings.route) {
                SettingsScreen(
                    onBack = { navController.popBackStack() },
                    onOpenMonitor = { goRoute(Screen.Monitor.route) },
                    onOpenPrivacy = { navController.navigate("privacy") },
                    onOpenPermissions = { navController.navigate("permissions") }
                )
            }
            composable("privacy") {
                PolicyDocumentScreen(kind = PolicyKind.PRIVACY, onBack = { navController.popBackStack() })
            }
            composable("permissions") {
                PolicyDocumentScreen(kind = PolicyKind.PERMISSION, onBack = { navController.popBackStack() })
            }
        }
    }
}

@Composable
private fun CuteBottomBar(currentRoute: String?, onSelect: (Screen) -> Unit) {
    val colors = ZXTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = colors.surface,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        shadowElevation = 10.dp,
        tonalElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEach { tab ->
                val selected = tab.screen.route == currentRoute
                val tint by animateColorAsState(
                    if (selected) colors.primary else colors.textFaint,
                    label = "tabTint"
                )
                val pill by animateColorAsState(
                    if (selected) colors.primarySoft else Color.Transparent,
                    label = "tabPill"
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onSelect(tab.screen) }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(pill)
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            tab.icon,
                            contentDescription = tab.screen.label,
                            tint = tint,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        tab.screen.label,
                        fontSize = 11.sp,
                        color = tint,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }
    }
}
