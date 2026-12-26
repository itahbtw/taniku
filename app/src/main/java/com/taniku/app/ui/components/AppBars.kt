package com.taniku.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Agriculture
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Agriculture
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Landscape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.taniku.app.R

/** Ikon garis untuk tab tidak aktif dan ikon penuh untuk tab aktif, sesuai pola Material 3. */
data class NavItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
)

val NAV_ITEMS = listOf(
    NavItem("home", "Beranda", Icons.Outlined.Home, Icons.Filled.Home),
    NavItem("lahan", "Lahan", Icons.Outlined.Landscape, Icons.Filled.Landscape),
    NavItem("aktivitas", "Aktivitas", Icons.Outlined.Description, Icons.Filled.Description),
    NavItem("panen", "Panen", Icons.Outlined.Agriculture, Icons.Filled.Agriculture),
    NavItem("saprotan", "Saprotan", Icons.Outlined.Inventory2, Icons.Filled.Inventory2),
)

@Composable
fun TanikuHeader(
    online: Boolean,
    onMenu: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 18.dp, end = 8.dp, top = 6.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_sprout_mark),
            contentDescription = null,
            modifier = Modifier.size(36.dp, 28.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            "Taniku",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        if (!online) {
            Spacer(Modifier.width(8.dp))
            OfflineBadge()
        }
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onMenu, modifier = Modifier.coachTarget("menu").size(48.dp)) {
            Icon(
                Icons.Filled.MoreVert,
                contentDescription = "Menu",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun FloatingNavBar(current: String, onSelect: (String) -> Unit) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 0.dp,
        modifier = Modifier.coachTarget("bottomNav"),
    ) {
        NAV_ITEMS.forEach { item ->
            NavigationBarItem(
                modifier = if (item.route == "saprotan") Modifier.coachTarget("navSaprotan") else Modifier,
                selected = current == item.route,
                onClick = { onSelect(item.route) },
                icon = {
                    Icon(
                        if (current == item.route) item.selectedIcon else item.icon,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                    )
                },
                label = { Text(item.label) },
                colors = NavigationBarItemDefaults.colors(
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            )
        }
    }
}

@Composable
fun OfflineBadge() {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(999.dp),
    ) {
        Text(
            "Offline",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}
