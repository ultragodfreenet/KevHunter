package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.local.AppSettings
import com.example.data.remote.FirestoreRepository
import com.example.network.LiveNetworkInfo
import com.example.ui.components.CyberBackground
import com.example.ui.navigation.BottomNavItem
import com.example.ui.navigation.MainBottomNavItems
import com.example.ui.navigation.Routes
import com.example.ui.screens.AdminScreen
import com.example.ui.screens.CommunityScreen
import com.example.ui.screens.CyberToolsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.HostHunterScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.VpnLabScreen
import com.example.ui.screens.ZeroRatedDirectoryScreen
import com.example.ui.theme.CyberBorderSubtle
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.KevHunterTheme
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.StatusWarn
import com.example.ui.theme.TextMuted
import com.example.vpn.TaragonVpnService
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        val app = application as KevHunterApp
        val firebaseConfigured = FirebaseApp.initializeApp(this) != null
        setContent {
            KevHunterTheme {
                if (firebaseConfigured) {
                    KevHunterRoot(app = app)
                } else {
                    KevHunterOfflineRoot(app = app)
                }
            }
        }
    }
}

@Composable
private fun KevHunterOfflineRoot(app: KevHunterApp) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Routes.HOME
    val networkInfo by remember { app.networkInfoProvider.observe() }
        .collectAsStateWithLifecycle(initialValue = LiveNetworkInfo())
    val vpnStatus by TaragonVpnService.status.collectAsStateWithLifecycle()
    val history by app.localDb.hostHistoryDao().observeHistory()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val favourites by app.localDb.favouriteHostDao().observeFavourites()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val configs by app.localDb.vpnConfigDao().observeConfigs()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val recentActivity by app.localDb.activityEventDao().observeRecent()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val settings by app.settingsStore.settings
        .collectAsStateWithLifecycle(initialValue = AppSettings())

    val localNavItems = MainBottomNavItems
        .filter { it.route in setOf(Routes.HOME, Routes.HOST_HUNTER, Routes.VPN_LAB, Routes.TOOLS) } +
        BottomNavItem(
            route = Routes.SETTINGS,
            label = "Settings",
            selectedIcon = Icons.Filled.Settings,
            unselectedIcon = Icons.Outlined.Settings,
            testTag = "nav_settings"
        )

    fun navigateTop(route: String) {
        if (route !in localNavItems.map { it.route } || route == currentRoute) return
        navController.navigate(route) {
            popUpTo(Routes.HOME) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    CyberBackground {
        Scaffold(
            containerColor = ComposeColor.Transparent,
            topBar = {
                Text(
                    text = "Offline mode: cloud features need Firebase configuration.",
                    color = StatusWarn,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ComposeColor(0xEE081022))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )
            },
            bottomBar = {
                Box(
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .border(1.dp, CyberBorderSubtle, RoundedCornerShape(22.dp))
                        .background(ComposeColor(0xEE081022))
                ) {
                    NavigationBar(containerColor = ComposeColor.Transparent, tonalElevation = 0.dp) {
                        localNavItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTop(item.route) },
                                modifier = Modifier.testTag(item.testTag),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = item.label,
                                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                                        maxLines = 1
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = NeonCyan,
                                    selectedTextColor = NeonCyan,
                                    indicatorColor = ElectricBlue.copy(alpha = 0.2f),
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted
                                )
                            )
                        }
                    }
                }
            }
        ) { _ ->
            NavHost(
                navController = navController,
                startDestination = Routes.HOME,
                modifier = Modifier.fillMaxSize()
            ) {
                composable(Routes.HOME) {
                    HomeScreen(
                        networkInfo = networkInfo,
                        vpnStatus = vpnStatus,
                        recentActivity = recentActivity,
                        onNavigate = { route -> navigateTop(route) }
                    )
                }
                composable(Routes.HOST_HUNTER) {
                    HostHunterScreen(app.localDb, history, favourites, settings.timeoutMs)
                }
                composable(Routes.VPN_LAB) {
                    VpnLabScreen(app.localDb, app.secureConfigStore, configs, vpnStatus, networkInfo)
                }
                composable(Routes.TOOLS) {
                    CyberToolsScreen(localDb = app.localDb)
                }
                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        settingsStore = app.settingsStore,
                        settings = settings,
                        localDb = app.localDb,
                        onBack = { navigateTop(Routes.HOME) }
                    )
                }
            }
        }
    }
}

@Composable
private fun KevHunterRoot(app: KevHunterApp) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Routes.SPLASH

    val firestoreRepo = remember { FirestoreRepository(app) }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val networkInfo by remember { app.networkInfoProvider.observe() }
        .collectAsStateWithLifecycle(initialValue = LiveNetworkInfo())
    val vpnStatus by TaragonVpnService.status.collectAsStateWithLifecycle()
    val history by app.localDb.hostHistoryDao().observeHistory()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val favourites by app.localDb.favouriteHostDao().observeFavourites()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val configs by app.localDb.vpnConfigDao().observeConfigs()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val recentActivity by app.localDb.activityEventDao().observeRecent()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val settings by app.settingsStore.settings
        .collectAsStateWithLifecycle(initialValue = AppSettings())

    val showBottomBar = currentRoute in MainBottomNavItems.map { it.route } || currentRoute == Routes.DIRECTORY

    fun navigateTop(route: String) {
        if (route == currentRoute) return
        navController.navigate(route) {
            popUpTo(Routes.HOME) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    CyberBackground {
        Scaffold(
            containerColor = ComposeColor.Transparent,
            bottomBar = {
                if (showBottomBar) {
                    Box(
                        modifier = Modifier
                            .navigationBarsPadding()
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .border(1.dp, CyberBorderSubtle, RoundedCornerShape(22.dp))
                            .background(ComposeColor(0xEE081022))
                    ) {
                        NavigationBar(
                            containerColor = ComposeColor.Transparent,
                            tonalElevation = 0.dp
                        ) {
                            MainBottomNavItems.forEach { item ->
                                val selected = currentRoute == item.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTop(item.route) },
                                    modifier = Modifier.testTag(item.testTag),
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.label
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = item.label,
                                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                                            maxLines = 1
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = NeonCyan,
                                        selectedTextColor = NeonCyan,
                                        indicatorColor = ElectricBlue.copy(alpha = 0.2f),
                                        unselectedIconColor = TextMuted,
                                        unselectedTextColor = TextMuted
                                    )
                                )
                            }
                        }
                    }
                }
            }
        ) { _ ->
            NavHost(
                navController = navController,
                startDestination = Routes.SPLASH,
                modifier = Modifier.fillMaxSize()
            ) {
                composable(Routes.SPLASH) {
                    SplashScreen(
                        onFinished = {
                            navController.navigate(Routes.HOME) {
                                popUpTo(Routes.SPLASH) { inclusive = true }
                            }
                        }
                    )
                }
                composable(Routes.HOME) {
                    HomeScreen(
                        networkInfo = networkInfo,
                        vpnStatus = vpnStatus,
                        recentActivity = recentActivity,
                        onNavigate = { route ->
                            if (route == Routes.SETTINGS || route == Routes.ADMIN) {
                                navController.navigate(route)
                            } else {
                                navigateTop(route)
                            }
                        }
                    )
                }
                composable(Routes.HOST_HUNTER) {
                    HostHunterScreen(
                        localDb = app.localDb,
                        history = history,
                        favourites = favourites,
                        defaultTimeoutMs = settings.timeoutMs
                    )
                }
                composable(Routes.VPN_LAB) {
                    VpnLabScreen(
                        localDb = app.localDb,
                        secureStore = app.secureConfigStore,
                        configs = configs,
                        vpnStatus = vpnStatus,
                        networkInfo = networkInfo
                    )
                }
                composable(Routes.COMMUNITY) {
                    CommunityScreen(
                        currentUser = currentUser,
                        firestoreRepo = firestoreRepo,
                        localDb = app.localDb,
                        secureStore = app.secureConfigStore
                    )
                }
                composable(Routes.DIRECTORY) {
                    ZeroRatedDirectoryScreen(
                        currentUser = currentUser,
                        firestoreRepo = firestoreRepo
                    )
                }
                composable(Routes.TOOLS) {
                    CyberToolsScreen(localDb = app.localDb)
                }
                composable(Routes.PROFILE) {
                    ProfileScreen(
                        currentUser = currentUser,
                        firestoreRepo = firestoreRepo,
                        settingsStore = app.settingsStore,
                        settings = settings,
                        savedHostsCount = favourites.size,
                        configsCount = configs.size,
                        onNavigate = { route ->
                            if (route == Routes.SETTINGS || route == Routes.ADMIN) {
                                navController.navigate(route)
                            } else {
                                navigateTop(route)
                            }
                        }
                    )
                }
                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        settingsStore = app.settingsStore,
                        settings = settings,
                        localDb = app.localDb,
                        onBack = { navController.popBackStack() }
                    )
                }
                composable(Routes.ADMIN) {
                    AdminScreen(
                        currentUser = currentUser,
                        firestoreRepo = firestoreRepo,
                        onBack = { navController.popBackStack() }
                    )
                }
            }
        }
    }
}
