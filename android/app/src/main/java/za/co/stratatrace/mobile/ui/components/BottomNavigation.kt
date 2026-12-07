package za.co.stratatrace.mobile.ui.components

import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import za.co.stratatrace.mobile.R
import za.co.stratatrace.mobile.ui.navigation.Routes
import za.co.stratatrace.mobile.ui.theme.*

data class BottomDestination(
    val labelRes: Int,
    val route: String,
    val icon: ImageVector
)

private val items = listOf(
    BottomDestination(R.string.nav_portfolio, Routes.PORTFOLIO, Icons.Outlined.Dashboard),
    BottomDestination(R.string.nav_structures, Routes.STRUCTURES, Icons.Outlined.Apartment),
    BottomDestination(R.string.nav_inspect, Routes.INSPECT_HOME, Icons.Outlined.Search),
    BottomDestination(R.string.nav_sync, Routes.OFFLINE_QUEUE, Icons.Outlined.CloudSync),
    BottomDestination(R.string.nav_settings, Routes.SETTINGS, Icons.Outlined.Settings)
)

@Composable
fun StrataTraceBottomBar(
    currentRoute: String?,
    onNavigate: (String) -> Unit
) {
    androidx.compose.material3.NavigationBar(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .height(58.dp)
            .clip(RoundedCornerShape(19.dp))
            .background(SurfaceCarbon, RoundedCornerShape(19.dp))
            .border(1.dp, BorderCarbon, RoundedCornerShape(19.dp)),
        containerColor = SurfaceCarbon,
        tonalElevation = 0.dp,
        windowInsets = WindowInsets(0, 0, 0, 0)
    ) {
        items.forEach { item ->
            val selected = isBottomDestinationSelected(currentRoute, item.route)
            val label = stringResource(item.labelRes)
            NavigationBarItem(
                selected = selected,
                onClick = { onNavigate(item.route) },
                icon = {
                    Icon(item.icon, contentDescription = label, modifier = Modifier.size(19.dp))
                },
                label = {
                    Text(
                        label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontSize = 11.sp
                    )
                },
                alwaysShowLabel = true,
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = SignalOrange,
                    selectedTextColor = SignalOrange,
                    indicatorColor = SurfaceCarbonAlt,
                    unselectedIconColor = SecondaryText,
                    unselectedTextColor = SecondaryText
                )
            )
        }
    }
}


internal fun isBottomDestinationSelected(
    currentRoute: String?,
    itemRoute: String
): Boolean = when (itemRoute) {
    Routes.INSPECT_HOME -> currentRoute in setOf(
        Routes.INSPECT_HOME, Routes.MONITORING_CASE, Routes.OBSERVATION_CAPTURE,
        Routes.OBSERVATION_DETAIL, Routes.EVIDENCE_CAPTURE, Routes.EVIDENCE_GALLERY,
        Routes.HISTORY, Routes.TREND_ANALYSIS, Routes.ENGINEER_REVIEW,
        Routes.ENGINEER_DECISION, Routes.NEW_CASE
    )
    Routes.STRUCTURES -> currentRoute in setOf(
        Routes.STRUCTURES, Routes.STRUCTURE_DETAIL, Routes.ADD_STRUCTURE,
        Routes.SEARCH_FILTERS, Routes.STRUCTURE_MAP, Routes.QR_SCANNER
    )
    Routes.OFFLINE_QUEUE -> currentRoute in setOf(Routes.OFFLINE_QUEUE, Routes.CONFLICT_RESOLUTION)
    Routes.SETTINGS -> currentRoute == Routes.SETTINGS
    else -> currentRoute == itemRoute
}
