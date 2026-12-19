package com.example.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.ui.graphics.vector.ImageVector

object Routes {
    const val SPLASH = "splash"
    const val HOME = "home"
    const val HOST_HUNTER = "host_hunter"
    const val VPN_LAB = "vpn_lab"
    const val COMMUNITY = "community"
    const val DIRECTORY = "directory"
    const val TOOLS = "tools"
    const val PROFILE = "profile"
    const val SETTINGS = "settings"
    const val ADMIN = "admin"
}

data class BottomNavItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

val MainBottomNavItems = listOf(
    BottomNavItem(Routes.HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    BottomNavItem(Routes.HOST_HUNTER, "Hunter", Icons.Filled.Radar, Icons.Outlined.Radar, "nav_hunter"),
    BottomNavItem(Routes.VPN_LAB, "VPN", Icons.Filled.Shield, Icons.Outlined.Shield, "nav_vpn"),
    BottomNavItem(Routes.COMMUNITY, "Chat", Icons.Filled.Forum, Icons.Outlined.Forum, "nav_community"),
    BottomNavItem(Routes.TOOLS, "Tools", Icons.Filled.Build, Icons.Outlined.Build, "nav_tools"),
    BottomNavItem(Routes.PROFILE, "Profile", Icons.Filled.Person, Icons.Outlined.Person, "nav_profile")
)
