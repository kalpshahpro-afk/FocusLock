package com.example.ui.groups

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.FocusLockApplication
import com.example.R
import com.example.data.remote.AvatarColorOptions
import com.example.data.remote.AvatarEmojiOptions
import com.example.data.remote.StudyGroupDoc
import com.example.data.remote.UserProfileDoc
import com.example.data.remote.onGoogleSignInClicked
import com.example.data.remote.signOutFromGoogle
import com.example.ui.theme.ElectricIndigo
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SoftTeal
import com.example.ui.theme.TabularStatTextStyle
import com.google.firebase.auth.FirebaseUser

@Composable
fun GroupsTabRoot(
    currentUser: FirebaseUser?,
    onShowSnackbar: (String) -> Unit,
    onProfileSynced: () -> Unit,
    onBeforeSignOut: suspend () -> Unit,
    modifier: Modifier = Modifier
) {
    if (currentUser == null) {
        GroupsSignInScreen(
            onAuthError = onShowSnackbar,
            modifier = modifier
        )
    } else {
        val uid = currentUser.uid
        key(uid) {
            AuthenticatedGroupsContent(
                currentUser = currentUser,
                onShowSnackbar = onShowSnackbar,
                onProfileSynced = onProfileSynced,
                onBeforeSignOut = onBeforeSignOut,
                modifier = modifier
            )
        }
    }
}

@Composable
private fun GroupsSignInScreen(
    onAuthError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var isLoading by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("groups_sign_in_screen"),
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
            Text(
                text = stringResource(R.string.nav_groups),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )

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
                            .aspectRatio(16f / 10f)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_groups_preview_1795351895641),
                            contentDescription = stringResource(R.string.groups_sign_in_title),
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
                                            MaterialTheme.colorScheme.surfaceContainer
                                        ),
                                        startY = 180f
                                    )
                                )
                        )
                    }

                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.groups_sign_in_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.groups_sign_in_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Button(
                            onClick = {
                                isLoading = true
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    onAuthSuccess = { isLoading = false },
                                    onAuthError = { msg ->
                                        isLoading = false
                                        onAuthError(msg)
                                    },
                                    scope = scope,
                                    onAuthCancelled = { isLoading = false }
                                )
                            },
                            enabled = !isLoading,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricIndigo,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("google_sign_in_button")
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Login,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.groups_sign_in_button),
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedGroupsContent(
    currentUser: FirebaseUser,
    onShowSnackbar: (String) -> Unit,
    onProfileSynced: () -> Unit,
    onBeforeSignOut: suspend () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val app = context.applicationContext as FocusLockApplication
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val groupsViewModel: GroupsViewModel = viewModel(
        key = currentUser.uid,
        factory = GroupsViewModel.Factory(
            groupsRepository = app.groupsRepository,
            focusRepository = app.repository,
            currentUserId = currentUser.uid
        )
    )

    val profileState by groupsViewModel.profileState.collectAsStateWithLifecycle()
    val myGroupsState by groupsViewModel.myGroupsState.collectAsStateWithLifecycle()
    val selectedGroupId by groupsViewModel.selectedGroupId.collectAsStateWithLifecycle()
    val groupDetailState by groupsViewModel.groupDetailState.collectAsStateWithLifecycle()
    val isSubmitting by groupsViewModel.isSubmitting.collectAsStateWithLifecycle()

    LaunchedEffect(groupsViewModel) {
        groupsViewModel.events.collect { event ->
            when (event) {
                is GroupsUiEvent.Message -> onShowSnackbar(event.text)
                is GroupsUiEvent.Error -> onShowSnackbar(event.text)
                GroupsUiEvent.ProfileSaved -> onProfileSynced()
            }
        }
    }

    when (val pState = profileState) {
        is GroupsLoadState.Loading -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = ElectricIndigo)
            }
        }

        is GroupsLoadState.Error -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = pState.message,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center
                )
            }
        }

        is GroupsLoadState.Success -> {
            val profile = pState.data
            if (profile == null) {
                ProfileSetupScreen(
                    suggestedName = currentUser.displayName.orEmpty(),
                    isSubmitting = isSubmitting,
                    onSaveProfile = groupsViewModel::saveProfile,
                    onSignOut = {
                        signOutFromGoogle(
                            credentialManager = credentialManager,
                            scope = scope,
                            beforeSignOut = onBeforeSignOut
                        )
                    },
                    modifier = modifier
                )
            } else if (selectedGroupId != null) {
                GroupDetailScreen(
                    detailState = groupDetailState,
                    currentUserId = currentUser.uid,
                    isSubmitting = isSubmitting,
                    onBack = groupsViewModel::closeGroupDetail,
                    onLeaveGroup = groupsViewModel::leaveGroup,
                    onDeleteGroup = groupsViewModel::deleteGroup,
                    modifier = modifier
                )
            } else {
                GroupsDashboardScreen(
                    profile = profile,
                    groupsState = myGroupsState,
                    isSubmitting = isSubmitting,
                    onOpenGroup = groupsViewModel::openGroup,
                    onCreateGroup = groupsViewModel::createGroup,
                    onJoinGroup = groupsViewModel::joinGroupByCode,
                    onEditProfile = groupsViewModel::saveProfile,
                    onSignOut = {
                        signOutFromGoogle(
                            credentialManager = credentialManager,
                            scope = scope,
                            beforeSignOut = onBeforeSignOut
                        )
                    },
                    modifier = modifier
                )
            }
        }
    }
}

@Composable
private fun ProfileSetupScreen(
    suggestedName: String,
    isSubmitting: Boolean,
    onSaveProfile: (String, String, Long) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    var displayName by remember(suggestedName) {
        mutableStateOf(suggestedName.trim().take(30))
    }
    var selectedEmoji by remember { mutableStateOf(AvatarEmojiOptions.first()) }
    var selectedColor by remember { mutableLongStateOf(AvatarColorOptions.first()) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("profile_setup_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.groups_profile_setup_title),
                    style = MaterialTheme.typography.headlineSmall
                )
                TextButton(onClick = onSignOut) {
                    Text(
                        text = stringResource(R.string.groups_sign_out),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                text = stringResource(R.string.groups_profile_setup_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AvatarBadge(
                        emoji = selectedEmoji,
                        colorHex = selectedColor,
                        sizeDp = 76,
                        showLiveDot = true
                    )

                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { if (it.length <= 30) displayName = it },
                        label = { Text(stringResource(R.string.groups_display_name_label)) },
                        placeholder = { Text(stringResource(R.string.groups_display_name_placeholder)) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_display_name_input")
                    )

                    AvatarPickerControls(
                        selectedEmoji = selectedEmoji,
                        selectedColor = selectedColor,
                        onSelectEmoji = { selectedEmoji = it },
                        onSelectColor = { selectedColor = it }
                    )

                    Button(
                        onClick = { onSaveProfile(displayName, selectedEmoji, selectedColor) },
                        enabled = !isSubmitting && displayName.trim().isNotEmpty(),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricIndigo,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("save_profile_setup_button")
                    ) {
                        if (isSubmitting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.groups_profile_save_continue),
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupsDashboardScreen(
    profile: UserProfileDoc,
    groupsState: GroupsLoadState<List<StudyGroupDoc>>,
    isSubmitting: Boolean,
    onOpenGroup: (String) -> Unit,
    onCreateGroup: (String) -> Unit,
    onJoinGroup: (String) -> Unit,
    onEditProfile: (String, String, Long) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showCreateDialog by remember { mutableStateOf(false) }
    var showJoinDialog by remember { mutableStateOf(false) }
    var showEditProfileDialog by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("groups_dashboard_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .statusBarsPadding(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "top_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.nav_groups),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("groups_sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = stringResource(R.string.groups_sign_out),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Profile Summary Card
            item(key = "profile_card") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            AvatarBadge(
                                emoji = profile.avatarEmoji,
                                colorHex = profile.avatarColorHex,
                                sizeDp = 48,
                                showLiveDot = profile.studyingActive
                            )
                            Column {
                                Text(
                                    text = profile.displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (profile.studyingActive) {
                                        "Focusing live • ${profile.activeSubjectTag.ifBlank { "Focus" }}"
                                    } else {
                                        "Ready to study with friends"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (profile.studyingActive) SoftTeal else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        IconButton(
                            onClick = { showEditProfileDialog = true },
                            modifier = Modifier.testTag("edit_profile_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = stringResource(R.string.cd_edit_profile),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Create / Join Action Row
            item(key = "actions_row") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = { showCreateDialog = true },
                        enabled = !isSubmitting,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricIndigo,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("create_group_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.groups_create_button))
                    }

                    FilledTonalButton(
                        onClick = { showJoinDialog = true },
                        enabled = !isSubmitting,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("join_group_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Key,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.groups_join_button))
                    }
                }
            }

            // Groups List
            when (groupsState) {
                is GroupsLoadState.Loading -> {
                    item(key = "loading_groups") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 36.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = ElectricIndigo)
                        }
                    }
                }

                is GroupsLoadState.Error -> {
                    item(key = "error_groups") {
                        Text(
                            text = groupsState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                is GroupsLoadState.Success -> {
                    val groups = groupsState.data
                    if (groups.isEmpty()) {
                        item(key = "empty_groups") {
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 24.dp, vertical = 34.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(60.dp)
                                            .clip(CircleShape)
                                            .background(ElectricIndigo.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Groups,
                                            contentDescription = null,
                                            tint = SoftTeal,
                                            modifier = Modifier.size(30.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Text(
                                        text = stringResource(R.string.groups_empty_title),
                                        style = MaterialTheme.typography.titleLarge,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = stringResource(R.string.groups_empty_subtitle),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    } else {
                        items(groups, key = { it.id }) { group ->
                            StudyGroupListCard(
                                group = group,
                                onClick = { onOpenGroup(group.id) },
                                onShareClick = {
                                    shareGroupInviteCode(context, group.name, group.inviteCode)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateGroupDialog(
            onConfirm = { name ->
                showCreateDialog = false
                onCreateGroup(name)
            },
            onDismiss = { showCreateDialog = false }
        )
    }

    if (showJoinDialog) {
        JoinGroupDialog(
            onConfirm = { code ->
                showJoinDialog = false
                onJoinGroup(code)
            },
            onDismiss = { showJoinDialog = false }
        )
    }

    if (showEditProfileDialog) {
        EditProfileDialog(
            currentProfile = profile,
            onConfirm = { name, emoji, color ->
                showEditProfileDialog = false
                onEditProfile(name, emoji, color)
            },
            onDismiss = { showEditProfileDialog = false }
        )
    }
}

@Composable
private fun StudyGroupListCard(
    group: StudyGroupDoc,
    onClick: () -> Unit,
    onShareClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag("study_group_card_${group.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = group.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Text(
                            text = group.inviteCode,
                            style = TabularStatTextStyle.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 12.sp,
                                letterSpacing = 1.5.sp
                            ),
                            color = SoftTeal,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Text(
                        text = "${group.memberCount} ${if (group.memberCount == 1L) "member" else "members"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onShareClick) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = stringResource(R.string.cd_share_invite),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun AvatarPickerControls(
    selectedEmoji: String,
    selectedColor: Long,
    onSelectEmoji: (String) -> Unit,
    onSelectColor: (Long) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = stringResource(R.string.groups_avatar_emoji_label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(AvatarEmojiOptions) { emoji ->
                val active = emoji == selectedEmoji
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(
                            if (active) ElectricIndigo.copy(alpha = 0.28f)
                            else MaterialTheme.colorScheme.surfaceContainerHigh
                        )
                        .border(
                            width = if (active) 2.dp else 1.dp,
                            color = if (active) SoftTeal else MaterialTheme.colorScheme.outlineVariant,
                            shape = CircleShape
                        )
                        .clickable { onSelectEmoji(emoji) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = emoji, fontSize = 20.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        Text(
            text = stringResource(R.string.groups_avatar_color_label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            AvatarColorOptions.forEach { hex ->
                val active = selectedColor == hex
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(hex))
                        .border(
                            width = if (active) 2.5.dp else 0.dp,
                            color = if (active) Color.White else Color.Transparent,
                            shape = CircleShape
                        )
                        .clickable { onSelectColor(hex) },
                    contentAlignment = Alignment.Center
                ) {
                    if (active) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CreateGroupDialog(
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var groupName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = { Text(stringResource(R.string.groups_create_dialog_title)) },
        text = {
            OutlinedTextField(
                value = groupName,
                onValueChange = { if (it.length <= 40) groupName = it },
                label = { Text(stringResource(R.string.groups_group_name_label)) },
                placeholder = { Text(stringResource(R.string.groups_group_name_placeholder)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_group_name_input")
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(groupName) },
                enabled = groupName.trim().isNotEmpty(),
                modifier = Modifier.testTag("confirm_create_group_button")
            ) {
                Text(stringResource(R.string.groups_create_button))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
private fun JoinGroupDialog(
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var code by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = { Text(stringResource(R.string.groups_join_dialog_title)) },
        text = {
            OutlinedTextField(
                value = code,
                onValueChange = { input ->
                    val cleaned = input.uppercase().filter { it.isLetterOrDigit() }.take(6)
                    code = cleaned
                },
                label = { Text(stringResource(R.string.groups_invite_code_label)) },
                placeholder = { Text(stringResource(R.string.groups_invite_code_placeholder)) },
                singleLine = true,
                textStyle = TabularStatTextStyle.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    letterSpacing = 3.sp
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("join_group_code_input")
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(code) },
                enabled = code.length == 6,
                modifier = Modifier.testTag("confirm_join_group_button")
            ) {
                Text(stringResource(R.string.groups_join_button))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
private fun EditProfileDialog(
    currentProfile: UserProfileDoc,
    onConfirm: (String, String, Long) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember(currentProfile) { mutableStateOf(currentProfile.displayName) }
    var emoji by remember(currentProfile) { mutableStateOf(currentProfile.avatarEmoji) }
    var color by remember(currentProfile) { mutableLongStateOf(currentProfile.avatarColorHex) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = { Text(stringResource(R.string.groups_profile_edit_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 30) name = it },
                    label = { Text(stringResource(R.string.groups_display_name_label)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                AvatarPickerControls(
                    selectedEmoji = emoji,
                    selectedColor = color,
                    onSelectEmoji = { emoji = it },
                    onSelectColor = { color = it }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, emoji, color) },
                enabled = name.trim().isNotEmpty()
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
