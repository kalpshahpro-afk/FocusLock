package com.example.blocker

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.MainActivity
import com.example.R
import com.example.data.local.FocusTimerMode
import com.example.ui.theme.CharcoalBackground
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.CoralDangerContainer
import com.example.ui.theme.ElectricIndigo
import com.example.ui.theme.ElectricIndigoContainer
import com.example.ui.theme.ElevatedCardSurface
import com.example.ui.theme.FocusLockTheme
import com.example.ui.theme.SoftTeal
import com.example.ui.theme.SoftTealContainer
import com.example.ui.theme.SubtleOutline
import com.example.ui.theme.TimerDisplayTextStyle
import com.example.ui.theme.WarmAmber
import com.example.ui.theme.WarmAmberContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

class BlockingOverlayActivity : ComponentActivity() {

    private var blockedPackageState = mutableStateOf("")
    private var blockedAppNameState = mutableStateOf("")
    private var blockReasonState = mutableStateOf(BlockReason.FOCUS_SESSION)
    private var dailyLimitMinutesState = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        readExtras(intent)

        setContent {
            FocusLockTheme {
                BlockingOverlayScreen(
                    blockedPackage = blockedPackageState.value,
                    blockedAppName = blockedAppNameState.value,
                    blockReason = blockReasonState.value,
                    dailyLimitMinutes = dailyLimitMinutesState.intValue,
                    onBackToFocus = { returnToFocusLock() },
                    onSafetyHatchTriggered = {
                        ActiveFocusSessionStore.disableStrictModeFromSafetyHatch(this)
                        Toast.makeText(
                            this,
                            getString(R.string.overlay_strict_disabled_toast),
                            Toast.LENGTH_LONG
                        ).show()
                        if (blockReasonState.value == BlockReason.STRICT_MODE) {
                            finish()
                        }
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readExtras(intent)
    }

    private fun readExtras(intent: Intent?) {
        val pkg = intent?.getStringExtra(EXTRA_BLOCKED_PACKAGE).orEmpty()
        blockedPackageState.value = pkg
        blockedAppNameState.value = intent?.getStringExtra(EXTRA_BLOCKED_APP_NAME)
            ?.takeIf { it.isNotBlank() }
            ?: if (pkg.isNotBlank()) UsageStatsHelper.loadAppLabel(this, pkg) else "Restricted App"
        blockReasonState.value = BlockReason.fromKey(intent?.getStringExtra(EXTRA_BLOCK_REASON))
        dailyLimitMinutesState.intValue = intent?.getIntExtra(EXTRA_DAILY_LIMIT_MINUTES, 0) ?: 0
    }

    private fun returnToFocusLock() {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        startActivity(launchIntent)
        finish()
    }

    companion object {
        const val EXTRA_BLOCKED_PACKAGE = "extra_blocked_package"
        const val EXTRA_BLOCKED_APP_NAME = "extra_blocked_app_name"
        const val EXTRA_BLOCK_REASON = "extra_block_reason"
        const val EXTRA_DAILY_LIMIT_MINUTES = "extra_daily_limit_minutes"
    }
}

@Composable
private fun BlockingOverlayScreen(
    blockedPackage: String,
    blockedAppName: String,
    blockReason: BlockReason,
    dailyLimitMinutes: Int,
    onBackToFocus: () -> Unit,
    onSafetyHatchTriggered: () -> Unit
) {
    val context = LocalContext.current
    val runtime by ActiveFocusSessionStore.state.collectAsStateWithLifecycle()

    // Intercept system back button so the user is guided back to FocusLock
    BackHandler {
        onBackToFocus()
    }

    var appIcon by remember(blockedPackage) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(blockedPackage) {
        if (blockedPackage.isNotBlank()) {
            appIcon = withContext(Dispatchers.IO) {
                UsageStatsHelper.loadAppIconBitmap(context, blockedPackage)
            }
        }
    }

    // 7-tap rapid developer safety hatch state on the overlay title
    var tapCount by remember { mutableIntStateOf(0) }
    var firstTapTimeMs by remember { mutableLongStateOf(0L) }
    var hatchActivated by remember { mutableStateOf(false) }

    fun onTitleTapped() {
        val now = SystemClock.elapsedRealtime()
        if (tapCount == 0 || (now - firstTapTimeMs) > 2_800L) {
            tapCount = 1
            firstTapTimeMs = now
        } else {
            tapCount += 1
        }
        if (tapCount >= 7) {
            tapCount = 0
            firstTapTimeMs = 0L
            hatchActivated = true
            onSafetyHatchTriggered()
        }
    }

    val accentColor = when (blockReason) {
        BlockReason.STRICT_MODE -> CoralDanger
        BlockReason.DAILY_LIMIT -> WarmAmber
        BlockReason.FOCUS_SESSION -> ElectricIndigo
        BlockReason.WEBSITE -> ElectricIndigo
    }
    val badgeBg = when (blockReason) {
        BlockReason.STRICT_MODE -> CoralDangerContainer
        BlockReason.DAILY_LIMIT -> WarmAmberContainer
        BlockReason.FOCUS_SESSION -> ElectricIndigoContainer
        BlockReason.WEBSITE -> ElectricIndigoContainer
    }
    val reasonText = when (blockReason) {
        BlockReason.STRICT_MODE -> stringResource(R.string.overlay_reason_strict)
        BlockReason.DAILY_LIMIT -> stringResource(R.string.overlay_reason_daily_limit)
        BlockReason.FOCUS_SESSION -> stringResource(R.string.overlay_reason_focus)
        BlockReason.WEBSITE -> stringResource(R.string.overlay_reason_website)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.18f),
                        CharcoalBackground,
                        CharcoalBackground
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Shield Emblem
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (blockReason == BlockReason.STRICT_MODE) {
                        Icons.Rounded.Lock
                    } else {
                        Icons.Rounded.Shield
                    },
                    contentDescription = stringResource(R.string.overlay_title),
                    tint = accentColor,
                    modifier = Modifier.size(42.dp)
                )
            }

            // Tappable Title (7 rapid taps disables Strict Mode as a developer safety hatch)
            Text(
                text = stringResource(R.string.overlay_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = ::onTitleTapped
                    )
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .testTag("blocking_overlay_title")
            )

            // Reason Pill
            Surface(
                color = badgeBg,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f))
            ) {
                Text(
                    text = reasonText,
                    style = MaterialTheme.typography.labelLarge,
                    color = accentColor,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }

            // Blocked App Card
            Card(
                colors = CardDefaults.cardColors(containerColor = ElevatedCardSurface),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, SubtleOutline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        if (appIcon != null) {
                            Image(
                                bitmap = appIcon!!,
                                contentDescription = blockedAppName,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                        }
                        Text(
                            text = blockedAppName,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.testTag("blocking_overlay_app_name")
                        )
                    }

                    if (blockReason == BlockReason.DAILY_LIMIT && dailyLimitMinutes > 0) {
                        Text(
                            text = stringResource(R.string.overlay_daily_limit_detail, dailyLimitMinutes),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }

                    if (runtime.isFocusSessionRunning) {
                        Spacer(modifier = Modifier.height(4.dp))
                        val isStopwatch = runtime.mode == FocusTimerMode.STOPWATCH
                        val displaySeconds = if (isStopwatch) runtime.elapsedSeconds else runtime.remainingSeconds

                        Text(
                            text = if (isStopwatch) {
                                stringResource(R.string.overlay_stopwatch_label)
                            } else {
                                stringResource(R.string.overlay_remaining_label)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = SoftTeal
                        )
                        Text(
                            text = formatTimerSeconds(displaySeconds),
                            style = TimerDisplayTextStyle,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("blocking_overlay_timer")
                        )
                        Surface(
                            color = SoftTealContainer,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Timer,
                                    contentDescription = null,
                                    tint = SoftTeal,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Focusing on ${runtime.subjectTag}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SoftTeal
                                )
                            }
                        }
                    }
                }
            }

            if (hatchActivated) {
                Text(
                    text = stringResource(R.string.overlay_strict_disabled_toast),
                    style = MaterialTheme.typography.labelMedium,
                    color = SoftTeal,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Button(
                onClick = onBackToFocus,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElectricIndigo,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("blocking_overlay_back_button")
            ) {
                Text(
                    text = stringResource(R.string.overlay_back_to_focus),
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}

private fun formatTimerSeconds(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val hours = safe / 3600
    val minutes = (safe % 3600) / 60
    val seconds = safe % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}
