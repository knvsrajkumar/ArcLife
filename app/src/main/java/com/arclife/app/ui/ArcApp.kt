package com.arclife.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.arclife.app.data.prefs.AppSettings
import com.arclife.app.ui.appearance.BrandingScreen
import com.arclife.app.ui.appearance.TextStyleScreen
import com.arclife.app.ui.appearance.ThemeStudioScreen
import com.arclife.app.ui.settings.AboutScreen
import com.arclife.app.ui.analytics.AnalyticsScreen
import com.arclife.app.ui.assistant.AiSettingsScreen
import com.arclife.app.ui.assistant.AssistantNav
import com.arclife.app.ui.assistant.AssistantScreen
import com.arclife.app.ui.backup.BackupScreen
import com.arclife.app.ui.body.BodyScreen
import com.arclife.app.ui.diet.DietScreen
import com.arclife.app.ui.home.HomeActions
import com.arclife.app.ui.home.HomeScreen
import com.arclife.app.ui.planner.CalendarScreen
import com.arclife.app.ui.planner.ChecklistScreen
import com.arclife.app.ui.planner.RemindersScreen
import com.arclife.app.ui.planner.TimetableScreen
import com.arclife.app.ui.profile.ProfileScreen
import com.arclife.app.ui.profile.SetupScreen
import com.arclife.app.ui.security.LockScreen
import com.arclife.app.ui.security.LockState
import com.arclife.app.ui.security.LockViewModel
import com.arclife.app.ui.security.SecurityScreen
import com.arclife.app.ui.settings.SettingsActions
import com.arclife.app.ui.settings.SettingsScreen
import com.arclife.app.ui.sleep.SleepScreen
import com.arclife.app.ui.theme.ArcTheme
import com.arclife.app.ui.theme.Arc
import com.arclife.app.ui.design.ArcBackdrop
import com.arclife.app.ui.design.LocalThemeImages
import com.arclife.app.ui.design.rememberThemeImages
import com.arclife.app.ui.design.ArcSplash
import com.arclife.app.ui.design.LocalBottomBarSpace
import com.arclife.app.ui.design.NavItem
import com.arclife.app.ui.design.PillNavBar
import com.arclife.app.ui.design.PillNavHeight
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import com.arclife.app.ui.design.ArcIcons
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.currentBackStackEntryAsState
import com.arclife.app.ui.design.LocalBrandLogo
import com.arclife.app.ui.design.LocalBranding
import com.arclife.app.data.prefs.Appearance
import androidx.compose.foundation.background
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.arclife.app.ui.update.UpdateDialog
import com.arclife.app.ui.water.WaterScreen
import com.arclife.app.ui.women.CycleScreen
import com.arclife.app.ui.workout.WorkoutScreen

object Routes {
    const val SETUP = "setup"
    const val HOME = "home"
    const val EDIT_PROFILE = "edit_profile"
    const val BODY = "body"
    const val DIET = "diet"
    const val WORKOUTS = "workouts"
    const val WATER = "water"
    const val SLEEP = "sleep"
    const val TIMETABLE = "timetable"
    const val CALENDAR = "calendar"
    const val REMINDERS = "reminders"
    const val CHECKLISTS = "checklists"
    const val ANALYTICS = "analytics"
    const val SETTINGS = "settings"
    const val CYCLE = "cycle"
    const val ASSISTANT = "assistant"
    const val COACH = "coach"
    const val COACH_OPTIONS = "coach_options"
    const val CHAT = "chat/{cat}"
    fun chat(cat: String) = "chat/$cat"
    const val BACKUP = "backup"
    const val SECURITY = "security"
    const val THEME_STUDIO = "theme_studio"
    const val TEXT_STYLE = "text_style"
    const val BRANDING = "branding"
    const val ABOUT = "about"
    const val AI_SETTINGS = "ai_settings"
    const val SOUNDS = "sounds"
    const val PREMIUM = "premium"
}

@Composable
fun ArcApp(mainVm: MainViewModel, lockVm: LockViewModel) {
    val settings by mainVm.settings.collectAsStateWithLifecycle()
    val appearance by mainVm.appearance.collectAsStateWithLifecycle()
    val logo by mainVm.logo.collectAsStateWithLifecycle()
    val lock by lockVm.state.collectAsStateWithLifecycle()
    val look = appearance ?: Appearance()
    ArcTheme(look, settings ?: AppSettings()) {
        val themeImages = rememberThemeImages(look.theme)
        CompositionLocalProvider(LocalBranding provides look.branding, LocalBrandLogo provides logo, LocalThemeImages provides themeImages) {
            ArcRoot(mainVm, lockVm, lock, appearanceLoaded = appearance != null)
        }
    }
}

@Composable
private fun ArcRoot(mainVm: MainViewModel, lockVm: LockViewModel, lock: LockState, appearanceLoaded: Boolean) {
    // The splash plays once per launch (not on rotation), after the saved theme has loaded.
    var splashDone by rememberSaveable { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().background(Arc.colors.background)) {
        ArcBackdrop()
        run {
            // While locked, the app stays underneath (so your place is kept) but is hidden
            // from screen readers; the opaque lock screen covers it and takes all touches.
            val hidden = if (lock != LockState.UNLOCKED) Modifier.clearAndSetSemantics { } else Modifier
            Box(Modifier.fillMaxSize().then(hidden)) {
                val state by mainVm.uiState.collectAsStateWithLifecycle()
                val isReady = state is MainUiState.Ready

                // Decide the start screen exactly once, when the database first answers.
                val startRoute = remember(isReady) {
                    (state as? MainUiState.Ready)?.let {
                        if (it.profile == null) Routes.SETUP else Routes.HOME
                    }
                }

                if (startRoute == null) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else {
                    val signedIn by mainVm.signedIn.collectAsStateWithLifecycle()
                    // People updating from a local-only version may continue offline for this session.
                    var offlineSession by rememberSaveable { mutableStateOf(false) }
                    if (!signedIn && !offlineSession) {
                        val hasLocalData = (state as? MainUiState.Ready)?.profile != null
                        com.arclife.app.ui.auth.LoginScreen(onContinueOffline = if (hasLocalData) ({ offlineSession = true }) else null)
                    } else {
                        val nav = rememberNavController()
                        ArcNavHost(nav, startRoute, mainVm)
                    }
                }
            }
            when (lock) {
                LockState.CHECKING -> Surface(Modifier.fillMaxSize()) {}
                LockState.LOCKED -> LockScreen(lockVm)
                LockState.UNLOCKED -> Unit
            }
        }
        val update by mainVm.update.collectAsStateWithLifecycle()
        val pending = update
        if (pending != null && lock == LockState.UNLOCKED && splashDone) {
            UpdateDialog(pending.manifest, pending.required, onLater = mainVm::dismissUpdate, onSkip = mainVm::skipUpdate)
        }
        if (!splashDone) {
            if (appearanceLoaded) {
                ArcSplash(onFinished = { splashDone = true })
            } else {
                // A few milliseconds until the saved theme is read: plain background, no flash.
                Box(Modifier.fillMaxSize().background(Arc.colors.background))
            }
        }
    }
}

@Composable
private fun ArcNavHost(nav: NavHostController, startRoute: String, mainVm: MainViewModel) {
    // Guarded so a quick double-tap can never pop the last screen and leave a blank window.
    val back: () -> Unit = {
        if (nav.previousBackStackEntry != null) nav.popBackStack()
    }
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val tabIndex = NAV_TABS.indexOfFirst { it.route == route }
    // The floating pill nav shows on the main tabs (the chat is full screen, so it hides there).
    val showNav = route != null && route != Routes.SETUP && route != Routes.ASSISTANT && tabIndex >= 0
    val t = Arc.tokens
    val d = t.duration(340)
    Box(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalBottomBarSpace provides if (showNav) PillNavHeight else 0.dp) {
            ArcNavGraph(nav, startRoute, mainVm, back, d)
        }
        AnimatedVisibility(
            visible = showNav,
            enter = if (d == 0) EnterTransition.None else fadeIn(tween(d)) + slideInVertically(tween(d)) { it },
            exit = if (d == 0) ExitTransition.None else fadeOut(tween(d / 2)) + slideOutVertically(tween(d / 2)) { it },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            PillNavBar(
                items = NAV_TABS.map { NavItem(it.label, it.icon) },
                selected = tabIndex,
                onSelect = { i ->
                    val target = NAV_TABS[i].route
                    if (target != route) {
                        nav.navigate(target) {
                            popUpTo(Routes.HOME) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                }
            )
        }
    }
}

private class NavTab(val route: String, val label: String, val icon: ImageVector)

private val NAV_TABS = listOf(
    NavTab(Routes.HOME, "Home", Icons.Filled.Home),
    NavTab(Routes.TIMETABLE, "Plan", ArcIcons.Plan),
    NavTab(Routes.COACH, "Coach", ArcIcons.Coach),
    NavTab(Routes.ANALYTICS, "Stats", ArcIcons.Stats),
    NavTab(Routes.SETTINGS, "Settings", Icons.Filled.Settings)
)

@Composable
private fun ArcNavGraph(nav: NavHostController, startRoute: String, mainVm: MainViewModel, back: () -> Unit, d: Int) {
    NavHost(
        navController = nav,
        startDestination = startRoute,
        // Container-transform style motion: the new screen grows in from slightly smaller while
        // the old one fades; going back reverses it. Off when animations are reduced.
        enterTransition = {
            if (d == 0) EnterTransition.None
            else fadeIn(tween(d)) + scaleIn(tween(d), initialScale = 0.94f) + slideInVertically(tween(d)) { it / 30 }
        },
        exitTransition = { if (d == 0) ExitTransition.None else fadeOut(tween(d / 2)) + scaleOut(tween(d), targetScale = 1.03f) },
        popEnterTransition = { if (d == 0) EnterTransition.None else fadeIn(tween(d)) + scaleIn(tween(d), initialScale = 1.03f) },
        popExitTransition = {
            if (d == 0) ExitTransition.None
            else fadeOut(tween(d / 2)) + scaleOut(tween(d), targetScale = 0.94f) + slideOutVertically(tween(d)) { it / 30 }
        }
    ) {
        composable(Routes.SETUP) {
            // First launch asks only for a name and a gender option.
            SetupScreen(
                onDone = {
                    nav.navigate(Routes.HOME) {
                        popUpTo(Routes.SETUP) { inclusive = true }
                    }
                }
            )
        }
        composable(Routes.HOME) {
            val ready by mainVm.uiState.collectAsStateWithLifecycle()
            val profile = (ready as? MainUiState.Ready)?.profile
            if (profile != null) {
                HomeScreen(
                    profile = profile,
                    actions = HomeActions(
                        editProfile = { nav.navigate(Routes.EDIT_PROFILE) },
                        body = { nav.navigate(Routes.BODY) },
                        diet = { nav.navigate(Routes.DIET) },
                        workouts = { nav.navigate(Routes.WORKOUTS) },
                        water = { nav.navigate(Routes.WATER) },
                        sleep = { nav.navigate(Routes.SLEEP) },
                        timetable = { nav.navigate(Routes.TIMETABLE) },
                        calendar = { nav.navigate(Routes.CALENDAR) },
                        reminders = { nav.navigate(Routes.REMINDERS) },
                        checklists = { nav.navigate(Routes.CHECKLISTS) },
                        analytics = { nav.navigate(Routes.ANALYTICS) },
                        settings = { nav.navigate(Routes.SETTINGS) },
                        cycle = { nav.navigate(Routes.CYCLE) },
                        assistant = { nav.navigate(Routes.COACH) }
                    )
                )
            }
        }
        composable(Routes.BODY) {
            val ready by mainVm.uiState.collectAsStateWithLifecycle()
            val current = ready as? MainUiState.Ready
            val profile = current?.profile
            if (current != null && profile != null) {
                BodyScreen(
                    profile = profile,
                    weights = current.weights,
                    onBack = back,
                    onEditProfile = { nav.navigate(Routes.EDIT_PROFILE) },
                    onAddWeight = mainVm::addWeight,
                    onDeleteWeight = mainVm::deleteWeight
                )
            }
        }
        composable(Routes.EDIT_PROFILE) {
            ProfileScreen(isSetup = false, onBack = back, onDone = back)
        }
        composable(Routes.DIET) { DietScreen(onBack = back) }
        composable(Routes.WORKOUTS) { WorkoutScreen(onBack = back) }
        composable(Routes.WATER) { WaterScreen(onBack = back) }
        composable(Routes.SLEEP) { SleepScreen(onBack = back) }
        composable(Routes.TIMETABLE) { TimetableScreen(onBack = back) }
        composable(Routes.CALENDAR) { CalendarScreen(onBack = back) }
        composable(Routes.REMINDERS) { RemindersScreen(onBack = back) }
        composable(Routes.CHECKLISTS) { ChecklistScreen(onBack = back) }
        composable(Routes.ANALYTICS) { AnalyticsScreen(onBack = back) }
        composable(Routes.CYCLE) { CycleScreen(onBack = back) }
        composable(Routes.COACH) {
            com.arclife.app.ui.assistant.CoachHubScreen(
                onDirect = { nav.navigate(Routes.chat(com.arclife.app.domain.AiCategory.DIRECT.id)) },
                onOptions = { nav.navigate(Routes.COACH_OPTIONS) }
            )
        }
        composable(Routes.COACH_OPTIONS) {
            com.arclife.app.ui.assistant.CoachOptionsScreen(
                onBack = back,
                onPick = { nav.navigate(Routes.chat(it.id)) },
                onAppCoach = { nav.navigate(Routes.ASSISTANT) }
            )
        }
        composable(Routes.CHAT) { e ->
            com.arclife.app.ui.assistant.DirectChatScreen(
                categoryId = e.arguments?.getString("cat") ?: com.arclife.app.domain.AiCategory.DIRECT.id,
                onBack = back,
                onAiSettings = { nav.navigate(Routes.AI_SETTINGS) }
            )
        }
        composable(Routes.ASSISTANT) {
            AssistantScreen(
                onBack = back,
                navTo = AssistantNav(
                    analytics = { nav.navigate(Routes.ANALYTICS) },
                    timetable = { nav.navigate(Routes.TIMETABLE) },
                    branding = { nav.navigate(Routes.BRANDING) },
                    themeStudio = { nav.navigate(Routes.THEME_STUDIO) },
                    aiSettings = { nav.navigate(Routes.AI_SETTINGS) },
                    foodScan = { nav.navigate(Routes.DIET) },
                    premium = { nav.navigate(Routes.PREMIUM) }
                )
            )
        }
        composable(Routes.AI_SETTINGS) { AiSettingsScreen(onBack = back, onPremium = { nav.navigate(Routes.PREMIUM) }) }
        composable(Routes.PREMIUM) { com.arclife.app.ui.premium.PaywallScreen(onBack = back) }
        composable(Routes.SOUNDS) { com.arclife.app.ui.settings.SoundsScreen(onBack = back) }
        composable(Routes.BACKUP) { BackupScreen(onBack = back) }
        composable(Routes.SECURITY) { SecurityScreen(onBack = back) }
        composable(Routes.THEME_STUDIO) { ThemeStudioScreen(onBack = back, onPremium = { nav.navigate(Routes.PREMIUM) }) }
        composable(Routes.TEXT_STYLE) { TextStyleScreen(onBack = back) }
        composable(Routes.BRANDING) { BrandingScreen(onBack = back) }
        composable(Routes.ABOUT) { AboutScreen(onBack = back) }
        composable(Routes.SETTINGS) {
            SettingsScreen(
                onBack = back,
                actions = SettingsActions(
                    openCycle = { nav.navigate(Routes.CYCLE) },
                    openBackup = { nav.navigate(Routes.BACKUP) },
                    openSecurity = { nav.navigate(Routes.SECURITY) },
                    openThemeStudio = { nav.navigate(Routes.THEME_STUDIO) },
                    openTextStyle = { nav.navigate(Routes.TEXT_STYLE) },
                    openBranding = { nav.navigate(Routes.BRANDING) },
                    openAbout = { nav.navigate(Routes.ABOUT) },
                    openAiSettings = { nav.navigate(Routes.AI_SETTINGS) },
                    openSounds = { nav.navigate(Routes.SOUNDS) },
                    openPremium = { nav.navigate(Routes.PREMIUM) }
                )
            )
        }
    }
}
