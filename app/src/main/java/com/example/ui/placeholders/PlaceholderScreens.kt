package com.example.ui.placeholders

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LockClock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.ElectricIndigo
import com.example.ui.theme.SoftTeal
import com.example.ui.theme.TabularStatTextStyle

@Composable
fun BlockerPlaceholderScreen(
    strictModeEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    PhasePlaceholderLayout(
        screenTag = "blocker_placeholder_screen",
        topTitle = stringResource(R.string.nav_blocker),
        phaseBadge = stringResource(R.string.placeholder_phase_badge_blocker),
        headline = stringResource(R.string.placeholder_blocker_title),
        description = stringResource(R.string.placeholder_blocker_desc),
        artworkRes = R.drawable.img_blocker_preview_1795351894772,
        artworkContentDescription = stringResource(R.string.placeholder_blocker_title),
        statusChipLabel = if (strictModeEnabled) "Strict Mode Armed" else "Strict Mode Standby",
        statusChipAccent = if (strictModeEnabled) ElectricIndigo else SoftTeal,
        highlights = listOf(
            Icons.Rounded.Shield to "Per-app blocklists synced with active focus sessions",
            Icons.Rounded.LockClock to "Strict Mode prevents bypassing until timer ends",
            Icons.Rounded.AutoGraph to "Automatic schedules linked directly to your Planner"
        ),
        modifier = modifier
    )
}

@Composable
fun GroupsPlaceholderScreen(
    modifier: Modifier = Modifier
) {
    PhasePlaceholderLayout(
        screenTag = "groups_placeholder_screen",
        topTitle = stringResource(R.string.nav_groups),
        phaseBadge = stringResource(R.string.placeholder_phase_badge_groups),
        headline = stringResource(R.string.placeholder_groups_title),
        description = stringResource(R.string.placeholder_groups_desc),
        artworkRes = R.drawable.img_groups_preview_1795351895641,
        artworkContentDescription = stringResource(R.string.placeholder_groups_title),
        statusChipLabel = "Accountability Rooms",
        statusChipAccent = SoftTeal,
        highlights = listOf(
            Icons.Rounded.Groups to "Live shared Pomodoro rooms with study partners",
            Icons.Rounded.LockClock to "Real-time session presence without chat clutter",
            Icons.Rounded.AutoGraph to "Weekly group streak milestones and gentle nudges"
        ),
        modifier = modifier
    )
}

@Composable
fun InsightsPlaceholderScreen(
    todayFocusMinutes: Int,
    streakDays: Int,
    todaySessionCount: Int,
    modifier: Modifier = Modifier
) {
    PhasePlaceholderLayout(
        screenTag = "insights_placeholder_screen",
        topTitle = stringResource(R.string.nav_insights),
        phaseBadge = stringResource(R.string.placeholder_phase_badge_insights),
        headline = stringResource(R.string.placeholder_insights_title),
        description = stringResource(R.string.placeholder_insights_desc),
        artworkRes = R.drawable.img_insights_preview_1795351895347,
        artworkContentDescription = stringResource(R.string.placeholder_insights_title),
        statusChipLabel = "Logged Today: $todayFocusMinutes min • $todaySessionCount sessions • ${streakDays}d streak",
        statusChipAccent = SoftTeal,
        highlights = listOf(
            Icons.Rounded.AutoGraph to "Weekly & monthly focus heatmaps powered by Room",
            Icons.Rounded.Shield to "Subject tag distribution and goal completion trends",
            Icons.Rounded.LockClock to "Peak focus hour discovery from your session logs"
        ),
        modifier = modifier
    )
}

@Composable
private fun PhasePlaceholderLayout(
    screenTag: String,
    topTitle: String,
    phaseBadge: String,
    headline: String,
    description: String,
    @DrawableRes artworkRes: Int,
    artworkContentDescription: String,
    statusChipLabel: String,
    statusChipAccent: Color,
    highlights: List<Pair<ImageVector, String>>,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag(screenTag),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = topTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, ElectricIndigo.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = phaseBadge,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            // Hero Artwork Card
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(4f / 3f)
                    ) {
                        Image(
                            painter = painterResource(id = artworkRes),
                            contentDescription = artworkContentDescription,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.88f)
                                        ),
                                        startY = 260f
                                    )
                                )
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.background.copy(alpha = 0.78f),
                            border = BorderStroke(1.dp, statusChipAccent.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(14.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(statusChipAccent)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = statusChipLabel,
                                    style = TabularStatTextStyle.copy(
                                        fontSize = MaterialTheme.typography.labelSmall.fontSize
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(
                            text = headline,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Feature Preview List
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                highlights.forEach { (icon, text) ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(ElectricIndigo.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = SoftTeal,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Text(
                                text = text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
