package com.example.ui.insights

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.blocker.AppUsageEntry
import com.example.blocker.PermissionsHelper
import com.example.blocker.UsageStatsHelper
import com.example.ui.components.AppIconThumbnail
import com.example.ui.components.PermissionsSetupCard
import com.example.ui.theme.ElectricIndigo
import com.example.ui.theme.ElectricIndigoContainer
import com.example.ui.theme.ElevatedCardSurface
import com.example.ui.theme.SoftTeal
import com.example.ui.theme.SoftTealContainer
import com.example.ui.theme.SubtleOutline
import com.example.ui.theme.SubtleOutlineVariant
import com.example.ui.theme.SurfaceContainerHigh
import com.example.ui.theme.TabularStatTextStyle
import com.example.ui.theme.WarmAmber
import com.example.ui.theme.WarmAmberContainer

@Composable
fun InsightsScreen(
    uiState: InsightsUiState,
    onSelectRange: (InsightsTimeRange) -> Unit,
    onSelectDayIndex: (Int) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Refresh permissions + UsageStats automatically whenever user returns from Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onRefresh()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .testTag("insights_lazy_column"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            item(key = "insights_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.insights_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = stringResource(R.string.insights_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.testTag("insights_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.cd_refresh_insights),
                            tint = SoftTeal
                        )
                    }
                }
            }

            // Permissions Setup Card
            item(key = "insights_permissions") {
                PermissionsSetupCard(status = uiState.permissionsStatus)
            }

            // Today's Summary Cards (Screen Time Today + Focus Time Today)
            item(key = "insights_today_summary") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    InsightMetricCard(
                        title = stringResource(R.string.insights_screen_time_today),
                        value = if (uiState.permissionsStatus.usageAccessGranted) {
                            UsageStatsHelper.formatDurationMillis(uiState.todayScreenTimeMillis)
                        } else {
                            "—"
                        },
                        subtitle = if (uiState.permissionsStatus.usageAccessGranted) {
                            "${uiState.todayApps.size} active apps"
                        } else {
                            "Needs Usage Access"
                        },
                        icon = Icons.Rounded.PhoneAndroid,
                        accentColor = SoftTeal,
                        iconBg = SoftTealContainer,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("insights_screen_time_card")
                    )

                    InsightMetricCard(
                        title = stringResource(R.string.insights_focus_time_today),
                        value = UsageStatsHelper.formatMinutes(uiState.todayFocusMinutes),
                        subtitle = "${uiState.streakDays}d streak",
                        icon = Icons.Rounded.Timer,
                        accentColor = ElectricIndigo,
                        iconBg = ElectricIndigoContainer,
                        badgeIcon = Icons.Rounded.LocalFireDepartment,
                        badgeColor = WarmAmber,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("insights_focus_time_card")
                    )
                }
            }

            // 7-Day Stacked Bar Chart: Focus Time vs Phone Screen Time
            item(key = "insights_7day_chart") {
                SevenDayStackedBarChartCard(
                    points = uiState.dailyComparison,
                    selectedIndex = uiState.selectedDayIndex,
                    onSelectDay = onSelectDayIndex
                )
            }

            // Most-Used Apps Header & Range Toggle
            item(key = "insights_most_used_header") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.insights_most_used_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        if (uiState.isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = SoftTeal
                            )
                        }
                    }

                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("insights_range_toggle")
                    ) {
                        SegmentedButton(
                            selected = uiState.selectedRange == InsightsTimeRange.TODAY,
                            onClick = { onSelectRange(InsightsTimeRange.TODAY) },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = ElectricIndigoContainer,
                                activeContentColor = MaterialTheme.colorScheme.onSurface,
                                inactiveContainerColor = ElevatedCardSurface,
                                inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                activeBorderColor = ElectricIndigo,
                                inactiveBorderColor = SubtleOutline
                            ),
                            modifier = Modifier.testTag("insights_range_today_btn")
                        ) {
                            Text(stringResource(R.string.insights_range_today))
                        }

                        SegmentedButton(
                            selected = uiState.selectedRange == InsightsTimeRange.PAST_7_DAYS,
                            onClick = { onSelectRange(InsightsTimeRange.PAST_7_DAYS) },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = ElectricIndigoContainer,
                                activeContentColor = MaterialTheme.colorScheme.onSurface,
                                inactiveContainerColor = ElevatedCardSurface,
                                inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                activeBorderColor = ElectricIndigo,
                                inactiveBorderColor = SubtleOutline
                            ),
                            modifier = Modifier.testTag("insights_range_7days_btn")
                        ) {
                            Text(stringResource(R.string.insights_range_7days))
                        }
                    }
                }
            }

            // Ranked App Usage List or Permission / Empty Prompt
            if (!uiState.permissionsStatus.usageAccessGranted) {
                item(key = "insights_usage_permission_prompt") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = ElevatedCardSurface),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, WarmAmber.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(WarmAmberContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.QueryStats,
                                    contentDescription = null,
                                    tint = WarmAmber
                                )
                            }
                            Text(
                                text = stringResource(R.string.insights_usage_permission_needed_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = stringResource(R.string.insights_usage_permission_needed_desc),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Button(
                                onClick = { PermissionsHelper.openUsageAccessSettings(context) },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricIndigo),
                                modifier = Modifier.testTag("insights_grant_usage_button")
                            ) {
                                Text(stringResource(R.string.insights_open_usage_settings))
                            }
                        }
                    }
                }
            } else if (uiState.activeRankedApps.isEmpty() && !uiState.isLoading) {
                item(key = "insights_empty_usage") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = ElevatedCardSurface),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, SubtleOutline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.insights_no_usage_data),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp)
                        )
                    }
                }
            } else {
                val maxUsageMillis = uiState.activeRankedApps.firstOrNull()?.usageMillis?.coerceAtLeast(1L) ?: 1L
                itemsIndexed(
                    items = uiState.activeRankedApps,
                    key = { _, entry -> "${uiState.selectedRange.name}_${entry.packageName}" }
                ) { index, entry ->
                    RankedAppUsageRow(
                        rank = index + 1,
                        entry = entry,
                        fractionOfTop = (entry.usageMillis.toFloat() / maxUsageMillis.toFloat()).coerceIn(0.05f, 1f)
                    )
                }
            }

            item(key = "insights_bottom_spacer") {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun InsightMetricCard(
    title: String,
    value: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accentColor: Color,
    iconBg: Color,
    badgeIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    badgeColor: Color = accentColor,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = ElevatedCardSurface),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, SubtleOutline),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(iconBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = value,
                style = TabularStatTextStyle,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (badgeIcon != null) {
                    Icon(
                        imageVector = badgeIcon,
                        contentDescription = null,
                        tint = badgeColor,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SevenDayStackedBarChartCard(
    points: List<DailyComparisonPoint>,
    selectedIndex: Int,
    onSelectDay: (Int) -> Unit
) {
    val safePoints = if (points.isEmpty()) {
        List(7) { DailyComparisonPoint("—", 0, 0) }
    } else {
        points
    }
    val selected = safePoints.getOrNull(selectedIndex.coerceIn(0, safePoints.lastIndex))
    val maxCombinedMinutes = safePoints
        .maxOfOrNull { it.focusMinutes + it.screenTimeMinutes }
        ?.coerceAtLeast(30) ?: 60

    Card(
        colors = CardDefaults.cardColors(containerColor = ElevatedCardSurface),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, SubtleOutline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("insights_stacked_bar_chart_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.insights_chart_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (selected != null) {
                    Surface(
                        color = SurfaceContainerHigh,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = selected.dayLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Legend + Selected Day Breakdown
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ChartLegendItem(
                    color = ElectricIndigo,
                    label = stringResource(R.string.insights_chart_legend_focus),
                    value = UsageStatsHelper.formatMinutes(selected?.focusMinutes ?: 0)
                )
                ChartLegendItem(
                    color = SoftTeal,
                    label = stringResource(R.string.insights_chart_legend_screen),
                    value = UsageStatsHelper.formatMinutes(selected?.screenTimeMinutes ?: 0)
                )
            }

            // Stacked Bar Canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 8.dp, bottom = 4.dp)
                ) {
                    val gridLineCount = 3
                    for (i in 0..gridLineCount) {
                        val y = size.height * (i.toFloat() / gridLineCount.toFloat())
                        drawLine(
                            color = SubtleOutlineVariant,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1.dp.toPx()
                        )
                    }

                    val count = safePoints.size.coerceAtLeast(1)
                    val slotWidth = size.width / count
                    val barWidth = (slotWidth * 0.44f).coerceIn(14.dp.toPx(), 28.dp.toPx())
                    val corner = CornerRadius(6.dp.toPx(), 6.dp.toPx())

                    safePoints.forEachIndexed { idx, point ->
                        val centerX = slotWidth * idx + slotWidth / 2f
                        val left = centerX - barWidth / 2f
                        val isSelected = idx == selectedIndex

                        // Background track bar
                        drawRoundRect(
                            color = SurfaceContainerHigh.copy(alpha = if (isSelected) 0.9f else 0.45f),
                            topLeft = Offset(left, 0f),
                            size = Size(barWidth, size.height),
                            cornerRadius = corner
                        )

                        val totalMins = (point.focusMinutes + point.screenTimeMinutes).toFloat()
                        if (totalMins > 0f) {
                            val totalHeight = (totalMins / maxCombinedMinutes.toFloat()) * size.height
                            val focusHeight = (point.focusMinutes.toFloat() / maxCombinedMinutes.toFloat()) * size.height
                            val screenHeight = (point.screenTimeMinutes.toFloat() / maxCombinedMinutes.toFloat()) * size.height

                            val topOfStack = (size.height - totalHeight).coerceAtLeast(0f)

                            // Screen Time (top segment of stack)
                            if (screenHeight > 0f) {
                                drawRoundRect(
                                    color = SoftTeal.copy(alpha = if (isSelected) 1f else 0.72f),
                                    topLeft = Offset(left, topOfStack),
                                    size = Size(barWidth, (screenHeight + if (focusHeight > 0f) 4.dp.toPx() else 0f).coerceAtMost(size.height - topOfStack)),
                                    cornerRadius = corner
                                )
                            }

                            // Focus Time (bottom segment of stack)
                            if (focusHeight > 0f) {
                                val focusTop = (size.height - focusHeight).coerceAtLeast(0f)
                                drawRoundRect(
                                    color = ElectricIndigo.copy(alpha = if (isSelected) 1f else 0.8f),
                                    topLeft = Offset(left, focusTop),
                                    size = Size(barWidth, focusHeight.coerceAtMost(size.height)),
                                    cornerRadius = corner
                                )
                            }
                        }
                    }
                }
            }

            // Interactive Day Selector Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                safePoints.forEachIndexed { idx, point ->
                    val isSelected = idx == selectedIndex
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSelected) ElectricIndigoContainer else Color.Transparent)
                            .clickable { onSelectDay(idx) }
                            .padding(vertical = 8.dp)
                            .testTag("insights_chart_day_$idx"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = point.dayLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChartLegendItem(
    color: Color,
    label: String,
    value: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = "$label:",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun RankedAppUsageRow(
    rank: Int,
    entry: AppUsageEntry,
    fractionOfTop: Float
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = ElevatedCardSurface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, SubtleOutlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("insights_app_row_${entry.packageName}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$rank",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(24.dp),
                textAlign = TextAlign.Center
            )

            AppIconThumbnail(
                packageName = entry.packageName,
                appName = entry.appName,
                size = 40.dp
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = entry.appName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = UsageStatsHelper.formatDurationMillis(entry.usageMillis),
                        style = MaterialTheme.typography.labelLarge,
                        color = SoftTeal,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                LinearProgressIndicator(
                    progress = { fractionOfTop },
                    color = SoftTeal,
                    trackColor = SurfaceContainerHigh,
                    strokeCap = StrokeCap.Round,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                )
            }
        }
    }
}
