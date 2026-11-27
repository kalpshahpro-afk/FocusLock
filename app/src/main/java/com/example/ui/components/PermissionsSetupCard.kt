package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.blocker.PermissionsHelper
import com.example.blocker.SystemPermissionsStatus
import com.example.blocker.UsageStatsHelper
import com.example.ui.theme.ElectricIndigo
import com.example.ui.theme.ElectricIndigoContainer
import com.example.ui.theme.ElevatedCardSurface
import com.example.ui.theme.SoftTeal
import com.example.ui.theme.SoftTealContainer
import com.example.ui.theme.SubtleOutline
import com.example.ui.theme.SubtleOutlineVariant
import com.example.ui.theme.SurfaceContainerHigh
import com.example.ui.theme.WarmAmber
import com.example.ui.theme.WarmAmberContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun PermissionsSetupCard(
    status: SystemPermissionsStatus,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var expanded by rememberSaveable(status.allGranted) {
        mutableStateOf(!status.allGranted)
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = ElevatedCardSurface),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (status.allGranted) SoftTeal.copy(alpha = 0.35f) else WarmAmber.copy(alpha = 0.35f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("permissions_setup_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Card Header (tappable to expand/collapse)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .testTag("permissions_setup_header"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (status.allGranted) SoftTealContainer else WarmAmberContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (status.allGranted) Icons.Rounded.Shield else Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = if (status.allGranted) SoftTeal else WarmAmber,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.permissions_card_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (status.allGranted) {
                            stringResource(R.string.permissions_card_subtitle_all_granted)
                        } else {
                            stringResource(R.string.permissions_card_subtitle_pending, status.grantedCount)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    color = if (status.allGranted) SoftTealContainer else WarmAmberContainer,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = "${status.grantedCount}/4",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (status.allGranted) SoftTeal else WarmAmber,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                Spacer(modifier = Modifier.width(4.dp))

                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse permissions" else "Expand permissions",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = SubtleOutlineVariant)

                    PermissionActionRow(
                        icon = Icons.Rounded.QueryStats,
                        title = stringResource(R.string.permission_usage_title),
                        description = stringResource(R.string.permission_usage_desc),
                        granted = status.usageAccessGranted,
                        onClick = { PermissionsHelper.openUsageAccessSettings(context) },
                        testTag = "permission_row_usage"
                    )

                    HorizontalDivider(
                        color = SubtleOutlineVariant,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )

                    PermissionActionRow(
                        icon = Icons.Rounded.Layers,
                        title = stringResource(R.string.permission_overlay_title),
                        description = stringResource(R.string.permission_overlay_desc),
                        granted = status.overlayGranted,
                        onClick = { PermissionsHelper.openOverlaySettings(context) },
                        testTag = "permission_row_overlay"
                    )

                    HorizontalDivider(
                        color = SubtleOutlineVariant,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )

                    PermissionActionRow(
                        icon = Icons.Rounded.AccessibilityNew,
                        title = stringResource(R.string.permission_accessibility_title),
                        description = stringResource(R.string.permission_accessibility_desc),
                        granted = status.accessibilityEnabled,
                        onClick = { PermissionsHelper.openAccessibilitySettings(context) },
                        testTag = "permission_row_accessibility"
                    )

                    HorizontalDivider(
                        color = SubtleOutlineVariant,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )

                    PermissionActionRow(
                        icon = Icons.Rounded.BatteryChargingFull,
                        title = stringResource(R.string.permission_battery_title),
                        description = stringResource(R.string.permission_battery_desc),
                        granted = status.batteryOptimizationIgnored,
                        onClick = { PermissionsHelper.openBatteryOptimizationSettings(context) },
                        testTag = "permission_row_battery"
                    )

                    if (!status.accessibilityEnabled || !status.usageAccessGranted) {
                        HorizontalDivider(
                            color = SubtleOutlineVariant,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )

                        RestrictedSettingsHelper(
                            onOpenAppInfo = { PermissionsHelper.openAppDetailsSettings(context) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionActionRow(
    icon: ImageVector,
    title: String,
    description: String,
    granted: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(SurfaceContainerHigh),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (granted) SoftTeal else ElectricIndigo,
                modifier = Modifier.size(20.dp)
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(10.dp))

        Surface(
            color = if (granted) SoftTealContainer else WarmAmberContainer,
            shape = RoundedCornerShape(999.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (granted) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = SoftTeal,
                        modifier = Modifier.size(13.dp)
                    )
                }
                Text(
                    text = if (granted) {
                        stringResource(R.string.permission_status_granted)
                    } else {
                        stringResource(R.string.permission_status_required)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (granted) SoftTeal else WarmAmber,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(modifier = Modifier.width(4.dp))

        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = "Open settings for $title",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun RestrictedSettingsHelper(
    onOpenAppInfo: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("restricted_settings_helper")
    ) {
        Text(
            text = stringResource(R.string.restricted_settings_title),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.restricted_settings_step1),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = stringResource(R.string.restricted_settings_step2),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(10.dp))
        FilledTonalButton(
            onClick = onOpenAppInfo,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = ElectricIndigoContainer,
                contentColor = ElectricIndigo
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .testTag("restricted_settings_open_app_info")
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.restricted_settings_button),
                style = MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.Center,
                maxLines = 2
            )
        }
    }
}

@Composable
fun AppIconThumbnail(
    packageName: String,
    appName: String,
    size: Dp = 42.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var iconBitmap by remember(packageName) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(packageName) {
        iconBitmap = withContext(Dispatchers.IO) {
            UsageStatsHelper.loadAppIconBitmap(context, packageName)
        }
    }

    if (iconBitmap != null) {
        Image(
            bitmap = iconBitmap!!,
            contentDescription = appName,
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(11.dp))
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(11.dp))
                .background(ElectricIndigoContainer),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = appName.firstOrNull()?.uppercase() ?: "A",
                style = MaterialTheme.typography.titleSmall,
                color = ElectricIndigo,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
