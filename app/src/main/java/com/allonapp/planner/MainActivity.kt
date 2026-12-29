package com.allonapp.planner

import androidx.compose.foundation.layout.fillMaxSize

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Menu
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll

import androidx.compose.runtime.setValue

import androidx.compose.runtime.remember

import androidx.compose.runtime.mutableStateOf

import androidx.compose.ui.semantics.contentDescription

import androidx.compose.ui.semantics.semantics

import androidx.compose.ui.semantics.clearAndSetSemantics

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var exactAlarmStepStarted = false
    private var askedBatteryThisSession = false
    private var askedFullScreenThisSession = false

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            // Result ignored either way - move on to the next permission in the chain.
            requestExactAlarmIfNeeded()
        }

    override fun onStop() {
        super.onStop()
        TodayWidget.refresh(this)
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        QuickAddRequest.fromIntent(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        QuickAddRequest.fromIntent(intent)
        L.init(this)
        if (Consent.accepted(this)) Ads.init(this)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            requestExactAlarmIfNeeded()
        }

        setContent {
            val themeVm: ThemeViewModel = viewModel()
            val mode by themeVm.mode.collectAsState()
            AutopilotTheme(mode = mode) {
                LockGate {
                ConsentGate {
                AutopilotApp(mode = mode, onToggleTheme = {
                    val next = when (mode) {
                        ThemeMode.SYSTEM -> ThemeMode.LIGHT
                        ThemeMode.LIGHT -> ThemeMode.DARK
                        ThemeMode.DARK -> ThemeMode.SYSTEM
                    }
                    themeVm.setMode(next)
                })
                }
                }
            }
        }
    }

    /** Step 2 of the chain: exact alarms have no simple yes/no dialog - Android
     * requires sending the user to a system settings screen with a toggle.
     * Only triggered if it isn't already granted. */
    private fun requestExactAlarmIfNeeded() {
        exactAlarmStepStarted = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val am = getSystemService(ALARM_SERVICE) as AlarmManager
            if (!am.canScheduleExactAlarms()) {
                startActivity(
                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                        .setData(Uri.parse("package:$packageName"))
                )
                return // step 3 runs in onResume, once the user returns from this screen
            }
        }
        requestBatteryOptimizationIfNeeded()
    }

    /** Step 3: this one IS a simple system Allow/Deny dialog (no settings page
     * needed), shown only if the app isn't already exempt. Core to the app's
     * reverse-alarm/reminder function, which is why Android allows asking. */
    private fun requestBatteryOptimizationIfNeeded() {
        if (askedBatteryThisSession) return
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        if (!pm.isIgnoringBatteryOptimizations(packageName)) {
            askedBatteryThisSession = true
            startActivity(
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            )
            return
        }
        requestFullScreenIntentIfNeeded()
    }

    /** Step 4, Android 14+ only: a separate settings-page permission (not a
     * simple dialog) specifically for showing full-screen UI like an alarm
     * ringing screen over the lock screen. Without this, the alarm's
     * notification posts normally but the ringing screen itself may never
     * show while the phone is locked - this is very likely why the alarm
     * "doesn't pop up" on a locked Android 14+ phone even though everything
     * else about it is scheduled and firing correctly. */
    private fun requestFullScreenIntentIfNeeded() {
        if (askedFullScreenThisSession) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val nm = getSystemService(NotificationManager::class.java)
            if (nm != null && !nm.canUseFullScreenIntent()) {
                askedFullScreenThisSession = true
                startActivity(
                    Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT)
                        .setData(Uri.parse("package:$packageName"))
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Opening the app while an alarm rings brings back the dismiss screen.
        AlarmService.ringing?.let { startActivity(Intent(it).setClass(this, AlarmRingActivity::class.java)) }
        // onResume also fires once right after onCreate, possibly before the
        // notification permission dialog has been answered - only continue the
        // chain here if the exact-alarm step has actually run at least once,
        // meaning this onResume is from returning off that settings screen.
        if (exactAlarmStepStarted) {
            requestBatteryOptimizationIfNeeded()
            requestFullScreenIntentIfNeeded()
        }
    }
}

private data class Tab(val route: String, val label: String, val emoji: String)

private val tabs = listOf(
    Tab("today", "Today", "\uD83C\uDFE0"),
    Tab("todo", "Todo", "\u2705"),
    Tab("habits", "Habits", "\u2764"),
    Tab("workout", "Workout", "\uD83C\uDFCB"),
    Tab("stats", "Progress", "\uD83D\uDCC8"),
    Tab("review", "Weekly review", "\uD83D\uDCCB"),
    Tab("reliability", "Reliability check", "\uD83D\uDEE1"),
    Tab("library", "Exercise library", "\uD83D\uDCDA"),
    Tab("jarvis", "Saathi", "\uD83E\uDD16"),
    Tab("focus", "Focus timer", "\u23F1"),
    Tab("exams", "Exams", "\uD83D\uDCDD"),
    Tab("rewards", "Rewards", "\uD83C\uDFC6"),
    Tab("cards", "Flashcards", "\uD83C\uDCCF"),
    Tab("timetable", "Timetable", "\uD83D\uDDD3"),
    Tab("sleep", "Sleep", "\uD83D\uDE34"),
    Tab("calendar", "Calendar", "\uD83D\uDCC5"),
    Tab("dayplan", "Plan my day", "\uD83D\uDDD3"),
    Tab("voice", "Voice", "\uD83C\uDFA4"),
    Tab("facts", "Fact Checker", "\uD83D\uDCDA"),
    Tab("alarm", "Alarm", "\u23F0"),
    Tab("settings", "Settings", "\u2699")
)

private val drawerGroups = listOf(
    "Daily" to listOf("today", "dayplan", "todo", "habits", "workout", "calendar"),
    "Study" to listOf("exams", "cards", "timetable", "focus", "sleep"),
    "Insights" to listOf("stats", "review", "jarvis", "rewards"),
    "Tools" to listOf("voice", "facts", "alarm", "library", "reliability", "settings")
)

@Composable
fun AutopilotApp(mode: ThemeMode, onToggleTheme: () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        AutopilotAppContent(mode, onToggleTheme)
        LevelUpHost()
        TutorialHost()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutopilotAppContent(mode: ThemeMode, onToggleTheme: () -> Unit) {
    val nav = rememberNavController()
    val activity = androidx.compose.ui.platform.LocalContext.current as? android.app.Activity
    androidx.compose.runtime.LaunchedEffect(Unit) {
        activity?.intent?.getStringExtra("route")?.let { r ->
            activity.intent.removeExtra("route")
            if (r in setOf("today", "todo", "habits", "workout", "voice", "session", "stats", "alarm", "jarvis", "focus", "exams", "rewards", "cards", "timetable", "sleep", "calendar")) {
                nav.navigate(r) { launchSingleTop = true }
            }
        }
    }
    val backStack by nav.currentBackStackEntryAsState()
    val current = backStack?.destination?.route
    val currentTab = tabs.find { it.route == current }

    val wide = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 600
    val railRoutes = setOf("today", "todo", "habits", "workout", "voice")
    val goTo: (String) -> Unit = { route ->
        nav.navigate(route) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    val navRequest by NavRequest.flow.collectAsState()
    androidx.compose.runtime.LaunchedEffect(navRequest) {
        navRequest?.let { goTo(it); NavRequest.flow.value = null }
    }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
              Column(Modifier.verticalScroll(rememberScrollState())) {
                Column(Modifier.padding(16.dp)) {
                    LogoHeader(mode = mode, modifier = Modifier.fillMaxWidth())
                }
                Spacer(Modifier.height(8.dp))
                drawerGroups.forEach { (groupTitle, routes) ->
                  Text(
                    L.t(groupTitle),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 28.dp, top = 12.dp, bottom = 4.dp)
                  )
                  routes.mapNotNull { r -> tabs.find { it.route == r } }.forEach { tab ->
                    NavigationDrawerItem(
                        label = { Text(L.t(tab.label)) },
                        selected = current == tab.route,
                        onClick = {
                            scope.launch { drawerState.close() }
                            nav.navigate(tab.route) {
                                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                    )
                  }
                }
                Spacer(Modifier.height(16.dp))
              }
            }
        }
    ) {
        var showQuickAdd by remember { mutableStateOf(false) }
        var quickAddTab by remember { mutableStateOf(0) }
        val qaTick by QuickAddRequest.flow.collectAsState()
        androidx.compose.runtime.LaunchedEffect(qaTick) { if (qaTick > 0) { quickAddTab = QuickAddRequest.tab.value; showQuickAdd = true } }
        if (showQuickAdd) QuickAddDialog(startTab = quickAddTab) { showQuickAdd = false }
        Scaffold(
            containerColor = androidx.compose.ui.graphics.Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            floatingActionButton = {
                if (current in setOf("today", "todo", "habits", "workout")) {
                    androidx.compose.material3.FloatingActionButton(
                        onClick = { quickAddTab = if (current == "workout") 4 else 0; showQuickAdd = true },
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
                        modifier = Modifier.semantics { contentDescription = "Quick add" }
                    ) { androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Default.Add, contentDescription = null) }
                }
            },
            topBar = {
                CenterAlignedTopAppBar(
                    title = { Text(L.t(currentTab?.label ?: when (current) { "plan" -> "My plan"; "session" -> "Workout session"; else -> "All on App" })) },
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Default.Menu, contentDescription = "Menu")
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = onToggleTheme,
                            modifier = Modifier.semantics {
                                contentDescription = "Change theme. Now: " + when (mode) {
                                    ThemeMode.SYSTEM -> "follow system"
                                    ThemeMode.LIGHT -> "light"
                                    ThemeMode.DARK -> "dark"
                                }
                            }
                        ) {
                            Text(
                                when (mode) {
                                    ThemeMode.SYSTEM -> "\u2699"
                                    ThemeMode.LIGHT -> "\u2600"
                                    ThemeMode.DARK -> "\u263D"
                                }
                            )
                        }
                        Image(
                            painter = painterResource(R.drawable.ic_launcher_foreground),
                            contentDescription = "All on App",
                            modifier = Modifier.size(34.dp).padding(end = 8.dp)
                        )
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = androidx.compose.ui.graphics.Color.Transparent, scrolledContainerColor = androidx.compose.ui.graphics.Color.Transparent)
                )
            },
            bottomBar = {
                if (!wide && current != "plan" && current != "session" && current != "jarvis") {
                    Column {
                        QuoteBanner()
                        NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceVariant, tonalElevation = 0.dp) {
                            tabs.filter { it.route in setOf("today", "todo", "habits", "workout", "voice") }.forEach { tab ->
                                NavigationBarItem(
                                    selected = current == tab.route,
                                    onClick = {
                                        nav.navigate(tab.route) {
                                            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = { androidx.compose.material3.Icon(AppIcons.forRoute(tab.route), contentDescription = null) },
                                    label = { Text(L.t(tab.label), fontSize = 11.sp, maxLines = 1) }
                                )
                            }
                        }
                    }
                }
            }
        ) { padding ->
            androidx.compose.foundation.layout.Row(Modifier.fillMaxSize().padding(padding)) {
            if (wide && current != "plan" && current != "session" && current != "jarvis") {
                androidx.compose.material3.NavigationRail(containerColor = androidx.compose.ui.graphics.Color.Transparent) {
                    Spacer(Modifier.weight(1f))
                    tabs.filter { it.route in railRoutes }.forEach { tab ->
                        androidx.compose.material3.NavigationRailItem(
                            selected = current == tab.route,
                            onClick = { goTo(tab.route) },
                            icon = { androidx.compose.material3.Icon(AppIcons.forRoute(tab.route), contentDescription = null) },
                            label = { Text(L.t(tab.label), fontSize = 11.sp, maxLines = 1) }
                        )
                    }
                    Spacer(Modifier.weight(1f))
                }
            }
            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = androidx.compose.ui.Alignment.TopCenter) {
            Box(Modifier.widthIn(max = 720.dp).fillMaxSize().imePadding()) {
            NavHost(
                navController = nav,
                startDestination = "today",
                enterTransition = { androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(220)) + androidx.compose.animation.slideInVertically(androidx.compose.animation.core.tween(220)) { it / 24 } },
                exitTransition = { androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(120)) },
                popEnterTransition = { androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(220)) },
                popExitTransition = { androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(120)) },
                modifier = Modifier
            ) {
                composable("today") { TodayScreen(onNavigate = { r -> nav.navigate(r) { launchSingleTop = true } }) }
                composable("todo") { TodoScreen(mode = mode) }
                composable("habits") { HabitScreen() }
                composable("workout") { WorkoutScreen(onOpenPlan = { nav.navigate("plan") }, onStartSession = { nav.navigate("session") }, onOpenLibrary = { nav.navigate("library") }) }
                composable("session") { SessionScreen(onExit = { nav.popBackStack() }) }
                composable("plan") { PlanSetupScreen(onFinished = { nav.navigate("workout") { popUpTo("workout") { inclusive = true }; launchSingleTop = true } }) }
                composable("stats") { StatsScreen() }
                composable("review") { WeeklyReviewScreen() }
                composable("jarvis") { JarvisScreen(onNavigate = { r -> nav.navigate(r) { launchSingleTop = true } }) }
                composable("library") { LibraryScreen(onDone = { nav.popBackStack() }, onStartRoutine = { nav.navigate("session") }) }
                composable("reliability") { ReliabilityScreen() }
                composable("voice") { VoiceScreen(nav = nav) }
                composable("facts") { FactCheckerScreen() }
                composable("alarm") { AlarmScreen() }
                composable("settings") { SettingsScreen(onOpenAbout = { nav.navigate("about") }, onOpenPlan = { nav.navigate("plan") }) }
                composable("about") { AboutScreen() }
                composable("focus") { FocusScreen() }
                composable("exams") { ExamsScreen() }
                composable("rewards") { RewardsScreen() }
                composable("cards") { FlashcardsScreen() }
                composable("timetable") { TimetableScreen() }
                composable("sleep") { SleepScreen() }
                composable("calendar") { CalendarScreen() }
                composable("dayplan") { DayPlanScreen() }
            }
            ConfettiOverlay()
            }
            }
            }
        }
    }
}
