package com.github739c1ae2.focuslock.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Rule
import androidx.compose.material.icons.automirrored.outlined.Rule
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation3.runtime.NavKey
import com.github739c1ae2.focuslock.R
import com.github739c1ae2.focuslock.ui.screen.adapter.AdapterConfigInfo
import kotlinx.serialization.Serializable

sealed interface AppRoute : NavKey {

    sealed interface TopLevel : AppRoute

    @Serializable
    data object Home : TopLevel

    @Serializable
    data object Schedules : TopLevel

    @Serializable
    data object Profiles : TopLevel

    @Serializable
    data object Settings : TopLevel

    @Serializable
    data class ScheduleEditor(val scheduleId: Long) : AppRoute

    @Serializable
    data object CourseTable : AppRoute

    @Serializable
    data class CourseEditor(val courseId: Long) : AppRoute

    @Serializable
    data object CourseTableSettings : AppRoute

    @Serializable
    data object CourseTableImport : AppRoute

    @Serializable
    data class PeriodScheduleEditor(val periodScheduleId: Long) : AppRoute

    @Serializable
    data class ProfileEditor(val profileId: Long) : AppRoute

    @Serializable
    data class AdapterConfigEditor(val packageName: String, val original: AdapterConfigInfo?) :
        AppRoute

    sealed interface SettingsDetail : AppRoute

    @Serializable
    data object Licenses : SettingsDetail

}

data class NavBarItem(
    val navKey: AppRoute.TopLevel,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
    @StringRes val label: Int
)

val NAV_ITEMS = listOf(
    NavBarItem(
        AppRoute.Home,
        icon = Icons.Outlined.Home,
        selectedIcon = Icons.Filled.Home,
        label = R.string.nav_home
    ),
    NavBarItem(
        AppRoute.Schedules,
        icon = Icons.Outlined.Schedule,
        selectedIcon = Icons.Filled.Schedule,
        label = R.string.nav_schedules
    ),
    NavBarItem(
        AppRoute.Profiles,
        icon = Icons.AutoMirrored.Outlined.Rule,
        selectedIcon = Icons.AutoMirrored.Filled.Rule,
        label = R.string.nav_profiles
    ),
    NavBarItem(
        AppRoute.Settings,
        icon = Icons.Outlined.Settings,
        selectedIcon = Icons.Filled.Settings,
        label = R.string.nav_settings
    )
)