package com.example.ui.groups

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.remote.DateKeys
import com.example.data.remote.GroupMemberDoc
import com.example.data.remote.StudyGroupDoc
import com.example.ui.focus.formatTimerSeconds
import com.example.ui.theme.ElectricIndigo
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SoftTeal
import com.example.ui.theme.TabularStatTextStyle
import com.example.ui.theme.WarmAmber
import kotlinx.coroutines.delay

enum class LeaderboardPeriod {
    DAILY,
    WEEKLY
}

fun shareGroupInviteCode(context: Context, groupName: String, inviteCode: String) {
    val shareText = context.getString(R.string.groups_share_message_format, groupName, inviteCode)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "FocusLock Study Group Invite")
        putExtra(Intent.EXTRA_TEXT, shareText)
    }
    context.startActivity(Intent.createChooser(intent, context.getString(R.string.groups_share_invite)))
}

@Composable
fun GroupDetailScreen(
    detailState: GroupsLoadState<GroupDetailState>,
    currentUserId: String,
    isSubmitting: Boolean,
    onBack: () -> Unit,
    onLeaveGroup: (StudyGroupDoc) -> Unit,
    onDeleteGroup: (StudyGroupDoc) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    var leaderboardPeriod by remember { mutableStateOf(LeaderboardPeriod.DAILY) }
    var showConfirmExitDialog by remember { mutableStateOf(false) }

    // Live 1-second ticker for active "Studying Now" elapsed timers
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val activeStudiers = remember(detailState) {
        (detailState as? GroupsLoadState.Success)?.data?.members
            ?.filter { it.studyingActive && it.sessionStartedEpochMs > 0L }
            ?.sortedBy { it.sessionStartedEpochMs }
            ?: emptyList()
    }

    LaunchedEffect(activeStudiers.isNotEmpty()) {
        while (activeStudiers.isNotEmpty()) {
            nowMillis = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("group_detail_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        when (detailState) {
            is GroupsLoadState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = ElectricIndigo)
                }
            }

            is GroupsLoadState.Error -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .statusBarsPadding()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = detailState.message,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error
                    )
                    Button(onClick = onBack) {
                        Text(stringResource(R.string.cd_navigate_back))
                    }
                }
            }

            is GroupsLoadState.Success -> {
                val group = detailState.data.group
                val members = detailState.data.members
                if (group == null) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("This study group is no longer available.")
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(onClick = onBack) {
                                Text(stringResource(R.string.cd_navigate_back))
                            }
                        }
                    }
                    return@Box
                }

                val isOwner = group.ownerId == currentUserId
                val todayKey = DateKeys.todayKey(nowMillis)
                val weekKey = DateKeys.currentWeekKey(nowMillis)
                val rankedMembers = remember(members, leaderboardPeriod, todayKey, weekKey) {
                    members.sortedWith(
                        compareByDescending<GroupMemberDoc> { member ->
                            if (leaderboardPeriod == LeaderboardPeriod.DAILY) {
                                member.effectiveDailyMinutes(todayKey)
                            } else {
                                member.effectiveWeeklyMinutes(weekKey)
                            }
                        }.thenByDescending { it.studyingActive }
                            .thenBy { it.displayName.lowercase() }
                    )
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 600.dp)
                        .statusBarsPadding(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Top header bar
                    item(key = "header") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                IconButton(
                                    onClick = onBack,
                                    modifier = Modifier.testTag("group_detail_back_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = stringResource(R.string.cd_navigate_back)
                                    )
                                }
                                Column {
                                    Text(
                                        text = group.name,
                                        style = MaterialTheme.typography.headlineSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${members.size} ${if (members.size == 1) "member" else "members"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            IconButton(
                                onClick = { showConfirmExitDialog = true },
                                enabled = !isSubmitting,
                                modifier = Modifier.testTag("group_exit_button")
                            ) {
                                Icon(
                                    imageVector = if (isOwner) Icons.Rounded.DeleteOutline else Icons.AutoMirrored.Rounded.Logout,
                                    contentDescription = if (isOwner) {
                                        stringResource(R.string.groups_delete_group)
                                    } else {
                                        stringResource(R.string.groups_leave_group)
                                    },
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Invite Code Card + Native Share Sheet button
                    item(key = "invite_banner") {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, ElectricIndigo.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "INVITE CODE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = group.inviteCode,
                                        style = TabularStatTextStyle.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 24.sp,
                                            letterSpacing = 3.sp
                                        ),
                                        color = SoftTeal,
                                        modifier = Modifier.testTag("group_invite_code_text")
                                    )
                                }

                                Button(
                                    onClick = {
                                        shareGroupInviteCode(context, group.name, group.inviteCode)
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ElectricIndigo,
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier.testTag("share_invite_code_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Share,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.groups_share_invite))
                                }
                            }
                        }
                    }

                    // Studying Now Section
                    item(key = "studying_now_section") {
                        StudyingNowSection(
                            activeStudiers = activeStudiers,
                            currentUserId = currentUserId,
                            nowMillis = nowMillis
                        )
                    }

                    // Leaderboard Header & Daily/Weekly Toggle
                    item(key = "leaderboard_header") {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.EmojiEvents,
                                        contentDescription = null,
                                        tint = WarmAmber,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.groups_leaderboard_title),
                                        style = MaterialTheme.typography.titleLarge
                                    )
                                }

                                // Daily / Weekly Segmented Toggle
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Row(modifier = Modifier.padding(3.dp)) {
                                        listOf(
                                            LeaderboardPeriod.DAILY to R.string.groups_leaderboard_daily,
                                            LeaderboardPeriod.WEEKLY to R.string.groups_leaderboard_weekly
                                        ).forEach { (period, labelRes) ->
                                            val selected = leaderboardPeriod == period
                                            Surface(
                                                shape = RoundedCornerShape(9.dp),
                                                color = if (selected) ElectricIndigo else Color.Transparent,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(9.dp))
                                                    .clickable { leaderboardPeriod = period }
                                                    .testTag("leaderboard_toggle_${period.name.lowercase()}")
                                            ) {
                                                Text(
                                                    text = stringResource(labelRes),
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                                    ),
                                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Ranked Leaderboard Rows
                    itemsIndexed(rankedMembers, key = { _, m -> m.userId }) { index, member ->
                        val minutes = if (leaderboardPeriod == LeaderboardPeriod.DAILY) {
                            member.effectiveDailyMinutes(todayKey)
                        } else {
                            member.effectiveWeeklyMinutes(weekKey)
                        }
                        LeaderboardMemberRow(
                            rank = index + 1,
                            member = member,
                            minutes = minutes,
                            isCurrentUser = member.userId == currentUserId
                        )
                    }

                    item(key = "bottom_spacer") {
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }

                if (showConfirmExitDialog) {
                    AlertDialog(
                        onDismissRequest = { showConfirmExitDialog = false },
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        title = {
                            Text(
                                text = if (isOwner) {
                                    stringResource(R.string.groups_delete_group)
                                } else {
                                    stringResource(R.string.groups_leave_group)
                                }
                            )
                        },
                        text = {
                            Text(
                                text = if (isOwner) {
                                    "Delete \"${group.name}\" and invalidate invite code ${group.inviteCode}?"
                                } else {
                                    "Leave \"${group.name}\"? You can rejoin anytime using its invite code."
                                },
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    showConfirmExitDialog = false
                                    if (isOwner) onDeleteGroup(group) else onLeaveGroup(group)
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = Color.White
                                )
                            ) {
                                Text(
                                    if (isOwner) stringResource(R.string.action_delete)
                                    else stringResource(R.string.groups_leave_group)
                                )
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showConfirmExitDialog = false }) {
                                Text(stringResource(R.string.action_cancel))
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun StudyingNowSection(
    activeStudiers: List<GroupMemberDoc>,
    currentUserId: String,
    nowMillis: Long
) {
    val pulseTransition = rememberInfiniteTransition(label = "live_dot_pulse")
    val liveAlpha by pulseTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "live_alpha"
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            1.dp,
            if (activeStudiers.isNotEmpty()) SoftTeal.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("studying_now_section")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .alpha(if (activeStudiers.isNotEmpty()) liveAlpha else 0.35f)
                            .clip(CircleShape)
                            .background(SoftTeal)
                    )
                    Text(
                        text = stringResource(R.string.groups_studying_now_title),
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (activeStudiers.isNotEmpty()) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    }
                ) {
                    Text(
                        text = "${activeStudiers.size} live",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (activeStudiers.isNotEmpty()) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (activeStudiers.isEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .padding(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Timer,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.groups_studying_now_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    activeStudiers.forEach { member ->
                        val elapsedSec = ((nowMillis - member.sessionStartedEpochMs) / 1000L)
                            .toInt()
                            .coerceAtLeast(0)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                AvatarBadge(
                                    emoji = member.avatarEmoji,
                                    colorHex = member.avatarColorHex,
                                    sizeDp = 40,
                                    showLiveDot = true
                                )
                                Column {
                                    Text(
                                        text = if (member.userId == currentUserId) {
                                            "${member.displayName} (You)"
                                        } else {
                                            member.displayName
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = ElectricIndigo.copy(alpha = 0.2f)
                                    ) {
                                        Text(
                                            text = member.activeSubjectTag.ifBlank { "Focus" },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }

                            Text(
                                text = formatTimerSeconds(elapsedSec),
                                style = TabularStatTextStyle.copy(
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = SoftTeal
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LeaderboardMemberRow(
    rank: Int,
    member: GroupMemberDoc,
    minutes: Int,
    isCurrentUser: Boolean
) {
    val rankColor = when (rank) {
        1 -> WarmAmber
        2 -> Color(0xFFCBD5E1)
        3 -> Color(0xFFD97706)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isCurrentUser) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (isCurrentUser) ElectricIndigo.copy(alpha = 0.6f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("leaderboard_row_${member.userId}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier.width(28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "#$rank",
                        style = TabularStatTextStyle.copy(fontSize = 15.sp),
                        color = rankColor
                    )
                }

                AvatarBadge(
                    emoji = member.avatarEmoji,
                    colorHex = member.avatarColorHex,
                    sizeDp = 38,
                    showLiveDot = member.studyingActive
                )

                Column {
                    Text(
                        text = if (isCurrentUser) "${member.displayName} (You)" else member.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (member.studyingActive) {
                        Text(
                            text = "Focusing • ${member.activeSubjectTag.ifBlank { "Focus" }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = SoftTeal
                        )
                    }
                }
            }

            Text(
                text = formatLeaderboardMinutes(minutes),
                style = TabularStatTextStyle.copy(fontSize = 16.sp),
                color = if (minutes > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun AvatarBadge(
    emoji: String,
    colorHex: Long,
    sizeDp: Int = 44,
    showLiveDot: Boolean = false
) {
    Box(modifier = Modifier.size(sizeDp.dp)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(Color(colorHex).copy(alpha = 0.26f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = emoji.ifBlank { "🦊" },
                fontSize = (sizeDp * 0.48f).sp
            )
        }
        if (showLiveDot) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(11.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.background)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(SoftTeal)
            )
        }
    }
}

private fun formatLeaderboardMinutes(minutes: Int): String {
    return if (minutes >= 60) {
        val h = minutes / 60
        val m = minutes % 60
        if (m == 0) "${h}h" else "${h}h ${m}m"
    } else {
        "${minutes} min"
    }
}
