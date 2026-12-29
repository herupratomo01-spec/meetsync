package com.example.ui.components

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import com.example.utils.AppLanguage
import com.example.utils.LanguageStrings

sealed class NavTab(val route: String, val stringKey: String, val iconFilled: ImageVector, val iconOutlined: ImageVector) {
    object Dashboard : NavTab("dashboard", "nav_dashboard", Icons.Filled.GridView, Icons.Outlined.GridView)
    object Meetings : NavTab("meetings", "nav_meetings", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth)
    object Tasks : NavTab("tasks", "nav_tasks", Icons.Filled.Assignment, Icons.Outlined.Assignment)
    object Analytics : NavTab("analytics", "nav_analytics", Icons.Filled.Analytics, Icons.Outlined.Analytics)
    object Settings : NavTab("settings", "nav_settings", Icons.Filled.Settings, Icons.Outlined.Settings)
}

@Composable
fun BottomNavBar(
    selectedRoute: String,
    language: AppLanguage,
    onTabSelected: (NavTab) -> Unit
) {
    val tabs = listOf(
        NavTab.Dashboard,
        NavTab.Meetings,
        NavTab.Tasks,
        NavTab.Analytics,
        NavTab.Settings
    )

    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        tabs.forEach { tab ->
            val isSelected = selectedRoute == tab.route
            val labelText = LanguageStrings.get(tab.stringKey, language)

            NavigationBarItem(
                selected = isSelected,
                onClick = { onTabSelected(tab) },
                icon = {
                    Icon(
                        imageVector = if (isSelected) tab.iconFilled else tab.iconOutlined,
                        contentDescription = labelText
                    )
                },
                label = { Text(text = labelText) },
                modifier = Modifier.testTag("nav_item_${tab.route}")
            )
        }
    }
}
