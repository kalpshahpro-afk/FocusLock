package com.example.ui.blocker

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.blocker.UsageStatsHelper
import com.example.ui.components.AppIconThumbnail
import com.example.ui.components.PermissionsSetupCard
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.CoralDangerContainer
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
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.School
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.LaunchedEffect
import com.example.blocker.InstalledAppInfo
import com.example.blocker.currentMinuteOfDay
import com.example.blocker.isMinuteInWindDownWindow
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun BlockerScreen(
    uiState: BlockerUiState,
    onSearchQueryChange: (String) -> Unit,
    onSelectFilter: (BlockerAppFilter) -> Unit,
    onToggleBlockDuringFocus: (BlockerAppItem, Boolean) -> Unit,
    onSetDailyLimit: (BlockerAppItem, Int) -> Unit,
    onToggleMindfulPause: (BlockerAppItem, Boolean) -> Unit,
    onToggleStrictMode: (Boolean) -> Unit,
    onToggleWhitelistMode: (Boolean) -> Unit,
    onSetWhitelistedPackages: (List<String>) -> Unit,
    onToggleWindDown: (Boolean) -> Unit,
    onSetWindDownStartMinutes: (Int) -> Unit,
    onSetWindDownEndMinutes: (Int) -> Unit,
    onToggleBlockInstagramReels: (Boolean) -> Unit,
    onSetInstagramReelsAlwaysActive: (Boolean) -> Unit,
    onToggleBlockYoutubeShorts: (Boolean) -> Unit,
    onSetYoutubeShortsAlwaysActive: (Boolean) -> Unit,
    onToggleYoutubeStudyMode: (Boolean) -> Unit,
    onAddBlockedWebsite: (String) -> Boolean,
    onSetBlockedWebsiteAlwaysActive: (BlockedWebsiteItem, Boolean) -> Unit,
    onRemoveBlockedWebsite: (BlockedWebsiteItem) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var editingLimitApp by remember { mutableStateOf<BlockerAppItem?>(null) }
    var showWhitelistPicker by remember { mutableStateOf(false) }
    var editingWindDownField by remember { mutableStateOf<WindDownTimeField?>(null) }

    // Auto-refresh permission statuses and installed app list whenever user returns from Settings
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
                .testTag("blocker_lazy_column"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            item(key = "blocker_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.blocker_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = stringResource(R.string.blocker_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        color = ElectricIndigoContainer,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = "${uiState.blockedCount} blocked · ${uiState.limitedCount} limited",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Permissions Setup Card
            item(key = "blocker_permissions") {
                PermissionsSetupCard(status = uiState.permissionsStatus)
            }

            // Strict Mode Status & Control Card
            item(key = "blocker_strict_mode_card") {
                StrictModeBlockerCard(
                    strictModeEnabled = uiState.strictModeEnabled,
                    isFocusRunning = uiState.isFocusSessionRunning,
                    onToggleStrictMode = onToggleStrictMode
                )
            }

            // Whitelist (Allow-Only) Mode
            item(key = "blocker_whitelist_mode_card") {
                WhitelistModeCard(
                    enabled = uiState.whitelistModeEnabled,
                    isFocusRunning = uiState.isFocusSessionRunning,
                    allowedApps = uiState.whitelistedApps,
                    maxApps = uiState.maxWhitelistedApps,
                    onToggle = onToggleWhitelistMode,
                    onAddApp = { showWhitelistPicker = true },
                    onRemoveApp = { packageName ->
                        onSetWhitelistedPackages(uiState.whitelistedPackages - packageName)
                    }
                )
            }

            // Bedtime Wind-Down schedule
            item(key = "blocker_wind_down_card") {
                WindDownCard(
                    enabled = uiState.windDownEnabled,
                    startMinutes = uiState.windDownStartMinutes,
                    endMinutes = uiState.windDownEndMinutes,
                    onToggle = onToggleWindDown,
                    onClickStart = { editingWindDownField = WindDownTimeField.START },
                    onClickEnd = { editingWindDownField = WindDownTimeField.END }
                )
            }

            // Short-form video blocking
            item(key = "blocker_short_form_header") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.shortform_section_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(R.string.shortform_section_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item(key = "blocker_short_form_instagram") {
                ShortFormBlockCard(
                    icon = Icons.Rounded.VideoLibrary,
                    title = stringResource(R.string.shortform_instagram_title),
                    subtitle = stringResource(R.string.shortform_instagram_subtitle),
                    blockEnabled = uiState.blockInstagramReels,
                    alwaysActive = uiState.instagramReelsAlwaysActive,
                    isFocusRunning = uiState.isFocusSessionRunning,
                    onToggleBlock = onToggleBlockInstagramReels,
                    onSetAlwaysActive = onSetInstagramReelsAlwaysActive,
                    testTagPrefix = "blocker_reels"
                )
            }

            item(key = "blocker_short_form_youtube") {
                ShortFormBlockCard(
                    icon = Icons.Rounded.Movie,
                    title = stringResource(R.string.shortform_youtube_title),
                    subtitle = stringResource(R.string.shortform_youtube_subtitle),
                    blockEnabled = uiState.blockYoutubeShorts,
                    alwaysActive = uiState.youtubeShortsAlwaysActive,
                    isFocusRunning = uiState.isFocusSessionRunning,
                    onToggleBlock = onToggleBlockYoutubeShorts,
                    onSetAlwaysActive = onSetYoutubeShortsAlwaysActive,
                    testTagPrefix = "blocker_shorts"
                )
            }

            // YouTube Study Mode
            item(key = "blocker_youtube_study_mode") {
                YoutubeStudyModeCard(
                    enabled = uiState.youtubeStudyMode,
                    isFocusRunning = uiState.isFocusSessionRunning,
                    onToggle = onToggleYoutubeStudyMode
                )
            }

            // Chrome website blocking
            item(key = "blocker_blocked_websites") {
                BlockedWebsitesCard(
                    websites = uiState.blockedWebsites,
                    onAddWebsite = onAddBlockedWebsite,
                    onSetAlwaysActive = onSetBlockedWebsiteAlwaysActive,
                    onRemove = onRemoveBlockedWebsite
                )
            }

            // Search Bar & Filter Chips
            item(key = "blocker_search_and_filters") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = uiState.searchQuery,
                        onValueChange = onSearchQueryChange,
                        singleLine = true,
                        placeholder = {
                            Text(
                                text = stringResource(R.string.blocker_search_placeholder),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        trailingIcon = {
                            if (uiState.searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { onSearchQueryChange("") },
                                    modifier = Modifier.testTag("blocker_clear_search_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.cd_clear_search),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElectricIndigo,
                            unfocusedBorderColor = SubtleOutline,
                            focusedContainerColor = ElevatedCardSurface,
                            unfocusedContainerColor = ElevatedCardSurface
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("blocker_search_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BlockerFilterChip(
                            label = stringResource(R.string.blocker_filter_all),
                            selected = uiState.activeFilter == BlockerAppFilter.ALL,
                            onClick = { onSelectFilter(BlockerAppFilter.ALL) },
                            testTag = "blocker_filter_all"
                        )
                        BlockerFilterChip(
                            label = "${stringResource(R.string.blocker_filter_blocked)} (${uiState.blockedCount})",
                            selected = uiState.activeFilter == BlockerAppFilter.FOCUS_BLOCKED,
                            onClick = { onSelectFilter(BlockerAppFilter.FOCUS_BLOCKED) },
                            testTag = "blocker_filter_blocked"
                        )
                        BlockerFilterChip(
                            label = "${stringResource(R.string.blocker_filter_limited)} (${uiState.limitedCount})",
                            selected = uiState.activeFilter == BlockerAppFilter.DAILY_LIMITED,
                            onClick = { onSelectFilter(BlockerAppFilter.DAILY_LIMITED) },
                            testTag = "blocker_filter_limited"
                        )
                    }
                }
            }

            // Installed Apps List
            if (uiState.isLoadingApps) {
                item(key = "blocker_loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = ElectricIndigo)
                    }
                }
            } else if (uiState.filteredApps.isEmpty()) {
                item(key = "blocker_empty") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = ElevatedCardSurface),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, SubtleOutline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.blocker_empty_search),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp)
                        )
                    }
                }
            } else {
                items(
                    items = uiState.filteredApps,
                    key = { it.packageName }
                ) { appItem ->
                    BlockerAppRuleRow(
                        item = appItem,
                        showTodayUsage = uiState.permissionsStatus.usageAccessGranted,
                        onToggleBlockDuringFocus = { enabled ->
                            onToggleBlockDuringFocus(appItem, enabled)
                        },
                        onToggleMindfulPause = { enabled ->
                            onToggleMindfulPause(appItem, enabled)
                        },
                        onClickDailyLimit = { editingLimitApp = appItem }
                    )
                }
            }

            item(key = "blocker_bottom_spacer") {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    val targetApp = editingLimitApp
    if (targetApp != null) {
        DailyLimitPickerDialog(
            appName = targetApp.appName,
            initialMinutes = targetApp.dailyLimitMinutes,
            onDismiss = { editingLimitApp = null },
            onConfirm = { chosenMinutes ->
                onSetDailyLimit(targetApp, chosenMinutes)
                editingLimitApp = null
            }
        )
    }

    if (showWhitelistPicker) {
        WhitelistPickerDialog(
            apps = uiState.allApps,
            initiallySelected = uiState.whitelistedPackages,
            maxSelected = uiState.maxWhitelistedApps,
            onDismiss = { showWhitelistPicker = false },
            onConfirm = { chosenPackages ->
                onSetWhitelistedPackages(chosenPackages)
                showWhitelistPicker = false
            }
        )
    }

    val timeField = editingWindDownField
    if (timeField != null) {
        val isStart = timeField == WindDownTimeField.START
        WindDownTimePickerDialog(
            title = stringResource(
                if (isStart) R.string.winddown_picker_start_title else R.string.winddown_picker_end_title
            ),
            initialMinutes = if (isStart) uiState.windDownStartMinutes else uiState.windDownEndMinutes,
            onDismiss = { editingWindDownField = null },
            onConfirm = { minutes ->
                if (isStart) onSetWindDownStartMinutes(minutes) else onSetWindDownEndMinutes(minutes)
                editingWindDownField = null
            }
        )
    }
}

@Composable
private fun StrictModeBlockerCard(
    strictModeEnabled: Boolean,
    isFocusRunning: Boolean,
    onToggleStrictMode: (Boolean) -> Unit
) {
    val activeNow = strictModeEnabled && isFocusRunning
    val accent = when {
        activeNow -> CoralDanger
        strictModeEnabled -> ElectricIndigo
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val iconBg = when {
        activeNow -> CoralDangerContainer
        strictModeEnabled -> ElectricIndigoContainer
        else -> SurfaceContainerHigh
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = ElevatedCardSurface),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (strictModeEnabled) accent.copy(alpha = 0.45f) else SubtleOutline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("blocker_strict_mode_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.strict_mode_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = when {
                        activeNow -> stringResource(R.string.blocker_strict_banner_active)
                        strictModeEnabled -> stringResource(R.string.blocker_strict_banner_armed)
                        else -> stringResource(R.string.strict_mode_subtitle)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Switch(
                checked = strictModeEnabled,
                onCheckedChange = onToggleStrictMode,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                    checkedTrackColor = if (activeNow) CoralDanger else ElectricIndigo
                ),
                modifier = Modifier.testTag("blocker_strict_mode_switch")
            )
        }
    }
}

private val QuickAddWebsiteDomains = listOf("reddit.com", "x.com", "instagram.com", "youtube.com")

@Composable
private fun YoutubeStudyModeCard(
    enabled: Boolean,
    isFocusRunning: Boolean,
    onToggle: (Boolean) -> Unit
) {
    val activeNow = enabled && isFocusRunning
    val accent = when {
        activeNow -> SoftTeal
        enabled -> ElectricIndigo
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val iconBg = when {
        activeNow -> SoftTealContainer
        enabled -> ElectricIndigoContainer
        else -> SurfaceContainerHigh
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = ElevatedCardSurface),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (enabled) accent.copy(alpha = 0.45f) else SubtleOutline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("blocker_study_mode_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.School,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = stringResource(R.string.studymode_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.studymode_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (enabled) {
                    Text(
                        text = if (activeNow) {
                            stringResource(R.string.studymode_status_active)
                        } else {
                            stringResource(R.string.studymode_status_armed)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = accent
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Switch(
                checked = enabled,
                onCheckedChange = onToggle,
                modifier = Modifier.testTag("blocker_study_mode_switch")
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BlockedWebsitesCard(
    websites: List<BlockedWebsiteItem>,
    onAddWebsite: (String) -> Boolean,
    onSetAlwaysActive: (BlockedWebsiteItem, Boolean) -> Unit,
    onRemove: (BlockedWebsiteItem) -> Unit
) {
    var input by remember { mutableStateOf("") }
    var showError by remember { mutableStateOf(false) }

    val submit: (String) -> Unit = { raw ->
        if (onAddWebsite(raw)) {
            input = ""
            showError = false
        } else {
            showError = true
        }
    }
    val quickAddDomains = QuickAddWebsiteDomains.filter { domain ->
        websites.none { it.domain == domain }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = ElevatedCardSurface),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, SubtleOutline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("blocker_websites_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (websites.isEmpty()) SurfaceContainerHigh else ElectricIndigoContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Language,
                        contentDescription = null,
                        tint = if (websites.isEmpty()) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            ElectricIndigo
                        },
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.websites_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.websites_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = {
                        input = it
                        showError = false
                    },
                    singleLine = true,
                    isError = showError,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.websites_input_placeholder),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    supportingText = if (showError) {
                        {
                            Text(
                                text = stringResource(R.string.websites_input_error),
                                color = CoralDanger
                            )
                        }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { submit(input) }),
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricIndigo,
                        unfocusedBorderColor = SubtleOutline,
                        focusedContainerColor = ElevatedCardSurface,
                        unfocusedContainerColor = ElevatedCardSurface
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("blocker_website_input")
                )
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = { submit(input) },
                    enabled = input.isNotBlank(),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricIndigo,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .height(56.dp)
                        .testTag("blocker_website_add_button")
                ) {
                    Text(text = stringResource(R.string.websites_add))
                }
            }

            if (quickAddDomains.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.websites_quick_add_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quickAddDomains.forEach { domain ->
                        FilterChip(
                            selected = false,
                            onClick = { onAddWebsite(domain) },
                            label = {
                                Text(
                                    text = domain,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            modifier = Modifier.testTag("blocker_website_quick_$domain")
                        )
                    }
                }
            }

            if (websites.isEmpty()) {
                Text(
                    text = stringResource(R.string.websites_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    websites.forEach { site ->
                        BlockedWebsiteRow(
                            item = site,
                            onSetAlwaysActive = { alwaysActive -> onSetAlwaysActive(site, alwaysActive) },
                            onRemove = { onRemove(site) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BlockedWebsiteRow(
    item: BlockedWebsiteItem,
    onSetAlwaysActive: (Boolean) -> Unit,
    onRemove: () -> Unit
) {
    Surface(
        color = SurfaceContainerHigh,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("blocker_website_row_${item.domain}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.domain,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.testTag("blocker_website_delete_${item.domain}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = stringResource(R.string.websites_delete_cd, item.domain),
                        tint = CoralDanger
                    )
                }
            }
            Row(
                modifier = Modifier.padding(end = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ShortFormModeChip(
                    label = stringResource(R.string.shortform_mode_focus_only),
                    selected = !item.alwaysActive,
                    enabled = true,
                    onClick = { onSetAlwaysActive(false) },
                    testTag = "blocker_website_mode_focus_${item.domain}"
                )
                ShortFormModeChip(
                    label = stringResource(R.string.shortform_mode_always),
                    selected = item.alwaysActive,
                    enabled = true,
                    onClick = { onSetAlwaysActive(true) },
                    testTag = "blocker_website_mode_always_${item.domain}"
                )
            }
        }
    }
}

@Composable
private fun ShortFormBlockCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    blockEnabled: Boolean,
    alwaysActive: Boolean,
    isFocusRunning: Boolean,
    onToggleBlock: (Boolean) -> Unit,
    onSetAlwaysActive: (Boolean) -> Unit,
    testTagPrefix: String
) {
    val activeNow = blockEnabled && (alwaysActive || isFocusRunning)
    val accent = when {
        activeNow -> SoftTeal
        blockEnabled -> ElectricIndigo
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val iconBg = when {
        activeNow -> SoftTealContainer
        blockEnabled -> ElectricIndigoContainer
        else -> SurfaceContainerHigh
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = ElevatedCardSurface),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (blockEnabled) accent.copy(alpha = 0.45f) else SubtleOutline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("${testTagPrefix}_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(iconBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = when {
                            activeNow -> stringResource(R.string.shortform_status_active)
                            blockEnabled -> stringResource(R.string.shortform_status_armed)
                            else -> subtitle
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Switch(
                    checked = blockEnabled,
                    onCheckedChange = onToggleBlock,
                    modifier = Modifier.testTag("${testTagPrefix}_switch")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ShortFormModeChip(
                    label = stringResource(R.string.shortform_mode_focus_only),
                    selected = !alwaysActive,
                    enabled = blockEnabled,
                    onClick = { onSetAlwaysActive(false) },
                    testTag = "${testTagPrefix}_mode_focus_only"
                )
                ShortFormModeChip(
                    label = stringResource(R.string.shortform_mode_always),
                    selected = alwaysActive,
                    enabled = blockEnabled,
                    onClick = { onSetAlwaysActive(true) },
                    testTag = "${testTagPrefix}_mode_always"
                )
            }
        }
    }
}

@Composable
private fun ShortFormModeChip(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        enabled = enabled,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium
            )
        },
        modifier = Modifier.testTag(testTag)
    )
}

@Composable
private fun BlockerFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium
            )
        },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = ElectricIndigoContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onSurface,
            containerColor = ElevatedCardSurface,
            labelColor = MaterialTheme.colorScheme.onSurfaceVariant
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = SubtleOutline,
            selectedBorderColor = ElectricIndigo
        ),
        modifier = Modifier.testTag(testTag)
    )
}

@Composable
private fun BlockerAppRuleRow(
    item: BlockerAppItem,
    showTodayUsage: Boolean,
    onToggleBlockDuringFocus: (Boolean) -> Unit,
    onToggleMindfulPause: (Boolean) -> Unit,
    onClickDailyLimit: () -> Unit
) {
    val hasAnyRule = item.blockDuringFocus || item.dailyLimitMinutes > 0 || item.mindfulPause

    Card(
        colors = CardDefaults.cardColors(containerColor = ElevatedCardSurface),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (hasAnyRule) ElectricIndigo.copy(alpha = 0.35f) else SubtleOutlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("blocker_app_card_${item.packageName}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppIconThumbnail(
                    packageName = item.packageName,
                    appName = item.appName,
                    size = 42.dp
                )

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.appName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitle = if (showTodayUsage) {
                        "Used today: ${UsageStatsHelper.formatMinutes(item.todayUsageMinutes)}"
                    } else {
                        item.packageName
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (item.isDailyLimitReached) CoralDanger else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Daily Limit Pill Button
                Surface(
                    color = when {
                        item.isDailyLimitReached -> CoralDangerContainer
                        item.dailyLimitMinutes > 0 -> WarmAmberContainer
                        else -> SurfaceContainerHigh
                    },
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(
                        width = 1.dp,
                        color = when {
                            item.isDailyLimitReached -> CoralDanger.copy(alpha = 0.5f)
                            item.dailyLimitMinutes > 0 -> WarmAmber.copy(alpha = 0.45f)
                            else -> SubtleOutline
                        }
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onClickDailyLimit)
                        .testTag("blocker_limit_btn_${item.packageName}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.HourglassTop,
                            contentDescription = "Set daily time limit for ${item.appName}",
                            tint = when {
                                item.isDailyLimitReached -> CoralDanger
                                item.dailyLimitMinutes > 0 -> WarmAmber
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (item.dailyLimitMinutes > 0) {
                                stringResource(R.string.blocker_daily_limit_format, item.dailyLimitMinutes)
                            } else {
                                stringResource(R.string.blocker_daily_limit_off)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = when {
                                item.isDailyLimitReached -> CoralDanger
                                item.dailyLimitMinutes > 0 -> WarmAmber
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }

            // Bottom control rows: Block During Focus switch, then Mindful Pause switch
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(SurfaceContainerHigh.copy(alpha = 0.55f))
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Block,
                        contentDescription = null,
                        tint = if (item.blockDuringFocus) SoftTeal else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.blocker_focus_toggle_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (item.blockDuringFocus) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }

                Switch(
                    checked = item.blockDuringFocus,
                    onCheckedChange = onToggleBlockDuringFocus,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = ElectricIndigo
                    ),
                    modifier = Modifier.testTag("blocker_focus_switch_${item.packageName}")
                )
            }

            // Mindful Pause ("Take a Breath"): a 10-second breathing pause every time the app opens
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(SurfaceContainerHigh.copy(alpha = 0.55f))
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Air,
                        contentDescription = null,
                        tint = if (item.mindfulPause) SoftTeal else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.blocker_mindful_pause_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (item.mindfulPause) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }

                Switch(
                    checked = item.mindfulPause,
                    onCheckedChange = onToggleMindfulPause,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = SoftTeal
                    ),
                    modifier = Modifier.testTag("blocker_mindful_switch_${item.packageName}")
                )
            }
        }
    }
}

private enum class WindDownTimeField { START, END }

private fun formatMinuteOfDay(minuteOfDay: Int): String {
    val safe = minuteOfDay.coerceIn(0, 1439)
    val hour24 = safe / 60
    val minute = safe % 60
    val period = if (hour24 >= 12) "PM" else "AM"
    val hour12 = if (hour24 % 12 == 0) 12 else hour24 % 12
    return String.format(Locale.US, "%d:%02d %s", hour12, minute, period)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WhitelistModeCard(
    enabled: Boolean,
    isFocusRunning: Boolean,
    allowedApps: List<InstalledAppInfo>,
    maxApps: Int,
    onToggle: (Boolean) -> Unit,
    onAddApp: () -> Unit,
    onRemoveApp: (String) -> Unit
) {
    val activeNow = enabled && isFocusRunning
    val accent = when {
        activeNow -> SoftTeal
        enabled -> ElectricIndigo
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val iconBg = when {
        activeNow -> SoftTealContainer
        enabled -> ElectricIndigoContainer
        else -> SurfaceContainerHigh
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = ElevatedCardSurface),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (enabled) accent.copy(alpha = 0.45f) else SubtleOutline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("blocker_whitelist_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(iconBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = stringResource(R.string.whitelist_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.whitelist_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (enabled) {
                        Text(
                            text = if (activeNow) {
                                stringResource(R.string.whitelist_status_active)
                            } else {
                                stringResource(R.string.whitelist_status_armed)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = accent
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Switch(
                    checked = enabled,
                    onCheckedChange = onToggle,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = if (activeNow) SoftTeal else ElectricIndigo
                    ),
                    modifier = Modifier.testTag("blocker_whitelist_switch")
                )
            }

            Text(
                text = stringResource(R.string.whitelist_allowed_count, allowedApps.size, maxApps),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                allowedApps.forEach { app ->
                    Surface(
                        color = SurfaceContainerHigh,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, SubtleOutline),
                        modifier = Modifier.testTag("blocker_whitelist_chip_${app.packageName}")
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = app.appName,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 150.dp)
                            )
                            IconButton(
                                onClick = { onRemoveApp(app.packageName) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.whitelist_remove_cd, app.appName),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }

                if (allowedApps.size < maxApps) {
                    Surface(
                        color = SoftTealContainer,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, SoftTeal.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = onAddApp)
                            .testTag("blocker_whitelist_add_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = SoftTeal,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = stringResource(R.string.whitelist_add_app),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = SoftTeal
                            )
                        }
                    }
                }
            }

            if (enabled && allowedApps.isEmpty()) {
                Text(
                    text = stringResource(R.string.whitelist_empty_warning),
                    style = MaterialTheme.typography.labelMedium,
                    color = WarmAmber
                )
            }
        }
    }
}

@Composable
private fun WhitelistPickerDialog(
    apps: List<InstalledAppInfo>,
    initiallySelected: List<String>,
    maxSelected: Int,
    onDismiss: () -> Unit,
    onConfirm: (List<String>) -> Unit
) {
    var selected by remember { mutableStateOf(initiallySelected) }
    var query by remember { mutableStateOf("") }
    val trimmedQuery = query.trim()
    val visibleApps = remember(apps, trimmedQuery) {
        if (trimmedQuery.isEmpty()) {
            apps
        } else {
            apps.filter {
                it.appName.contains(trimmedQuery, ignoreCase = true) ||
                    it.packageName.contains(trimmedQuery, ignoreCase = true)
            }
        }
    }
    val limitReached = selected.size >= maxSelected

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ElevatedCardSurface,
        title = {
            Text(
                text = stringResource(R.string.whitelist_picker_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.whitelist_picker_subtitle, maxSelected),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.whitelist_picker_search),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SoftTeal,
                        unfocusedBorderColor = SubtleOutline,
                        focusedContainerColor = SurfaceContainerHigh,
                        unfocusedContainerColor = SurfaceContainerHigh
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("whitelist_picker_search")
                )

                Text(
                    text = stringResource(R.string.whitelist_picker_selected, selected.size, maxSelected),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (limitReached) WarmAmber else MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (limitReached) {
                    Text(
                        text = stringResource(R.string.whitelist_picker_limit_reached),
                        style = MaterialTheme.typography.labelSmall,
                        color = WarmAmber
                    )
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .testTag("whitelist_picker_list")
                ) {
                    items(items = visibleApps, key = { it.packageName }) { app ->
                        val isSelected = app.packageName in selected
                        val canToggle = isSelected || !limitReached
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = canToggle) {
                                    selected = if (isSelected) {
                                        selected - app.packageName
                                    } else {
                                        selected + app.packageName
                                    }
                                }
                                .padding(horizontal = 4.dp, vertical = 6.dp)
                                .testTag("whitelist_picker_row_${app.packageName}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = isSelected,
                                onCheckedChange = null,
                                enabled = canToggle,
                                colors = CheckboxDefaults.colors(checkedColor = SoftTeal)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            AppIconThumbnail(
                                packageName = app.packageName,
                                appName = app.appName,
                                size = 34.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = app.appName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface.copy(
                                    alpha = if (canToggle) 1f else 0.4f
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(selected) },
                modifier = Modifier.testTag("whitelist_picker_save")
            ) {
                Text(
                    text = stringResource(R.string.action_save),
                    color = SoftTeal,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.action_cancel),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    )
}

@Composable
private fun WindDownCard(
    enabled: Boolean,
    startMinutes: Int,
    endMinutes: Int,
    onToggle: (Boolean) -> Unit,
    onClickStart: () -> Unit,
    onClickEnd: () -> Unit
) {
    // Re-check twice a minute so "Active now" flips on its own at the start/end time
    var nowMinutes by remember { mutableIntStateOf(currentMinuteOfDay()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            nowMinutes = currentMinuteOfDay()
        }
    }

    val activeNow = enabled && isMinuteInWindDownWindow(nowMinutes, startMinutes, endMinutes)
    val accent = when {
        activeNow -> WarmAmber
        enabled -> ElectricIndigo
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val iconBg = when {
        activeNow -> WarmAmberContainer
        enabled -> ElectricIndigoContainer
        else -> SurfaceContainerHigh
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = ElevatedCardSurface),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (enabled) accent.copy(alpha = 0.45f) else SubtleOutline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("blocker_wind_down_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(iconBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NightsStay,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = stringResource(R.string.winddown_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.winddown_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (enabled && startMinutes != endMinutes) {
                        Text(
                            text = if (activeNow) {
                                stringResource(R.string.winddown_status_active)
                            } else {
                                stringResource(R.string.winddown_status_armed, formatMinuteOfDay(startMinutes))
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = accent
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Switch(
                    checked = enabled,
                    onCheckedChange = onToggle,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = if (activeNow) WarmAmber else ElectricIndigo
                    ),
                    modifier = Modifier.testTag("blocker_wind_down_switch")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                WindDownTimePill(
                    label = stringResource(R.string.winddown_start_label),
                    minutes = startMinutes,
                    highlighted = enabled,
                    onClick = onClickStart,
                    testTag = "blocker_wind_down_start",
                    modifier = Modifier.weight(1f)
                )
                WindDownTimePill(
                    label = stringResource(R.string.winddown_end_label),
                    minutes = endMinutes,
                    highlighted = enabled,
                    onClick = onClickEnd,
                    testTag = "blocker_wind_down_end",
                    modifier = Modifier.weight(1f)
                )
            }

            if (startMinutes == endMinutes) {
                Text(
                    text = stringResource(R.string.winddown_same_time_warning),
                    style = MaterialTheme.typography.labelMedium,
                    color = WarmAmber
                )
            }
        }
    }
}

@Composable
private fun WindDownTimePill(
    label: String,
    minutes: Int,
    highlighted: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (highlighted) ElectricIndigoContainer else SurfaceContainerHigh,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (highlighted) ElectricIndigo.copy(alpha = 0.35f) else SubtleOutline
        ),
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = formatMinuteOfDay(minutes),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WindDownTimePickerDialog(
    title: String,
    initialMinutes: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    val timePickerState = rememberTimePickerState(
        initialHour = initialMinutes.coerceIn(0, 1439) / 60,
        initialMinute = initialMinutes.coerceIn(0, 1439) % 60,
        is24Hour = false
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ElevatedCardSurface,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                TimePicker(state = timePickerState)
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(timePickerState.hour * 60 + timePickerState.minute) },
                modifier = Modifier.testTag("wind_down_time_save")
            ) {
                Text(
                    text = stringResource(R.string.action_save),
                    color = SoftTeal,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.action_cancel),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DailyLimitPickerDialog(
    appName: String,
    initialMinutes: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    val presets = listOf(0, 15, 30, 45, 60, 90, 120)
    var selectedMinutes by remember(initialMinutes) { mutableIntStateOf(initialMinutes) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ElevatedCardSurface,
        title = {
            Text(
                text = stringResource(R.string.blocker_daily_limit_dialog_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    text = stringResource(R.string.blocker_daily_limit_dialog_subtitle, appName),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    presets.forEach { preset ->
                        val isSelected = selectedMinutes == preset
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedMinutes = preset },
                            label = {
                                Text(
                                    text = if (preset == 0) "Off" else "${preset}m",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricIndigoContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier.testTag("daily_limit_preset_$preset")
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Custom Limit",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (selectedMinutes == 0) "Off" else "${selectedMinutes} min / day",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selectedMinutes == 0) MaterialTheme.colorScheme.onSurfaceVariant else WarmAmber
                        )
                    }
                    Slider(
                        value = selectedMinutes.toFloat(),
                        onValueChange = { raw ->
                            val snapped = (raw / 5f).roundToInt() * 5
                            selectedMinutes = snapped.coerceIn(0, 240)
                        },
                        valueRange = 0f..240f,
                        colors = SliderDefaults.colors(
                            thumbColor = ElectricIndigo,
                            activeTrackColor = ElectricIndigo,
                            inactiveTrackColor = SurfaceContainerHigh
                        ),
                        modifier = Modifier.testTag("daily_limit_slider")
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(selectedMinutes) },
                modifier = Modifier.testTag("daily_limit_save_button")
            ) {
                Text(
                    text = stringResource(R.string.action_save),
                    color = SoftTeal,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("daily_limit_cancel_button")
            ) {
                Text(
                    text = stringResource(R.string.action_cancel),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    )
}
