package ir.smsguard.app.navigation

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import ir.smsguard.core.localization.R
import ir.smsguard.features.about.AboutRoute
import ir.smsguard.features.blockedmessages.BlockedMessagesRoute
import ir.smsguard.features.dashboard.DashboardRoute
import ir.smsguard.features.detectionlab.DetectionLabRoute
import ir.smsguard.features.history.HISTORY_SENDER_ARG
import ir.smsguard.features.history.HistoryRoute
import ir.smsguard.features.messagedetails.DETAILS_ID_ARG
import ir.smsguard.features.messagedetails.MessageDetailsRoute
import ir.smsguard.features.onboarding.OnboardingRoute
import ir.smsguard.features.reports.ReportsRoute
import ir.smsguard.features.rules.RulesRoute
import ir.smsguard.features.senderlists.SenderListsRoute
import ir.smsguard.features.settings.SettingsRoute
import java.net.URLEncoder

object Routes {
    const val ONBOARDING = "onboarding"
    const val DASHBOARD = "dashboard"
    const val BLOCKED = "blocked"
    const val LAB = "lab"
    const val REPORTS = "reports"
    const val SETTINGS = "settings"
    const val HISTORY = "history?$HISTORY_SENDER_ARG={$HISTORY_SENDER_ARG}"
    const val DETAILS = "details/{$DETAILS_ID_ARG}"
    const val SENDERS = "senders"
    const val RULES = "rules"
    const val ABOUT = "about"

    fun history(sender: String? = null) = if (sender == null) "history" else "history?$HISTORY_SENDER_ARG=" + URLEncoder.encode(sender, "UTF-8")
    fun details(id: Long) = "details/$id"
}

private data class TopLevel(val route: String, val label: Int, val icon: ImageVector)

private val topLevel = listOf(
    TopLevel(Routes.DASHBOARD, R.string.nav_dashboard, Icons.Filled.Dashboard),
    TopLevel(Routes.BLOCKED, R.string.nav_blocked_short, Icons.Filled.Block),
    TopLevel(Routes.LAB, R.string.nav_lab, Icons.Filled.Science),
    TopLevel(Routes.REPORTS, R.string.nav_reports, Icons.Filled.Assessment),
    TopLevel(Routes.SETTINGS, R.string.nav_settings, Icons.Filled.Settings),
)

private fun titleFor(route: String?): Int = when (route) {
    Routes.DASHBOARD -> R.string.app_name
    Routes.BLOCKED -> R.string.nav_blocked
    Routes.LAB -> R.string.nav_lab_full
    Routes.REPORTS -> R.string.nav_reports
    Routes.SETTINGS -> R.string.nav_settings
    Routes.HISTORY -> R.string.nav_history
    Routes.DETAILS -> R.string.nav_details
    Routes.SENDERS -> R.string.nav_senders
    Routes.RULES -> R.string.nav_rules
    Routes.ABOUT -> R.string.nav_about
    else -> R.string.app_name
}

@Composable
fun SmsGuardApp(startWithOnboarding: Boolean, versionName: String) {
    val navController = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    val backStack by navController.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val isTopLevel = topLevel.any { it.route == route }
    val showChrome = route != Routes.ONBOARDING && route != null

    Scaffold(
        topBar = {
            if (showChrome) {
                TopAppBar(
                    title = { Text(stringResource(titleFor(route)), style = MaterialTheme.typography.titleLarge) },
                    navigationIcon = {
                        if (!isTopLevel) {
                            IconButton(onClick = { navController.navigateUp() }) {
                                // In RTL the "back" arrow points to the right.
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = stringResource(R.string.action_back))
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                )
            }
        },
        bottomBar = {
            if (showChrome && isTopLevel) {
                NavigationBar {
                    topLevel.forEach { item ->
                        val selected = backStack?.destination?.hierarchy?.any { it.route == item.route } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navController.navigateTopLevel(item.route) },
                            icon = { Icon(item.icon, contentDescription = null) },
                            label = { Text(stringResource(item.label), maxLines = 1, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("nav_${item.route}"),
                        )
                    }
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { padding ->
        AppNavHost(navController, startWithOnboarding, versionName, snackbar, padding)
    }
}

private fun NavHostController.navigateTopLevel(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

@Composable
private fun AppNavHost(
    navController: NavHostController,
    startWithOnboarding: Boolean,
    versionName: String,
    snackbar: SnackbarHostState,
    padding: PaddingValues,
) {
    val openDetails: (Long) -> Unit = { navController.navigate(Routes.details(it)) }
    NavHost(navController, startDestination = if (startWithOnboarding) Routes.ONBOARDING else Routes.DASHBOARD) {
        composable(Routes.ONBOARDING) {
            OnboardingRoute(onFinished = {
                navController.navigate(Routes.DASHBOARD) { popUpTo(Routes.ONBOARDING) { inclusive = true } }
            })
        }
        composable(Routes.DASHBOARD) {
            DashboardRoute(
                onOpenDetails = openDetails,
                onOpenHistory = { navController.navigate(Routes.history()) },
                onOpenSenders = { navController.navigate(Routes.SENDERS) },
                onOpenRules = { navController.navigate(Routes.RULES) },
                onOpenAbout = { navController.navigate(Routes.ABOUT) },
                contentPadding = padding,
            )
        }
        composable(Routes.BLOCKED) { BlockedMessagesRoute(openDetails, snackbar, padding) }
        composable(Routes.LAB) { DetectionLabRoute(padding) }
        composable(Routes.REPORTS) { ReportsRoute(snackbar, padding) }
        composable(Routes.SETTINGS) {
            SettingsRoute(
                onOpenRules = { navController.navigate(Routes.RULES) },
                onOpenSenders = { navController.navigate(Routes.SENDERS) },
                onOpenHistory = { navController.navigate(Routes.history()) },
                onOpenAbout = { navController.navigate(Routes.ABOUT) },
                snackbarHostState = snackbar,
                contentPadding = padding,
            )
        }
        composable(
            Routes.HISTORY,
            arguments = listOf(navArgument(HISTORY_SENDER_ARG) { type = NavType.StringType; nullable = true; defaultValue = null }),
        ) { HistoryRoute(openDetails, snackbar, padding) }
        composable(Routes.DETAILS, arguments = listOf(navArgument(DETAILS_ID_ARG) { type = NavType.LongType })) {
            MessageDetailsRoute(onDeleted = { navController.popBackStack() }, snackbarHostState = snackbar, contentPadding = padding)
        }
        composable(Routes.SENDERS) {
            SenderListsRoute(onOpenSenderHistory = { navController.navigate(Routes.history(it)) }, snackbarHostState = snackbar, contentPadding = padding)
        }
        composable(Routes.RULES) { RulesRoute(snackbar, padding) }
        composable(Routes.ABOUT) { AboutRoute(versionName, padding) }
    }
}
